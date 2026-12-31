package zelesta.topka.features.module.api.settings.impl;

import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.settings.Setting;

@Environment(EnvType.CLIENT)
public class BooleanValueSetting extends Setting<Boolean> {
    private Boolean booleanValue;

    public BooleanValueSetting(String name, Boolean booleanValue) {
        super(name, booleanValue);
        this.booleanValue = booleanValue;
    }

    public BooleanValueSetting(Module module, String name, Boolean booleanValue) {
        super(module, name, booleanValue);
        this.booleanValue = booleanValue;
    }

    public static BooleanValueSetting of(String text, Boolean booleanValue) {
        return new BooleanValueSetting(text, booleanValue);
    }

    public BooleanValueSetting setVisible(Supplier<Boolean> visible) {
        return (BooleanValueSetting)super.setVisible(visible);
    }

    public BooleanValueSetting set(Boolean flag) {
        BooleanValueSetting booleanValueSetting = (BooleanValueSetting)super.set(flag);
        this.booleanValue = super.getValue() && this.getVisible().get();
        return booleanValueSetting;
    }

    public BooleanValueSetting onAction(Runnable action) {
        return (BooleanValueSetting)super.onAction(() -> {
            action.run();
            this.booleanValue = super.getValue() && this.getVisible().get();
        });
    }

    public BooleanSetting onSetVisible(Runnable onSetVisible) {
        return (BooleanSetting)super.onSetVisible(onSetVisible);
    }

    public Boolean getValue() {
        if (this.booleanValue == null) {
            this.booleanValue = super.getValue();
        }

        return this.booleanValue && this.getVisible().get();
    }
}
