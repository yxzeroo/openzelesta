package zelesta.topka.features.module.api.settings.impl;

import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.settings.Setting;
import zelesta.topka.other.utils.animation.satoshi.Animation;
import zelesta.topka.other.utils.animation.satoshi.EaseAnimation;

@Environment(EnvType.CLIENT)
public class ModeStringSetting extends Setting<String> {
    public List<String> values;
    private String effectiveValue;
    public Animation animation = new EaseAnimation(300, 1.0);
    public boolean opened;

    public ModeStringSetting(Module module, String name, String... strings) {
        super(module, name, strings[0]);
        this.values = List.of(strings);
        this.set(strings[0]);
        this.effectiveValue = strings[0];
    }

    public int getIndex() {
        int i = 0;

        for (String text2 : this.values) {
            if (text2.equalsIgnoreCase(this.getValue())) {
                return i;
            }

            i++;
        }

        return 0;
    }

    public boolean is(String text2) {
        return this.getValue().equalsIgnoreCase(text2) && this.getVisible().get();
    }

    public ModeStringSetting set(String text2) {
        ModeStringSetting modeStringSetting = (ModeStringSetting)super.set(text2);
        this.effectiveValue = super.getValue();
        return modeStringSetting;
    }

    public ModeStringSetting setVisible(Supplier<Boolean> visible) {
        return (ModeStringSetting)super.setVisible(visible);
    }

    public ModeStringSetting onAction(Runnable action) {
        return (ModeStringSetting)super.onAction(() -> {
            action.run();
            this.effectiveValue = super.getValue();
        });
    }

    public ModeStringSetting onSetVisible(Runnable onSetVisible) {
        return (ModeStringSetting)super.onSetVisible(onSetVisible);
    }

    public String getValue() {
        if (this.effectiveValue == null) {
            this.effectiveValue = super.getValue();
        }

        return this.effectiveValue;
    }
}
