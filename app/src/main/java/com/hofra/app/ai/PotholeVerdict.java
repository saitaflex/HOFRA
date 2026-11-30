package com.hofra.app.ai;

/**
 * US-12 decision rules on top of the YOLOv8n pothole model (pure Java, unit-tested).
 * Thresholds were checked on sample images: potholes scored 0.37 to 0.62, empty road below 0.06.
 */
public final class PotholeVerdict {

    public static final float POTHOLE_THRESHOLD = 0.35f;    // report photo accepted
    public static final float CLEAR_THRESHOLD = 0.25f;      // repair photo: no pothole left

    public enum Severity { LOW, MEDIUM, HIGH }

    public final float confidence;       // best pothole score 0..1
    public final float largestAreaRatio; // largest pothole box / image area
    public final int detections;         // boxes above CLEAR_THRESHOLD

    public PotholeVerdict(float confidence, float largestAreaRatio, int detections) {
        this.confidence = confidence;
        this.largestAreaRatio = largestAreaRatio;
        this.detections = detections;
    }

    public boolean isPothole() {
        return confidence >= POTHOLE_THRESHOLD;
    }

    /** For the construction worker's "after" photo: the repair is confirmed when no pothole is detected. */
    public boolean isRepaired() {
        return confidence < CLEAR_THRESHOLD;
    }

    public Severity severity() {
        if (largestAreaRatio >= 0.08f || detections >= 4) return Severity.HIGH;
        if (largestAreaRatio >= 0.02f || detections >= 2) return Severity.MEDIUM;
        return Severity.LOW;
    }

    /**
     * Reads YOLOv8 output0 ([1][37][8400]: rows 0..3 = cx, cy, w, h in pixels of the 640 input, row 4 =
     * pothole score, rows 5..36 = mask coefficients, not needed here).
     */
    public static PotholeVerdict fromOutput(float[][] rows, int inputSize) {
        float best = 0f, bestArea = 0f;
        int count = 0;
        int n = rows[4].length;
        float imageArea = (float) inputSize * inputSize;
        for (int i = 0; i < n; i++) {
            float s = rows[4][i];
            if (s > best) best = s;
            if (s >= CLEAR_THRESHOLD) {
                count++;
                float area = Math.max(0f, rows[2][i]) * Math.max(0f, rows[3][i]) / imageArea;
                if (area > bestArea) bestArea = area;
            }
        }
        // Overlapping anchors fire on the same pothole: estimate distinct potholes roughly.
        int distinct = count == 0 ? 0 : Math.max(1, Math.round(count / 6f));
        return new PotholeVerdict(best, Math.min(1f, bestArea), distinct);
    }
}
