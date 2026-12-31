package zelesta.topka.features.module.api.settings.impl;

import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.settings.Setting;

@Environment(EnvType.CLIENT)
public class DelimiterSetting extends Setting<String> {
    public DelimiterSetting(Module module, String name) {
        super(module, name, "");
    }

    public DelimiterSetting setVisible(Supplier<Boolean> visible) {
        return (DelimiterSetting)super.setVisible(visible);
    }

    public DelimiterSetting onAction(Runnable onAction) {
        return (DelimiterSetting)super.onAction(onAction);
    }

    public DelimiterSetting onSetVisible(Runnable onSetVisible) {
        return (DelimiterSetting)super.onSetVisible(onSetVisible);
    }

    public String getValue() {
        return super.getValue();
    }
}
