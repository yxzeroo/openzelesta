package zelesta.topka.other.utils.colors;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.theme.ThemeProvider;

@Environment(EnvType.CLIENT)
public final class ColorChoice {
    public final ModeSetting mode;
    public final SliderSetting rainbowSpeed;
    public final ColorSetting custom;

    public ColorChoice(Module module, String text, String text2, int i, String... strings) {
        String[] strings2 = new String[strings.length + 3];
        System.arraycopy(strings, 0, strings2, 0, strings.length);
        strings2[strings.length] = "Theme";
        strings2[strings.length + 1] = "Rainbow";
        strings2[strings.length + 2] = "Custom";
        this.mode = new ModeSetting(module, text, strings2);
        this.rainbowSpeed = new SliderSetting(module, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F).setVisible(() -> this.mode.is("Rainbow"));
        this.custom = new ColorSetting(module, text2, i).setVisible(() -> this.mode.is("Custom"));
    }

    public ColorChoice defaultTo(String text) {
        this.mode.set(text);
        return this;
    }

    public int get() {
        return switch (this.mode.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Custom" -> this.custom.getValue();
            default -> ThemeProvider.getVisualColor();
        };
    }

    public int get(long l) {
        return switch (this.mode.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue(), l);
            case "Custom" -> this.custom.getValue();
            default -> ColorUtil.client(l);
        };
    }
}
