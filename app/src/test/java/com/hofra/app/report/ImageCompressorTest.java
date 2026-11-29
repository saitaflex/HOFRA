package com.hofra.app.report;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ImageCompressorTest {

    @Test
    public void smallPhotoIsNotSubsampled() {
        assertEquals(1, ImageCompressor.computeInSampleSize(1280, 960, 1280));
    }

    @Test
    public void twelveMegapixelPhotoIsSubsampledTwice() {
        // 4000x3000 -> sample 2 gives 2000x1500 (both >= 1280), sample 4 would be 1000x750
        assertEquals(2, ImageCompressor.computeInSampleSize(4000, 3000, 1280));
    }

    @Test
    public void hugePhotoIsSubsampledMore() {
        assertEquals(4, ImageCompressor.computeInSampleSize(8000, 6000, 1280));
    }
}
