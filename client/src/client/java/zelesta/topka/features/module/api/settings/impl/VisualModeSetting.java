package zelesta.topka.features.module.api.settings.impl;

import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import zelesta.topka.features.module.api.Module;

@Environment(EnvType.CLIENT)
public class VisualModeSetting extends MultiBooleanSetting {
    private final Identifier[] icons;
    private final float[] iconScales;
    private final int columns;

    public VisualModeSetting(Module module, String text, int columns, BooleanSetting... booleanSettings) {
        this(module, text, columns, null, null, booleanSettings);
    }

    public VisualModeSetting(
        Module module, String text, int columns, @Nullable Identifier[] identifierArray, @Nullable float[] amountArray, BooleanSetting... booleanSettings
    ) {
        super(module, text, booleanSettings);
        this.icons = identifierArray;
        this.iconScales = amountArray;
        this.columns = columns;
    }

    public float aspect(int i) {
        return this.iconScales != null && i >= 0 && i < this.iconScales.length ? this.iconScales[i] : 1.0F;
    }

    @Nullable
    public Identifier image(int i) {
        return this.icons != null && i >= 0 && i < this.icons.length ? this.icons[i] : null;
    }

    public int columns() {
        return this.columns;
    }

    public VisualModeSetting setVisible(Supplier<Boolean> visible) {
        return (VisualModeSetting)super.setVisible(visible);
    }
}
