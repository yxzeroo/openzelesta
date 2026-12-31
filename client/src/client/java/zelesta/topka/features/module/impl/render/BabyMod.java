package zelesta.topka.features.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "BabyMod",
    desc = "Tiny player models",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class BabyMod extends Module {
    public final BooleanSetting self = new BooleanSetting(this, "On self", true);
    public final BooleanSetting players = new BooleanSetting(this, "On players", false);
    public final SliderSetting scale = new SliderSetting(this, "Scale", 1.0F, 0.1F, 2.0F, 0.05F);

    public static BabyMod get() {
        return Instance.get(BabyMod.class);
    }

    public float getScale() {
        return this.scale.getValue();
    }

    public static float scaleFor(boolean self) {
        BabyMod babyMod = get();
        return babyMod != null && babyMod.isEnabled() && (self ? babyMod.self.getValue() : babyMod.players.getValue()) ? babyMod.getScale() : 1.0F;
    }
}
