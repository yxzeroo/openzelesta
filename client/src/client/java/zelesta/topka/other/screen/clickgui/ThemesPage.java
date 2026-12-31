package zelesta.topka.other.screen.clickgui;

import java.awt.Color;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.animation.Spring;
import zelesta.topka.other.theme.CustomThemeManager;
import zelesta.topka.other.theme.ThemeShading;
import zelesta.topka.other.utils.dialog.PopupManager;
import zelesta.topka.other.utils.other.GuiSounds;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.IconGlyphs;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
final class ThemesPage extends FramePage {
    private static final int COLUMNS = 3;
    private static final float TILE_HEIGHT = 72.0F;
    private static final float TILE_GAP = 5.0F;
    private static final float TILE_PREVIEW_HEIGHT = 44.0F;
    private static final List<String> MODE_LABELS = List.of("Solid", "Gradient", "Rainbow");
    private static final List<String> FLOW_LABELS = List.of("Shifting", "Static");
    private final Field field = new Field(32);
    private final Field hexField = new Field(7);
    private final float[] pickerHsb = new float[3];
    private final Map<String, TileSprings> tileSprings = new HashMap<>();
    private final TileSprings adderSprings = new TileSprings(false);
    private final Spring[] stopSprings = new Spring[]{new Spring(1.0, 0.3, 0.62), new Spring(0.0, 0.3, 0.62)};
    private final Spring secondColorSpring = new Spring(1.0, 0.36, 0.72);
    private final Spring saturationKnob = new Spring(0.5, 0.2, 0.86);
    private final Spring brightnessKnob = new Spring(0.5, 0.2, 0.86);
    private final Spring hueKnob = new Spring(0.5, 0.2, 0.86);
    private final Spring previewToggle = new Spring(1.0, 0.32, 0.78);
    private final Spring flowFade = new Spring(1.0, 0.3, 0.8);
    private ThemeShading.Mode mode = ThemeShading.Mode.TWO_COLORS;
    private String activeName;
    private int editedStop;
    private int pickerColor;
    private int shownColor1;
    private int shownColor2;
    private boolean pickerLoaded;
    private boolean draggingPicker;
    private boolean knobsPlaced;

    @Override
    String title() {
        return "Themes";
    }

    @Override
    String icon() {
        return "#7";
    }

    @Override
    void opened() {
        super.opened();
        this.editedStop = 0;
        this.pickerLoaded = false;
        this.activeName = null;
        this.shownColor1 = ThemeShading.getColor1() | 0xFF000000;
        this.shownColor2 = ThemeShading.getColor2() | 0xFF000000;
        this.knobsPlaced = false;
    }

    @Override
    protected void draw() {
        CustomThemeManager.CustomTheme helper = activeTheme();
        String activeName = helper == null ? "" : helper.name;
        if (!activeName.equals(this.activeName)) {
            this.activeName = activeName;
            this.field.set(activeName);
        }

        int i = CustomThemeManager.getThemes().size();
        FramePalette.right(
            Fonts.sf_regular,
            i == 1 ? "1 saved theme" : i + " saved themes",
            this.head.right(),
            this.head.cy(),
            7.8F * this.scale,
            FramePalette.tint(-1962934273, this.alpha)
        );
        this.drawThemeGrid(helper);
        this.drawEditor(helper);
    }

