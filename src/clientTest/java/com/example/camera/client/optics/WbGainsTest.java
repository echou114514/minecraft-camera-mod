package com.example.camera.client.optics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WbGainsTest {

    @Test
    void greenIsNormalizedToOne() {
        for (float cct : new float[]{2000, 5500, 6500, 10000}) {
            assertEquals(1.0f, WbGains.gainsFromCct(cct)[1], 1e-5);
        }
    }

    @Test
    void lowKelvinBoostsRedAndCutsBlue() {
        float[] warm = WbGains.gainsFromCct(2500);
        float[] cold = WbGains.gainsFromCct(9000);
        assertTrue(warm[0] > cold[0], "低色温曲线需要更多红色补偿");
        assertTrue(warm[2] < cold[2], "低色温曲线需要更少蓝色补偿");
    }

    @Test
    void relativeGainsPointTowardTheScene() {
        // 传感器设 2000K（偏暖）拍 6500K（日光）场景 → 需要压红提蓝。
        float[] g = WbGains.relativeGains(2000, 6500);
        assertTrue(g[0] < 1f);
        assertTrue(g[2] > 1f);
    }

    @Test
    void relativeGainsAreReciprocal() {
        float[] ab = WbGains.relativeGains(5500, 6500);
        float[] ba = WbGains.relativeGains(6500, 5500);
        assertEquals(1.0f, ab[0] * ba[0], 0.02f);
        assertEquals(1.0f, ab[2] * ba[2], 0.02f);
    }

    @Test
    void gainsAreClamped() {
        float[] g = WbGains.relativeGains(1000, 40000);
        for (float v : g) {
            assertTrue(v >= 0.25f && v <= 4f, "增益 clamp 在 [0.25, 4]");
        }
    }
}
