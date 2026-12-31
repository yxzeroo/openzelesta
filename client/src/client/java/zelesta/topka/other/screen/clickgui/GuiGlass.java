package zelesta.topka.other.screen.clickgui;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.engine.Client;
import zelesta.topka.features.module.impl.display.ClickGui;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.TintGlassPipeline;

@Environment(EnvType.CLIENT)
public final class GuiGlass {
    private static final float BLUR_RADIUS = 40.0F;
    private static final float GLASS_OPACITY = 0.84F;
    static final float HUD_TINT_ALPHA = 0.88F;
    static final int SMOKE_BASE = -15132388;
    private static ClickGui clickGui;

    private GuiGlass() {
    }

    public static ClickGui clickGui() {
        if (clickGui == null && Client.get() != null) {
            clickGui = Client.get().moduleManager().get(ClickGui.class);
        }

        return clickGui;
    }

    static boolean themed() {
        ClickGui clickGui2 = clickGui();
        return clickGui2 == null || clickGui2.effect.getValue("Theme background");
    }

    public static boolean onPanel() {
        return false;
    }

    public static boolean isMirageGlass() {
        return false;
    }

    public static boolean isTintGlass() {
        return false;
    }

    public static boolean isSmokeGlass() {
        return true;
    }

    public static void requestSmokeGlass(float f, float f2, float width, float height, float f5, float alpha, float smoothing) {
        int i = SMOKE_BASE;
        TintGlassPipeline.requestGlass(
            f,
            f2,
            width,
            height,
            f5,
            40.0F,
            alpha,
            smoothing,
            (i >> 16 & 0xFF) / 255.0F,
            (i >> 8 & 0xFF) / 255.0F,
            (i & 0xFF) / 255.0F,
            0.88F
        );
    }

    public static void requestSmokeGlass(
        float f, float f2, float width, float height, float topLeft, float topRight, float bottomRight, float bottomLeft, float alpha
    ) {
        int i = SMOKE_BASE;
        TintGlassPipeline.requestGlass(
            f,
            f2,
            width,
            height,
            topLeft,
            topRight,
            bottomRight,
            bottomLeft,
            40.0F,
            alpha,
            0.0F,
            (i >> 16 & 0xFF) / 255.0F,
            (i >> 8 & 0xFF) / 255.0F,
            (i & 0xFF) / 255.0F,
            0.88F
        );
    }

    public static void drawSmokeGlass(float f, float f2, float width, float height, float f5, float alpha) {
        if (onPanel()) {
            Draw2D.rect(f, f2, width, height, ColorUtil.getColor(8, 8, 10, alpha), f5);
        } else {
            int i = SMOKE_BASE;
            TintGlassPipeline.requestGlass(
                f,
                f2,
                width,
                height,
                f5,
                40.0F,
                alpha,
                0.0F,
                (i >> 16 & 0xFF) / 255.0F,
                (i >> 8 & 0xFF) / 255.0F,
                (i & 0xFF) / 255.0F,
                GLASS_OPACITY
            );
            TintGlassPipeline.flush();
        }

        int color = ColorUtil.getColor(255, 0.045F * alpha);
        int color2 = ColorUtil.getColor(255, 0.018F * alpha);
        int color3 = ColorUtil.getColor(0, 0.0F);
        Draw2D.gradientRect(f, f2, width, height, new int[]{color, color2, color3, color3}, f5);
        if (hasGlassOutline()) {
            Draw2D.outline(f, f2, width, height, 0.5F, ColorUtil.getColor(255, 0.16F * alpha), f5);
        }
    }

    public static boolean isLiquidGlass() {
        return false;
    }

    public static boolean isGlass() {
        return true;
    }

    public static boolean hasGlassOutline() {
        return true;
    }

    public static boolean isBlack() {
        return false;
    }

    public static int panelBg(float f, boolean flag) {
        return flag ? ColorUtil.getColor(7, 7, 9, 0.6F * f) : ColorUtil.getColor(0, 0, 0, f);
    }

    public static int panelBorder(float f, boolean flag) {
        if (flag) {
            if (!hasGlassOutline()) {
                return 0;
            } else {
                return isSmokeGlass() ? ColorUtil.getColor(255, 0.08F * f) : ColorUtil.replAlpha(ColorUtil.client(), 0.35F * f);
            }
        } else {
            return ColorUtil.getColor(20, 20, 24, f);
        }
    }