    private void drawThemeGrid(CustomThemeManager.CustomTheme helper) {
        List<CustomThemeManager.CustomTheme> themes = CustomThemeManager.getThemes();
        float f = 5.0F * this.scale;
        float w = (this.main.w() - f * 2.0F) / 3.0F;
        float h = 72.0F * this.scale;
        int i = themes.size() + 1;
        int i2 = (i + 3 - 1) / 3;
        float offset = this.listOffset(this.main, i2 * h + (i2 - 1) * f);
        this.beginClip(
            new Box(
                this.main.x() - 2.0F * this.scale, this.main.y() - 2.0F * this.scale, this.main.w() + 4.0F * this.scale, this.main.h() + 4.0F * this.scale
            )
        );

        for (int j = 0; j < i; j++) {
            Box box = new Box(this.main.x() + j % 3 * (w + f), this.main.y() + j / 3 * (h + f) - offset, w, h);
            if (!(box.bottom() < this.main.y()) && !(box.y() > this.main.bottom())) {
                if (j == themes.size()) {
                    this.drawAdder(box, j);
                } else {
                    CustomThemeManager.CustomTheme helper5 = themes.get(j);
                    this.drawTile(box, helper5, helper5 == helper, j, themes.size());
                }
            }
        }

        this.endClip();
    }

    private Box tileBox(Box box, TileSprings helper, int i, boolean flag4) {
        float f = Math.clamp(helper.enter.setOwner(1.0).getFloat(), 0.0F, 1.2F);
        float f2 = Math.clamp(this.enter(i) * 1.4F, 0.0F, 1.0F);
        if (f2 < 1.0F) {
            helper.enter.snap(0.0);
        }

        float floatValue = helper.press.setOwner(0.0).getFloat();
        float f3 = (floatValue * 3.2F - (flag4 ? 0.6F : 0.0F)) * this.scale + (1.0F - f) * 6.0F * this.scale;
        return new Box(box.x() + f3, box.y() + f3 + (1.0F - f) * 10.0F * this.scale, box.w() - f3 * 2.0F, box.h() - f3 * 2.0F);
    }

    private void drawTile(Box box, CustomThemeManager.CustomTheme helper, boolean flag4, int i, int i2) {
        TileSprings ifAbsent = this.tileSprings.computeIfAbsent(helper.name, text2 -> new TileSprings(flag4));
        boolean hovered = this.hovered(box);
        Box box2 = this.tileBox(box, ifAbsent, i, hovered);
        float f = Math.clamp(ifAbsent.on.setOwner(flag4 ? 1.0 : 0.0).getFloat(), 0.0F, 1.15F);
        float f2 = this.hover("tile " + helper.name, box);
        int i3 = helper.color1 | 0xFF000000;
        int i4 = (helper.mode == ThemeShading.Mode.ONE_COLOR ? helper.color1 : helper.color2) | 0xFF000000;
        int i5 = FramePalette.mix(352321535, FramePalette.accent(), Math.min(f, 1.0F) * 0.9F);
        FramePalette.card(box2, FramePalette.mix(FramePalette.deep(), -1, 0.045F + 0.03F * f2), i5, this.scale, this.alpha);
        Box box3 = new Box(
            box2.x() + 4.0F * this.scale, box2.y() + 4.0F * this.scale, box2.w() - 8.0F * this.scale, TILE_PREVIEW_HEIGHT * this.scale * box2.h() / (72.0F * this.scale)
        );
        float floatValue = ifAbsent.fill.setOwner(hovered ? 0.86 : (flag4 ? 0.62 : 0.42)).getFloat();
        this.drawThemePreview(box3, helper.mode, i3, i4, floatValue, flag4);
        float f3 = (box3.bottom() + box2.bottom()) / 2.0F;
        float f4 = 9.0F * this.scale * Math.clamp(f, 0.0F, 1.15F);
        float f5 = box2.w() - 16.0F * this.scale - (f > 0.02F ? 12.0F * this.scale : 0.0F);
        FramePalette.label(
            Fonts.sf_bold,
            helper.name,
            box2.x() + 8.0F * this.scale,
            f3,
            8.6F * this.scale,
            f5,
            FramePalette.tint(FramePalette.mix(-1107296257, -1, Math.max(Math.min(f, 1.0F), f2)), this.alpha)
        );
        if (f > 0.02F) {
            float f6 = box2.right() - 8.0F * this.scale - 4.5F * this.scale;
            Draw2D.rect(
                f6 - f4 / 2.0F, f3 - f4 / 2.0F, f4, f4, FramePalette.tint(-1, this.alpha * Math.min(f, 1.0F)), f4 / 2.0F
            );
            IconGlyphs.checkmark(f6, f3, f4 * 0.7F, FramePalette.tint(-16381941, this.alpha * Math.min(f, 1.0F)));
        }

        this.action(box, () -> {
            ifAbsent.press.push(9.0);
            if (!flag4) {
                CustomThemeManager.apply(helper.name);
                this.pickerLoaded = false;
                GuiSounds.theme(i, i2);
            }
        });
    }

