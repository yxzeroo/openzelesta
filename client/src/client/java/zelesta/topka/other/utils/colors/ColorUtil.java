package zelesta.topka.other.utils.colors;

import com.google.gson.JsonElement;
import it.unimi.dsi.fastutil.chars.Char2IntArrayMap;
import java.awt.Color;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.DelayQueue;
import java.util.concurrent.Delayed;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.UtilityClass;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.MathHelper;
import zelesta.topka.other.manager.Theme;
import zelesta.topka.other.screen.ClickGuiScreen;
import zelesta.topka.other.theme.ThemeProvider;
import zelesta.topka.other.theme.ThemeShading;
import zelesta.topka.other.utils.math.InterpolationUtil;

@Environment(EnvType.CLIENT)
@UtilityClass
public class ColorUtil {
    private static final long CACHE_LIFETIME_MILLIS = 60000L;
    private static final ConcurrentHashMap<ColorKey, CachedColor> COLOR_CACHE = new ConcurrentHashMap<>();
    private static final ScheduledExecutorService CACHE_CLEANER = Executors.newScheduledThreadPool(1);
    private static final DelayQueue<CachedColor> EXPIRY_QUEUE = new DelayQueue<>();
    public static Char2IntArrayMap colorCodes = new Char2IntArrayMap() {
        {
            this.put('0', 0);
            this.put('1', 170);
            this.put('2', 43520);
            this.put('3', 43690);
            this.put('4', 11141120);
            this.put('5', 11141290);
            this.put('6', 16755200);
            this.put('7', 11184810);
            this.put('8', 5592405);
            this.put('9', 5592575);
            this.put('A', 5635925);
            this.put('B', 5636095);
            this.put('C', 16733525);
            this.put('D', 16733695);
            this.put('E', 16777045);
            this.put('F', 16777215);
        }
    };
    public static final Pattern FORMATTING_CODE_PATTERN = Pattern.compile("(?i)§[0-9a-f-or]");

    static {
        CACHE_CLEANER.scheduleWithFixedDelay(() -> {
            for (CachedColor helper = EXPIRY_QUEUE.poll(); helper != null; helper = EXPIRY_QUEUE.poll()) {
                if (helper.isExpired()) {
                    COLOR_CACHE.remove(helper.getKey());
                }
            }
        }, 0L, 1L, TimeUnit.SECONDS);
    }

    public static final int RED = getColor(255, 0, 0);
    public static final int GREEN = getColor(0, 255, 0);
    public static final int BLUE = getColor(0, 0, 255);
    public static final int YELLOW = getColor(255, 255, 0);
    public static final int WHITE = getColor(255);
    public static final int BLACK = getColor(0);

    public static int[] solid8(int i) {
        return new int[]{i, i, i, i, i, i, i, i};
    }

    public static int interpolateColorsBackAndForth(int i, int i2, int i3, int i4, boolean flag) {
        int i5 = (int)((System.currentTimeMillis() / i + i2) % 360L);
        i5 = (i5 >= 180 ? 360 - i5 : i5) * 2;
        return interpolateColor(i3, i4, i5 / 360.0F, flag);
    }

    public static int getHealthColor(float f, float f2) {
        float f3 = MathHelper.clamp(f / f2, 0.0F, 1.0F);
        return f3 <= 0.5F
            ? interpolateColor2(new Color(255, 0, 0).getRGB(), new Color(255, 255, 0).getRGB(), f3 / 0.5F)
            : interpolateColor2(new Color(255, 255, 0).getRGB(), new Color(0, 255, 0).getRGB(), (f3 - 0.5F) / 0.5F);
    }

    public static int client() {
        return client(0L);
    }

    public static int client(long l) {
        return ThemeShading.visualAccentAt(l);
    }

    public static String hex(int i) {
        return i >>> 24 == 255 ? String.format("#%06X", i & 16777215) : String.format("#%08X", i);
    }

    public static int parseColor(JsonElement jsonElement) {
        if (jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isString()) {
            String text = jsonElement.getAsString().trim();
            if (text.startsWith("#")) {
                long longValue = Long.parseLong(text.substring(1), 16);
                return text.length() <= 7 ? (int)(longValue | 4278190080L) : (int)longValue;
            }
        }

        return jsonElement.getAsInt();
    }

