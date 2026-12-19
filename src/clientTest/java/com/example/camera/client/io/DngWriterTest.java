package com.example.camera.client.io;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.FloatBuffer;
import java.nio.file.Files;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DngWriterTest {

    @TempDir
    File tmp;

    private File write(int w, int h, boolean hasDepth) throws Exception {
        FloatBuffer rgb = FloatBuffer.allocate(w * h * 4);
        FloatBuffer depth = FloatBuffer.allocate(w * h);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                rgb.put(i * 4, 0.5f);
                rgb.put(i * 4 + 1, 0.25f);
                rgb.put(i * 4 + 2, 0.1f);
                depth.put(i, 10f + x);   // 10..10+w-1
            }
        }
        File f = new File(tmp, "t.dng");
        DngWriter.writeLinearRawDng(f, rgb, depth, w, h, 1f, 50f, hasDepth,
                200, 125, 2.8f, 24f, 0f, 5, 2, 1, false,
                "MC Lens 24mm f/2.8", "MC DSLR F", "2026:12:19 12:00:00");
        return f;
    }

    @Test
    void writesValidLinearRawDng() throws Exception {
        int w = 8, h = 4;
        File f = write(w, h, true);
        TiffProbe t = new TiffProbe(f);

        assertEquals(34892, t.entries.get(262).inlineShort(), "PhotometricInterpretation = LinearRaw");
        assertEquals(3, t.entries.get(277).inlineShort(), "SamplesPerPixel");
        assertEquals(16, t.slice(t.entries.get(258).offset(), 2).getShort(), "BitsPerSample = 16");
        assertEquals(65535, t.entries.get(50717).offset(), "WhiteLevel");

        // DNGVersion 内联字节 = 1.5.0.0（TIFF ≤4 字节规范）
        assertArrayEquals(new byte[]{1, 5, 0, 0}, t.entries.get(50706).valueField());

        // 深度标签齐全且 DepthMap 长度正确
        assertEquals(1, t.entries.get(51177).inlineShort());
        assertEquals(w * h * 2, t.entries.get(51182).count());

        // 像素：文件第一行 = 源最后一行；首像素 R = 0.5 -> 32768
        int pixelOff = (int) t.entries.get(273).offset();
        assertEquals(32768, t.slice(pixelOff, 2).getShort() & 0xFFFF);
        assertEquals(16384, t.slice(pixelOff + 2, 2).getShort() & 0xFFFF);
    }

    @Test
    void depthMapIsNormalized() throws Exception {
        int w = 8, h = 4;
        File f = write(w, h, true);
        TiffProbe t = new TiffProbe(f);
        long depthOff = t.entries.get(51182).offset();
        // 首深度像素 x=0 -> z=10，near=1 far=50 -> (9/49)*65535 ≈ 12037
        int v = t.slice(depthOff, 2).getShort() & 0xFFFF;
        assertEquals(Math.round(9f / 49f * 65535f), v, 2);
    }

    @Test
    void withoutDepthSkipsDepthTags() throws Exception {
        File f = write(8, 4, false);
        TiffProbe t = new TiffProbe(f);
        assertTrue(!t.entries.containsKey(51182), "无深度时不写 DepthMap");
        assertTrue(t.entries.containsKey(50706));
    }

    @Test
    void exifSubIfdIsLinked() throws Exception {
        File f = write(8, 4, true);
        TiffProbe t = new TiffProbe(f);
        long exifOff = t.entries.get(34665).offset();
        int n = t.slice(exifOff, 2).getShort() & 0xFFFF;
        java.util.Set<Integer> tags = new java.util.HashSet<>();
        for (int i = 0; i < n; i++) {
            tags.add(t.slice(exifOff + 2 + i * 12, 2).getShort() & 0xFFFF);
        }
        assertTrue(tags.contains(33434), "ExposureTime");
        assertTrue(tags.contains(34855), "ISO");
        assertTrue(tags.contains(42036), "LensModel");
    }
}
