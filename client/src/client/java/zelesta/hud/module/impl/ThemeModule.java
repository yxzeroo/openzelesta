package zelesta.hud.module.impl;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Util;
import zelesta.hud.module.HudCategory;
import zelesta.hud.module.HudModule;
import zelesta.hud.render.Theme;
import zelesta.hud.render.font.Fonts;
import zelesta.hud.render.style.GlassStyle;
import zelesta.hud.render.style.Paint;
import zelesta.hud.setting.ActionSetting;
import zelesta.hud.setting.BooleanSetting;
import zelesta.hud.setting.ChoiceSetting;
import zelesta.hud.setting.ColorSetting;
import zelesta.hud.setting.FileChoiceSetting;
import zelesta.hud.setting.NumberSetting;
import zelesta.hud.util.ArgbUtil;
import zelesta.topka.other.config.ZelestaPaths;

@Environment(EnvType.CLIENT)
public final class ThemeModule extends HudModule {
    private boolean applyingPreset;
    private final ChoiceSetting<Level> preset;
    private final NumberSetting blur;
    private final NumberSetting blurSpread;
    private final ColorSetting tint;
    private final ChoiceSetting<LabelColor> label;
    private final NumberSetting refraction;
    private final NumberSetting bevel;
    private final NumberSetting curve;
    private final NumberSetting magnify;
    private final NumberSetting dispersion;
    private final NumberSetting depth;
    private final NumberSetting wobble;
    private final NumberSetting wobbleScale;
    private final NumberSetting wobbleSpeed;
    private final NumberSetting light;
    private final NumberSetting sharpness;
    private final ColorSetting specularColor;
    private final NumberSetting rim;
    private final NumberSetting rimWidth;
    private final NumberSetting fresnel;
    private final NumberSetting lightAngle;
    private final BooleanSetting lightMouse;
    private final NumberSetting correction;
    private final NumberSetting brightness;
    private final NumberSetting contrast;
    private final NumberSetting grain;
    private final ChoiceSetting<Type> cornerStyle;
    private final NumberSetting cornerSmoothness;
    private final NumberSetting cornerScale;
    public static final Path FONTS_DIR = ZelestaPaths.HUD.resolve("fonts");
    private static List<Path> cachedFontFiles = List.of();
    private static long fontsScannedMillis;
    private final ChoiceSetting<Fonts.Type> textFont;
    private final ChoiceSetting<Fonts.Type> titleFont;
    private final FileChoiceSetting fontFile;
    private final ActionSetting openFonts;