    private void drawThemePreview(Box box, ThemeShading.Mode mode, int i, int i2, float f, boolean flag4) {
        float f2 = 4.5F * this.scale;
        Draw2D.rect(box.x(), box.y(), box.w(), box.h(), FramePalette.tint(1543503872, this.alpha), f2);
        if (mode == ThemeShading.Mode.RAINBOW) {
            FramePalette.rainbow(box.x(), box.y(), box.w(), box.h(), f2, this.alpha * 0.16F);
        } else {
            Draw2D.gradientLR(
                box.x(), box.y(), box.w(), box.h(), FramePalette.tint(i, this.alpha * 0.16F), FramePalette.tint(i2, this.alpha * 0.16F), f2
            );
        }

        float f3 = box.x() + 6.0F * this.scale;
        float f4 = box.y() + 6.0F * this.scale;
        float f5 = 13.0F * this.scale;
        this.fillSwatch(f3, f4, f5, f5, f5 * 0.29F, mode, i, i2, 1.0F);
        IconGlyphs.draw("A", f3 + f5 / 2.0F, f4 + f5 / 2.0F, f5 * 0.66F, FramePalette.tint(-16381941, this.alpha));
        Draw2D.rect(
            f3 + f5 + 5.0F * this.scale,
            f4 + 2.6F * this.scale,
            box.w() * 0.32F,
            3.0F * this.scale,
            FramePalette.tint(-1929379841, this.alpha),
            1.5F * this.scale
        );
        Draw2D.rect(
            f3 + f5 + 5.0F * this.scale,
            f4 + 8.0F * this.scale,
            box.w() * 0.2F,
            2.4F * this.scale,
            FramePalette.tint(1090519039, this.alpha),
            1.2F * this.scale
        );
        float f6 = 16.0F * this.scale;
        float f7 = 9.0F * this.scale;
        float f8 = box.right() - 6.0F * this.scale - f6;
        float f9 = f4 + f5 / 2.0F - f7 / 2.0F;
        this.fillSwatch(f8, f9, f6, f7, f7 / 2.0F, mode, i, i2, 1.0F);
        float f10 = f7 - 3.0F * this.scale;
        Draw2D.rect(
            f8 + f6 - 1.5F * this.scale - f10, f9 + 1.5F * this.scale, f10, f10, FramePalette.tint(-1, this.alpha), f10 / 2.0F
        );
        float f11 = box.bottom() - 8.0F * this.scale;
        float f12 = box.x() + 8.0F * this.scale;
        float f13 = box.w() - 16.0F * this.scale;
        Draw2D.rect(f12, f11 - 1.6F * this.scale, f13, 3.2F * this.scale, FramePalette.tint(1711276032, this.alpha), 1.6F * this.scale);
        float f14 = Math.clamp(f, 0.0F, 1.0F);
        this.fillSwatch(
            f12, f11 - 1.6F * this.scale, Math.max(3.2F * this.scale, f13 * f14), 3.2F * this.scale, 1.6F * this.scale, mode, i, i2, 1.0F
        );
        float f15 = (flag4 ? 7.0F : 6.0F) * this.scale;
        Draw2D.rect(f12 + f13 * f14 - f15 / 2.0F, f11 - f15 / 2.0F, f15, f15, FramePalette.tint(-1, this.alpha), f15 / 2.0F);
    }

