package com.example.camera.client.metering;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class MeteringFormatTest {

    @Test
    void shutterToSeconds() {
        assertEquals(1.0 / 125, Metering.shutterToSeconds(125), 1e-9);
        assertEquals(2.0, Metering.shutterToSeconds(-200), 1e-9);
        assertEquals(1.0, Metering.shutterToSeconds(1), 1e-9);
    }

    @Test
    void formatShutter() {
        assertEquals("1/125", Metering.formatShutter(125));
        assertEquals("1s", Metering.formatShutter(1));
        assertEquals("2s", Metering.formatShutter(-200));
        assertEquals("3.5s", Metering.formatShutter(-350));
    }

    @Test
    void formatShutterCanon() {
        assertEquals("1/80", Metering.formatShutterCanon(80));
        assertEquals("0\"5", Metering.formatShutterCanon(-50));
        assertEquals("1\"", Metering.formatShutterCanon(1));
        assertEquals("2\"", Metering.formatShutterCanon(-200));
        assertEquals("3\"5", Metering.formatShutterCanon(-350));
    }

    @Test
    void formatAperture() {
        assertEquals("F5.6", Metering.formatAperture(5.6f));
        assertEquals("F4", Metering.formatAperture(4f));
        assertEquals("F0.95", Metering.formatAperture(0.95f));
    }

    @Test
    void cameraEvFollowsPhotographicFormula() {
        // EV = log2(N^2/t) - log2(ISO/100)
        double expected = Math.log(2.8 * 2.8 / (1.0 / 125)) / Math.log(2);
        assertEquals(expected, Metering.cameraEV(2.8f, 125, 100), 1e-6);
        assertEquals(expected - 2.0, Metering.cameraEV(2.8f, 125, 400), 1e-6, "ISO 400 少 2 档");
    }
}
