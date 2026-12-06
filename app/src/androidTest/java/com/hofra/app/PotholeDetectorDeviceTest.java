package com.hofra.app;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.util.Log;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.hofra.app.ai.PotholeDetector;
import com.hofra.app.ai.PotholeVerdict;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;

/**
 * US-12 on a real device: runs the on-device YOLOv8n model exactly as the app does.
 * Real photo: push any pothole JPEG first (kept out of Git):
 *   adb push pothole.jpg /sdcard/Android/data/com.hofra.app/files/test_pothole.jpg
 */
@RunWith(AndroidJUnit4.class)
public class PotholeDetectorDeviceTest {

    private final Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();

    @Test
    public void realPotholePhotoIsDetected() throws Exception {
        File photo = new File(app.getExternalFilesDir(null), "test_pothole.jpg");
        assumeTrue("push a pothole photo first", photo.exists());
        PotholeVerdict v = PotholeDetector.get(app).analyse(photo.getAbsolutePath());
        Log.i("HofraAiTest", "real photo: confidence=" + v.confidence + " severity=" + v.severity());
        assertTrue("pothole expected, confidence " + v.confidence, v.isPothole());
        assertFalse(v.isRepaired());
    }

    @Test
    public void smoothRoadCountsAsRepaired() throws Exception {
        Bitmap road = Bitmap.createBitmap(800, 600, Bitmap.Config.ARGB_8888);
        road.eraseColor(Color.rgb(96, 96, 96));               // even, unbroken asphalt grey
        PotholeVerdict v = PotholeDetector.get(app).analyse(road);
        Log.i("HofraAiTest", "smooth road: confidence=" + v.confidence);
        assertTrue("no pothole expected, confidence " + v.confidence, v.isRepaired());
    }
}