    private void fillSwatch(
        float f, float f2, float f3, float f4, float f5, ThemeShading.Mode mode, int i, int i2, float f6
    ) {
        if (mode == ThemeShading.Mode.RAINBOW) {
            FramePalette.rainbow(f, f2, f3, f4, f5, this.alpha * f6);
        } else {
            Draw2D.gradientLR(f, f2, f3, f4, FramePalette.tint(i, this.alpha * f6), FramePalette.tint(i2, this.alpha * f6), f5);
        }
    }

    private void drawAdder(Box box, int i) {
        boolean hovered = this.hovered(box);
        Box box2 = this.tileBox(box, this.adderSprings, i, hovered);
        float f = this.hover("adder", box);
        FramePalette.card(box2, FramePalette.mix(1241513984, 536870911, f), 352321535, this.scale, this.alpha);
        float f2 = (14.0F + 2.0F * f) * this.scale;
        float f3 = box2.cy() - 6.0F * this.scale;
        Draw2D.rect(
            box2.cx() - f2 / 2.0F,
            f3 - f2 / 2.0F,
            f2,
            f2,
            FramePalette.tint(FramePalette.mix(587202559, FramePalette.accent(), f * 0.9F), this.alpha),
            f2 / 2.0F
        );
        IconGlyphs.draw(
            "#31", box2.cx(), f3, f2 * (0.6F + f * 0.05F), FramePalette.tint(FramePalette.mix(-1107296257, -16381941, f), this.alpha)
        );
        FramePalette.center(
            Fonts.sf_medium,
            "Save current colors",
            box2.cx(),
            box2.cy() + 12.0F * this.scale,
            7.8F * this.scale,
            FramePalette.tint(FramePalette.mix(-1962934273, -1, f), this.alpha)
        );
        this.action(box, () -> {
            this.adderSprings.press.push(9.0);
            this.saveNewTheme();
        });
    }

    private void drawEditor(CustomThemeManager.CustomTheme helper) {
        ThemeShading.Mode mode = ThemeShading.getMode();
        boolean flag4 = mode == ThemeShading.Mode.TWO_COLORS;
        boolean flag5 = mode == ThemeShading.Mode.RAINBOW;
        if (!flag4) {
            this.editedStop = 0;
        }

        int i = this.editedStop == 0 ? ThemeShading.getColor1() : ThemeShading.getColor2();
        if (!this.pickerLoaded || this.pickerColor != i) {
            this.loadPickerColor(i);
        }

        float glide = FramePalette.glide(this.step);
        this.shownColor1 = FramePalette.mix(this.shownColor1, ThemeShading.getColor1() | 0xFF000000, glide);
        this.shownColor2 = FramePalette.mix(this.shownColor2, (flag4 ? ThemeShading.getColor2() : ThemeShading.getColor1()) | 0xFF000000, glide);
        float x = this.side.x() + 8.0F * this.scale;
        float w = this.side.w() - 16.0F * this.scale;
        float y = this.side.y() + 8.0F * this.scale;
        this.field(
            new Box(x, y, w - 42.0F * this.scale, 18.0F * this.scale),
            this.field,
            helper == null ? "Unsaved colors" : "Theme name",
            "#36",
            () -> this.saveThemeName(helper)
        );
        this.button(
            "duplicate",
            new Box(x + w - 39.0F * this.scale, y, 18.0F * this.scale, 18.0F * this.scale),
            "#1",
            "",
            Type.NORMAL,
            helper == null ? null : () -> this.duplicateTheme(helper)
        );
        this.button(
            "delete",
            new Box(x + w - 18.0F * this.scale, y, 18.0F * this.scale, 18.0F * this.scale),
            "#34",
            "",
            Type.DANGER,
            helper == null ? null : () -> this.remove(helper)
        );
        y += 26.0F * this.scale;
        this.drawStrip(x, y, w, 18.0F * this.scale, mode);
        y += 26.0F * this.scale;
        float f2 = Math.max(
            60.0F * this.scale, this.side.bottom() - 8.0F * this.scale - 25.0F * this.scale - 8.0F * this.scale - 75.0F * this.scale - 22.0F * this.scale - y
        );
        this.drawPicker(x, y, w, f2, i, flag5);
        y += f2 + 22.0F * this.scale;
        Draw2D.rect(
            x, y, 18.0F * this.scale, 18.0F * this.scale, FramePalette.tint(i | 0xFF000000, this.alpha * (flag5 ? 0.4F : 1.0F)), 4.5F * this.scale
        );
        FramePalette.rim(x, y, 18.0F * this.scale, 18.0F * this.scale, 4.5F * this.scale, 352321535, this.alpha);
        this.field(
            new Box(x + 22.0F * this.scale, y, w - 22.0F * this.scale, 18.0F * this.scale),
            this.hexField,
            "#RRGGBB",
            null,
            this::commitHexInput
        );
        y += 25.0F * this.scale;
        this.segmented(
            "mode",
            new Box(x, y, w, 17.0F * this.scale),
            MODE_LABELS,
            flag5 ? 2 : (flag4 ? 1 : 0),
            8.0F,
            i2 -> this.switchMode(
                i2 == 0 ? ThemeShading.Mode.ONE_COLOR : (i2 == 1 ? ThemeShading.Mode.TWO_COLORS : ThemeShading.Mode.RAINBOW)
            )
        );
        y += 25.0F * this.scale;
        float a = this.alpha;
        this.alpha = this.alpha * this.flowFade.setOwner(flag4 ? 1.0 : 0.35).getFloat();
        this.segmented(
            "flow",
            new Box(x, y, w, 17.0F * this.scale),
            FLOW_LABELS,
            ThemeShading.getFlow() == ThemeShading.Flow.STATIC ? 1 : 0,
            8.0F,
            i3 -> this.chooseFlow(i3 == 1 ? ThemeShading.Flow.STATIC : ThemeShading.Flow.SHIFTING)
        );
        this.alpha = a;
        y += 25.0F * this.scale;
        this.drawPreview(new Box(x, y, w, 25.0F * this.scale));
    }

