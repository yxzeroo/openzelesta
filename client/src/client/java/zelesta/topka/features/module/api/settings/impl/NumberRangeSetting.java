package zelesta.topka.features.module.api.settings.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.settings.Setting;

@Environment(EnvType.CLIENT)
public class NumberRangeSetting extends Setting<float[]> {
    public float min;
    public float max;
    public float increment;
    public int selectedDot;
    private final List<Float> markers = new ArrayList<>();
    private float[] range;

    public NumberRangeSetting(Module module, String name, float f, float f2, float min, float max, float increment) {
        super(module, name, new float[]{f, f2});
        this.min = min;
        this.max = max;
        this.increment = increment;
        this.set(f, f2);
    }

    public NumberRangeSetting set(float f, float f2) {
        return this.set(new float[]{f, f2});
    }

    public NumberRangeSetting set(float[] floats) {
        NumberRangeSetting numberRangeSetting = (NumberRangeSetting)super.set(this.sanitizeRange(floats));
        this.range = super.getValue();
        return numberRangeSetting;
    }

    public float[] getValue() {
        if (this.range == null) {
            this.range = super.getValue();
        }

        return this.range;
    }

    public float getSelectedMin() {
        return this.getValue()[0];
    }

    public float getSelectedMax() {
        return this.getValue()[1];
    }

    public NumberRangeSetting setVisible(Supplier<Boolean> visible) {
        return (NumberRangeSetting)super.setVisible(visible);
    }

    public NumberRangeSetting onAction(Runnable action) {
        return (NumberRangeSetting)super.onAction(() -> {
            action.run();
            this.range = super.getValue();
        });
    }

    public NumberRangeSetting onSetVisible(Runnable onSetVisible) {
        return (NumberRangeSetting)super.onSetVisible(onSetVisible);
    }

    public NumberRangeSetting withMarkers(float... markers) {
        for (float marker : markers) {
            this.markers.add(marker);
        }

        return this;
    }

    public List<Float> getMarkers() {
        return this.markers;
    }

    private float[] sanitizeRange(float[] floats) {
        float f = Float.isNaN(floats[0]) ? this.min : Math.clamp(floats[0], this.min, this.max);
        float f2 = Float.isNaN(floats[1]) ? this.max : Math.clamp(floats[1], this.min, this.max);
        return new float[]{Math.min(f, f2), Math.max(f, f2)};
    }
}
