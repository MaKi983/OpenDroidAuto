package it.smg.hu.projection;

import java.nio.ByteBuffer;
import java.util.Random;
import org.junit.Test;
import static org.junit.Assert.*;

public class PcmBufferTest {
    @Test public void stallAndBurstAreVisibleWithoutLosingSamples() throws Exception {
        PcmBuffer queue = new PcmBuffer(16, 2);
        byte[] bytes = new byte[16];
        queue.put(ByteBuffer.wrap(new byte[]{1,2}), 10);
        assertEquals(2, queue.read(bytes, 2, 0));
        queue.put(ByteBuffer.wrap(new byte[]{3,4,5,6,7,8,9,10}), 155);
        assertEquals(8, queue.read(bytes, 2, 0));
        assertEquals(3, bytes[0]);
        assertEquals(10, bytes[7]);
        assertEquals(0, queue.droppedBytes());
        assertTrue(queue.report().contains("145 ms"));
        assertTrue(queue.report().contains("50%"));
    }

    @Test public void partialFramesAndWrapPreserveSamples() throws Exception {
        PcmBuffer q = new PcmBuffer(8, 2);
        byte[] block = new byte[4];
        q.put(ByteBuffer.wrap(new byte[]{1,2,3,4,5}), 1);
        assertEquals(4, q.read(block, 2, 0));
        assertEquals(0, q.read(block, 2, 0));
        q.put(ByteBuffer.wrap(new byte[]{6,7,8,9,10,11,12}), 20);
        assertEquals(4, q.read(block, 2, 0));
        assertArrayEquals(new byte[]{5,6,7,8}, block);
        assertEquals(4, q.read(block, 2, 0));
        assertArrayEquals(new byte[]{9,10,11,12}, block);
    }

    @Test public void overflowKeepsNewestWholeFrames() throws Exception {
        PcmBuffer q = new PcmBuffer(4, 2);
        q.put(ByteBuffer.wrap(new byte[]{1,2}), 1);
        q.put(ByteBuffer.wrap(new byte[]{3,4,5,6,7,8}), 2);
        byte[] b = new byte[4];
        assertEquals(4, q.read(b, 2, 0));
        assertArrayEquals(new byte[]{5,6,7,8}, b);
        assertEquals(4, q.droppedBytes());
    }

    @Test public void simulatedUsbBurstsKeepPcmInOrder() throws Exception {
        int chunk = 1920; // 10 ms at 48 kHz stereo 16-bit
        PcmBuffer q = new PcmBuffer(chunk * 24, 4);
        Random rand = new Random(11);
        byte[] out = new byte[chunk];
        int next = 0;
        for (int i=0; i<1000; i++) {
            int burst = 1 + rand.nextInt(12);
            ByteBuffer input = ByteBuffer.allocateDirect(chunk * burst);
            for (int j=0; j<burst; j++) input.putInt(next+j).position((j+1)*chunk);
            input.rewind();
            q.put(input, 1L + next * 10L);
            for (int j=0; j<burst; j++) {
                assertEquals(chunk, q.read(out, 4, 0));
                assertEquals(next++, ByteBuffer.wrap(out).getInt());
            }
        }
        assertEquals(0, q.droppedBytes());
    }
}
