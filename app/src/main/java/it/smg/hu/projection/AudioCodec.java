package it.smg.hu.projection;

import android.media.AudioFormat;
import android.os.Process;
import android.os.SystemClock;
import android.media.AudioTrack;

import java.nio.ByteBuffer;

import it.smg.libs.common.Log;

public class AudioCodec implements IAudioCodec {
    private static final String TAG = "AudioCodec";

    private final String name_;
    private final int streamType_;
    private final int sampleRate_;
    private final int channelConfig_;
    private final int sampleSize_;
    private final int frameBytes_, chunkBytes_;
    private final boolean media_, speech_;
    private static volatile PcmBuffer lastSpeech;

    public static String speechReport() {
        PcmBuffer queue = lastSpeech;
        return queue == null ? "Fala sem dados" : "Fala • " + queue.metrics()
                + " • blocos com eco reduzido " + SpeechEcho.INSTANCE.matches();
    }
    private static volatile PcmBuffer lastMedia;

    public static String mediaReport() {
        PcmBuffer queue = lastMedia;
        return queue == null ? "Nenhuma reprodução nesta execução." : queue.report();
    }
    private volatile PcmBuffer queue_;
    private Thread worker_;

    public AudioCodec(String name, int streamType, int sampleRate, int channelConfig, int sampleSize, boolean media, boolean speech){
        name_ = name;
        streamType_ = streamType;
        sampleRate_ = sampleRate;
        channelConfig_ = channelConfig;
        sampleSize_ = sampleSize;
        frameBytes_ = channelConfig * (sampleSize / 8);
        chunkBytes_ = Math.max(1, sampleRate / 100) * frameBytes_;
        media_ = media;
        speech_ = speech;
    }

    private static int channels2num(int channels){
        switch (channels){
            case 1:
                return AudioFormat.CHANNEL_OUT_MONO;
            case 2:
                return AudioFormat.CHANNEL_OUT_STEREO;
            case 4:
                return AudioFormat.CHANNEL_OUT_QUAD;
            case 6:
                return AudioFormat.CHANNEL_OUT_5POINT1;
            case 8:
                return AudioFormat.CHANNEL_OUT_7POINT1_SURROUND;
            default:
                return -1;
        }
    }

    public static int sampleSizeFromInt(int sampleSize){
        switch (sampleSize){
            case 16:
                return AudioFormat.ENCODING_PCM_16BIT;
            case 8:
                return AudioFormat.ENCODING_PCM_8BIT;
            default:
                return -1;
        }
    }

    @Override
    public void write(ByteBuffer buffer, long timestamp) {
        PcmBuffer queue = queue_;
        if (queue != null) {
            int position = buffer.position();
            try {
                queue.put(buffer, SystemClock.elapsedRealtime());
            } finally {
                buffer.position(position);
            }
        }
    }

    @Override
    public synchronized void start() {
        if (queue_ != null) return;
        PcmBuffer queue = new PcmBuffer(chunkBytes_ * 24, frameBytes_);
        queue_ = queue;
        if (media_) lastMedia = queue;
        if (speech_) lastSpeech = queue;
        worker_ = new Thread(() -> play(queue), name_);
        worker_.start();
    }

    @Override
    public synchronized void stop() {
        queue_ = null;
        if (worker_ != null) worker_.interrupt();
        worker_ = null;
    }

    @Override
    public void delete() { stop(); }

    private void play(PcmBuffer queue) {
        AudioTrack track = null;
        long longestWriteMs = 0;
        long startMs = SystemClock.elapsedRealtime();
        long cpuMs = SystemClock.currentThreadTimeMillis();
        try {
            try {
                Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO);
            } catch (SecurityException denied) {
                Log.w(TAG, "Audio priority unavailable", denied);
            }
            int channels = channels2num(channelConfig_);
            int format = sampleSizeFromInt(sampleSize_);
            int min = AudioTrack.getMinBufferSize(sampleRate_, channels, format);
            if (min <= 0) throw new IllegalStateException("Invalid audio format");
            track = new AudioTrack(streamType_, sampleRate_, channels, format,
                    min * 3, AudioTrack.MODE_STREAM);
            if (track.getState() != AudioTrack.STATE_INITIALIZED)
                throw new IllegalStateException("AudioTrack not initialized");
            byte[] block = new byte[2 * chunkBytes_];
            boolean playing = false;
            boolean reference = speech_ && SpeechEcho.supported(sampleRate_, channelConfig_, sampleSize_);
            while (queue_ == queue) {
                // Smooth the first speech packets arriving in a short USB burst.
                int count = queue.read(block, speech_ && !playing ? 3 * chunkBytes_ : frameBytes_, 40);
                if (count == 0 || queue_ != queue) continue;
                if (!playing) {
                    track.play();
                    playing = true;
                }
                for (int pos = 0; pos < count && queue_ == queue;) {
                    long before = SystemClock.elapsedRealtime();
                    int n = track.write(block, pos, count - pos);
                    long writeMs = SystemClock.elapsedRealtime() - before;
                    if (writeMs > longestWriteMs) {
                        longestWriteMs = writeMs;
                        queue.longestWriteMs = writeMs;
                    }
                    if (n <= 0) throw new IllegalStateException("AudioTrack.write returned " + n);
                    if (reference) SpeechEcho.INSTANCE.speaker(block, pos, n, SystemClock.elapsedRealtime());
                    pos += n;
                }
            }
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
        } catch (RuntimeException error) {
            Log.e(TAG, name_ + " playback failed", error);
        } finally {
            if (track != null) {
                try {
                    if (track.getPlayState() == AudioTrack.PLAYSTATE_PLAYING) {
                        track.pause();
                        track.flush();
                    }
                } catch (IllegalStateException error) {
                    Log.w(TAG, "Could not flush audio", error);
                } finally {
                    track.release();
                }
            }
            synchronized (this) {
                if (queue_ == queue) {
                    queue_ = null;
                    worker_ = null;
                }
            }
            if (Log.isInfo()) Log.i(TAG, name_ + " " + queue.metrics() + " maxWriteMs=" + longestWriteMs
                    + " cpuMs=" + (SystemClock.currentThreadTimeMillis() - cpuMs)
                    + " elapsedMs=" + (SystemClock.elapsedRealtime() - startMs));
        }
    }
}