    private void drawStrip(float f, float f2, float f3, float f4, ThemeShading.Mode mode) {
        float f5 = f4 / 2.0F;
        if (mode == ThemeShading.Mode.RAINBOW) {
            float f6 = (float)(System.nanoTime() % 4000000000L) / 4.0E9F;
            FramePalette.rainbow(f, f2, f3, f4, f5, this.alpha);
            Draw2D.rect(f + f6 * (f3 - f4), f2, f4, f4, FramePalette.tint(1442840575, this.alpha), f5);
            FramePalette.rim(f, f2, f3, f4, f5, 352321535, this.alpha);
        } else {
            Draw2D.gradientLR(f, f2, f3, f4, FramePalette.tint(this.shownColor1, this.alpha), FramePalette.tint(this.shownColor2, this.alpha), f5);
            FramePalette.rim(f, f2, f3, f4, f5, 352321535, this.alpha);
            boolean flag4 = mode == ThemeShading.Mode.TWO_COLORS;
            float f7 = Math.clamp(this.secondColorSpring.setOwner(flag4 ? 1.0 : 0.0).getFloat(), 0.0F, 1.1F);
            float f8 = f2 + f4 / 2.0F;
            int i = !flag4 && !(f7 > 0.02F) ? 1 : 2;

            for (int j = 0; j < i; j++) {
                float f9 = j == 0 ? f + f5 : f + f3 - f5;
                float f10 = f + f3 / 2.0F + (f9 - f - f3 / 2.0F) * f7;
                Box box = new Box(f10 - 11.0F * this.scale, f2 - 3.0F * this.scale, 22.0F * this.scale, f4 + 6.0F * this.scale);
                float floatValue = this.stopSprings[j].setOwner(j == this.editedStop ? 1.0 : 0.0).getFloat();
                float f11 = (5.5F + 1.8F * floatValue + 0.8F * this.hover("stop " + j, box)) * this.scale;
                float f12 = this.alpha * (j == 1 && !flag4 ? f7 : 1.0F);
                Draw2D.rect(
                    f10 - f11 - 1.6F * this.scale,
                    f8 - f11 - 1.6F * this.scale,
                    (f11 + 1.6F * this.scale) * 2.0F,
                    (f11 + 1.6F * this.scale) * 2.0F,
                    FramePalette.tint(-1, f12 * (0.6F + 0.4F * Math.clamp(floatValue, 0.0F, 1.0F))),
                    f11 + 1.6F * this.scale
                );
                Draw2D.rect(
                    f10 - f11,
                    f8 - f11,
                    f11 * 2.0F,
                    f11 * 2.0F,
                    FramePalette.tint(j == 0 ? this.shownColor1 : this.shownColor2, f12),
                    f11
                );
                int editedStop = j;
                if (flag4 && j != this.editedStop) {
                    this.action(box, () -> {
                        this.editedStop = editedStop;
                        this.pickerLoaded = false;
                        GuiSounds.chip(editedStop, 2);
                    });
                }
            }
        }
    }

