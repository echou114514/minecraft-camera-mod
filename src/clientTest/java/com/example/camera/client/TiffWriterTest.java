package com.example.camera.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;

import com.example.camera.client.io.TiffProbe;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TiffWriterTest {

    @TempDir
    File tmp;

    @Test
    void writesFloatRgbWithExif() throws Exception {
        int w = 4, h = 3;
        java.nio.ByteBuffer rgb = java.nio.ByteBuffer.allocate(w * h * 12)
                .order(java.nio.ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < w * h; i++) {
            rgb.putFloat(0.1f * i);
            rgb.putFloat(0.2f);
            rgb.putFloat(0.3f);
        }
        rgb.flip();

        File f = new File(tmp, "t.tiff");
        TiffWriter.writeRgb32fBuffer(f, rgb, w, h,
                800, 250, 2.8f, 35f, 0.5f,
                5500, 5, 2, 1, false,
                "MC Lens 35mm f/2.8", "MC DSLR H", "2026:12:19 12:00:00");

        TiffProbe t = new TiffProbe(f);
        assertEquals(w, t.entries.get(256).offset());
        assertEquals(h, t.entries.get(257).offset());
        assertEquals(2, t.entries.get(262).inlineShort(), "RGB photometric");
        assertEquals("MC Camera Mod", t.ascii(305), "Software tag");
        assertEquals("Minecraft", t.ascii(271));

        var bps = t.slice(t.entries.get(258).offset(), 6);
        assertEquals(32, bps.getShort());

        long pixelOff = t.entries.get(273).offset();
        assertEquals(0.0f, t.slice(pixelOff, 4).getFloat(), 1e-6);
        assertEquals(0.2f, t.slice(pixelOff + 4, 4).getFloat(), 1e-6);

        long exif = t.entries.get(34665).offset();
        int n = t.slice(exif, 2).getShort() & 0xFFFF;
        java.util.Set<Integer> tags = new java.util.HashSet<>();
        for (int i = 0; i < n; i++) {
            tags.add(t.slice(exif + 2 + i * 12, 2).getShort() & 0xFFFF);
        }
        assertTrue(tags.contains(33434), "ExposureTime");
        assertTrue(tags.contains(34855), "ISO");
        assertTrue(tags.contains(37386), "FocalLength");
        assertTrue(tags.contains(42036), "LensModel");
    }
}
