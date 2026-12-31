package zelesta.topka.features.module.api.settings.impl;

import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.settings.Setting;

@Environment(EnvType.CLIENT)
public class ModeEnumSetting<T> extends Setting<T> {
    public List<T> values;
    private T value;

    @SafeVarargs
    public ModeEnumSetting(Module module, String name, T... values) {
        super(module, name, values[0]);
        this.values = List.of(values);
        this.set(values[0]);
        this.value = values[0];
    }

    public int getIndex() {
        int i = 0;

        for (Object object : this.values) {
            if (object.equals(this.getValue())) {
                return i;
            }

            i++;
        }

        return 0;
    }

    public boolean is(T value2) {
        return this.getValue().equals(value2);
    }

    public ModeEnumSetting<T> set(T value2) {
        ModeEnumSetting<T> modeEnumSetting = (ModeEnumSetting)super.set(value2);
        this.value = super.getValue();
        return modeEnumSetting;
    }

    public ModeEnumSetting<T> setAsObject(Object asObject) {
        ModeEnumSetting<T> modeEnumSetting = (ModeEnumSetting)super.set((T)asObject);
        this.value = super.getValue();
        return modeEnumSetting;
    }

    public ModeEnumSetting<T> setVisible(Supplier<Boolean> visible) {
        return (ModeEnumSetting<T>)super.setVisible(visible);
    }

    public ModeEnumSetting<T> onAction(Runnable action) {
        return (ModeEnumSetting<T>)super.onAction(() -> {
            action.run();
            this.value = super.getValue();
        });
    }

    public ModeEnumSetting<T> onSetVisible(Runnable onSetVisible) {
        return (ModeEnumSetting<T>)super.onSetVisible(onSetVisible);
    }

    @Override
    public T getValue() {
        if (this.value == null) {
            this.value = super.getValue();
        }

        return this.value;
    }
}
