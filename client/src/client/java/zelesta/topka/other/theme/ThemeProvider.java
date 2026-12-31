package zelesta.topka.other.theme;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.other.utils.colors.ColorUtil;

@Environment(EnvType.CLIENT)
public final class ThemeProvider {
    private ThemeProvider() {
    }

    public static int getVisualColor() {
        return ColorUtil.client();
    }

    public static int getHudColor() {
        return ThemeShading.currentAccent();
    }

    public static int getHudColor(float f) {
        return ColorUtil.replAlpha(ThemeShading.currentAccent(), f);
    }

    public static int getTextColor() {
        return ColorUtil.getColor(255);
    }

    public static int getDarkTextColor() {
        return ColorUtil.getColor(175);
    }

    public static int getBackgroundColor() {
        return ThemeRepository.get().getActive().get(1);
    }

    public static int getOutlineColor() {
        return ThemeRepository.get().getActive().get(2);
    }

    public static int getSeparatorColor() {
        return ColorUtil.getColor(255, 0.1F);
    }

    public static int getLightBackgroundColor() {
        return ThemeRepository.get().getActive().get(7);
    }

    public static int byIndex(int i) {
        return ThemeRepository.get().getActive().get(i);
    }

    public static float getOpacity() {
        return ThemeRepository.get().getActive().getSlider(0);
    }

    public static int getBlur() {
        return Math.round(ThemeRepository.get().getActive().getSlider(1));
    }

    public static boolean getShadow() {
        return ThemeRepository.get().getActive().getBool(0);
    }

    public static boolean getDistortion() {
        return ThemeRepository.get().getActive().getBool(1);
    }

    public static int getSeparatorColor(float f) {
        return ColorUtil.multAlpha(ThemeRepository.get().getActive().get(6), f);
    }

    public static int getTextColor(float f) {
        return ColorUtil.replAlpha(ThemeRepository.get().getActive().get(3), f);
    }

    public static int getLightBackgroundColor(float f) {
        return ColorUtil.multAlpha(ThemeRepository.get().getActive().get(7), f);
    }

    public static int getOutlineColor(float f) {
        return ColorUtil.multAlpha(ThemeRepository.get().getActive().get(2), f);
    }

    public static int getDarkTextColor(float f) {
        return ColorUtil.replAlpha(ThemeRepository.get().getActive().get(4), f);
    }

    public static int getBackgroundColor(float f) {
        return ColorUtil.replAlpha(ThemeRepository.get().getActive().get(1), f);
    }
}
