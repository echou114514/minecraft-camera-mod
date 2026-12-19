package com.example.camera.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;

import org.junit.jupiter.api.Test;

class LensSpecTest {

    @Test
    void sanitizeClampsInvalidValues() {
        LensSpec s = new LensSpec(0, 0, false, false, 0f).sanitize();
        assertEquals(13, s.focalLength, "焦距 0 回退到 13");
        assertTrue(s.maxFocalLength >= s.focalLength);
        assertEquals(s.focalLength, s.baseFocalLength);
        assertEquals(1.8f, s.maxAperture, 1e-6, "光圈 0 回退到 1.8（不再出现 f/0.0）");
    }

    @Test
    void sanitizeFixesZoomBase() {
        LensSpec s = new LensSpec(50, 200, true, false, 2.8f);
        s.baseFocalLength = 500;   // 广角端大于当前焦距
        s.sanitize();
        assertEquals(50, s.baseFocalLength);
    }

    @Test
    void sanitizeClampsHugeAperture() {
        LensSpec s = new LensSpec(35, 35, false, false, 1000f).sanitize();
        assertEquals(64f, s.maxAperture, 1e-6);
    }

    @Test
    void nextFocalWalksTheLadder() {
        assertEquals(20, LensSpec.nextFocal(13, 1));
        assertEquals(13, LensSpec.nextFocal(13, 0));
        assertEquals(1200, LensSpec.nextFocal(13, 99), "封顶在最长焦");
        assertEquals(24, LensSpec.nextFocal(22, 1), "非标准值向下取档再走一步");
    }

    @Test
    void maxFocalWithinRespectsZoomCap() {
        assertEquals(200, LensSpec.maxFocalWithin(50, 4.5f));
        assertEquals(50, LensSpec.maxFocalWithin(50, 1.0f), "4.5x 内无更长档时保持原值");
    }

    @Test
    void snapAperturePicksNearestStandardStop() {
        assertEquals(2.8f, LensSpec.snapAperture(2.7f), 1e-6);
        assertEquals(0.95f, LensSpec.snapAperture(0.1f), 1e-6);
        assertEquals(22f, LensSpec.snapAperture(99f), 1e-6);
    }

    @Test
    void copyPreservesBaseFocalLength() {
        LensSpec s = new LensSpec(35, 105, true, true, 4f);
        s.baseFocalLength = 24;
        LensSpec c = s.copy();
        assertEquals(24, c.baseFocalLength);
        assertEquals(105, c.maxFocalLength);
        c.focalLength = 50;
        assertEquals(35, s.focalLength, "copy 是深拷贝");
    }

    @Test
    void codecRoundtripsAllFields() {
        LensSpec s = new LensSpec(28, 140, true, true, 3.5f);
        s.baseFocalLength = 20;
        var encoded = LensSpec.CODEC.encodeStart(JsonOps.INSTANCE, s).getOrThrow();
        LensSpec back = LensSpec.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();
        assertEquals(28, back.focalLength);
        assertEquals(140, back.maxFocalLength);
        assertEquals(20, back.baseFocalLength);
        assertTrue(back.isZoom);
        assertTrue(back.autoFocus);
        assertEquals(3.5f, back.maxAperture, 1e-6);
    }

    @Test
    void codecSanitizesOnDecode() {
        com.google.gson.JsonObject json = new com.google.gson.JsonObject();
        json.addProperty("focalLength", 0);
        json.addProperty("maxFocalLength", 0);
        json.addProperty("baseFocalLength", 0);
        json.addProperty("isZoom", false);
        json.addProperty("autoFocus", false);
        json.addProperty("maxAperture", 0f);
        LensSpec back = LensSpec.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(13, back.focalLength);
        assertEquals(1.8f, back.maxAperture, 1e-6);
    }
}
