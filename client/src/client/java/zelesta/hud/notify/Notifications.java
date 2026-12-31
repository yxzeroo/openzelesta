package zelesta.hud.notify;

import java.util.ArrayDeque;
import java.util.Deque;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import zelesta.hud.animation.Spring;
import zelesta.hud.gui.UiSounds;
import zelesta.hud.module.HudModule;
import zelesta.hud.module.impl.hud.NotificationsHudModule;
import zelesta.hud.render.Theme;

@Environment(EnvType.CLIENT)
public final class Notifications {
    private static final int MAX_QUEUED = 6;
    private static final long APPEAR_MILLIS = 150L;
    private static final long OPEN_MILLIS = 330L;
    private static final long CLOSE_MILLIS = 380L;
    private static final Deque<Entry> QUEUE = new ArrayDeque<>();
    private static final Spring OPEN_SPRING = new Spring(0.0, 0.42, 0.78);
    private static final Spring POP_SPRING = new Spring(0.0, 0.5, 0.66);
    private static Entry entry;
    private static State state = State.IDLE;
    private static long stateStartTime;

    private Notifications() {
    }

    public static void show(Kind kind, String text, String text2) {
        String name = text + (text2 != null && !text2.isEmpty() ? " - " + text2 : "");
        boolean enabled = kind != Kind.ERROR && kind != Kind.WARNING;
        NotificationsHudModule.push(name, enabled);
        UiSounds.play(UiSounds.Sound.NOTIFY);
    }

    public static Shown shown() {
        return null;
    }

    public static void moduleToggled(HudModule hudModule) {
        NotificationsHudModule.push(hudModule.name(), hudModule.isEnabled());
    }

    public static void render(DrawContext context) {
    }

    @Environment(EnvType.CLIENT)
    private record Entry(Kind kind, String message, String subtitle, long durationMs) {
    }

    @Environment(EnvType.CLIENT)
    public static enum Kind {
        INFO,
        SUCCESS,
        NEUTRAL,
        WARNING,
        ERROR;

        public int getColor() {
            return switch (this) {
                case INFO -> Theme.accent();
                case SUCCESS -> Theme.positive;
                case NEUTRAL -> Theme.neutral;
                case WARNING -> Theme.warning;
                case ERROR -> Theme.danger;
            };
        }

        boolean important() {
            return this == WARNING || this == ERROR;
        }
    }

    @Environment(EnvType.CLIENT)
    public record Shown(String message, String subtitle, int kind, float remaining) {
    }

    @Environment(EnvType.CLIENT)
    private static enum State {
        IDLE,
        APPEAR,
        OPEN,
        CLOSE,
        HIDE;
    }
}
