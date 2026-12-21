package it.smg.hu.manager;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

/** Back is a projected command. Only an explicit on-screen exit ends a session. */
public final class ProjectionKeys {
    public static final int BACK = 4;
    public static final int HONDA_BACK = -65527;
    public static final int HONDA_BACK_LONG = -65524;

    public interface Listener { void back(boolean longPress); }

    public static boolean isBack(int code) {
        return code == BACK || code == HONDA_BACK || code == HONDA_BACK_LONG;
    }

    public static int[] advertised(Collection<Integer> mapped) {
        Set<Integer> codes = new LinkedHashSet<>(mapped);
        codes.add(BACK);
        int[] result = new int[codes.size()];
        int i = 0;
        for (int code : codes) result[i++] = code;
        return result;
    }

    public static void dispatch(boolean longPress, Runnable back, Runnable showExit) {
        if (longPress) showExit.run();
        else back.run();
    }

    public static void clickBack(WheelKeys.Output output) {
        output.send(0, BACK);
        output.send(1, BACK);
    }

    private ProjectionKeys() {}
}
