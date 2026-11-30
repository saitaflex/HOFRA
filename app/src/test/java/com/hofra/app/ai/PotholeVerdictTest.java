package com.hofra.app.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PotholeVerdictTest {

    /** Builds a fake YOLOv8 output0 [37][n] with one box. */
    private static float[][] output(int n, int index, float score, float w, float h) {
        float[][] rows = new float[37][n];
        rows[2][index] = w;
        rows[3][index] = h;
        rows[4][index] = score;
        return rows;
    }

    @Test
    public void emptyRoadIsNotAPothole() {
        PotholeVerdict v = PotholeVerdict.fromOutput(new float[37][8400], 640);
        assertFalse(v.isPothole());
        assertTrue(v.isRepaired());
        assertEquals(0, v.detections);
    }

    @Test
    public void confidentLargePotholeIsHighSeverity() {
        PotholeVerdict v = PotholeVerdict.fromOutput(output(8400, 100, 0.62f, 300, 200), 640); // ~14.6% of image
        assertTrue(v.isPothole());
        assertFalse(v.isRepaired());
        assertEquals(PotholeVerdict.Severity.HIGH, v.severity());
    }

    @Test
    public void smallPotholeIsLowSeverity() {
        PotholeVerdict v = PotholeVerdict.fromOutput(output(8400, 5, 0.40f, 40, 40), 640);
        assertTrue(v.isPothole());
        assertEquals(PotholeVerdict.Severity.LOW, v.severity());
    }

    @Test
    public void uncertainScoreIsNeitherConfirmedNorRepaired() {
        PotholeVerdict v = PotholeVerdict.fromOutput(output(8400, 7, 0.30f, 100, 100), 640);
        assertFalse(v.isPothole());   // below 0.35: ask to retake
        assertFalse(v.isRepaired());  // above 0.25: repair not confirmed
    }
}
