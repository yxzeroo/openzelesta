package zelesta.hud.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.animation.Spring;
import zelesta.hud.render.style.GlassStyle;
import zelesta.topka.other.theme.ThemeShading;

@Environment(EnvType.CLIENT)
public final class Theme {
    private static final long START_NANOS = System.nanoTime();
    public static float cornerShape = 2.6F;
    public static float cornerScale = 1.0F;
    public static float blurSpread = 1.6F;
    public static float lightAngle = 238.0F;
    public static int positive = -13577896;
    public static int warning = -24822;
    public static int danger = -47814;
    public static int neutral = -7434605;
    private static GlassStyle glassStyle = GlassStyle.dark();
    private static GlassStyle targetGlass = GlassStyle.dark();
    private static final Spring GLASS_TRANSITION = new Spring(1.0, 0.5, 1.0);

    private Theme() {
    }

    public static float startTime() {
        return (float)(System.nanoTime() - START_NANOS) / 1.0E9F;
    }

    public static float lightX() {
        return (float)Math.cos(Math.toRadians(lightAngle));
    }

    public static float lightY() {
        return (float)Math.sin(Math.toRadians(lightAngle));
    }

    public static int accent() {
        return ThemeShading.getMode() == ThemeShading.Mode.TWO_COLORS && !ThemeShading.staticGradient()
            ? ThemeShading.currentAccent()
            : ThemeShading.primary();
    }

    public static int accent2() {
        return ThemeShading.secondary();
    }

    public static int accent3() {
        return ThemeShading.primary();
    }

    public static boolean gradient(int i) {
        return ThemeShading.staticGradient() && i == ThemeShading.getColor1();
    }

    public static int gradientEnd() {
        return ThemeShading.getColor2();
    }

    public static GlassStyle glass() {
        float f = Math.clamp(GLASS_TRANSITION.getFloat(), 0.0F, 1.0F);
        return f >= 1.0F ? targetGlass : GlassStyle.lerp(glassStyle, targetGlass, f);
    }

    public static void setGlass(GlassStyle glassStyle3, boolean flag) {
        glassStyle = flag ? glass() : glassStyle3;
        targetGlass = glassStyle3;
        GLASS_TRANSITION.snap(flag ? 0.0 : 1.0);
        GLASS_TRANSITION.setOwner(1.0);
    }
}
