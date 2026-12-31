package zelesta.topka.features.module.api.settings.impl;

import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.settings.Setting;
import zelesta.topka.other.utils.animation.satoshi.Animation;
import zelesta.topka.other.utils.animation.satoshi.EaseAnimation;

@Environment(EnvType.CLIENT)
public class BindSetting extends Setting<Integer> {
    public final boolean allowMouse;
    public Animation animation = new EaseAnimation(300, 1.0);
    private Integer integer;

    public BindSetting(Module module, String name) {
        super(module, name, -1);
        this.allowMouse = true;
        this.integer = -1;
    }

    public BindSetting(Module module, String name, boolean allowMouse) {
        super(module, name, -1);
        this.allowMouse = allowMouse;
        this.integer = -1;
    }

    public BindSetting(Module module, String name, Integer integer2) {
        super(module, name, integer2);
        this.allowMouse = true;
        this.integer = integer2;
    }

    public BindSetting(Module module, String name, Integer integer2, boolean allowMouse) {
        super(module, name, integer2);
        this.allowMouse = allowMouse;
        this.integer = integer2;
    }

    public BindSetting setVisible(Supplier<Boolean> visible) {
        return (BindSetting)super.setVisible(visible);
    }

    public BindSetting set(Integer i) {
        BindSetting bindSetting = (BindSetting)super.set(i);
        this.integer = super.getValue();
        return bindSetting;
    }

    public BindSetting onAction(Runnable action) {
        return (BindSetting)super.onAction(() -> {
            action.run();
            this.integer = super.getValue();
        });
    }

    public BindSetting onSetVisible(Runnable onSetVisible) {
        return (BindSetting)super.onSetVisible(onSetVisible);
    }

    public Integer get() {
        if (this.integer == null) {
            this.integer = super.getValue();
        }

        return this.integer;
    }

    public Integer getValue() {
        if (this.integer == null) {
            this.integer = super.getValue();
        }

        return this.integer;
    }
}
