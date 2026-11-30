package com.hofra.app.payment;

import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** US-08: unique, hard-to-guess receipt numbers, e.g. HOFRA-20261201-K7Q2M9. */
public final class ReceiptNumber {
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // no 0/O/1/I
    private static final SecureRandom RNG = new SecureRandom();

    private ReceiptNumber() { }

    public static String create(Date when) {
        SimpleDateFormat f = new SimpleDateFormat("yyyyMMdd", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("Africa/Tunis"));
        StringBuilder sb = new StringBuilder("HOFRA-").append(f.format(when)).append('-');
        for (int i = 0; i < 6; i++) sb.append(ALPHABET.charAt(RNG.nextInt(ALPHABET.length())));
        return sb.toString();
    }

    public static boolean isValid(String s) {
        return s != null && s.matches("HOFRA-\\d{8}-[" + ALPHABET + "]{6}");
    }
}
