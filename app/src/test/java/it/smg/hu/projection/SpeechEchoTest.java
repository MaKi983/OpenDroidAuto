package it.smg.hu.projection;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Random;
import org.junit.Test;
import static org.junit.Assert.*;

public class SpeechEchoTest {
    private final SpeechEcho echo = new SpeechEcho();
    private final Random random = new Random(45);
    private final ByteBuffer speaker = ByteBuffer.allocate(20000).order(ByteOrder.LITTLE_ENDIAN);
    private final ByteBuffer mic = ByteBuffer.allocateDirect(640).order(ByteOrder.LITTLE_ENDIAN);

    private void play() {
        for (int i = 0; i < 10000; i++) speaker.putShort((short)(4 * (random.nextInt(6000) - 3000)));
        echo.speaker(speaker.array(), 0, speaker.capacity(), 1000);
    }

    @Test public void delayedEchoAfterRingWrap() {
        play();
        for (int i = 0; i < 320; i++) mic.putShort((short)(speaker.getShort(2*(5301+i))/4));
        mic.rewind();
        echo.filter(mic, 640, 1100);
        assertEquals(0, mic.position());
        assertEquals(1, echo.matches());
        for (int i = 0; i < 320; i++) assertEquals(0, mic.getShort());
    }

    @Test public void independentSpeechSurvivesEchoSubtraction() {
        play();
        short[] local = new short[320];
        for (int i = 0; i < 320; i++) {
            local[i] = (short)(random.nextInt(2000)-1000);
            mic.putShort((short)(local[i] + speaker.getShort(2*(7000+i))/4));
        }
        mic.rewind();
        echo.filter(mic, 640, 1010);
        assertEquals(1, echo.matches());
        long error = 0, voice = 0;
        for (short sample : local) {
            int diff = sample - mic.getShort();
            error += diff*diff;
            voice += sample*sample;
        }
        assertTrue(error < voice / 20);
    }

    @Test public void unrelatedSpeechIsUnchanged() {
        play();
        byte[] original = new byte[640];
        random.nextBytes(original);
        mic.put(original);
        mic.rewind();
        echo.filter(mic, 640, 1010);
        byte[] result = new byte[640];
        mic.get(result);
        assertArrayEquals(original, result);
        assertEquals(0, echo.matches());
    }

    @Test public void staleAndIncompleteAudioAreIgnored() {
        play();
        mic.put(speaker.array(), 19000, 640);
        mic.rewind();
        echo.filter(mic, 318, 1010);
        echo.filter(mic, 640, 1600);
        assertEquals(0, echo.matches());
        assertFalse(SpeechEcho.supported(48000,2,16));
        assertTrue(SpeechEcho.supported(16000,1,16));
    }
}
