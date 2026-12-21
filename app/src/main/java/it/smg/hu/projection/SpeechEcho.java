package it.smg.hu.projection;

import java.nio.ByteBuffer;

/** Playback reference for 16 kHz mono PCM. Only speaker samples are retained. */
final class SpeechEcho {
    static final SpeechEcho INSTANCE = new SpeechEcho();
    private static final int MASK = 8191;
    private final short[] ring = new short[MASK + 1];
    private final short[] reference = new short[MASK + 1];
    private final short[] mic = new short[320];
    private final Object captureLock = new Object();
    private int end, valid;
    private long writtenAt;
    private volatile int matches;

    static boolean supported(int rate, int channels, int bits) {
        return rate == 16000 && channels == 1 && bits == 16;
    }

    synchronized void speaker(byte[] data, int offset, int count, long now) {
        if (now - writtenAt > 500) valid = 0;
        for (int i = offset; i + 1 < offset + count; i += 2) {
            ring[end] = (short)((data[i] & 255) | (data[i + 1] << 8));
            end = (end + 1) & MASK;
        }
        valid = Math.min(ring.length, valid + count / 2);
        writtenAt = now;
    }

    int matches() { return matches; }

    // Snapshot before searching so the AudioTrack writer never waits for DSP.
    private synchronized int snapshot(long now) {
        if (now - writtenAt > 500 || valid < 160) return 0;
        int start = (end - valid) & MASK;
        int first = Math.min(valid, ring.length - start);
        System.arraycopy(ring, start, reference, 0, first);
        System.arraycopy(ring, 0, reference, first, valid - first);
        return valid;
    }

    // Single capture reader. A coarse match is checked again at full resolution
    // before subtracting the estimated loudspeaker component from the mixture.
    void filter(ByteBuffer input, int bytes, long now) {
        synchronized (captureLock) {
            try {
                process(input, bytes, now);
            } finally {
                java.util.Arrays.fill(mic, (short)0);
            }
        }
    }

    private void process(ByteBuffer input, int bytes, long now) {
        int length = snapshot(now);
        if (length == 0) return;
        for (int pos = 0; pos + 320 <= bytes; pos += mic.length * 2) {
            int n = Math.min(mic.length, (bytes - pos) / 2);
            for (int i = 0; i < n; i++) {
                int j = pos + 2 * i;
                mic[i] = (short)((input.get(j) & 255) | (input.get(j + 1) << 8));
            }
            int best = -1;
            double score = 0;
            // Search on a sparse grid, then check adjacent sample offsets.
            for (int k = length - n; k >= 0; k--) {
                long cross = 0, energy = 0;
                for (int i = 0; i < n; i += 8) {
                    int r = reference[k + i];
                    cross += r * mic[i];
                    energy += r * r;
                }
                double s = (double) cross * cross / (energy + 1);
                if (s > score) { score = s; best = k; }
            }
            if (best < 0) continue;
            double gain = 0, strongest = 0;
            int at = -1;
            for (int k = Math.max(0, best - 1); k <= Math.min(best + 1, length - n); k++) {
                long cross = 0, refPower = 0, micPower = 0;
                for (int i = 0; i < n; i++) {
                    int r = reference[k + i], m = mic[i];
                    cross += r * m;
                    refPower += r * r;
                    micPower += m * m;
                }
                if (refPower < 4096L * n || micPower == 0) continue;
                double similarity = (double) cross * cross / ((double) refPower * micPower);
                if (similarity > 0.49 && similarity > strongest) {
                    strongest = similarity;
                    gain = (double) cross / refPower;
                    at = k;
                }
            }
            if (at < 0) continue;
            matches++;
            for (int i = 0; i < n; i++) {
                int value = (int)Math.round(mic[i] - gain * reference[at + i]);
                value = Math.max(-32768, Math.min(32767, value));
                input.put(pos + 2 * i, (byte)value);
                input.put(pos + 2 * i + 1, (byte)(value >> 8));
            }
        }
    }
}
