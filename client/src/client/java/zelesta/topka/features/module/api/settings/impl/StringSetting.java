package zelesta.topka.features.module.api.settings.impl;

import java.util.function.Supplier;
import lombok.Getter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.settings.Setting;

@Environment(EnvType.CLIENT)
@Getter
public class StringSetting extends Setting<String> {
    private final boolean onlyNumber;
    private String cachedValue;

    public StringSetting(Module module, String name, String cachedValue) {
        super(module, name, cachedValue);
        this.onlyNumber = false;
        this.cachedValue = cachedValue;
    }

    public StringSetting(Module module, String name, String cachedValue, boolean onlyNumber) {
        super(module, name, cachedValue);
        this.onlyNumber = onlyNumber;
        this.cachedValue = cachedValue;
    }

    public StringSetting set(String text) {
        StringSetting stringSetting = (StringSetting)super.set(text);
        this.cachedValue = super.getValue();
        return stringSetting;
    }

    public StringSetting setVisible(Supplier<Boolean> visible) {
        return (StringSetting)super.setVisible(visible);
    }

    public StringSetting onAction(Runnable action) {
        return (StringSetting)super.onAction(() -> {
            action.run();
            this.cachedValue = super.getValue();
        });
    }

    public StringSetting onSetVisible(Runnable onSetVisible) {
        return (StringSetting)super.onSetVisible(onSetVisible);
    }

    public String getValue() {
        if (this.cachedValue == null) {
            this.cachedValue = super.getValue();
        }

        return this.cachedValue;
    }
}