    public static int background() {
        Theme theme = currentTheme();
        Theme theme2 = previewedTheme();
        return interpolate(theme.getRect(), theme2.getRect(), 1.0F - ClickGuiScreen.openAnimation.getOutput());
    }

    private static Theme currentTheme() {
        return ClickGuiScreen.selectedTheme != null ? ClickGuiScreen.selectedTheme : Theme.NIGHT;
    }

    private static Theme previewedTheme() {
        return ClickGuiScreen.preSelectedTheme != null ? ClickGuiScreen.preSelectedTheme : Theme.NIGHT;
    }

    public static int interpolateColor2(int i, int i2, float value) {
        value = MathHelper.clamp(value, 0.0F, 1.0F);
        Color color = new Color(i, true);
        Color color2 = new Color(i2, true);
        int i3 = (int)(color.getRed() + (color2.getRed() - color.getRed()) * value);
        int i4 = (int)(color.getGreen() + (color2.getGreen() - color.getGreen()) * value);
        int i5 = (int)(color.getBlue() + (color2.getBlue() - color.getBlue()) * value);
        int i6 = (int)(color.getAlpha() + (color2.getAlpha() - color.getAlpha()) * value);
        return new Color(i3, i4, i5, i6).getRGB();
    }

    public static int interpolateColor(int i, int i2, float f, boolean flag) {
        f = Math.min(1.0F, Math.max(0.0F, f));
        Color color = new Color(i, true);
        Color color2 = new Color(i2, true);
        return new Color(
                (int)(color.getRed() + (color2.getRed() - color.getRed()) * f),
                (int)(color.getGreen() + (color2.getGreen() - color.getGreen()) * f),
                (int)(color.getBlue() + (color2.getBlue() - color.getBlue()) * f),
                (int)(color.getAlpha() + (color2.getAlpha() - color.getAlpha()) * f)
            )
            .getRGB();
    }

    public static int applyOpacity(int i, float f) {
        int i2 = i >> 24 & 0xFF;
        int i3 = (int)(i2 * f);
        i3 = Math.max(0, Math.min(255, i3));
        return i & 16777215 | i3 << 24;
    }

    public static int interpolateColor(int i, int i2, float f) {
        f = Math.min(1.0F, Math.max(0.0F, f));
        int i3 = i >> 24 & 0xFF;
        int i4 = i >> 16 & 0xFF;
        int i5 = i >> 8 & 0xFF;
        int i6 = i & 0xFF;
        int i7 = i2 >> 24 & 0xFF;
        int i8 = i2 >> 16 & 0xFF;
        int i9 = i2 >> 8 & 0xFF;
        int i10 = i2 & 0xFF;
        int i11 = (int)(i3 + (i7 - i3) * f);
        int i12 = (int)(i4 + (i8 - i4) * f);
        int i13 = (int)(i5 + (i9 - i5) * f);
        int i14 = (int)(i6 + (i10 - i6) * f);
        return i11 << 24 | i12 << 16 | i13 << 8 | i14;
    }

    public static int[] solid(int i) {
        return new int[]{i, i, i, i, i, i, i, i, i};
    }

    public static String removeFormatting(String text) {
        return text != null && !text.isEmpty() ? FORMATTING_CODE_PATTERN.matcher(text).replaceAll("") : null;
    }

    public static int multRed(int i, float f) {
        return getColorRaw(
            red(i), Math.min(255, Math.round(green(i) / f)), Math.min(255, Math.round(blue(i) / f)), alpha(i)
        );
    }

    public static int reAlphaInt(int i, int value) {
        return MathHelper.clamp(value, 0, 255) << 24 | i & 16777215;
    }

    public static int swapAlpha(int i, float f) {
        int i2 = i >> 16 & 0xFF;
        int i3 = i >> 8 & 0xFF;
        int i4 = i & 0xFF;
        return getColor2(i2, i3, i4, (int)f);
    }

    public static int getColor2(int i, int i2, int i3, int i4) {
        int i5 = 0;
        i5 |= i4 << 24;
        i5 |= i << 16;
        i5 |= i2 << 8;
        int i6;
        return i6 = i5 | i3;
    }

