package com.hofra.app.core;

/** Input rules (pure Java, unit-tested). */
public final class Validators {
    private Validators() { }

    public static final int MIN_PASSWORD = 8;
    private static final String TN_PREFIX = "+216";

    /**
     * Normalises a Tunisian mobile number to E.164 (+216XXXXXXXX). Accepts "22 123 456", "0021622123456",
     * "+216 22123456". Returns null when the number is not a valid 8-digit Tunisian number.
     */
    public static String toE164Tunisia(String raw) {
        if (raw == null) return null;
        String digits = raw.replaceAll("[^0-9+]", "");
        if (digits.startsWith("00216")) digits = "+216" + digits.substring(5);
        if (digits.startsWith("+216")) digits = digits.substring(4);
        if (digits.startsWith("+")) return null; // another country
        if (!digits.matches("[2-9][0-9]{7}")) return null;
        return TN_PREFIX + digits;
    }

    /**
     * Email-style identifier used for phone + password login (Firebase email/password provider).
     * The phone itself is verified once by SMS at sign-up.
     */
    public static String loginIdForPhone(String e164) {
        return e164.replace("+", "") + "@phone.hofra.app";
    }

    /** At least 8 characters with at least one letter and one digit. */
    public static boolean isStrongPassword(String p) {
        if (p == null || p.length() < MIN_PASSWORD) return false;
        boolean letter = false, digit = false;
        for (char c : p.toCharArray()) {
            if (Character.isLetter(c)) letter = true;
            if (Character.isDigit(c)) digit = true;
        }
        return letter && digit;
    }

    public static boolean isValidName(String n) {
        return n != null && n.trim().length() >= 2 && n.trim().length() <= 60;
    }

    public static boolean isValidSmsCode(String c) {
        return c != null && c.matches("[0-9]{6}");
    }

    /** Repair cost in TND: positive, at most 1,000,000, at most 3 decimals (millimes). */
    public static boolean isValidCost(double cost) {
        return cost > 0 && cost <= 1_000_000 && Math.abs(cost * 1000 - Math.round(cost * 1000)) < 1e-6;
    }

    /** Trims and limits free text (notes, chat, reasons) to keep documents small. */
    public static String cleanText(String s, int max) {
        if (s == null) return "";
        String t = s.trim().replaceAll("\\s+", " ");
        return t.length() > max ? t.substring(0, max) : t;
    }
}
