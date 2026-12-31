package zelesta.topka.other.utils.dialog;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.util.Window;
import zelesta.engine.Client;
import zelesta.topka.other.manager.event_impl.EventKey;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.screen.ClickGuiScreen;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.render.Render2D;

@Environment(EnvType.CLIENT)
public final class PopupManager implements IMinecraft {
    private static final Queue<Popup> QUEUE = new ConcurrentLinkedQueue<>();
    private static final PopupManager INSTANCE = new PopupManager();
    private static boolean subscribed = false;

    private PopupManager() {
    }

    private static void ensureSubscribed() {
        if (!subscribed) {
            subscribed = true;
            Client.eventHandler().subscribe(INSTANCE);
        }
    }

    public static void show(String text, String text2, Runnable action) {
        show(text, text2, null, action, null);
    }

    public static void show(String title, String text2, String confirmLabel, Runnable onConfirm) {
        enqueue(new Popup(title, text2, null, confirmLabel, "Cancel", onConfirm, null, false));
    }

    public static void show(String text, String text2, String text3, Runnable action, Runnable action2) {
        enqueue(new Popup(text, text2, text3, action, action2, false));
    }

    public static void showInfo(String text, String text2) {
        enqueue(new Popup(text, text2, null, null, null, true));
    }

    private static void enqueue(Popup popup) {
        ensureSubscribed();

        for (Popup popup2 : QUEUE) {
            if (popup2.sameAs(popup)) {
                return;
            }
        }

        QUEUE.add(popup);
    }

    public static boolean isActive() {
        return !QUEUE.isEmpty();
    }

    public static boolean onMouseButton(int i, int i2) {
        Popup popup = QUEUE.peek();
        if (popup == null) {
            return false;
        } else {
            if (i2 == 1 && i == 0) {
                float[] scaledSizeAndMouse2 = scaledSizeAndMouse();
                popup.press(scaledSizeAndMouse2[2], scaledSizeAndMouse2[3]);
            }

            return true;
        }
    }

    public static boolean onEsc() {
        Popup popup = QUEUE.peek();
        if (popup == null) {
            return false;
        } else {
            popup.close(false);
            return true;
        }
    }

    @EventHandler
    public void onKey(EventKey event) {
        if (event.getKey() == 256) {
            onEsc();
        }
    }

    public static void renderOverlay() {
        Popup popup = QUEUE.peek();
        if (popup != null && mc != null && mc.getWindow() != null) {
            if (Client.get() != null && Client.get().render2D() != null) {
                Render2D.beginOverlay();

                try {
                    float[] scaledSizeAndMouse2 = scaledSizeAndMouse();
                    popup.render(scaledSizeAndMouse2[0], scaledSizeAndMouse2[1], scaledSizeAndMouse2[2], scaledSizeAndMouse2[3], mc.currentScreen instanceof ClickGuiScreen ? ClickGuiScreen.S : 1.0F);
                } finally {
                    Client.get().render2D().flushAll();
                    Render2D.endOverlay();
                }

                if (popup.isDead()) {
                    QUEUE.poll();
                    popup.finish();
                }
            }
        }
    }

    private static float[] scaledSizeAndMouse() {
        Window window = mc.getWindow();
        float f = 2.0F / window.getScaleFactor();
        return new float[]{
            window.getScaledWidth() / f,
            window.getScaledHeight() / f,
            (float)(mc.mouse.getScaledX(window) / f),
            (float)(mc.mouse.getScaledY(window) / f)
        };
    }
}