    public static Color TwoColoreffect(Color color, Color color2, double d) {
        float end = MathHelper.clamp((float)Math.sin((Math.PI * 6) * (d / 4.0 % 1.0)) / 2.0F + 0.5F, 0.0F, 1.0F);
        return new Color(
            MathHelper.lerp(color.getRed() / 255.0F, color2.getRed() / 255.0F, end),
            MathHelper.lerp(color.getGreen() / 255.0F, color2.getGreen() / 255.0F, end),
            MathHelper.lerp(color.getBlue() / 255.0F, color2.getBlue() / 255.0F, end),
            MathHelper.lerp(color.getAlpha() / 255.0F, color2.getAlpha() / 255.0F, end)
        );
    }

    public static int interpolateInt(int i, int i2, double d) {
        return interpolateD(i, i2, (float)d).intValue();
    }

    public static Double interpolateD(double d, double d2, double d3) {
        return d + (d2 - d) * d3;
    }

    public static int skyRainbow(int i, int i2) {
        double d = (int)((System.currentTimeMillis() / i + i2) % 360L);
        double d2;
        return Color.getHSBColor((d2 = d % 360.0) / 360.0 < 0.5 ? -((float)(d2 / 360.0)) : (float)(d2 / 360.0), 0.5F, 1.0F)
            .hashCode();
    }

    public static float[] normalize(Color color) {
        return new float[]{color.getRed() / 255.0F, color.getGreen() / 255.0F, color.getBlue() / 255.0F, color.getAlpha() / 255.0F};
    }

    public static float[] normalize(int i) {
        int[] unpack2 = unpack(i);
        return new float[]{unpack2[0] / 255.0F, unpack2[1] / 255.0F, unpack2[2] / 255.0F, unpack2[3] / 255.0F};
    }

    public static int[] unpack(int i) {
        return new int[]{i >> 16 & 0xFF, i >> 8 & 0xFF, i & 0xFF, i >> 24 & 0xFF};
    }

    public static int fadeBetween(float f, int i, int i2, int i3) {
        long l = System.currentTimeMillis() + i;
        double d = (Math.sin(l * 0.001 * f) + 1.0) / 2.0;
        int i4 = i2 >> 16 & 0xFF;
        int i5 = i2 >> 8 & 0xFF;
        int i6 = i2 & 0xFF;
        int i7 = i3 >> 16 & 0xFF;
        int i8 = i3 >> 8 & 0xFF;
        int i9 = i3 & 0xFF;
        int i10 = (int)(i4 + (i7 - i4) * d);
        int i11 = (int)(i5 + (i8 - i5) * d);
        int i12 = (int)(i6 + (i9 - i6) * d);
        return i10 << 16 | i11 << 8 | i12;
    }

    public static int fadeBetween(int i, int i2, float f) {
        f = clamp01(f);
        int i3 = i >> 24 & 0xFF;
        int i4 = i >> 16 & 0xFF;
        int i5 = i >> 8 & 0xFF;
        int i6 = i & 0xFF;
        int i7 = i2 >> 24 & 0xFF;
        int i8 = i2 >> 16 & 0xFF;
        int i9 = i2 >> 8 & 0xFF;
        int i10 = i2 & 0xFF;
        int i11 = (int)(i3 + (i7 - i3) * f);
        int i12 = (int)(i4 + (i8 - i4) * f);
        int i13 = (int)(i5 + (i9 - i5) * f);
        int i14 = (int)(i6 + (i10 - i6) * f);
        return (i11 & 0xFF) << 24 | (i12 & 0xFF) << 16 | (i13 & 0xFF) << 8 | i14 & 0xFF;
    }

    private static float clamp01(float f) {
        if (f < 0.0F) {
            return 0.0F;
        } else {
            return f > 1.0F ? 1.0F : f;
        }
    }

    public static float[] rgba(int i) {
        return new float[]{(i >> 16 & 0xFF) / 255.0F, (i >> 8 & 0xFF) / 255.0F, (i & 0xFF) / 255.0F, (i >> 24 & 0xFF) / 255.0F};
    }

    public static int[] rgbas(int i) {
        return new int[]{
            (int)((i >> 16 & 0xFF) / 255.0F),
            (int)((i >> 8 & 0xFF) / 255.0F),
            (int)((i & 0xFF) / 255.0F),
            (int)((i >> 24 & 0xFF) / 255.0F)
        };
    }

