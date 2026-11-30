package com.hofra.app;

public class CostValidator {

    public static final CostValidator INSTANCE = new CostValidator();

    public static Double parseValidTndCost(String rawInput) {
        if (rawInput == null) {
            return null;
        }
        String cleaned = rawInput.trim().replace(',', '.');
        if (cleaned.isEmpty()) {
            return null;
        }
        try {
            double amount = Double.parseDouble(cleaned);
            if (!Double.isFinite(amount) || amount <= 0.0) {
                return null;
            }
            return amount;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}