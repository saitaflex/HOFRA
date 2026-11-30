package com.hofra.app.payment;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Date;
import java.util.List;

public class PaymentLogicTest {

    private static long millimes(List<Double> shares) {
        long sum = 0;
        for (double d : shares) sum += Math.round(d * 1000);
        return sum;
    }

    @Test
    public void equalSplit() {
        List<Double> s = CostSplitter.split(450, 3);
        assertEquals(3, s.size());
        for (double d : s) assertEquals(150.0, d, 1e-9);
    }

    @Test
    public void unevenSplitAddsUpExactly() {
        List<Double> s = CostSplitter.split(100, 3);           // 33.334 + 33.333 + 33.333
        assertEquals(100_000, millimes(s));
        assertEquals(33.334, s.get(0), 1e-9);
        assertEquals(33.333, s.get(2), 1e-9);
    }

    @Test(expected = IllegalArgumentException.class)
    public void noParticipantsIsRejected() {
        CostSplitter.split(100, 0);
    }

    @Test
    public void receiptNumbersAreWellFormedAndUnique() {
        String a = ReceiptNumber.create(new Date()), b = ReceiptNumber.create(new Date());
        assertTrue(ReceiptNumber.isValid(a));
        assertNotEquals(a, b);
        assertFalse(ReceiptNumber.isValid("HOFRA-2026-XYZ"));
    }

    @Test
    public void onlineAndOfflineMethods() {
        assertTrue(PaymentMethod.FLOUCI.online);
        assertTrue(PaymentMethod.KONNECT.online);
        assertTrue(PaymentMethod.D17.online);
        assertFalse(PaymentMethod.CASH.online);
        assertFalse(PaymentMethod.IN_PERSON.online);
    }
}
