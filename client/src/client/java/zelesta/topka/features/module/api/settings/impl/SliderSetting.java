package zelesta.topka.features.module.api.settings.impl;

import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.settings.Setting;
import zelesta.topka.other.utils.animation.satoshi.Animation;
import zelesta.topka.other.utils.animation.satoshi.EaseAnimation;

@Environment(EnvType.CLIENT)
public class SliderSetting extends Setting<Float> {
    public float min;
    public float max;
    public float increment;
    private Float floatValue;
    private float manualMax = Float.NaN;
    public Animation animation = new EaseAnimation(300, 1.0);
    public Animation animation2 = new EaseAnimation(300, 1.0);
    public Animation animation3 = new EaseAnimation(300, 1.0);

    public SliderSetting(Module module, String name, float floatValue, float min, float max, float increment) {
        super(module, name, floatValue);
        this.min = min;
        this.max = max;
        this.increment = increment;
        this.floatValue = floatValue;
    }

    public SliderSetting set(Float f) {
        if (!Float.isNaN(this.manualMax)) {
            if (Float.isNaN(f)) {
                return this;
            }

            f = Math.clamp(f, this.min, this.manualMax());
        }

        SliderSetting sliderSetting = (SliderSetting)super.set(f);
        this.floatValue = super.getValue();
        return sliderSetting;
    }

    public SliderSetting withManualMax(float manualMax) {
        if (Float.isFinite(manualMax) && !(manualMax < this.max)) {
            this.manualMax = manualMax;
            return this;
        } else {
            throw new IllegalArgumentException("Invalid manual slider maximum");
        }
    }

    public float manualMax() {
        return Float.isNaN(this.manualMax) ? this.max : this.manualMax;
    }

    public void setBounded(float bounded) {
        if (!Float.isNaN(bounded)) {
            this.set(Math.clamp(bounded, this.min, this.manualMax()));
        }
    }

    public SliderSetting setVisible(Supplier<Boolean> visible) {
        return (SliderSetting)super.setVisible(visible);
    }

    public SliderSetting onAction(Runnable action) {
        return (SliderSetting)super.onAction(() -> {
            action.run();
            this.floatValue = super.getValue();
        });
    }

    public SliderSetting onSetVisible(Runnable onSetVisible) {
        return (SliderSetting)super.onSetVisible(onSetVisible);
    }

    public Float getValue() {
        if (this.floatValue == null) {
            this.floatValue = super.getValue();
        }

        return this.floatValue;
    }
}