    public static int red(int i) {
        return i >> 16 & 0xFF;
    }

    public static int green(int i) {
        return i >> 8 & 0xFF;
    }

    public static int blue(int i) {
        return i & 0xFF;
    }

    public static int alpha(int i) {
        return i >> 24 & 0xFF;
    }

    public static float redf(int i) {
        return red(i) / 255.0F;
    }

    public static float greenf(int i) {
        return green(i) / 255.0F;
    }

    public static float bluef(int i) {
        return blue(i) / 255.0F;
    }

    public static float alphaf(int i) {
        return alpha(i) / 255.0F;
    }

    public static int[] getRGBA(int i) {
        return new int[]{red(i), green(i), blue(i), alpha(i)};
    }

    public static int[] getRGB(int i) {
        return new int[]{red(i), green(i), blue(i)};
    }

    public static float[] getRGBAf(int i) {
        return new float[]{redf(i), greenf(i), bluef(i), alphaf(i)};
    }

    public static float[] getRGBf(int i) {
        return new float[]{redf(i), greenf(i), bluef(i)};
    }

    public static int getColor(float f, float f2, float f3, float f4) {
        return getColor(Math.round(f * 255.0F), Math.round(f2 * 255.0F), Math.round(f3 * 255.0F), Math.round(f4 * 255.0F));
    }

    public static int getColor(int i, int i2, int i3, float f) {
        return getColor(i, i2, i3, Math.round(f * 255.0F));
    }

    public static int getColor(float f, float f2, float f3) {
        return getColor(f, f2, f3, 1.0F);
    }

    public static int getColor(int i, int i2) {
        return getColor(i, i, i, i2);
    }

    public static int getColor(int i, float f) {
        return getColor(i, Math.round(f * 255.0F));
    }

    public static int getColor(int i) {
        return getColor(i, i, i);
    }

    public static int replAlpha(int i, int i2) {
        return getColorRaw(red(i), green(i), blue(i), i2);
    }

    public static int replAlpha(int i, float f) {
        return getColorRaw(red(i), green(i), blue(i), Math.round(f * 255.0F));
    }

    public static int multAlpha(int i, float f) {
        return getColorRaw(red(i), green(i), blue(i), Math.round(alpha(i) * f));
    }

    public static int toGray(int i, float f) {
        int i2 = red(i);
        int green2 = green(i);
        int blue2 = blue(i);
        int alpha2 = alpha(i);
        int s = 128;
        i2 = Math.round(i2 + (s - i2) * f);
        green2 = Math.round(green2 + (s - green2) * f);
        blue2 = Math.round(blue2 + (s - blue2) * f);
        float f2 = f / 2.0F;
        i2 = Math.round(i2 * f2);
        green2 = Math.round(green2 * f2);
        blue2 = Math.round(blue2 * f2);
        return getColorRaw(i2, green2, blue2, alpha2);
    }

    public static int multDark(int i, float f) {
        return getColorRaw(Math.round(red(i) * f), Math.round(green(i) * f), Math.round(blue(i) * f), alpha(i));
    }

    public static int multBright(int i, float f) {
        return getColorRaw(
            Math.min(255, Math.round(red(i) / f)),
            Math.min(255, Math.round(green(i) / f)),
            Math.min(255, Math.round(blue(i) / f)),
            alpha(i)
        );
    }

    public static int overCol(int i, int i2, float value) {
        float f = MathHelper.clamp(value, 0.0F, 1.0F);
        return getColorRaw(
            InterpolationUtil.lerp(red(i), red(i2), f),
            InterpolationUtil.lerp(green(i), green(i2), f),
            InterpolationUtil.lerp(blue(i), blue(i2), f),
            InterpolationUtil.lerp(alpha(i), alpha(i2), f)
        );
    }

    public static int overCol(int i, int i2) {
        return overCol(i, i2, 0.5F);
    }

    public static int[] genGradientForText(int i, int i2, int i3) {
        int[] ints = new int[i3];

        for (int j = 0; j < i3; j++) {
            float f = (float)j / (i3 - 1);
            ints[j] = overCol(i, i2, f);
        }

        return ints;
    }

