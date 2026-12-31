package zelesta.topka.features.module.api.settings.impl;

import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.settings.Setting;
import zelesta.topka.other.utils.animation.Animation;
import zelesta.topka.other.utils.animation.Easings;

@Environment(EnvType.CLIENT)
public class ButtonSetting extends Setting<Boolean> {
    private final Runnable action;
    public final Animation pressAnim = new Animation();

    public ButtonSetting(Module module, String name, Runnable runnable) {
        super(module, name, false);
        this.action = runnable;
    }

    public void press() {
        if (this.action != null) {
            this.action.run();
        }

        this.pressAnim.set(1.0);
        this.pressAnim.animate(0.0, 0.45F, Easings.QUAD_OUT);
    }

    public ButtonSetting setVisible(Supplier<Boolean> visible) {
        return (ButtonSetting)super.setVisible(visible);
    }
}