    public ThemeModule() {
        super("theme", HudCategory.INTERFACE, true);
        this.section("glass", 57524);
        this.preset = this.add(new ChoiceSetting<>("preset", Level.DARK)).onChange(this::applyPreset);
        this.blur = this.addGlassSlider("blur", 80.0, 0.0, 100.0, 1.0, "zelesta.unit.percent");
        this.blurSpread = this.addGlassSlider("blur_spread", 1.6, 0.5, 4.0, 0.1, "");
        this.tint = this.add(new ColorSetting("tint", -2146562542, true)).onChange(this::onGlassSettingChanged);
        this.label = this.add(new ChoiceSetting<>("label", LabelColor.AUTO)).onChange(this::onGlassSettingChanged);
        this.refraction = this.addGlassSlider("refraction", 6.0, -30.0, 30.0, 0.5, "zelesta.unit.pixels");
        this.bevel = this.addGlassSlider("bevel", 10.0, 1.0, 40.0, 0.5, "zelesta.unit.pixels");
        this.curve = this.addGlassSlider("curve", 2.0, 0.5, 6.0, 0.1, "");
        this.magnify = this.addGlassSlider("magnify", 100.0, 50.0, 200.0, 1.0, "zelesta.unit.percent");
        this.dispersion = this.addGlassSlider("dispersion", 20.0, 0.0, 100.0, 1.0, "zelesta.unit.percent");
        this.depth = this.addGlassSlider("depth", 8.0, 0.0, 40.0, 1.0, "zelesta.unit.percent");
        this.wobble = this.addGlassSlider("wobble", 0.0, 0.0, 12.0, 0.1, "zelesta.unit.pixels");
        this.wobbleScale = this.addGlassSlider("wobble_scale", 1.0, 0.2, 5.0, 0.1, "");
        this.wobbleSpeed = this.addGlassSlider("wobble_speed", 1.0, 0.0, 5.0, 0.1, "");
        this.section("light", 57720);
        this.light = this.addGlassSlider("specular", 35.0, 0.0, 200.0, 1.0, "zelesta.unit.percent");
        this.sharpness = this.addGlassSlider("sharpness", 5.0, 1.0, 20.0, 0.5, "");
        this.specularColor = this.add(new ColorSetting("specular_color", -1, false)).onChange(this::onGlassSettingChanged);
        this.rim = this.addGlassSlider("rim", 22.0, 0.0, 100.0, 1.0, "zelesta.unit.percent");
        this.rimWidth = this.addGlassSlider("rim_width", 1.5, 0.0, 6.0, 0.1, "zelesta.unit.pixels");
        this.fresnel = this.addGlassSlider("fresnel", 0.0, 0.0, 100.0, 1.0, "zelesta.unit.percent");
        this.lightAngle = this.addGlassSlider("light_angle", 238.0, 0.0, 360.0, 1.0, "zelesta.unit.degrees");
        this.lightMouse = this.add(new BooleanSetting("light_mouse", false)).onChange(this::onGlassSettingChanged);
        this.section("correction", 58780);
        this.correction = this.addGlassSlider("saturation", 125.0, 0.0, 250.0, 1.0, "zelesta.unit.percent");
        this.brightness = this.addGlassSlider("brightness", 0.0, -50.0, 50.0, 1.0, "zelesta.unit.percent");
        this.contrast = this.addGlassSlider("contrast", 100.0, 50.0, 200.0, 1.0, "zelesta.unit.percent");
        this.grain = this.addGlassSlider("grain", 0.0, 0.0, 20.0, 0.5, "zelesta.unit.percent");
        this.section("shape", 58633);
        this.cornerStyle = this.add(new ChoiceSetting<>("corner_style", Type.SQUIRCLE)).onChange(this::onGlassSettingChanged);
        this.cornerSmoothness = this.add(new NumberSetting("corner_smoothness", 2.6, 2.0, 10.0, 0.1, ""))
            .visibleWhen(() -> this.cornerStyle.get() == Type.SQUIRCLE)
            .onChange(this::onGlassSettingChanged);
        this.cornerScale = this.addGlassSlider("corner_scale", 100.0, 0.0, 250.0, 1.0, "zelesta.unit.percent");
        this.section("font", 57752);
        this.textFont = this.add(new ChoiceSetting<>("text_font", Fonts.Type.INTER)).onChange(this::onGlassSettingChanged);
        this.titleFont = this.add(new ChoiceSetting<>("title_font", Fonts.Type.INTER)).onChange(this::onGlassSettingChanged);
        this.fontFile = this.add(new FileChoiceSetting("font_file", ThemeModule::fontFiles)).visibleWhen(this::usesCustomFont).onChange(this::onGlassSettingChanged);
        this.openFonts = this.add(new ActionSetting("open_fonts", 57927, ThemeModule::openFontsFolder)).visibleWhen(this::usesCustomFont);
    }

    @Override
    public boolean isAlwaysOn() {
        return true;
    }

    @Override
    public int icon() {
        return 57821;
    }

    @Override
    public void onConfigLoaded() {
        this.applyGlass(false);
    }

    private NumberSetting addGlassSlider(String text, double d, double min, double max, double unitVector, String suffixKey) {
        return this.add(new NumberSetting(text, d, min, max, unitVector, suffixKey)).onChange(this::onGlassSettingChanged);
    }

    private void onGlassSettingChanged() {
        if (!this.applyingPreset) {
            this.applyGlass(false);
        }
    }

    public void applyAnimated() {
        this.applyGlass(true);
    }

    private boolean usesCustomFont() {
        return this.textFont.get() == Fonts.Type.CUSTOM || this.titleFont.get() == Fonts.Type.CUSTOM;
    }

    private static List<Path> fontFiles() {
        long currentTimeMillis = System.currentTimeMillis();
        if (currentTimeMillis - fontsScannedMillis < 2000L) {
            return cachedFontFiles;
        } else {
            fontsScannedMillis = currentTimeMillis;

            try {
                Files.createDirectories(FONTS_DIR);

                try (Stream<Path> stream = Files.list(FONTS_DIR)) {
                    cachedFontFiles = stream.filter(path -> {
                        String text = path.getFileName().toString().toLowerCase(Locale.ROOT);
                        return text.endsWith(".ttf") || text.endsWith(".otf");
                    }).sorted(Comparator.reverseOrder()).toList();
                }
            } catch (IOException exception) {
                cachedFontFiles = List.of();
            }

            return cachedFontFiles;
        }
    }

    private static void openFontsFolder() {
        try {
            Files.createDirectories(FONTS_DIR);
        } catch (IOException ignored) {
        }

        Util.getOperatingSystem().open(FONTS_DIR);
    }