    private void drawPicker(float x, float y, float w, float h, int i, boolean flag4) {
        float f = this.alpha * (flag4 ? 0.35F : 1.0F);
        int i2 = Color.HSBtoRGB(this.pickerHsb[0], 1.0F, 1.0F);
        float f2 = 4.5F * this.scale;
        Draw2D.gradientLR(x, y, w, h, FramePalette.tint(-1, f), FramePalette.tint(i2 | 0xFF000000, f), f2);
        Draw2D.gradientRect(
            x, y, w, h, new int[]{0, 0, FramePalette.tint(-16777216, f), FramePalette.tint(-16777216, f)}, f2
        );
        FramePalette.rim(x, y, w, h, f2, 352321535, f);
        if (!this.knobsPlaced) {
            this.saturationKnob.snap(Math.clamp(this.pickerHsb[1], 0.03F, 0.97F));
            this.brightnessKnob.snap(Math.clamp(1.0F - this.pickerHsb[2], 0.04F, 0.96F));
            this.hueKnob.snap(this.pickerHsb[0]);
            this.knobsPlaced = true;
        }

        float f3 = x + Math.clamp(this.saturationKnob.setOwner(Math.clamp(this.pickerHsb[1], 0.03F, 0.97F)).getFloat(), 0.0F, 1.0F) * w;
        float f4 = y
            + Math.clamp(this.brightnessKnob.setOwner(Math.clamp(1.0F - this.pickerHsb[2], 0.04F, 0.96F)).getFloat(), 0.0F, 1.0F) * h;
        float f5 = (this.draggingPicker ? 6.8F : 5.5F) * this.scale;
        Draw2D.rect(f3 - f5, f4 - f5, f5 * 2.0F, f5 * 2.0F, FramePalette.tint(-1, f), f5);
        Draw2D.rect(
            f3 - f5 + 1.7F * this.scale,
            f4 - f5 + 1.7F * this.scale,
            (f5 - 1.7F * this.scale) * 2.0F,
            (f5 - 1.7F * this.scale) * 2.0F,
            FramePalette.tint(i | 0xFF000000, f),
            f5 - 1.7F * this.scale
        );
        float f6 = y + h + 8.0F * this.scale;
        FramePalette.rainbow(x, f6, w, 6.0F * this.scale, 3.0F * this.scale, f);
        float f7 = x
            + 4.0F * this.scale
            + Math.clamp(this.hueKnob.setOwner(this.pickerHsb[0]).getFloat(), 0.0F, 1.0F) * (w - 8.0F * this.scale);
        Draw2D.rect(
            f7 - 5.0F * this.scale, f6 - 2.0F * this.scale, 10.0F * this.scale, 10.0F * this.scale, FramePalette.tint(-1, f), 5.0F * this.scale
        );
        Draw2D.rect(
            f7 - 3.2F * this.scale,
            f6 - 0.2F * this.scale,
            6.4F * this.scale,
            6.4F * this.scale,
            FramePalette.tint(i2 | 0xFF000000, f),
            3.2F * this.scale
        );
        if (!flag4) {
            this.draggable(new Box(x, y, w, h), (f8, f9) -> {
                this.draggingPicker = true;
                this.pickerHsb[1] = f8;
                this.pickerHsb[2] = 1.0F - f9;
                this.applyPickerColor();
            });
            this.draggable(new Box(x, f6 - 5.0F * this.scale, w, 16.0F * this.scale), (f10, f11) -> {
                this.draggingPicker = true;
                this.pickerHsb[0] = Math.clamp((f10 * w - 4.0F * this.scale) / (w - 8.0F * this.scale), 0.0F, 0.999F);
                this.applyPickerColor();
            });
        }
    }

