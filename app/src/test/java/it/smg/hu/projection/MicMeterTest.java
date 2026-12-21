package it.smg.hu.projection;

import java.nio.ByteBuffer;
import org.junit.Test;
import static org.junit.Assert.*;

public class MicMeterTest {
    @Test public void distinguishesSilenceAndSignalWithoutChangingBuffer() {
        MicMeter meter = new MicMeter();
        ByteBuffer pcm = ByteBuffer.allocateDirect(6);
        pcm.put(3, (byte) 0x80);
        meter.observe(pcm, 2, 16);
        assertTrue(meter.report().contains("pico 0/"));
        meter.observe(pcm, 4, 16);
        assertTrue(meter.report().contains("pico 32768/"));
        assertEquals(0, pcm.position());
    }

    @Test public void handlesUnsignedSilenceAndReadErrors() {
        MicMeter meter = new MicMeter();
        ByteBuffer pcm = ByteBuffer.wrap(new byte[]{(byte)128});
        meter.observe(pcm, 1, 8);
        meter.observe(pcm, -3, 8);
        assertTrue(meter.report().contains("pico 0/"));
        assertTrue(meter.report().contains("erro -3"));
    }
}
