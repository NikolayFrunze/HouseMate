package com.example.housemate.ui;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.housemate.R;

public class ProfileActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.profile_activity); // créalo con TextView
        // Lee SharedPreferences y rellena los TextView
    }
}