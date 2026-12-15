package it.smg.hu.manager;

/** Bounded timings for legacy USB negotiation and AOAP re-enumeration. */
final class UsbRetryPolicy {
    static final int NEGOTIATION_ATTEMPTS = 3;
    static final int REENUMERATION_ATTEMPTS = 9;

    /**
     * Delays (from the moment a session finishes, not cumulative) for the
     * rescans that look for the device coming back after finishSession()'s
     * reset-driven teardown. A real on-car test showed the device sometimes
     * takes longer than the original 750ms/1500ms pair to re-enumerate; this
     * stretches the window to ~15s without polling indefinitely.
     */
    static final long[] FINISH_SESSION_RESCAN_DELAYS_MS = {750L, 1500L, 3000L, 6000L, 10000L, 15000L};

    private UsbRetryPolicy() {}

    static long negotiationDelayMs(int failedAttempt) {
        return failedAttempt <= 0 ? 250L : 600L;
    }

    static long reenumerationDelayMs(int scanAttempt) {
        return 350L + Math.min(Math.max(scanAttempt, 0) * 250L, 1000L);
    }
}