    public static int cardBg(float f, boolean flag, float f2) {
        if (flag && isMirageGlass()) {
            return ColorUtil.overCol(ColorUtil.getColor(10, 12, 18, 0.3F * f), ColorUtil.getColor(14, 16, 24, 0.38F * f), f2);
        } else {
            return flag
                ? ColorUtil.overCol(ColorUtil.getColor(7, 7, 9, 0.55F * f), ColorUtil.getColor(13, 13, 16, 0.65F * f), f2)
                : ColorUtil.overCol(ColorUtil.getColor(0, 0, 0, f), ColorUtil.getColor(8, 8, 8, f), f2);
        }
    }

    public static int cardBorder(float f, boolean flag, boolean flag2, float f2) {
        if (flag && !hasGlassOutline()) {
            return 0;
        } else if (flag2) {
            return ColorUtil.replAlpha(ColorUtil.client(), (flag ? 0.75F : 0.85F) * f);
        } else {
            return flag
                ? ColorUtil.overCol(ColorUtil.getColor(255, 0.14F * f), ColorUtil.getColor(255, 0.28F * f), f2)
                : ColorUtil.overCol(ColorUtil.getColor(24, 24, 28, f), ColorUtil.getColor(36, 36, 42, f), f2);
        }
    }

    public static int pillBg(boolean flag, float f, float f2, boolean flag2) {
        if (flag) {
            return ColorUtil.replAlpha(ColorUtil.client(), (flag2 ? 0.45F : 0.38F) * f2);
        } else if (flag2 && isMirageGlass()) {
            return ColorUtil.overCol(ColorUtil.getColor(10, 12, 18, 0.22F * f2), ColorUtil.getColor(14, 16, 24, 0.32F * f2), f);
        } else {
            return flag2
                ? ColorUtil.overCol(ColorUtil.getColor(10, 10, 12, 0.38F * f2), ColorUtil.getColor(16, 16, 20, 0.48F * f2), f)
                : ColorUtil.overCol(ColorUtil.getColor(0, f2), ColorUtil.getColor(14, f2), f);
        }
    }

    public static int pillBorder(boolean flag, float f, float f2, boolean flag2) {
        if (flag2 && !hasGlassOutline()) {
            return 0;
        } else if (flag) {
            return ColorUtil.replAlpha(ColorUtil.client(), 0.85F * f2);
        } else {
            return flag2
                ? ColorUtil.overCol(ColorUtil.getColor(255, 0.14F * f2), ColorUtil.getColor(255, 0.32F * f2), f)
                : ColorUtil.overCol(ColorUtil.getColor(255, 0.05F * f2), ColorUtil.getColor(255, 0.12F * f2), f);
        }
    }

    public static int controlBg(float f, boolean flag, float f2) {
        if (flag && isMirageGlass()) {
            return ColorUtil.overCol(ColorUtil.getColor(8, 10, 16, 0.34F * f), ColorUtil.getColor(12, 14, 22, 0.44F * f), f2);
        } else {
            return flag
                ? ColorUtil.overCol(ColorUtil.getColor(6, 6, 8, 0.58F * f), ColorUtil.getColor(12, 12, 15, 0.68F * f), f2)
                : ColorUtil.overCol(ColorUtil.getColor(0, 0, 0, f), ColorUtil.getColor(8, 8, 8, f), f2);
        }
    }

    public static int controlBorder(float f, boolean flag, float f2) {
        if (flag && !hasGlassOutline()) {
            return 0;
        } else {
            return flag
                ? ColorUtil.overCol(ColorUtil.getColor(255, 0.18F * f), ColorUtil.getColor(255, 0.38F * f), f2)
                : ColorUtil.overCol(ColorUtil.getColor(22, 22, 26, f), ColorUtil.getColor(32, 32, 38, f), f2);
        }
    }

    public static int textPrimary(float f, boolean flag) {
        return ColorUtil.getColor(255, f);
    }

    public static int textSecondary(float f, boolean flag) {
        return ColorUtil.getColor(flag ? 230 : 215, (flag ? 0.75F : 0.72F) * f);
    }

    public static int textBright(float f, boolean flag) {
        return ColorUtil.getColor(255, f);
    }
}