    private void drawPreview(Box box) {
        boolean flag4 = this.previewToggle.owner() > 0.5;
        float floatValue = this.previewToggle.getFloat();
        FramePalette.panel(box, Math.clamp(floatValue, 0.0F, 1.0F), this.hover("preview", box), this.scale, this.alpha);
        FramePalette.tile("A", box.x() + 5.0F * this.scale, box.y() + 4.5F * this.scale, 16.0F * this.scale, floatValue, this.alpha);
        FramePalette.label(
            Fonts.sf_bold,
            "Attack Aura",
            box.x() + 26.0F * this.scale,
            box.cy(),
            8.6F * this.scale,
            box.w() - 54.0F * this.scale,
            FramePalette.tint(-1, this.alpha)
        );
        FramePalette.toggle(
            box.right() - 25.0F * this.scale, box.cy() - 5.5F * this.scale, 19.0F * this.scale, 11.0F * this.scale, floatValue, 0.0F, this.scale, this.alpha
        );
        this.action(box, () -> {
            this.previewToggle.setOwner(flag4 ? 0.0 : 1.0);
            GuiSounds.toggle(!flag4);
        });
    }

    @Override
    void mouseReleased(int i) {
        if (i == 0 && this.draggingPicker) {
            this.draggingPicker = false;
            GuiSounds.sliderRelease();
        }

        super.mouseReleased(i);
    }

    private static CustomThemeManager.CustomTheme activeTheme() {
        String activeThemeName = CustomThemeManager.getActiveThemeName();
        ThemeShading.Mode mode = ThemeShading.getMode();

        for (CustomThemeManager.CustomTheme theme : CustomThemeManager.getThemes()) {
            if (theme.name.equalsIgnoreCase(activeThemeName)
                && mode == theme.mode
                && (
                    mode == ThemeShading.Mode.RAINBOW
                        || theme.color1 == ThemeShading.getColor1()
                            && (mode == ThemeShading.Mode.ONE_COLOR || theme.color2 == ThemeShading.getColor2())
                )) {
                return theme;
            }
        }

        return null;
    }

    private void switchMode(ThemeShading.Mode mode) {
        ThemeShading.Mode mode3 = ThemeShading.getMode();
        if (mode3 != ThemeShading.Mode.RAINBOW) {
            this.mode = mode3;
        }

        if (mode3 != mode) {
            if (mode == ThemeShading.Mode.TWO_COLORS
                && mode3 == ThemeShading.Mode.ONE_COLOR
                && ThemeShading.getColor2() == ThemeShading.getColor1()) {
                float[] floats = Color.RGBtoHSB(
                    ThemeShading.getColor1() >> 16 & 0xFF, ThemeShading.getColor1() >> 8 & 0xFF, ThemeShading.getColor1() & 0xFF, null
                );
                ThemeShading.setColor2(0xFF000000 | Color.HSBtoRGB((floats[0] + 0.16F) % 1.0F, floats[1], floats[2]));
            }

            CustomThemeManager.clearActive();
            ThemeShading.setMode(mode);
            this.editedStop = 0;
            this.pickerLoaded = false;
        }
    }

