package com.example.camera.client.io;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;

/** 测试用的最小 TIFF/DNG 解析器：读 IFD0 条目并支持任意偏移切片。 */
public final class TiffProbe {
    public final byte[] data;
    public final Map<Integer, Entry> entries = new LinkedHashMap<>();

    public record Entry(int type, int count, byte[] valueField) {
        public long offset() {
            return ByteBuffer.wrap(valueField).order(ByteOrder.LITTLE_ENDIAN).getInt() & 0xFFFFFFFFL;
        }

        public int inlineShort() {
            return ByteBuffer.wrap(valueField).order(ByteOrder.LITTLE_ENDIAN).getShort() & 0xFFFF;
        }
    }

    public TiffProbe(File f) throws IOException {
        data = Files.readAllBytes(f.toPath());
        if (data[0] != 'I' || data[1] != 'I') throw new IOException("not little-endian TIFF");
        int ifd = ByteBuffer.wrap(data, 4, 4).order(ByteOrder.LITTLE_ENDIAN).getInt();
        int n = ByteBuffer.wrap(data, ifd, 2).order(ByteOrder.LITTLE_ENDIAN).getShort() & 0xFFFF;
        for (int i = 0; i < n; i++) {
            int o = ifd + 2 + i * 12;
            ByteBuffer b = ByteBuffer.wrap(data, o, 12).order(ByteOrder.LITTLE_ENDIAN);
            int tag = b.getShort() & 0xFFFF;
            int type = b.getShort() & 0xFFFF;
            int count = b.getInt();
            byte[] vf = new byte[4];
            b.get(vf);
            entries.put(tag, new Entry(type, count, vf));
        }
    }

    public ByteBuffer slice(long offset, int len) {
        ByteBuffer b = ByteBuffer.wrap(data, (int) offset, len).order(ByteOrder.LITTLE_ENDIAN).slice()
                .order(ByteOrder.LITTLE_ENDIAN);
        return b;
    }

    public String ascii(int tag) {
        Entry e = entries.get(tag);
        ByteBuffer b = slice(e.offset(), e.count());
        byte[] s = new byte[e.count()];
        b.get(s);
        int end = s.length;
        while (end > 0 && s[end - 1] == 0) end--;
        return new String(s, 0, end, java.nio.charset.StandardCharsets.US_ASCII);
    }
}
