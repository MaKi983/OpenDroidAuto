package it.smg.hu.manager;

import org.junit.Test;
import static org.junit.Assert.*;

public class SteeringSessionTest {
    private final SteeringSession session = new SteeringSession();

    @Test public void thirdPartyCanRestoreMenuWithoutAudioFocus() {
        Object first = new Object();
        Object replacement = new Object();
        session.setBindingRequested(true);
        session.resume();
        assertTrue(session.acceptsCallback(first, first));
        session.pause();
        assertFalse(session.acceptsCallback(first, first));
        session.resume();
        assertFalse(session.acceptsCallback(replacement, first));
        assertTrue(session.acceptsCallback(replacement, replacement));
        session.setBindingRequested(false);
        assertFalse(session.acceptsCallback(replacement, replacement));
    }

    @Test public void reconnectWhileVisibleRegistersOnce() {
        session.setBindingRequested(true);
        session.resume();
        assertTrue(session.shouldRegister(true, false));
        assertFalse(session.shouldRegister(true, true));
        assertFalse(session.shouldRegister(false, false));
        assertTrue(session.bindingRequested());
        assertTrue(session.shouldRegister(true, false));
    }

    @Test public void connectionDuringPauseWaitsForResume() {
        session.setBindingRequested(true);
        session.resume();
        session.pause();
        assertFalse(session.shouldRegister(true, false));
        session.resume();
        assertTrue(session.shouldRegister(true, false));
    }

    @Test public void failedOrReleasedBindingCannotTakeKeys() {
        session.resume();
        assertFalse(session.shouldRegister(true, false));
        session.setBindingRequested(true);
        session.setBindingRequested(false);
        assertFalse(session.shouldRegister(true, false));
    }
}
