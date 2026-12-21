package it.smg.hu.projection;

import java.nio.ByteBuffer;
import java.util.concurrent.TimeUnit;

/** Bounded PCM queue. The USB reader must never wait for the sound card. */
final class PcmBuffer {
    private final byte[] data;
    private final int frame;
    private int head, size, peak;
    volatile long longestWriteMs;
    private long gaps, received;
    private long dropped, longestGapMs, lastArrival, emptyWaits;

    PcmBuffer(int capacity, int frame) {
        if (frame < 1 || capacity < frame || capacity % frame != 0) throw new IllegalArgumentException();
        this.frame = frame;
        data = new byte[capacity];
    }

    synchronized void put(ByteBuffer source, long nowMs) {
        int count = source.remaining();
        if (count == 0) return;
        if (lastArrival != 0) longestGapMs = Math.max(longestGapMs, nowMs - lastArrival);
        if (lastArrival != 0 && nowMs - lastArrival >= 80) gaps++;
        lastArrival = nowMs;
        received += count;
        int excess = size + count - data.length;
        if (excess > 0) {
            int skip = ((excess + frame - 1) / frame) * frame;
            dropped += skip;
            int queued = Math.min(size, skip);
            head = (head + queued) % data.length;
            size -= queued;
            source.position(source.position() + skip - queued);
            count = source.remaining();
        }
        int tail = (head + size) % data.length;
        int first = Math.min(count, data.length - tail);
        source.get(data, tail, first);
        if (first < count) source.get(data, 0, count - first);
        size += count;
        peak = Math.max(peak, size);
        notifyAll();
    }

    synchronized int read(byte[] out, int target, int timeoutMs) throws InterruptedException {
        long end = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs);
        while (size < target) {
            long left = end - System.nanoTime();
            if (left <= 0) break;
            TimeUnit.NANOSECONDS.timedWait(this, left);
        }
        int count = Math.min(size, out.length);
        count -= count % frame;
        if (count == 0) {
            emptyWaits++;
            return 0;
        }
        int first = Math.min(count, data.length - head);
        System.arraycopy(data, head, out, 0, first);
        if (first < count) System.arraycopy(data, 0, out, first, count - first);
        head = (head + count) % data.length;
        size -= count;
        return count;
    }

    synchronized long droppedBytes() { return dropped; }

    synchronized String report() {
        return "Amostras recebidas por canal  " + received / frame
                + "\nMaior intervalo de chegada  " + longestGapMs + " ms"
                + "\nIntervalos de 80 ms ou mais  " + gaps
                + "\nMaior espera na saída  " + longestWriteMs + " ms"
                + "\nPico da fila  " + (100L * peak / data.length) + "%"
                + "\nAmostras descartadas por canal  " + dropped / frame
                + "\nEsperas de 40 ms sem dados  " + emptyWaits;
    }

    synchronized String metrics() {
        return "maxInputGapMs=" + longestGapMs + " emptyWaits=" + emptyWaits
                + " droppedFrames=" + dropped / frame;
    }
}
