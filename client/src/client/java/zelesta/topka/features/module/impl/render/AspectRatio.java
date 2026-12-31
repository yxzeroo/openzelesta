package zelesta.topka.features.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Aspect Ratio",
    desc = "Game view aspect ratio",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class AspectRatio extends Module {
    public final BooleanSetting usePreset = new BooleanSetting(this, "Use preset", false);
    public final ModeSetting preset = new ModeSetting(this, "Preset", "16:9", "16:10", "5:4", "4:3", "21:9")
        .setVisible(this.usePreset::getValue);
    public final SliderSetting factor = new SliderSetting(this, "Factor", 1.0F, 0.5F, 3.0F, 0.01F)
        .setVisible(() -> !this.usePreset.getValue());

    public static AspectRatio get() {
        return Instance.get(AspectRatio.class);
    }

    public float getRatio() {
        if (!this.usePreset.getValue()) {
            return this.factor.getValue();
        }

        switch (this.preset.getValue()) {
            case "4:3":
                return 1.3333334F;
            case "5:4":
                return 1.25F;
            case "21:9":
                return 2.3333333F;
            case "16:10":
                return 1.6F;
        }

        return 1.7777778F;
    }
}