    public static int interpolate(int i, int i2, double value) {
        value = (float)MathHelper.clamp(value, 0.0, 1.0);
        return getColorRaw(
            InterpolationUtil.lerp(red(i), red(i2), value),
            InterpolationUtil.lerp(green(i), green(i2), value),
            InterpolationUtil.lerp(blue(i), blue(i2), value),
            InterpolationUtil.lerp(alpha(i), alpha(i2), value)
        );
    }

    public static int rainbow(int i, int i2, float f, float f2, float f3) {
        int i3 = (int)((System.currentTimeMillis() / i + i2) % 360L);
        float f4 = i3 / 360.0F;
        int i4 = Color.HSBtoRGB(f4, f, f2);
        return getColor(red(i4), green(i4), blue(i4), Math.round(f3 * 255.0F));
    }

    public static int fade(int i, int i2, int i3, int i4) {
        int i5 = (int)((System.currentTimeMillis() / i + i2) % 360L);
        i5 = i5 >= 180 ? 360 - i5 : i5;
        return overCol(i3, i4, i5 / 180.0F);
    }

    public static int fade(int i) {
        return fade(10, i, getClientColor1(i), multBright(getClientColor1(i), 0.75F));
    }

    public static int getGlobalRainbow(float f) {
        return getGlobalRainbow(f, 0L);
    }

    public static int getGlobalRainbow(float f, long l) {
        float f2 = (float)Math.floorMod(System.currentTimeMillis() + l, 20000L) / 20000.0F * 4.0F * f % 1.0F;
        return Color.HSBtoRGB(f2, 1.0F, 1.0F);
    }

    public static int getClientColor1(int i) {
        return ThemeProvider.getVisualColor();
    }

    public static int getRectColor(float f) {
        return replAlpha(ThemeProvider.getBackgroundColor(), f);
    }

    public static int getClientColor(int i) {
        return ThemeProvider.getHudColor();
    }

    public static int gradient(int i, int i2, int i3, int i4, int i5, int i6, int i7) {
        double d = (System.currentTimeMillis() + i6 * 50L) % i7;
        float f = (float)(d / i7);
        int i8;
        int i9;
        float f2;
        if (f < 0.2F) {
            i8 = i;
            i9 = i2;
            f2 = f / 0.2F;
        } else if (f < 0.4F) {
            i8 = i2;
            i9 = i3;
            f2 = (f - 0.2F) / 0.2F;
        } else if (f < 0.6F) {
            i8 = i3;
            i9 = i4;
            f2 = (f - 0.4F) / 0.2F;
        } else if (f < 0.8F) {
            i8 = i4;
            i9 = i5;
            f2 = (f - 0.6F) / 0.2F;
        } else {
            i8 = i5;
            i9 = i;
            f2 = (f - 0.8F) / 0.2F;
        }

        return interpolateHsb(i8, i9, f2);
    }

    private static int interpolateHsb(int i, int i2, float f) {
        float[] floats = Color.RGBtoHSB(i >> 16 & 0xFF, i >> 8 & 0xFF, i & 0xFF, null);
        float[] floats2 = Color.RGBtoHSB(i2 >> 16 & 0xFF, i2 >> 8 & 0xFF, i2 & 0xFF, null);
        float f2 = (float)(1.0 - Math.cos(f * Math.PI)) / 2.0F;
        float f3 = interpolateHue(floats[0], floats2[0], f2);
        float f4 = interpolateHue(floats[1], floats2[1], f2);
        float f5 = interpolateHue(floats[2], floats2[2], f2);
        return Color.HSBtoRGB(f3, f4, f5);
    }

    private static float interpolateHue(float f, float f2, float f3) {
        if (Math.abs(f2 - f) > 0.5) {
            if (f2 > f) {
                f++;
            } else {
                f2++;
            }
        }

        float f4 = f + (f2 - f) * f3;
        return f4 > 1.0F ? f4 - 1.0F : f4;
    }

    public static int getColorRectMain(float f) {
        return replAlpha(getClientColor(1), f);
    }

