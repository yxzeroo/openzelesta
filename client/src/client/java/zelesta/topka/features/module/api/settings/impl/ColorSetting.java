package zelesta.topka.features.module.api.settings.impl;

import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.settings.Setting;
import zelesta.topka.other.utils.colors.ColorUtil;

@Environment(EnvType.CLIENT)
public class ColorSetting extends Setting<Integer> {
    private Integer integer;

    public ColorSetting(Module module, String name) {
        super(module, name, ColorUtil.RED);
        this.integer = ColorUtil.RED;
    }

    public ColorSetting(Module module, String name, Integer integer2) {
        super(module, name, integer2);
        this.integer = integer2;
    }

    public ColorSetting set(Integer i) {
        ColorSetting colorSetting = (ColorSetting)super.set(i);
        this.integer = super.getValue();
        return colorSetting;
    }

    public ColorSetting setVisible(Supplier<Boolean> visible) {
        return (ColorSetting)super.setVisible(visible);
    }

    public ColorSetting onAction(Runnable action) {
        return (ColorSetting)super.onAction(() -> {
            action.run();
            this.integer = super.getValue();
        });
    }

    public ColorSetting onSetVisible(Runnable onSetVisible) {
        return (ColorSetting)super.onSetVisible(onSetVisible);
    }

    public Integer getValue() {
        if (this.integer == null) {
            this.integer = super.getValue();
        }

        return this.integer;
    }
}
