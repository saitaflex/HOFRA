package com.hofra.app.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * US-12 (SCRUM-21): checks the exact edges of the AI decision rules,
 * so a change to a threshold is caught by the tests.
 */
public class PotholeVerdictThresholdsTest {

    // --- Report photo: accepted from 0.35 ---

    @Test
    public void scoreExactlyAtPotholeThresholdIsAccepted() {
        assertTrue(new PotholeVerdict(0.35f, 0.01f, 1).isPothole());
    }

    @Test
    public void scoreJustBelowPotholeThresholdIsRejected() {
        assertFalse(new PotholeVerdict(0.349f, 0.01f, 1).isPothole());
    }

    // --- Repair photo: confirmed below 0.25 ---

    @Test
    public void scoreJustBelowClearThresholdConfirmsRepair() {
        assertTrue(new PotholeVerdict(0.249f, 0f, 0).isRepaired());
    }

    @Test
    public void scoreExactlyAtClearThresholdIsNotRepaired() {
        assertFalse(new PotholeVerdict(0.25f, 0f, 0).isRepaired());
    }

    // --- Severity by size of the largest pothole ---

    @Test
    public void areaAtTwoPercentIsMedium() {
        assertEquals(PotholeVerdict.Severity.MEDIUM, new PotholeVerdict(0.5f, 0.02f, 1).severity());
    }

    @Test
    public void areaJustBelowTwoPercentIsLow() {
        assertEquals(PotholeVerdict.Severity.LOW, new PotholeVerdict(0.5f, 0.019f, 1).severity());
    }

    @Test
    public void areaAtEightPercentIsHigh() {
        assertEquals(PotholeVerdict.Severity.HIGH, new PotholeVerdict(0.5f, 0.08f, 1).severity());
    }

    @Test
    public void areaJustBelowEightPercentIsMedium() {
        assertEquals(PotholeVerdict.Severity.MEDIUM, new PotholeVerdict(0.5f, 0.079f, 1).severity());
    }

    // --- Severity by number of potholes in the photo ---

    @Test
    public void twoSmallPotholesAreMedium() {
        assertEquals(PotholeVerdict.Severity.MEDIUM, new PotholeVerdict(0.5f, 0.01f, 2).severity());
    }

    @Test
    public void fourSmallPotholesAreHigh() {
        assertEquals(PotholeVerdict.Severity.HIGH, new PotholeVerdict(0.5f, 0.01f, 4).severity());
    }

    @Test
    public void threeSmallPotholesStayMedium() {
        assertEquals(PotholeVerdict.Severity.MEDIUM, new PotholeVerdict(0.5f, 0.01f, 3).severity());
    }

    // --- Boundary and extreme value tests ---

    @Test
    public void scoreOfZeroIsNotAPothole() {
        assertFalse(new PotholeVerdict(0.0f, 0.0f, 0).isPothole());
    }

    @Test
    public void scoreOfOneIsAPothole() {
        assertTrue(new PotholeVerdict(1.0f, 0.05f, 1).isPothole());
    }

    @Test
    public void areaAboveOneHundredPercentIsHighSeverity() {
        assertEquals(PotholeVerdict.Severity.HIGH, new PotholeVerdict(0.9f, 1.5f, 1).severity());
    }
}