    public static int gradient(int i, int i2, int i3, int i4, int i5) {
        float f = ((float)System.currentTimeMillis() / i5 + i4) % 360.0F / 360.0F;
        int i6 = f < 0.5F ? interpolate(i, i2, f * 2.0F) : interpolate(i2, i3, (f - 0.5F) * 2.0F);

        float[] rgba2 = rgba(i6);
        float[] floats2 = Color.RGBtoHSB((int)(rgba2[0] * 255.0F), (int)(rgba2[1] * 255.0F), (int)(rgba2[2] * 255.0F), null);
        floats2[1] *= 1.5F;
        floats2[1] = Math.min(floats2[1], 1.0F);
        return Color.HSBtoRGB(floats2[0], floats2[1], floats2[2]);
    }

    public static int gradient(int i, int i2, int i3, int i4) {
        int i5 = (int)((System.currentTimeMillis() / i4 + i3) % 360L);
        i5 = (i5 > 180 ? 360 - i5 : i5) + 180;
        int i6 = interpolate(i, i2, MathHelper.clamp(i5 / 180.0F - 1.0F, 0.0F, 1.0F));
        float[] rgba2 = rgba(i6);
        float[] floats2 = Color.RGBtoHSB((int)(rgba2[0] * 255.0F), (int)(rgba2[1] * 255.0F), (int)(rgba2[2] * 255.0F), null);
        floats2[1] *= 1.5F;
        floats2[1] = Math.min(floats2[1], 1.0F);
        return Color.HSBtoRGB(floats2[0], floats2[1], floats2[2]);
    }

    public static int getColor(int red, int green, int blue, int alpha) {
        ColorKey key = new ColorKey(red, green, blue, alpha);
        CachedColor ifAbsent = COLOR_CACHE.computeIfAbsent(key, key2 -> {
            CachedColor helper = new CachedColor(key2, packArgb(red, green, blue, alpha), CACHE_LIFETIME_MILLIS);
            EXPIRY_QUEUE.offer(helper);
            return helper;
        });
        return ifAbsent.getColor();
    }

    public static int getColorRaw(int value, int value2, int value3, int value4) {
        return MathHelper.clamp(value4, 0, 255) << 24
            | MathHelper.clamp(value, 0, 255) << 16
            | MathHelper.clamp(value2, 0, 255) << 8
            | MathHelper.clamp(value3, 0, 255);
    }

    public static int getColorRaw(float f, float f2, float f3, float f4) {
        return MathHelper.clamp(Math.round(f4), 0, 255) << 24
            | MathHelper.clamp(Math.round(f), 0, 255) << 16
            | MathHelper.clamp(Math.round(f2), 0, 255) << 8
            | MathHelper.clamp(Math.round(f3), 0, 255);
    }

    public static int getColor(int i, int i2, int i3) {
        return getColor(i, i2, i3, 255);
    }

    private static int packArgb(int value, int value2, int value3, int value4) {
        return MathHelper.clamp(value4, 0, 255) << 24
            | MathHelper.clamp(value, 0, 255) << 16
            | MathHelper.clamp(value2, 0, 255) << 8
            | MathHelper.clamp(value3, 0, 255);
    }

    public static void shutdownCacheCleaner() {
        CACHE_CLEANER.shutdown();
    }

    @Environment(EnvType.CLIENT)
    @Getter
    private static class CachedColor implements Delayed {
        private final ColorKey key;
        private final int color;
        private final long expirationTime;

        CachedColor(ColorKey key2, int color, long l) {
            this.key = key2;
            this.color = color;
            this.expirationTime = System.currentTimeMillis() + l;
        }

        @Override
        public long getDelay(TimeUnit timeUnit) {
            long l = this.expirationTime - System.currentTimeMillis();
            return timeUnit.convert(l, TimeUnit.MILLISECONDS);
        }

        public int compareTo(Delayed delayed) {
            return delayed instanceof CachedColor ? Long.compare(this.expirationTime, ((CachedColor)delayed).expirationTime) : 0;
        }

        public boolean isExpired() {
            return System.currentTimeMillis() > this.expirationTime;
        }
    }

    @Environment(EnvType.CLIENT)
    @Getter
    @EqualsAndHashCode
    @RequiredArgsConstructor
    private static class ColorKey {
        final int red;
        final int green;
        final int blue;
        final int alpha;
    }
}
