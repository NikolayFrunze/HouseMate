package com.example.housemate.ui;

import com.example.housemate.R;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.housemate.dto.CreateExpenseRequest;
import com.example.housemate.dto.ExpenseResponse;
import com.example.housemate.dto.ExpensesResponse;
import com.example.housemate.network.ApiClient;

import java.math.BigDecimal;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Screen opened from the "Expenses" button of {@link UserActivity}.
 * - If the user belongs to a house, the expenses of that house are shown, together with
 *   the amount each tenant has to pay (the backend does the split, without the landlord).
 * - Landlords also see a form to add expenses to their house.
 * - If the user does not belong to any house, a message is shown instead.
 */
public class ExpenseActivity extends AppCompatActivity {

    private static final String TAG = "ExpenseActivity";

    // Id of the logged user, received from UserActivity
    private long userId;
    // True if the logged user is a landlord (only landlords can add expenses)
    private boolean isLandlord;

    // Message shown at the top ("Loading...", "You don't belong to any house", errors...)
    private TextView textMessage;
    // Card with the summary and the expenses (shown when there is data)
    private View cardExpenses;
    // Text with the total and the number of members
    private TextView textSummary;
    // Container where one row per expense is added
    private LinearLayout layoutExpenseItems;
    // Card with the form to add an expense (landlords only)
    private View layoutExpenseForm;
    // Fields and button of the add expense form
    private EditText editExpenseName, editExpenseAmount;
    private Button buttonAddExpense;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.expense_activity);

        // Read the user id sent by UserActivity (-1 if it is missing)
        userId = getIntent().getLongExtra(UserActivity.EXTRA_USER_ID, -1L);
        if (userId == -1L) {
            Toast.makeText(this, R.string.invalid_data, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // Read the role saved at login (the same value UserActivity uses)
        SharedPreferences sharedPref = getSharedPreferences(LoginActivity.PREFS_NAME, Context.MODE_PRIVATE);
        isLandlord = "Landlord".equals(sharedPref.getString(UserActivity.EXTRA_ROLE, ""));

        // Link the Java variables with the views in the XML
        textMessage = findViewById(R.id.textExpenseMessage);
        cardExpenses = findViewById(R.id.cardExpenses);
        textSummary = findViewById(R.id.textExpenseSummary);
        layoutExpenseItems = findViewById(R.id.layoutExpenseItems);
        layoutExpenseForm = findViewById(R.id.layoutExpenseForm);
        editExpenseName = findViewById(R.id.editExpenseName);
        editExpenseAmount = findViewById(R.id.editExpenseAmount);
        buttonAddExpense = findViewById(R.id.buttonAddExpense);

        buttonAddExpense.setOnClickListener(view -> addExpense());

        // The add form depends only on the role: landlords always see it
        layoutExpenseForm.setVisibility(isLandlord ? View.VISIBLE : View.GONE);

        loadExpenses();
    }

    /**
     * Asks the backend for the expenses of the user's house (GET /users/{userId}/expenses).
     * 200 -> show the expenses, 404 -> the user has no house, anything else -> error.
     */
    private void loadExpenses() {
        showMessage(R.string.expenses_loading);

        ApiClient.expenseApi().getExpenses(userId).enqueue(new Callback<ExpensesResponse>() {

            @Override
            public void onResponse(Call<ExpensesResponse> call, Response<ExpensesResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    showExpenses(response.body());
                } else if (response.code() == 404) {
                    // The user does not belong to any house
                    showMessage(R.string.expenses_not_in_house);
                } else {
                    showError();
                }
            }

            @Override
            public void onFailure(Call<ExpensesResponse> call, Throwable t) {
                Log.e(TAG, "No se pudieron cargar los gastos", t);
                showError();
            }
        });
    }

    /**
     * Shows the summary and one row per expense.
     */
    private void showExpenses(ExpensesResponse data) {
        // Nothing to show yet: the house exists but has no expenses
        if (data.expenses == null || data.expenses.isEmpty()) {
            cardExpenses.setVisibility(View.GONE);
            textMessage.setText(R.string.expenses_empty);
            textMessage.setVisibility(View.VISIBLE);
            return;
        }

        textMessage.setVisibility(View.GONE);
        cardExpenses.setVisibility(View.VISIBLE);

        String people = getResources().getQuantityString(
                R.plurals.expense_people_count, (int) data.memberCount, (int) data.memberCount);
        textSummary.setText(getString(R.string.expenses_summary_format,
                formatAmount(data.totalAmount), people));

        // Remove the rows of a previous load, then add one row per expense
        layoutExpenseItems.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        for (ExpenseResponse expense : data.expenses) {
            View row = inflater.inflate(R.layout.item_expense, layoutExpenseItems, false);

            ((TextView) row.findViewById(R.id.textExpenseName))
                    .setText(getString(R.string.expense_item_format, expense.name, formatAmount(expense.amount)));

            ((TextView) row.findViewById(R.id.textExpenseDetail))
                    .setText(getString(R.string.expense_share_format, people, formatAmount(expense.sharePerPerson)));

            layoutExpenseItems.addView(row);
        }
    }

    /**
     * Reads the form and adds the expense to the house (POST /users/{userId}/expenses).
     * On success the form is cleared and the list is reloaded.
     */
    private void addExpense() {
        String name = editExpenseName.getText().toString().trim();
        String amountText = editExpenseAmount.getText().toString().trim();

        if (name.isEmpty() || amountText.isEmpty()) {
            Toast.makeText(this, R.string.house_fields_required, Toast.LENGTH_SHORT).show();
            return;
        }

        BigDecimal amount;
        try {
            amount = new BigDecimal(amountText);
        } catch (NumberFormatException e) {
            Toast.makeText(this, R.string.expense_invalid_amount, Toast.LENGTH_SHORT).show();
            return;
        }
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            Toast.makeText(this, R.string.expense_invalid_amount, Toast.LENGTH_SHORT).show();
            return;
        }

        // Disable the button while the request is running
        buttonAddExpense.setEnabled(false);

        ApiClient.expenseApi()
                .addExpense(userId, new CreateExpenseRequest(name, amount))
                .enqueue(new Callback<ExpenseResponse>() {

                    @Override
                    public void onResponse(Call<ExpenseResponse> call, Response<ExpenseResponse> response) {
                        buttonAddExpense.setEnabled(true);
                        if (response.isSuccessful()) {
                            Toast.makeText(ExpenseActivity.this, R.string.expense_added, Toast.LENGTH_SHORT).show();
                            editExpenseName.setText("");
                            editExpenseAmount.setText("");
                            loadExpenses();
                        } else if (response.code() == 404) {
                            Toast.makeText(ExpenseActivity.this, R.string.expenses_not_in_house, Toast.LENGTH_LONG).show();
                        } else {
                            Toast.makeText(ExpenseActivity.this, R.string.invalid_data, Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<ExpenseResponse> call, Throwable t) {
                        Log.e(TAG, "No se pudo añadir el gasto", t);
                        buttonAddExpense.setEnabled(true);
                        Toast.makeText(ExpenseActivity.this, R.string.server_unreachable, Toast.LENGTH_LONG).show();
                    }
                });
    }

    /**
     * Shows only a message (loading, no house) and hides the expense card.
     */
    private void showMessage(int messageResId) {
        cardExpenses.setVisibility(View.GONE);
        textMessage.setText(messageResId);
        textMessage.setVisibility(View.VISIBLE);
    }

    /**
     * Shows an error when the expenses could not be loaded from the server.
     */
    private void showError() {
        cardExpenses.setVisibility(View.GONE);
        textMessage.setText(R.string.server_unreachable);
        textMessage.setVisibility(View.VISIBLE);
        Toast.makeText(this, R.string.server_unreachable, Toast.LENGTH_LONG).show();
    }

    /**
     * Formats an amount without useless zeros: 80.00 -> "80", 16.50 -> "16.5".
     */
    private String formatAmount(BigDecimal amount) {
        if (amount == null) {
            return "0";
        }
        return amount.stripTrailingZeros().toPlainString();
    }
}
