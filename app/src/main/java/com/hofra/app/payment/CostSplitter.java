package com.hofra.app.payment;

import java.util.ArrayList;
import java.util.List;

/**
 * US-05: the repair cost is split into equal shares between the citizens who reported the pothole.
 * Works in millimes (1 TND = 1000 millimes) so the shares always add up exactly to the cost.
 */
public final class CostSplitter {
    private CostSplitter() { }

    public static List<Double> split(double totalTnd, int people) {
        if (people <= 0) throw new IllegalArgumentException("No participants");
        if (totalTnd <= 0) throw new IllegalArgumentException("Cost must be positive");
        long total = Math.round(totalTnd * 1000);
        long base = total / people;
        long remainder = total % people;
        List<Double> shares = new ArrayList<>(people);
        for (int i = 0; i < people; i++) {
            long m = base + (i < remainder ? 1 : 0);  // first shares absorb the leftover millimes
            shares.add(m / 1000d);
        }
        return shares;
    }
}
