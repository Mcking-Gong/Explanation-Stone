package com.mcking.stonespeaker.client;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Path;

/** 读取 OGG Vorbis 的时长（解析 Vorbis 头里的采样率和最后 Ogg 页的 granule position）。 */
public final class OggDuration {
    private OggDuration() {
    }

    /** 返回秒数，解析失败返回 -1。 */
    public static double seconds(Path path) {
        try (RandomAccessFile raf = new RandomAccessFile(path.toFile(), "r")) {
            byte[] header = new byte[27];
            if (raf.length() < 64) {
                return -1;
            }
            raf.readFully(header);
            if (header[0] != 'O' || header[1] != 'g' || header[2] != 'g' || header[3] != 'S') {
                return -1;
            }
            int segments = header[26] & 0xFF;
            byte[] segTable = new byte[segments];
            raf.readFully(segTable);
            int payload = 0;
            for (byte b : segTable) {
                payload += b & 0xFF;
            }
            byte[] data = new byte[Math.min(payload, 64)];
            raf.readFully(data);
            // Vorbis identification header: 0x01 "vorbis" | version(4) | channels(1) | sampleRate(4)
            if (data.length < 16 || data[0] != 1) {
                return -1;
            }
            int rate = (data[12] & 0xFF) | ((data[13] & 0xFF) << 8)
                    | ((data[14] & 0xFF) << 16) | ((data[15] & 0xFF) << 24);
            if (rate <= 0) {
                return -1;
            }
            long granule = lastGranule(raf);
            if (granule <= 0) {
                return -1;
            }
            return (double) granule / rate;
        } catch (Throwable t) {
            return -1;
        }
    }

    private static long lastGranule(RandomAccessFile raf) throws IOException {
        long length = raf.length();
        int chunk = (int) Math.min(length, 1 << 16);
        byte[] buffer = new byte[chunk];
        raf.seek(length - chunk);
        raf.readFully(buffer);
        for (int i = chunk - 27; i >= 0; i--) {
            if (buffer[i] == 'O' && buffer[i + 1] == 'g' && buffer[i + 2] == 'g' && buffer[i + 3] == 'S') {
                long granule = 0;
                for (int j = 0; j < 8; j++) {
                    granule |= (long) (buffer[i + 6 + j] & 0xFF) << (8 * j);
                }
                if (granule > 0) {
                    return granule;
                }
            }
        }
        return -1;
    }
}
