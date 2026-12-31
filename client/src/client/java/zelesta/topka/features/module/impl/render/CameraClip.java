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
    name = "CameraClip",
    desc = "Camera clips blocks",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class CameraClip extends Module {
    public final SliderSetting distance = new SliderSetting(this, "Distance", 4.0F, 1.0F, 25.0F, 0.5F);
    public final BooleanSetting noClip = new BooleanSetting(this, "No clip", true);

    public static CameraClip get() {
        return Instance.get(CameraClip.class);
    }
}
