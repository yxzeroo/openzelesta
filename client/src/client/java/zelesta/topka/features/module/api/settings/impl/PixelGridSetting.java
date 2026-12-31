package zelesta.topka.features.module.api.settings.impl;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.settings.Setting;

@Environment(EnvType.CLIENT)
public class PixelGridSetting extends Setting<boolean[][]> {
    public final int size;

    public PixelGridSetting(Module module, String name, int size2) {
        super(module, name, new boolean[size2][size2]);
        this.size = size2;
        this.reset();
    }

    public int center() {
        return this.size / 2;
    }

    public boolean inBounds(int i, int i2) {
        return i >= 0 && i2 >= 0 && i < this.size && i2 < this.size;
    }

    public boolean get(int i, int i2) {
        return this.inBounds(i, i2) && this.getValue()[i2][i];
    }

    public void put(int i, int i2, boolean flag) {
        if (this.inBounds(i, i2)) {
            this.getValue()[i2][i] = flag;
        }
    }

    public void clear() {
        for (boolean[] flags : this.getValue()) {
            Arrays.fill(flags, false);
        }
    }

    public boolean isEmpty() {
        for (boolean[] flags : this.getValue()) {
            for (boolean flag : flags) {
                if (flag) {
                    return false;
                }
            }
        }

        return true;
    }

    public void reset() {
        this.clear();
        int center = this.center();
        int i = Math.max(1, this.size / 7);
        int i2 = Math.max(2, this.size / 5);

        for (int j = i; j < i + i2 && center + j < this.size; j++) {
            this.put(center, center - j, true);
            this.put(center, center + j, true);
            this.put(center - j, center, true);
            this.put(center + j, center, true);
        }
    }

    public List<String> toRows() {
        List<String> texts = new ArrayList<>(this.size);

        for (boolean[] flags : this.getValue()) {
            StringBuilder builder = new StringBuilder(this.size);

            for (boolean flag : flags) {
                builder.append((flag ? '1' : '0'));
            }

            texts.add(builder.toString());
        }

        return texts;
    }

    public void fromRows(List<String> texts) {
        this.clear();

        for (int i = 0; i < this.size && i < texts.size(); i++) {
            String text = texts.get(i);

            for (int j = 0; j < this.size && j < text.length(); j++) {
                this.getValue()[i][j] = text.charAt(j) == '1';
            }
        }
    }

    public PixelGridSetting setVisible(Supplier<Boolean> visible) {
        return (PixelGridSetting)super.setVisible(visible);
    }
}
