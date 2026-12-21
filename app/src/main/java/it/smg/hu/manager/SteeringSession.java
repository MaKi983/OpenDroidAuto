package it.smg.hu.manager;

/** A service binding survives a disconnect. Its callback belongs to one connection only. */
final class SteeringSession {
    private volatile boolean bindingRequested;
    private volatile boolean active;

    boolean bindingRequested() { return bindingRequested; }
    void setBindingRequested(boolean requested) { bindingRequested = requested; }
    void resume() { active = true; }
    void pause() { active = false; }
    // THIRD_PARTY never sets the PREINSTALL audio manager running flag.
    boolean acceptsCallback(Object current, Object sender) {
        return active && bindingRequested && current != null && current == sender;
    }

    boolean shouldRegister(boolean connected, boolean registered) {
        return active && bindingRequested && connected && !registered;
    }
}