    private void applyPreset() {
        if (!this.applyingPreset) {
            GlassStyle glassStyle = switch (this.preset.get()) {
                case UNSET -> GlassStyle.clear();
                case LIGHT -> GlassStyle.light();
                case DARK -> GlassStyle.dark();
            };
            this.applyingPreset = true;

            try {
                this.blur.setter(glassStyle.blur * 100.0);
                this.refraction.setter((double)glassStyle.refraction);
                this.bevel.setter((double)glassStyle.bevel);
                this.curve.setter((double)glassStyle.curve);
                this.magnify.setter(glassStyle.magnify * 100.0);
                this.dispersion.setter(glassStyle.dispersion * 100.0);
                this.light.setter(glassStyle.specular * 100.0);
                this.sharpness.setter((double)glassStyle.sharpness);
                this.specularColor.setter(glassStyle.specularColor);
                this.rim.setter(glassStyle.rim * 100.0);
                this.rimWidth.setter((double)glassStyle.rimWidth);
                this.fresnel.setter(glassStyle.fresnel * 100.0);
                this.correction.setter(glassStyle.saturation * 100.0);
                this.brightness.setter(glassStyle.brightness * 100.0);
                this.contrast.setter(glassStyle.contrast * 100.0);
                this.grain.setter(glassStyle.grain * 100.0);
                this.wobble.setter((double)glassStyle.wobble);
                this.depth.setter(glassStyle.depth * 100.0);
                this.tint.setter(glassStyle.tint.getColor(0));
                this.label.setter(LabelColor.AUTO);
            } finally {
                this.applyingPreset = false;
            }

            this.applyGlass(true);
        }
    }

    private void applyGlass(boolean flag2) {
        GlassStyle glassStyle = new GlassStyle();
        glassStyle.blur = this.blur.floatValue() / 100.0F;
        glassStyle.refraction = this.refraction.floatValue();
        glassStyle.bevel = this.bevel.floatValue();
        glassStyle.curve = this.curve.floatValue();
        glassStyle.magnify = this.magnify.floatValue() / 100.0F;
        glassStyle.dispersion = this.dispersion.floatValue() / 100.0F;
        glassStyle.specular = this.light.floatValue() / 100.0F;
        glassStyle.sharpness = this.sharpness.floatValue();
        glassStyle.specularColor = this.specularColor.get();
        glassStyle.rim = this.rim.floatValue() / 100.0F;
        glassStyle.rimWidth = this.rimWidth.floatValue();
        glassStyle.fresnel = this.fresnel.floatValue() / 100.0F;
        glassStyle.saturation = this.correction.floatValue() / 100.0F;
        glassStyle.brightness = this.brightness.floatValue() / 100.0F;
        glassStyle.contrast = this.contrast.floatValue() / 100.0F;
        glassStyle.grain = this.grain.floatValue() / 100.0F;
        glassStyle.wobble = this.wobble.floatValue();
        glassStyle.wobbleScale = this.wobbleScale.floatValue();
        glassStyle.wobbleSpeed = this.wobbleSpeed.floatValue();
        glassStyle.depth = this.depth.floatValue() / 100.0F;
        glassStyle.tint = Paint.solid(this.tint.get());
        glassStyle.getName = this.resolveLabelColor();
        glassStyle.lightFollowsMouse = this.lightMouse.isOn();
        Theme.setGlass(glassStyle, flag2);
        Theme.lightAngle = this.lightAngle.floatValue();
        Theme.blurSpread = this.blurSpread.floatValue();

        Theme.cornerShape = switch (this.cornerStyle.get()) {
            case ROUND, SHARP -> 2.0F;
            case SQUIRCLE -> this.cornerSmoothness.floatValue();
            case BEVEL -> 1.0F;
            case SCOOP -> -1.0F;
        };
        Theme.cornerScale = this.cornerStyle.get() == Type.SHARP ? 0.0F : this.cornerScale.floatValue() / 100.0F;
        Fonts.configure(this.textFont.get(), this.titleFont.get(), this.usesCustomFont() ? this.fontFile.isChecked() : null);
    }

    private int resolveLabelColor() {
        return switch (this.label.get()) {
            case AUTO -> {
                int tint = this.tint.get();
                float f = ArgbUtil.getAlpha(tint) / 255.0F;
                float f2 = (ArgbUtil.getRed(tint) * 0.2126F + ArgbUtil.getGreen(tint) * 0.7152F + ArgbUtil.getBlue(tint) * 0.0722F)
                    / 255.0F;
                yield f2 * f + 0.22F * (1.0F - f) > 0.5F ? -14935010 : -1;
            }
            case LIGHT -> -1;
            case DARK -> -14935010;
        };
    }

    @Environment(EnvType.CLIENT)
    public static enum Level {
        UNSET,
        LIGHT,
        DARK;
    }

    @Environment(EnvType.CLIENT)
    public static enum LabelColor {
        AUTO,
        LIGHT,
        DARK;
    }

    @Environment(EnvType.CLIENT)
    public static enum Type {
        ROUND,
        SQUIRCLE,
        BEVEL,
        SCOOP,
        SHARP;
    }
}
