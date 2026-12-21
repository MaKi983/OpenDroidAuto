package it.smg.hu.projection;

import java.nio.ByteBuffer;

/** Only aggregate levels are kept. Never retain the native capture buffer. */
final class MicMeter {
    private long bytes;
    private int peak, error;

    synchronized void observe(ByteBuffer pcm, int count, int bits) {
        if (count < 0) {
            error = count;
            return;
        }
        bytes += count;
        if (bits == 16) {
            for (int i = 0; i + 1 < count; i += 2) {
                int sample = (pcm.get(i) & 255) | (pcm.get(i + 1) << 8);
                peak = Math.max(peak, Math.abs(sample));
            }
        } else if (bits == 8) {
            for (int i = 0; i < count; i++) {
                peak = Math.max(peak, Math.abs((pcm.get(i) & 255) - 128) * 256);
            }
        }
    }

    synchronized String report() {
        return "Microfone • " + bytes + " bytes • pico " + peak + "/32768"
                + (error == 0 ? "" : " • erro " + error);
    }
}
