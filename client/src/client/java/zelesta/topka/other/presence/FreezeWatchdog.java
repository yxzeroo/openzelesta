package zelesta.topka.other.presence;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.InactivityFpsLimiter.LimitReason;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Environment(EnvType.CLIENT)
public final class FreezeWatchdog {
    private static final Logger LOGGER = LoggerFactory.getLogger("client/FreezeWatchdog");
    private static final long SAMPLE_INTERVAL_MS = 25L;
    private static final long STUCK_THRESHOLD_MS = 400L;
    private static final long REPORT_WINDOW_MS = 5000L;
    private static final int LOW_FPS_THRESHOLD = 30;
    private static final int HOT_PATH_DEPTH = 7;
    private static volatile boolean started;

    private FreezeWatchdog() {
    }

    public static synchronized void start() {
        if (!started) {
            started = true;
            Thread thread = new Thread(FreezeWatchdog::watch, "zelesta-freeze-watchdog");
            thread.setDaemon(true);
            thread.setPriority(1);
            thread.start();
        }
    }

    private static void watch() {
        Thread thread = null;
        String text = null;
        long l = 0L;
        boolean flag2 = false;
        Map<String, int[]> map = new HashMap<>();
        int i = 0;
        long currentTimeMillis = System.currentTimeMillis();

        while (true) {
            try {
                Thread.sleep(SAMPLE_INTERVAL_MS);
            } catch (InterruptedException exception) {
                return;
            }

            if (thread == null || !thread.isAlive()) {
                thread = findRenderThread();
            }

            StackTraceElement[] stackTraceElements = thread == null ? null : thread.getStackTrace();
            long now = System.currentTimeMillis();
            if (stackTraceElements != null && stackTraceElements.length != 0 && !isWaitingForEvents(stackTraceElements)) {
                i++;
                map.computeIfAbsent(describeHotPath(stackTraceElements), text2 -> new int[1])[0]++;
                String string = stackSignature(stackTraceElements);
                if (!string.equals(text)) {
                    text = string;
                    l = now;
                    flag2 = false;
                } else {
                    long l2 = now - l;
                    if (l2 >= STUCK_THRESHOLD_MS && !flag2) {
                        flag2 = true;
                        LOGGER.warn("[zelesta] render thread stuck {} ms at:{}", l2, formatStackTrace(stackTraceElements));
                    }
                }
            } else {
                text = null;
                flag2 = false;
            }

            if (now - currentTimeMillis >= REPORT_WINDOW_MS) {
                reportWindow(map, i);
                map.clear();
                i = 0;
                currentTimeMillis = now;
            }
        }
    }

    private static void reportWindow(Map<String, int[]> map, int i) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.world != null && i >= 20) {
            int currentFps = client.getCurrentFps();
            if (currentFps > 0 && currentFps < LOW_FPS_THRESHOLD && !throttled(client)) {
                List<Entry<String, int[]>> entries = new ArrayList<>(map.entrySet());
                entries.sort((entry, entry2) -> Integer.compare(entry2.getValue()[0], entry.getValue()[0]));
                StringBuilder builder = new StringBuilder();

                for (int j = 0; j < Math.min(4, entries.size()); j++) {
                    Entry<String, int[]> entry3 = (Entry)entries.get(j);
                    builder.append("\n  ").append(entry3.getValue()[0] * 100 / i).append("% ").append(entry3.getKey());
                }

                LOGGER.warn("[zelesta] low fps {} over {} busy samples, hot render-thread paths:{}", new Object[]{currentFps, i, builder});
            }
        }
    }

    public static boolean throttled(MinecraftClient client) {
        LimitReason limitReason = client.getInactivityFpsLimiter().getLimitReason();
        return limitReason != LimitReason.NONE && limitReason != LimitReason.OUT_OF_LEVEL_MENU;
    }

    private static Thread findRenderThread() {
        for (Entry<Thread, StackTraceElement[]> entry : Thread.getAllStackTraces().entrySet()) {
            if (entry.getKey().getName().equals("Render thread")) {
                return entry.getKey();
            }
        }

        return null;
    }

    private static boolean isWaitingForEvents(StackTraceElement[] stackTraceElements) {
        int i = Math.min(stackTraceElements.length, 3);

        for (int j = 0; j < i; j++) {
            String methodName = stackTraceElements[j].getMethodName();
            if (methodName.startsWith("glfwWaitEvents") || methodName.startsWith("glfwPollEvents")) {
                return true;
            }
        }

        return false;
    }

    private static String stackSignature(StackTraceElement[] stackTraceElements) {
        int i = Math.min(stackTraceElements.length, 4);
        StringBuilder builder = new StringBuilder();

        for (int j = 0; j < i; j++) {
            builder.append(stackTraceElements[j]).append('|');
        }

        return builder.toString();
    }

    private static String describeHotPath(StackTraceElement[] stackTraceElements) {
        int i = Math.min(stackTraceElements.length, HOT_PATH_DEPTH);
        StringBuilder builder = new StringBuilder();

        for (int j = 0; j < i; j++) {
            if (j > 0) {
                builder.append(" < ");
            }

            builder.append(shortFrameName(stackTraceElements[j]));
        }

        return builder.toString();
    }

    private static String shortFrameName(StackTraceElement stackTraceElement) {
        String className = stackTraceElement.getClassName();
        int i = className.lastIndexOf(46);
        return (i < 0 ? className : className.substring(i + 1)) + "." + stackTraceElement.getMethodName();
    }

    private static String formatStackTrace(StackTraceElement[] stackTraceElements) {
        int i = Math.min(stackTraceElements.length, 25);
        StringBuilder builder = new StringBuilder();

        for (int j = 0; j < i; j++) {
            builder.append("\n    at ").append(stackTraceElements[j]);
        }

        return builder.toString();
    }
}
