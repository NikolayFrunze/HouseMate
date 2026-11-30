package com.example.housemate.dto;

import java.math.BigDecimal;

/**
 * Data sent to the backend to add an expense to the house of the user (POST /users/{userId}/expenses).
 * Gson converts it to JSON: {"name": "...", "amount": 80.00}
 */
public class CreateExpenseRequest {

    // Name of the expense, for example "Light"
    public final String name;
    // Total amount of the expense
    public final BigDecimal amount;

    public CreateExpenseRequest(String name, BigDecimal amount) {
        this.name = name;
        this.amount = amount;
    }
}
