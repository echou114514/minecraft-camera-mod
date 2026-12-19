package com.example.camera.client.dof;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DepthOfFieldTest {

    private static final float MM_PER_BLOCK = 375f;
    private static final float SENSOR_H = 24f;
    private static final int IMG_H = 4320;

    private static float coc(float dist, float focus, float focal, float f) {
        return DepthOfField.computeCocPixels(dist, focus, focal, f, IMG_H, SENSOR_H, MM_PER_BLOCK);
    }

    @Test
    void atFocusPlaneIsDiffractionLimited() {
        // 合焦处几何 CoC = 0，但仍有 550nm 艾里斑下限（约 ~0.7px @ f/2.8）。
        float airyPx = (2.44f * 0.00055f * 2.8f) / SENSOR_H * IMG_H;
        float c = Math.abs(coc(10f, 10f, 50f, 2.8f));
        assertTrue(c <= airyPx * 1.01f, "合焦面应只受衍射下限约束: " + c + " > " + airyPx);
    }

    @Test
    void backgroundIsPositiveForegroundNegative() {
        assertTrue(coc(30f, 10f, 50f, 2.8f) > 0f, "背景 CoC 为正");
        assertTrue(coc(2f, 10f, 50f, 2.8f) < 0f, "前景 CoC 为负");
    }

    @Test
    void widerApertureBlursMore() {
        float wide = Math.abs(coc(30f, 10f, 50f, 1.8f));
        float narrow = Math.abs(coc(30f, 10f, 50f, 8f));
        assertTrue(wide > narrow, "f/1.8 应比 f/8 虚化更强");
    }

    @Test
    void longerFocalBlursMore() {
        float tele = Math.abs(coc(30f, 10f, 200f, 2.8f));
        float wide = Math.abs(coc(30f, 10f, 24f, 2.8f));
        assertTrue(tele > wide, "长焦背景虚化更强");
    }

    @Test
    void infiniteFocusStaysPositiveAndBounded() {
        float c = coc(500f, Float.POSITIVE_INFINITY, 50f, 2.8f);
        assertTrue(c > 0f);
        assertTrue(Float.isFinite(c));
    }

    @Test
    void diffractionFloorAtSmallAperture() {
        // 550nm 艾里斑直径 = 2.44 * 0.00055mm * N，换算成像素后是 CoC 的下限。
        float airyPx = (2.44f * 0.00055f * 22f) / SENSOR_H * IMG_H;
        float c = Math.abs(coc(1000f, 1000f, 50f, 22f));
        assertTrue(c >= airyPx * 0.99f, "f/22 的远景点也应受衍射下限约束, got " + c + " airy " + airyPx);
    }

    @Test
    void halfFrameHasLargerPixelCoc() {
        float ff = DepthOfField.computeCocPixels(30f, 10f, 50f, 2.8f, IMG_H, 24f, MM_PER_BLOCK);
        float hf = DepthOfField.computeCocPixels(30f, 10f, 50f, 2.8f, IMG_H, 16f, MM_PER_BLOCK);
        assertTrue(Math.abs(hf) > Math.abs(ff), "同 mm 弥散，小底像素 CoC 更大");
    }

    @Test
    void invalidInputsReturnZero() {
        assertEquals(0f, coc(0f, 10f, 50f, 2.8f));
        assertEquals(0f, coc(10f, 10f, 0f, 2.8f));
        assertEquals(0f, coc(10f, 10f, 50f, 0f));
    }

    @Test
    void clampAndSoftKneeBehave() {
        assertEquals(IMG_H * 0.02f, DepthOfField.clampCoc(IMG_H, IMG_H), 1e-3);
        assertEquals(-IMG_H * 0.02f, DepthOfField.clampCoc(-IMG_H, IMG_H), 1e-3);
        assertEquals(-DepthOfField.softKnee(5f), DepthOfField.softKnee(-5f), 1e-6);
        assertTrue(DepthOfField.softKnee(50f) > DepthOfField.softKnee(10f));
        assertEquals(0f, DepthOfField.softKnee(0f), 1e-6);
    }
}
