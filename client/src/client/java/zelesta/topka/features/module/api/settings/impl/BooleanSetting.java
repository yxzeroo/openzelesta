package zelesta.topka.features.module.api.settings.impl;

import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.settings.Setting;
import zelesta.topka.other.utils.animation.satoshi.Animation;
import zelesta.topka.other.utils.animation.satoshi.EaseAnimation;

@Environment(EnvType.CLIENT)
public class BooleanSetting extends Setting<Boolean> {
    private Boolean value;
    public Animation animation = new EaseAnimation(300, 1.0);
    public Animation animation2 = new EaseAnimation(300, 1.0);
    public Animation animation3 = new EaseAnimation(300, 1.0);

    public BooleanSetting(String name, Boolean flag) {
        super(name, flag);
        this.value = flag;
    }

    public BooleanSetting(Module module, String name, Boolean flag) {
        super(module, name, flag);
        this.value = flag;
    }

    public static BooleanSetting of(String text, Boolean flag) {
        return new BooleanSetting(text, flag);
    }

    public BooleanSetting setVisible(Supplier<Boolean> visible) {
        return (BooleanSetting)super.setVisible(visible);
    }

    public BooleanSetting set(Boolean flag) {
        this.value = flag;
        return (BooleanSetting)super.set(flag);
    }

    public BooleanSetting onAction(Runnable action) {
        return (BooleanSetting)super.onAction(() -> {
            action.run();
            this.value = super.getValue();
        });
    }

    public BooleanSetting onSetVisible(Runnable onSetVisible) {
        return (BooleanSetting)super.onSetVisible(onSetVisible);
    }

    public boolean rawValue() {
        if (this.value == null) {
            this.value = super.getValue();
        }

        return this.value;
    }

    public Boolean getValue() {
        if (this.value == null) {
            this.value = super.getValue();
        }

        return this.value && this.getVisible().get();
    }
}