    private void chooseFlow(ThemeShading.Flow flow) {
        ThemeShading.setFlow(flow);
        if (ThemeShading.getMode() != ThemeShading.Mode.TWO_COLORS) {
            this.switchMode(ThemeShading.Mode.TWO_COLORS);
        }
    }

    private void loadPickerColor(int internal) {
        this.pickerColor = internal;
        this.pickerLoaded = true;
        Color.RGBtoHSB(internal >> 16 & 0xFF, internal >> 8 & 0xFF, internal & 0xFF, this.pickerHsb);
        this.hexField.set(String.format(Locale.ROOT, "#%06X", internal & 16777215));
    }

    private void applyPickerColor() {
        int pickerColor = Color.HSBtoRGB(this.pickerHsb[0], this.pickerHsb[1], this.pickerHsb[2]);
        this.setStopColor(pickerColor);
        this.pickerColor = pickerColor;
        this.hexField.set(String.format(Locale.ROOT, "#%06X", pickerColor & 16777215));
    }

    private void commitHexInput() {
        String text2 = this.hexField.text.strip().replaceFirst("^#", "");
        if (!text2.matches("[0-9A-Fa-f]{6}")) {
            this.loadPickerColor(this.pickerColor);
            GuiSounds.editCancel();
        } else {
            int stopColor = 0xFF000000 | Integer.parseInt(text2, 16);
            this.setStopColor(stopColor);
            this.loadPickerColor(stopColor);
            GuiSounds.editCommit();
        }
    }

    private void setStopColor(int stopColor) {
        CustomThemeManager.clearActive();
        if (this.editedStop == 0) {
            ThemeShading.setColor1(stopColor);
        }

        if (this.editedStop == 1 || ThemeShading.getMode() == ThemeShading.Mode.ONE_COLOR) {
            ThemeShading.setColor2(stopColor);
        }
    }

    private void saveNewTheme() {
        String uniqueName2 = this.field.text.strip();
        if (uniqueName2.isEmpty() || CustomThemeManager.nameInUse(uniqueName2, null)) {
            uniqueName2 = uniqueName(uniqueName2.isEmpty() ? "Theme" : uniqueName2);
        }

        if (CustomThemeManager.saveCurrentAs(uniqueName2)) {
            CustomThemeManager.apply(uniqueName2);
            GuiSounds.editCommit();
        }
    }

    private void duplicateTheme(CustomThemeManager.CustomTheme helper) {
        String uniqueName2 = uniqueName(helper.name);
        if (CustomThemeManager.saveCurrentAs(uniqueName2)) {
            CustomThemeManager.apply(uniqueName2);
        }
    }

    private void saveThemeName(CustomThemeManager.CustomTheme helper) {
        if (helper == null) {
            this.saveNewTheme();
        } else {
            if (CustomThemeManager.update(helper, this.field.text, helper.mode, helper.color1, helper.color2)) {
                GuiSounds.editCommit();
            } else {
                this.field.set(helper.name);
                GuiSounds.editCancel();
            }
        }
    }

    private void remove(CustomThemeManager.CustomTheme helper) {
        PopupManager.show("Delete theme", "Delete " + helper.name + "?", () -> CustomThemeManager.delete(helper.name));
    }

    private static String uniqueName(String text2) {
        int i = 2;

        while (true) {
            String text3 = text2 + " " + i;
            if (!CustomThemeManager.nameInUse(text3, null)) {
                return text3;
            }

            i++;
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class TileSprings {
        final Spring on;
        final Spring press = new Spring(0.0, 0.22, 0.62);
        final Spring fill = new Spring(0.5, 0.34, 0.7);
        final Spring enter = new Spring(0.0, 0.42, 0.78);

        TileSprings(boolean flag4) {
            this.on = new Spring(flag4 ? 1.0 : 0.0, 0.3, 0.62);
        }
    }
}
