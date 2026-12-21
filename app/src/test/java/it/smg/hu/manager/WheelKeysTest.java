package it.smg.hu.manager;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class WheelKeysTest {
    private final WheelKeys keys = new WheelKeys();
    private final Map<Integer, Integer> map = new HashMap<>();
    private final List<Integer> sent = new ArrayList<>();
    private final WheelKeys.Output out = (action, button) -> sent.add(action == 0 ? button : -button);

    @Test public void tracksHaveExactlyOneDownAndUpEach() {
        map.put(-65533, 87);
        map.put(-65532, 88);
        keys.attach(map, out);
        assertTrue(keys.click(-65533));
        assertTrue(keys.click(-65532));
        assertEquals(Arrays.asList(87,-87,88,-88), sent);
    }

    @Test public void voiceRespectsRemapping() {
        map.put(-65526, 84);
        map.put(123, 1);
        keys.attach(map, out);
        assertTrue(keys.click(-65526));
        assertTrue(keys.click(123));
        assertEquals(Arrays.asList(84,-84,1,-1), sent);
    }

    @Test public void androidVoiceKeysUseAdvertisedActionOnly() {
        keys.attach(map, out);
        assertFalse(keys.click(231));
        map.put(-65526, 84);
        assertTrue(keys.click(84));
        assertTrue(keys.click(231));
        map.put(231, 87);
        assertTrue(keys.click(231));
        assertEquals(Arrays.asList(84,-84,84,-84,87,-87), sent);
    }

    @Test public void hondaShortAndLongTalkAreConsumedWithoutSystemInjection() {
        map.put(-65526, 84);
        keys.attach(map, out);
        assertTrue(keys.route(-65526, -65531, true));
        assertTrue(keys.route(-65522, -65531, true));
        assertEquals(Arrays.asList(84,-84,84,-84), sent);
        keys.detach(out);
        assertTrue(keys.route(-65522, -65531, true));
        assertFalse(keys.route(-65522, -65531, false));
        assertEquals(4, sent.size());
    }

    @Test public void androidAssistDoesNotRepeatOnUpOrHeldDown() {
        map.put(-65526, 1);
        keys.attach(map, out);
        assertTrue(keys.voice(219, true));
        assertTrue(keys.voice(219, false));
        assertTrue(keys.voice(219, false));
        assertEquals(Arrays.asList(1,-1), sent);
        assertFalse(keys.voice(-65531, true));
        map.put(-65522, 87);
        assertFalse(keys.voice(-65522, true));
        keys.microphoneRequested();
        assertTrue(keys.report().contains("microfone • 1"));
    }

    @Test public void sourceNeverFallsThroughToSystemDuringProjection() {
        assertFalse(keys.route(-65531, -65531, false));
        assertTrue(keys.route(-65531, -65531, true));
        map.put(-65531, 85);
        keys.attach(map, out);
        assertTrue(keys.route(-65531, -65531, true));
        keys.detach(out);
        assertTrue(keys.route(-65531, -65531, true));
        assertEquals(Arrays.asList(85,-85), sent);
        assertTrue(keys.report().contains("recebidos 3"));
        assertTrue(keys.report().contains("enviados 1"));
    }

    @Test public void sourceSendsOneTogglePerPress() {
        map.put(-65531, 85);
        keys.attach(map, out);
        assertTrue(keys.click(-65531));
        assertTrue(keys.click(-65531));
        assertEquals(Arrays.asList(85,-85,85,-85), sent);
    }

    @Test public void otherKeysKeepOriginalRoute() {
        map.put(-65535, 19);
        keys.attach(map, out);
        assertFalse(keys.click(-65535));
        assertFalse(keys.click(999));
        assertTrue(sent.isEmpty());
    }

    @Test public void lateStopCannotClearReplacementSession() {
        map.put(42, 87);
        assertFalse(keys.click(42));
        keys.attach(map, out);
        keys.detach(out);
        assertFalse(keys.click(42));
        keys.attach(map, (action, code) -> sent.add(action));
        keys.detach(out);
        assertTrue(keys.click(42));
        assertEquals(Arrays.asList(0,1), sent);
    }
}
