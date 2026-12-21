package it.smg.hu.manager;

import java.util.Map;

/** Routes complete Honda wheel clicks to the current projection, without OS key injection. */
public final class WheelKeys {
    public interface Output {
        void send(int action, int button);
    }

    // Android Auto ButtonCodeEnum values, after applying the user keymap.
    private static final int TOGGLE_PLAY = 85, NEXT = 87, PREVIOUS = 88, TALK = 84, ALTERNATE_TALK = 1;
    private Map<Integer, Integer> mapping;
    private Output output;
    private int received, sourceClicks, delivered;
    private int lastKey;
    // ModeMgrManager.KEYCODE_STRG_TALK and KEYCODE_STRG_TALK_L
    private static final int HONDA_TALK = -65526, HONDA_TALK_LONG = -65522;
    private int voiceReceived, voiceSent, microphoneRequests;

    public synchronized void microphoneRequested() { microphoneRequests++; }

    private static boolean voiceKey(int key) {
        return key == HONDA_TALK || key == HONDA_TALK_LONG
                || key == 84 || key == 219 || key == 231;
    }

    // Called for complete Honda clicks and for Android key pairs. Only
    // consume the latter on UP/repeat, never synthesize a second click.
    public synchronized boolean voice(int key, boolean firstDown) {
        Integer action = mapping == null ? null : mapping.get(key);
        if (!voiceKey(key) && (action == null || (action != TALK && action != ALTERNATE_TALK))) return false;
        if (action != null && action != TALK && action != ALTERNATE_TALK) return false;
        if (key == HONDA_TALK_LONG && action == null && mapping != null) {
            Integer shortPress = mapping.get(HONDA_TALK);
            if (shortPress != null && shortPress != TALK && shortPress != ALTERNATE_TALK) return false;
        }
        if (!firstDown) return true;
        voiceReceived++;
        lastKey = key;
        if (output == null) return true;
        if (action == null) {
            if (mapping.containsValue(TALK)) action = TALK;
            else if (mapping.containsValue(ALTERNATE_TALK)) action = ALTERNATE_TALK;
            else return true;
        }
        output.send(0, action);
        output.send(1, action);
        voiceSent++;
        return true;
    }

    public synchronized String report() {
        return "Volante • eventos " + received + " • último código " + lastKey
                + "\nSource • recebidos " + sourceClicks + " • enviados " + delivered
                + "\nVoz • recebidos " + voiceReceived + " • enviados " + voiceSent
                + "\nSolicitações de microfone • " + microphoneRequests;
    }

    // Never synthesize a system Source key during projection. The Honda
    // launcher can interpret it as a request to switch to radio or CD.
    synchronized boolean route(int key, int sourceKey, boolean projecting) {
        received++;
        lastKey = key;
        if (projecting && voice(key, true)) return true;
        if (!projecting || key != sourceKey || sourceKey == -1) return click(key);
        sourceClicks++;
        Integer action = mapping == null ? null : mapping.get(key);
        if (output != null && action != null && action > 0) {
            output.send(0, action);
            output.send(1, action);
            delivered++;
        }
        return true;
    }

    public synchronized void attach(Map<Integer, Integer> mapping, Output output) {
        this.mapping = mapping;
        this.output = output;
    }

    public synchronized void detach(Output owner) {
        if (output == owner) {
            output = null;
            mapping = null;
        }
    }

    // A single onSteeringSWDown represents a click. Keep both edges together
    // and serialize against detach before the underlying JNI device is released.
    synchronized boolean click(int key) {
        if (output == null) return false;
        Integer button = mapping.get(key);
        // Some Honda services report the Android search/voice key instead of
        // the vendor TALK code. Only send a voice code advertised at binding.
        if (button == null && (key == 84 || key == 231)) {
            if (mapping.containsValue(TALK)) button = TALK;
            else if (mapping.containsValue(ALTERNATE_TALK)) button = ALTERNATE_TALK;
        }
        if (button == null || (button != TOGGLE_PLAY && button != NEXT && button != PREVIOUS &&
                button != TALK && button != ALTERNATE_TALK)) return false;
        output.send(0, button); // ACTION_DOWN
        output.send(1, button); // ACTION_UP
        return true;
    }
}
