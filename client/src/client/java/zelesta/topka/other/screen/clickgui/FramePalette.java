package zelesta.topka.other.screen.clickgui;

import java.awt.Color;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.animation.Spring;
import zelesta.topka.other.theme.ThemeShading;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.IconGlyphs;
import zelesta.topka.other.utils.render.TintGlassPipeline;
import zelesta.topka.other.utils.render.font.ClientFont;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public final class FramePalette {
    public static final float WIDTH = 560.0F;
    public static final float HEIGHT = 358.0F;
    public static final float TOP = 36.0F;
    public static final float BAR = 32.0F;
    public static final float PAD = 10.0F;
    public static final float GAP = 4.0F;
    public static final float ROW = 25.0F;
    public static final float R_WINDOW = 10.0F;
    public static final float R_PART = 4.5F;
    public static final float R_CARD = 6.0F;
    public static final float R_CONTROL = 4.5F;
    public static final float R_INNER = 3.5F;
    public static final float R_KEY = 2.5F;
    public static final float LINE = 0.55F;
    public static final float GLASS_ALPHA = 0.96F;
    public static final int DIVIDER = 234881023;
    public static final int OUTLINE = 352321535;
    public static final int CARD = 1241513984;
    public static final int WIDGET_LINE = 352321535;
    public static final int WELL = -1946157056;
    public static final int RAISED = 285212671;
    public static final int RAISED_HOVER = 536870911;
    public static final int HOVER = 184549375;
    public static final int SELECTED = 402653183;
    public static final int TEXT_COLOR = -1;
    public static final int SECOND = -1107296257;
    public static final int MUTED = -1962934273;
    public static final int FAINT = 1728053247;
    public static final int INK = -16381941;
    public static final int DIM = 1560281087;
    public static final int KNOB_ON = -1;
    public static final int CHECK = -1052686;
    public static final int CHECK_MARK = -15198180;
    public static final int TRACK = 385875967;
    public static final int GOOD = -10826874;
    public static final int GOOD_TILE = -15583194;
    public static final int DANGER = -38045;
    public static final float T_TITLE = 9.0F;
    public static final float T_ROW = 8.6F;
    public static final float T_LABEL = 8.6F;
    public static final float T_VALUE = 8.4F;
    public static final float T_CONTROL = 8.0F;
    public static final float T_SEGMENT = 6.8F;
    public static final float T_NOTE = 7.8F;
    public static final float T_SECTION = 6.4F;
    private static int surface = -15002353;
    private static int surfaceEnd = -15002353;
    private static float surfaceOpacity = 0.96F;
    private static int accent = -4806145;
    private static int accentEnd = -4806145;
    private static final Map<Object, KeycapState> KEYCAPS = new WeakHashMap<>();

    private FramePalette() {
    }

    public static void updateSurface() {
        if (ThemeShading.getMode() == ThemeShading.Mode.TWO_COLORS && !ThemeShading.staticGradient()) {
            accent = ThemeShading.currentAccent();
            accentEnd = accent;
        } else {
            accent = ThemeShading.primary();
            accentEnd = ThemeShading.secondary();
        }

        if (!GuiGlass.themed()) {
            surfaceEnd = -15132388;
            surface = -15132388;
            surfaceOpacity = 0.88F;
        } else {
            surfaceOpacity = 0.96F;
            surface = tintedSurface(accent);
            surfaceEnd = accentEnd == accent ? surface : tintedSurface(accentEnd);
        }
    }

    private static int tintedSurface(int i) {
        float[] floats = Color.RGBtoHSB(i >> 16 & 0xFF, i >> 8 & 0xFF, i & 0xFF, null);
        float f = Math.clamp(floats[1] / 0.2F, 0.0F, 1.0F);
        float f2 = f * f * (3.0F - 2.0F * f);
        float f3 = 0.03F + (Math.min(0.38F, 0.25F + floats[1] * 0.17F) - 0.03F) * f2;
        return 0xFF000000 | Color.HSBtoRGB(floats[0], f3, 0.175F) & 16777215;
    }

    public static float glide(float f) {
        return 1.0F - (float)Math.sqrt(1.0F - f);
    }

    public static int accent() {
        return accent;
    }

    public static int accentEnd() {
        return accentEnd;
    }

    public static int soft(int i) {
        return mix(i, surface, 0.36F);
    }

    public static int light(int i) {
        return mix(i, -1, 0.4F);
    }

    private static int withBrightness(int i, float f) {
        float[] floats = Color.RGBtoHSB(i >> 16 & 0xFF, i >> 8 & 0xFF, i & 0xFF, null);
        return 0xFF000000 | Color.HSBtoRGB(floats[0], floats[1] * 1.15F, f) & 16777215;
    }

    private static void drawShadedFill(Box box, float f, float f2, float f3, float f4) {
        float f5 = Math.min(6.0F * f3, box.h() * 0.29F);
        Draw2D.gradientRect(
            box.x(),
            box.y(),
            box.w(),
            box.h(),
            new int[]{
                tint(withBrightness(surface, f), f4),
                tint(withBrightness(surfaceEnd, f), f4),
                tint(withBrightness(surfaceEnd, f2), f4),
                tint(withBrightness(surface, f2), f4)
            },
            f5
        );
        rim(box.x(), box.y(), box.w(), box.h(), f5, 318767103, f4);
    }

    public static void accentCard(Box box, float f, float f2) {
        drawShadedFill(box, 0.26F, 0.25F, f, f2);
    }

    public static void track(Box box, float f, float f2) {
        Draw2D.rect(box.x(), box.y(), box.w(), box.h(), tint(WELL, f2), Math.min(6.0F * f, box.h() * 0.29F));
    }

    public static void thumb(Box box, float f, float f2) {
        drawShadedFill(box, 0.29F, 0.2F, f, f2);
    }

    public static void fadeOut(Box box, Box box2, float f) {
        int i = mix(surface, surfaceEnd, (box.x() - box2.x()) / box2.w());
        int i2 = mix(surface, surfaceEnd, (box.right() - box2.x()) / box2.w());
        Draw2D.gradientRect(
            box.x(), box.y(), box.w(), box.h(), new int[]{i & 16777215, i2 & 16777215, tint(i2, f), tint(i, f)}, 0.0F
        );
    }

    public static int onAccent() {
        int i = mix(accent, accentEnd, 0.5F);
        float f = ((i >> 16 & 0xFF) * 0.299F + (i >> 8 & 0xFF) * 0.587F + (i & 0xFF) * 0.114F) / 255.0F;
        return f > 0.55F ? INK : -1;
    }

    public static void accentIcon(String text, float f, float f2, float f3, int i, float f4, float f5) {
        IconGlyphs.drawGradient(text, f, f2, f3, tint(mix(i, accent, f4), f5), tint(mix(i, accentEnd, f4), f5));
    }

    public static void accentFill(float f, float f2, float f3, float f4, float f5, float f6, float f7) {
        Draw2D.gradientLR(f, f2, f3, f4, tint(accent, f7), tint(mix(accent, accentEnd, f5), f7), f6);
    }

    public static int surface() {
        return surface;
    }

    public static int deep() {
        return mix(surface, surfaceEnd, 0.5F);
    }

    public static void lift(float f, float f2, float f3, float f4, float f5, float f6, float f7) {
        if (f6 * f7 > 0.002F) {
            Draw2D.rect(f, f2, f3, f4, tint(-1, f6 * f7), f5);
        }
    }

    public static void well(float f, float f2, float f3, float f4, float f5, float f6) {
        Draw2D.rect(f, f2, f3, f4, tint(1795162112, f6), f5);
    }

    public static void lit(float f, float f2, float f3, float f4, float f5, float f6) {
        if (f6 > 0.004F) {
            Draw2D.gradientLR(f, f2, f3, f4, tint(accent, f6), tint(accentEnd, f6), f5);
        }
    }

    public static void rim(float f, float f2, float f3, float f4, float f5, int i, float f6) {
        Draw2D.roundedWidget(f, f2, f3, f4, f5, 0, tint(i, f6));
    }

    public static void panel(float f, float f2, float f3, float f4, float f5, float f6, float f7, float f8) {
        int i = mix(CARD, RAISED_HOVER, 0.6F * f5 + 0.35F * f6 * (1.0F - f5));
        card(f, f2, f3, f4, i, mix(16777215, 654311423, f5), f7, f8);
    }

    public static void panel(Box box, float f, float f2, float f3, float f4) {
        panel(box.x(), box.y(), box.w(), box.h(), f, f2, f3, f4);
    }

    public static void tile(String text, float f, float f2, float f3, float f4, float f5) {
        float f6 = Math.clamp(f4, 0.0F, 1.0F);
        lit(f, f2, f3, f3, f3 * 0.29F, f5 * f6);
        IconGlyphs.draw(
            text, f + f3 / 2.0F, f2 + f3 / 2.0F, f3 * (0.74F - 0.1F * f6), tint(mix(SECOND, INK, f6), f5)
        );
    }

    public static int menu() {
        return 0xFF000000 | mix(surface, -1, 0.04F) & 16777215;
    }

    public static int tint(int i, float f) {
        float f2 = Math.clamp(f, 0.0F, 1.0F) * ((i >>> 24) / 255.0F);
        return Math.round(f2 * 255.0F) << 24 | i & 16777215;
    }

    public static int mix(int i, int i2, float f) {
        float f2 = Math.clamp(f, 0.0F, 1.0F);
        int i3 = Math.round((i >>> 24 & 0xFF) + ((i2 >>> 24 & 0xFF) - (i >>> 24 & 0xFF)) * f2);
        int i4 = Math.round((i >> 16 & 0xFF) + ((i2 >> 16 & 0xFF) - (i >> 16 & 0xFF)) * f2);
        int i5 = Math.round((i >> 8 & 0xFF) + ((i2 >> 8 & 0xFF) - (i >> 8 & 0xFF)) * f2);
        int i6 = Math.round((i & 0xFF) + ((i2 & 0xFF) - (i & 0xFF)) * f2);
        return i3 << 24 | i4 << 16 | i5 << 8 | i6;
    }

    public static void glass(Box box, float f, float alpha) {
        float f3 = box.x();
        float f4 = box.y();
        float width = box.w();
        float height = box.h();
        float f7 = 10.0F * f;
        if (GuiGlass.onPanel()) {
            Draw2D.gradientLR(f3, f4, width, height, tint(surface, alpha), tint(surfaceEnd, alpha), f7);
            Draw2D.outline(f3, f4, width, height, 0.55F * f, tint(352321535, alpha), f7);
        } else {
            TintGlassPipeline.drawWindow(f3, f4, width, height, f7, 40.0F, alpha, surface, surfaceEnd, surfaceOpacity, 0.55F * f);
        }

        int i = tint(218103807, alpha);
        Draw2D.gradientRect(f3, f4, width, height, new int[]{i, i, 16777215, 16777215}, f7);
    }

    public static void card(float f, float f2, float f3, float f4, int i, int i2, float f5, float f6) {
        Draw2D.roundedWidget(f, f2, f3, f4, Math.min(6.0F * f5, f4 * 0.29F), tint(i, f6), tint(i2, f6));
    }

    public static void card(Box box, int i, int i2, float f, float f2) {
        card(box.x(), box.y(), box.w(), box.h(), i, i2, f, f2);
    }

    public static float capY(ClientFont clientFont, float f, float f2) {
        return f - clientFont.getInkCenterY("H", f2);
    }

    public static void label(ClientFont clientFont, String text, float f, float f2, float f3, float f4, int i) {
        if (text != null && !(f4 <= 0.0F)) {
            clientFont.draw(clientFont.fit(text, f3, f4), f, capY(clientFont, f2, f3), f3, i);
        }
    }

    public static void right(ClientFont clientFont, String text, float f, float f2, float f3, int i) {
        clientFont.draw(text, f - clientFont.getWidth(text, f3), capY(clientFont, f2, f3), f3, i);
    }

    public static void center(ClientFont clientFont, String text, float f, float f2, float f3, int i) {
        clientFont.drawCentered(text, f, capY(clientFont, f2, f3), f3, i);
    }

    public static void toggle(float f, float f2, float f3, float f4, float f5, float f6, float f7, float f8) {
        toggle(f, f2, f3, f4, f5, f6, 0.0F, f7, f8);
    }

    public static Spring switchSpring(boolean flag) {
        return new Spring(flag ? 1.0 : 0.0, 0.3, 0.7);
    }

    public static void toggle(float f, float f2, float f3, float f4, float f5, float f6, float f7, float f8, float f9) {
        float f10 = Math.clamp(f5, 0.0F, 1.0F);
        float f11 = Math.clamp(f5 - f10, -0.3F, 0.3F);
        float f12 = f10 * f10 * (3.0F - 2.0F * f10);
        float f13 = f4 / 2.0F;
        lift(f, f2, f3, f4, f13, 0.09F + 0.05F * f6, f9);
        if (f12 > 0.004F) {
            Draw2D.gradientLR(f, f2, f3, f4, tint(soft(accent), f9 * f12), tint(soft(accentEnd), f9 * f12), f13);
        }

        rim(f, f2, f3, f4, f13, 352321535, f9);
        float f14 = 1.2F * f8;
        float f15 = f4 - 2.0F * f14;
        float f16 = f3 - 2.0F * f14 - f15;
        float f17 = f7 * 2.6F * f8 + f10 * (1.0F - f10) * 7.0F * f8;
        float f18 = Math.abs(f11) * f15 * 0.8F;
        float f19 = f + f14 + f16 * f10 - f17 * f10;
        float f20 = f15 + f17 - f18;
        if (f11 > 0.0F) {
            f19 += f18;
        }

        float f21 = f18 * 0.35F;
        Draw2D.rect(
            f19, f2 + f14 - f21 / 2.0F, f20, f15 + f21, tint(mix(-771751937, -1, f12), f9), (f15 + f21) / 2.0F
        );
    }

    public static void checkbox(float f, float f2, float f3, float f4, float f5, float f6, float f7) {
        float f8 = Math.clamp(f4, 0.0F, 1.0F);
        Draw2D.rect(f, f2, f3, f3, tint(mix(939524096, RAISED_HOVER, f5 * 0.4F), f7 * (1.0F - f8)), 2.5F * f6);
        if (f8 > 0.02F) {
            Draw2D.gradientLR(
                f, f2, f3, f3, tint(light(accent), f7 * f8), tint(light(accentEnd), f7 * f8), 2.5F * f6
            );
        }

        rim(f, f2, f3, f3, 2.5F * f6, 738197503, f7 * (1.0F - f8));
        if (f8 > 0.02F) {
            IconGlyphs.checkmark(f + f3 / 2.0F, f2 + f3 / 2.0F, f3 * 0.72F * (0.7F + 0.3F * f8), tint(INK, f7 * f8));
        }
    }

    public static float keycapWidth(String text, float f) {
        return Math.max(13.0F * f, Fonts.sf_bold.getWidth(text, 7.4F * f) + 7.0F * f);
    }

    public static void keycap(float f, float f2, float f3, float f4, String text, float f5, boolean listening, float f6, float f7) {
        keycap(null, f, f2, f3, f4, text, f5, listening, f6, f7);
    }

    public static void keycap(
        Object object, float f, float f2, float f3, float f4, String text, float f5, boolean listening, float f6, float f7
    ) {
        float owner = listening ? 1.0F : 0.0F;
        float f9 = 0.0F;
        float f10 = f3;
        if (object != null) {
            KeycapState ifAbsent = KEYCAPS.computeIfAbsent(object, object2 -> new KeycapState(listening, f3 / f6));
            if (ifAbsent.listening != listening) {
                ifAbsent.listening = listening;
                ifAbsent.pop.push(listening ? 7.0 : 9.0);
            }

            owner = Math.clamp(ifAbsent.lit.setOwner(owner).getFloat(), 0.0F, 1.0F);
            f9 = ifAbsent.pop.setOwner(0.0).getFloat();
            f10 = Math.max(f4, ifAbsent.width.setOwner(f3 / f6).getFloat() * f6);
        }

        float f11 = 1.0F + 0.12F * f9;
        float f12 = f10 * f11;
        float f13 = f4 * f11;
        float f14 = f + f3 - f10 / 2.0F;
        float f15 = f2 + f4 / 2.0F;
        float f16 = f14 - f12 / 2.0F;
        float f17 = f15 - f13 / 2.0F;
        float f18 = 3.0F * f6 * f11;
        if (owner < 0.995F) {
            lift(f16, f17, f12, f13, f18, (0.07F + 0.06F * f5) * (1.0F - owner), f7);
        }

        if (owner > 0.005F) {
            float f19 = listening ? (float)(Math.sin(System.nanoTime() / 1.0E9 * 4.0) * 0.5 + 0.5) : 1.0F;
            lit(f16, f17, f12, f13, f18, f7 * owner * (0.42F + 0.28F * f19));
        }

        rim(f16, f17, f12, f13, f18, 352321535, f7);
        if (!listening) {
            int i = mix(SECOND, -1, owner);
            if (text.isEmpty()) {
                Draw2D.rect(
                    f14 - 2.0F * f6, f15 - 0.35F * f6, GAP * f6, 0.7F * f6, tint(MUTED, f7 * 0.8F), 0.35F * f6
                );
            } else {
                center(Fonts.sf_bold, text, f14, f15, 7.4F * f6 * f11, tint(i, f7));
            }
        } else {
            float f20 = (float)System.nanoTime() / 1.0E9F * 7.5F;
            float f21 = 1.6F * f6;

            for (int j = 0; j < 3; j++) {
                float f22 = Math.max(0.0F, (float)Math.sin(f20 - j * 0.85F));
                float f23 = f14 + (j - 1) * 3.2F * f6 - f21 / 2.0F;
                Draw2D.rect(f23, f15 - f21 / 2.0F - f22 * 1.7F * f6, f21, f21, tint(-1, f7 * owner), f21 / 2.0F);
            }
        }
    }

    public static Spring grabSpring() {
        return new Spring(0.0, 0.26, 0.5);
    }

    public static void sliderTrack(float f, float f2, float f3, float f4, float f5, float f6, float f7, float f8) {
        float f9 = (2.4F + 1.2F * Math.clamp(f6, 0.0F, 1.0F)) * f7;
        float f10 = R_INNER * f7;
        Draw2D.rect(f - f10, f2 - f9 / 2.0F, f3 + f10 * 2.0F, f9, tint(TRACK, f8), f9 / 2.0F);
        float f11 = f3 * Math.clamp(f4, 0.0F, 1.0F);
        Draw2D.gradientLR(
            f - f10,
            f2 - f9 / 2.0F,
            f11 + f10,
            f9,
            tint(light(accent), f8 * 0.12F),
            tint(light(mix(accent, accentEnd, f4)), f8 * 0.95F),
            f9 / 2.0F
        );
        sliderKnob(f + f11, f2, f5, f6, f7, f8);
    }

    public static void sliderKnob(float f, float f2, float f3, float f4, float f5, float f6) {
        float f7 = T_CONTROL * f5 * (1.0F + 0.16F * f3 + 0.34F * f4);
        float f8 = Math.clamp(f4, 0.0F, 1.0F);
        if (f8 > 0.01F) {
            float f9 = f7 + 7.0F * f5 * f8;
            Draw2D.rect(
                f - f9 / 2.0F, f2 - f9 / 2.0F, f9, f9, tint(mix(accent, accentEnd, 0.5F), f6 * 0.24F * f8), f9 / 2.0F
            );
        }

        Draw2D.rect(f - f7 / 2.0F, f2 - f7 / 2.0F, f7, f7, tint(-1, f6), f7 / 2.0F);
    }

    public static void scrollbar(Box box, float f, float f2, float f3, float f4, float f5) {
        if (!(f3 <= 0.0F)) {
            float f6 = Math.max(14.0F * f4, box.h() * box.h() / f);
            float f7 = box.y() + (box.h() - f6) * f2 / f3;
            Draw2D.rect(box.right() + 2.2F * f4, f7, 1.4F * f4, f6, tint(788529151, f5), 0.7F * f4);
        }
    }

    public static void rainbow(float f, float f2, float f3, float f4, float f5, float f6) {
        int[] ints = new int[]{-65536, -256, -16711936, -16711681, -16776961, -65281, -65536};
        float f7 = f3 / 6.0F;

        for (int i = 0; i < 6; i++) {
            float f8 = i == 0 ? f5 : 0.0F;
            float f9 = i == 5 ? f5 : 0.0F;
            int i2 = tint(ints[i], f6);
            int i3 = tint(ints[i + 1], f6);
            Draw2D.gradientRect(
                f + i * f7,
                f2,
                f7 + (i < 5 ? 0.5F : 0.0F),
                f4,
                new int[]{i2, i3, i3, i2},
                f8,
                f9,
                f9,
                f8
            );
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class KeycapState {
        final Spring lit;
        final Spring pop = new Spring(0.0, 0.3, 0.42);
        final Spring width;
        boolean listening;

        KeycapState(boolean listening, float previousPosition) {
            this.listening = listening;
            this.lit = new Spring(listening ? 1.0 : 0.0, 0.26, 1.0);
            this.width = new Spring(previousPosition, 0.3, 0.8);
        }
    }
}
