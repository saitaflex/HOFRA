package com.hofra.app;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        EditText etCost = findViewById(R.id.etRepairCostTnd);
        TextView tvError = findViewById(R.id.tvCostError);
        Button btnSave = findViewById(R.id.btnSaveRepairCost);

        btnSave.setOnClickListener(v -> {
            Double validCost = CostValidator.INSTANCE.parseValidTndCost(etCost.getText().toString());
            if (validCost == null) {
                tvError.setText("Enter a repair cost greater than 0 TND.");
                tvError.setVisibility(View.VISIBLE);
            } else {
                tvError.setVisibility(View.GONE);
                Toast.makeText(this, "Valid cost: " + validCost + " TND", Toast.LENGTH_SHORT).show();
            }
        });
    }
}