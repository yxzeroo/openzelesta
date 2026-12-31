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
    name = "See Invisibles",
    desc = "Reveals invisibles",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class SeeInvisibles extends Module {
    public final SliderSetting alpha = new SliderSetting(this, "Alpha", 0.5F, 0.05F, 1.0F, 0.05F);
    public final BooleanSetting armorStands = new BooleanSetting(this, "Armor stands", false);

    public static SeeInvisibles get() {
        return Instance.get(SeeInvisibles.class);
    }
}
