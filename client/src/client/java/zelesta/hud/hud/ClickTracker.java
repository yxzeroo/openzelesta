package zelesta.hud.hud;

import java.util.ArrayDeque;
import java.util.Deque;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class ClickTracker {
    private static final long CPS_WINDOW_MILLIS = 1000L;
    private static final Deque<Long> LEFT_CLICKS = new ArrayDeque<>();
    private static final Deque<Long> RIGHT_CLICKS = new ArrayDeque<>();
    private static long sessionStartMillis = -1L;

    private ClickTracker() {
    }

    public static void mousePressed(int i) {
        long currentTimeMillis = System.currentTimeMillis();
        if (i == 0) {
            LEFT_CLICKS.addLast(currentTimeMillis);
        } else if (i == 1) {
            RIGHT_CLICKS.addLast(currentTimeMillis);
        }
    }

    public static int cps(boolean flag) {
        Deque<Long> deque = flag ? LEFT_CLICKS : RIGHT_CLICKS;
        long l = System.currentTimeMillis() - CPS_WINDOW_MILLIS;

        while (!deque.isEmpty() && deque.peekFirst() < l) {
            deque.pollFirst();
        }

        return deque.size();
    }

    public static void sessionStarted() {
        sessionStartMillis = System.currentTimeMillis();
    }

    public static void sessionEnded() {
        sessionStartMillis = -1L;
    }

    public static long sessionMillis() {
        return sessionStartMillis < 0L ? 0L : System.currentTimeMillis() - sessionStartMillis;
    }
}
