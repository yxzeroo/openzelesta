package zelesta.topka.other.screen;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.util.Util;
import zelesta.engine.Client;
import zelesta.hud.render.ShapeBatch;
import zelesta.hud.render.style.Corners;
import zelesta.topka.features.module.impl.utils.Panic;
import zelesta.topka.other.utils.colors.ColorUtil;

@Environment(EnvType.CLIENT)
public final class BackdropButtons {
    private static final float MAX_CORNER_RADIUS = 7.0F;
    private static final float SLIDER_TRACK_INSET = 11.0F;
    private static final float SLIDER_TRACK_HEIGHT = 2.0F;
    private static final float SLIDER_KNOB_SIZE = 5.0F;
    private static final float SLIDER_TRACK_BOTTOM_OFFSET = 5.5F;
    private static final long REFRESH_INTERVAL_MS = 200L;
    private static long lastCheckTime = -4611686018427387904L;
    private static boolean cachedEnabled;

    private BackdropButtons() {
    }

    public static boolean enabled() {
        long measuringTimeMs = Util.getMeasuringTimeMs();
        if (measuringTimeMs - lastCheckTime >= REFRESH_INTERVAL_MS) {
            lastCheckTime = measuringTimeMs;
            cachedEnabled = computeEnabled();
        }

        return cachedEnabled;
    }

    private static boolean computeEnabled() {
        if (!MainMenuScreen.glassUi()) {
            return false;
        } else {
            Panic panic = Client.get() != null && Client.get().moduleManager() != null
                ? Client.get().moduleManager().get(Panic.class)
                : null;
            return panic == null || !panic.isEnabled();
        }
    }

    public static boolean highlighted(ClickableWidget clickableWidget) {
        return clickableWidget.isHovered() || clickableWidget.isFocused() && MinecraftClient.getInstance().getNavigationType().isKeyboard();
    }

    public static void panel(DrawContext context, float f, float f2, float f3, float f4, float f5, boolean flag2) {
        panel(context, f, f2, f3, f4, f5, flag2, 1.0F);
    }

    public static void panel(DrawContext context, float f, float f2, float f3, float f4, float f5, boolean flag2, float f6) {
        if (!(f3 <= 1.0F) && !(f4 <= 1.0F)) {
            if (MenuOverlay.styled()) {
                drawPanel(context, f, f2, f3, f4, f5, flag2, f6, 218103807, 486539263, 117440511);
            } else {
                drawPanel(context, f, f2, f3, f4, f5, flag2, f6, -1206774759, -937220301, -1944972263);
            }
        }
    }

    private static void drawPanel(
        DrawContext context,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        boolean flag2,
        float f6,
        int i,
        int i2,
        int i3
    ) {
        Corners corners = Corners.round(Math.min(f4 * 0.5F, MAX_CORNER_RADIUS));
        int i4 = flag2 ? ColorUtil.interpolateColor(i, i2, f5) : i3;
        ShapeBatch.fill(context, f, f2, f3, f4, corners, i4, i4, i4, i4, f6);
        int i5 = flag2 ? ColorUtil.interpolateColor(352321535, ColorUtil.replAlpha(ColorUtil.client(), 0.5F), f5) : 184549375;
        ShapeBatch.border(context, f, f2, f3, f4, corners, 1.0F, i5, f6);
    }

    public static boolean sliderTrack(
        DrawContext context, float f, float f2, float f3, float f4, float f5, boolean flag2, float f6
    ) {
        if (!MenuOverlay.styled()) {
            return false;
        } else {
            float f7 = f + 11.0F;
            float f8 = f + f3 - 11.0F;
            float f9 = f2 + f4 - SLIDER_TRACK_BOTTOM_OFFSET;
            float f10 = Math.clamp(f5, f7, f8);
            Corners corners = Corners.round(1.0F);
            int i = 587202559;
            int i2 = flag2 ? ColorUtil.client() : 1090519039;
            ShapeBatch.fill(context, f7, f9, f8 - f7, 2.0F, corners, i, i, i, i, f6);
            ShapeBatch.fill(context, f7, f9, f10 - f7, 2.0F, corners, i2, i2, i2, i2, f6);
            int i3 = flag2 ? -1 : -2130706433;
            ShapeBatch.fill(context, f10 - 2.5F, f9 + 1.0F - 2.5F, 5.0F, 5.0F, Corners.round(2.5F), i3, i3, i3, i3, f6);
            return true;
        }
    }
}
