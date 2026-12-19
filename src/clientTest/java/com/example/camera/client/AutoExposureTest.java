package com.example.camera.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.camera.client.metering.Metering;
import com.example.camera.client.metering.MeteringMode;

import org.junit.jupiter.api.Test;

class AutoExposureTest {

    private static double evOf(int iso, float aperture, int shutter) {
        return Math.log(aperture * aperture / Metering.shutterToSeconds(shutter)) / Math.log(2)
                - Math.log(iso / 100.0) / Math.log(2);
    }

    @Test
    void fullAutoMatchesSceneEvWithinAStop() {
        double sceneEv = 8.0;
        AutoExposure.AutoResult r = AutoExposure.computeFullAuto(sceneEv, 50, 1.8f, -400, 0, true);
        assertEquals(sceneEv, evOf(r.iso, r.aperture, r.shutter), 1.0,
                "自动解的曝光值应贴近测光场景 EV");
    }

    @Test
    void avLocksAperture() {
        AutoExposure.AutoResult r = AutoExposure.computeAv(8.0, 2.8f, 50, -400, 0, true);
        assertEquals(2.8f, r.aperture, 1e-4);
        assertEquals(8.0, evOf(r.iso, r.aperture, r.shutter), 1.0);
    }

    @Test
    void tvLocksShutter() {
        AutoExposure.AutoResult r = AutoExposure.computeTv(8.0, 125, 50, 1.8f, 0, true);
        assertEquals(125, r.shutter);
        assertEquals(8.0, evOf(r.iso, r.aperture, r.shutter), 1.0);
    }

    @Test
    void manualIsoIsRespected() {
        AutoExposure.AutoResult r = AutoExposure.computeFullAuto(8.0, 50, 1.8f, -400, 800, true);
        assertEquals(800, r.iso);
    }

    @Test
    void darkSceneStaysWithinTables() {
        AutoExposure.AutoResult r = AutoExposure.computeFullAuto(-4.0, 50, 1.8f, -400, 0, true);
        boolean isoKnown = java.util.Arrays.stream(AutoExposure.ISO_STOPS).anyMatch(i -> i == r.iso);
        boolean shutterKnown = java.util.Arrays.stream(AutoExposure.SHUTTER_STOPS).anyMatch(i -> i == r.shutter);
        assertTrue(isoKnown && shutterKnown);
        assertTrue(r.aperture >= 1.8f);
    }

    @Test
    void halfFrameCapsIsoLower() {
        AutoExposure.AutoResult ff = AutoExposure.computeFullAuto(-6.0, 50, 1.8f, -400, 0, true);
        AutoExposure.AutoResult hf = AutoExposure.computeFullAuto(-6.0, 50, 1.8f, -400, 0, false);
        assertTrue(hf.iso <= ff.iso, "半画幅 ISO 上限更低");
    }

    @Test
    void nearestIndexFindsClosest() {
        int[] stops = {100, 200, 400};
        assertEquals(2, AutoExposure.nearestIndex(stops, 380));
        assertEquals(0, AutoExposure.nearestIndex(stops, 10));
        assertEquals(1, AutoExposure.nearestIndex(stops, 250));
    }
}
