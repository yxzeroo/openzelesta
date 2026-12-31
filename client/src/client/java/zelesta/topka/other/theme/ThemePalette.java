package zelesta.topka.other.theme;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public class ThemePalette {
    public static final int ACCENT = 0;
    public static final int BACKGROUND = 1;
    public static final int OUTLINE = 2;
    public static final int PRIMARY_TEXT = 3;
    public static final int SECONDARY_TEXT = 4;
    public static final int ELEMENT = 5;
    public static final int SEPARATOR = 6;
    public static final int LIGHT_BG = 7;
    public static final int COLOR_COUNT = 8;
    public static final String[] NAMES = new String[]{
        "Visual color", "Background color", "Outline", "Light text", "Dark text", "HUD color", "Separator color", "Light background color"
    };
    public static final int OPACITY = 0;
    public static final int BLUR = 1;
    public static final String[] SLIDER_NAMES = new String[]{"Opacity", "Blur strength"};
    public static final float[] SLIDER_MIN = new float[]{0.1F, 0.0F};
    public static final float[] SLIDER_MAX = new float[]{1.0F, 6.0F};
    public static final float[] SLIDER_DEF = new float[]{1.0F, 0.0F};
    public static final float[] SLIDER_STEP = new float[]{0.0F, 1.0F};
    public static final int SHADOW = 0;
    public static final int DISTORTION = 1;
    public static final String[] BOOL_NAMES = new String[]{"Shadow effect", "Distortion effect"};
    public static final boolean[] BOOL_DEF = new boolean[]{true, false};
    public String name;
    public final int[] colors = new int[8];
    public final float[] sliders = new float[2];
    public final boolean[] booleans = new boolean[BOOL_NAMES.length];
    public boolean builtin = false;

    public static int rgb(int i, int i2, int i3) {
        return 0xFF000000 | (i & 0xFF) << 16 | (i2 & 0xFF) << 8 | i3 & 0xFF;
    }

    public ThemePalette(String name) {
        this.name = name;
        this.colors[0] = -1;
        this.colors[1] = -15856110;
        this.colors[2] = -1;
        this.colors[PRIMARY_TEXT] = -1;
        this.colors[SECONDARY_TEXT] = -1;
        this.colors[ELEMENT] = -1;
        this.colors[SEPARATOR] = -1;
        this.colors[LIGHT_BG] = -15066592;
        System.arraycopy(SLIDER_DEF, 0, this.sliders, 0, this.sliders.length);
        System.arraycopy(BOOL_DEF, 0, this.booleans, 0, this.booleans.length);
    }

    public int get(int i) {
        return this.colors[i];
    }

    public void set(int i, int i2) {
        this.colors[i] = i2;
    }

    public float getSlider(int i) {
        return clampSlider(i, this.sliders[i]);
    }

    public void setSlider(int i, float f) {
        this.sliders[i] = clampSlider(i, f);
    }

    private static float clampSlider(int i, float f) {
        float f2 = SLIDER_STEP[i];
        if (f2 > 0.0F) {
            f = Math.round(f / f2) * f2;
        }

        if (f < SLIDER_MIN[i]) {
            return SLIDER_MIN[i];
        } else {
            return f > SLIDER_MAX[i] ? SLIDER_MAX[i] : f;
        }
    }

    public boolean getBool(int i) {
        return this.booleans[i];
    }

    public void setBool(int i, boolean flag) {
        this.booleans[i] = flag;
    }

    public ThemePalette copy(String name) {
        ThemePalette themeColors = new ThemePalette(name);
        System.arraycopy(this.colors, 0, themeColors.colors, 0, 8);
        System.arraycopy(this.sliders, 0, themeColors.sliders, 0, this.sliders.length);
        System.arraycopy(this.booleans, 0, themeColors.booleans, 0, this.booleans.length);
        return themeColors;
    }
}
