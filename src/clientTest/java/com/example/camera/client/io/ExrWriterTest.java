package com.example.camera.client.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.FloatBuffer;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExrWriterTest {

    @TempDir
    File tmp;

    @Test
    void writesValidScanlineExrWithDepth() throws Exception {
        int w = 8, h = 4;
        FloatBuffer rgb = FloatBuffer.allocate(w * h * 4);
        FloatBuffer depth = FloatBuffer.allocate(w * h);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                rgb.put(i * 4, x * 0.1f);
                rgb.put(i * 4 + 1, y * 0.2f);
                rgb.put(i * 4 + 2, 0.05f);
                depth.put(i, 2f + x);
            }
        }
        Map<String, String> meta = new LinkedHashMap<>();
        meta.put("camera", "MC DSLR F");
        meta.put("software", "MC Camera Mod");

        File f = new File(tmp, "t.exr");
        ExrWriter.writeRgbHalfZ(f, rgb, depth, w, h, 0.5f, 64f, meta);

        byte[] d = Files.readAllBytes(f.toPath());
        assertEquals(0x76, d[0] & 0xFF);
        assertEquals(0x2f, d[1] & 0xFF);
        assertEquals(0x31, d[2] & 0xFF);
        assertEquals(0x01, d[3] & 0xFF);

        // 解析 header 属性
        int pos = 8;
        Map<String, String> types = new LinkedHashMap<>();
        Map<String, byte[]> payloads = new LinkedHashMap<>();
        while (d[pos] != 0) {
            int ne = indexOf(d, (byte) 0, pos);
            String name = new String(d, pos, ne - pos);
            int ts = ne + 1;
            int te = indexOf(d, (byte) 0, ts);
            String type = new String(d, ts, te - ts);
            pos = te + 1;
            int size = java.nio.ByteBuffer.wrap(d, pos, 4).order(java.nio.ByteOrder.LITTLE_ENDIAN).getInt();
            pos += 4;
            types.put(name, type);
            payloads.put(name, java.util.Arrays.copyOfRange(d, pos, pos + size));
            pos += size;
        }
        int headerEnd = pos + 1;

        assertEquals("chlist", types.get("channels"));
        assertEquals("string", types.get("camera"));
        assertEquals("MC DSLR F", new String(payloads.get("camera")).trim());

        java.nio.ByteBuffer dw = java.nio.ByteBuffer.wrap(payloads.get("dataWindow")).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        assertEquals(0, dw.getInt());
        assertEquals(0, dw.getInt());
        assertEquals(w - 1, dw.getInt());
        assertEquals(h - 1, dw.getInt());

        // chlist 含 R/G/B/Z
        String chlist = new String(payloads.get("channels"));
        for (String ch : new String[]{"R", "G", "B", "Z"}) {
            assertTrue(chlist.contains(ch + "\u0000"), "缺少通道 " + ch);
        }

        // 扫描线：第 y 行 chunk 在 offset table 之后，每行 8 + w*8 字节
        int chunkY0 = headerEnd + h * 8;
        java.nio.ByteBuffer row = java.nio.ByteBuffer.wrap(d, chunkY0, 8 + w * 8).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        assertEquals(0, row.getInt());
        assertEquals(w * 8, row.getInt());
        // 行 0 对应源缓冲最后一行（h-1），x=0 的 R = 0.0, Z = 2.0
        short rHalf = row.getShort();
        row.getShort();
        row.getShort();
        short zHalf = row.getShort();
        assertEquals(0.0f, Float.float16ToFloat(rHalf), 1e-3);
        assertEquals(2.0f, Float.float16ToFloat(zHalf), 0.01f);

        // 最后一行（y=h-1）应对应源第 0 行：G = 0, Z = 2 (x=0)
        int chunkYLast = chunkY0 + (h - 1) * (8 + w * 8);
        java.nio.ByteBuffer last = java.nio.ByteBuffer.wrap(d, chunkYLast, 8 + w * 8).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        last.getInt();
        last.getInt();
        last.getShort();
        short gHalf = last.getShort();
        assertEquals(0.0f, Float.float16ToFloat(gHalf), 1e-3);
    }

    private static int indexOf(byte[] d, byte b, int from) {
        for (int i = from; i < d.length; i++) {
            if (d[i] == b) return i;
        }
        return -1;
    }
}
