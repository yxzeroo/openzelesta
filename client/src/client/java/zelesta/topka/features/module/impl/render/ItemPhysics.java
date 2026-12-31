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
    name = "Item Physics",
    desc = "Dropped item physics",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class ItemPhysics extends Module {
    public final ModeSetting mode = new ModeSetting(this, "Pose", "Full", "Spin 360", "Laying");
    public final SliderSetting spinSpeed = new SliderSetting(this, "Spin speed", 1.0F, 0.1F, 3.0F, 0.05F)
        .setVisible(() -> this.mode.is("Full") || this.mode.is("Spin 360"));
    public final BooleanSetting reduceSize = new BooleanSetting(this, "Reduce item size", false);
    public final SliderSetting groundScale = new SliderSetting(this, "Laying size", 0.5F, 0.1F, 1.0F, 0.05F)
        .setVisible(this.reduceSize::getValue);

    public static ItemPhysics get() {
        return Instance.get(ItemPhysics.class);
    }

    public boolean spinsInAir() {
        return this.mode.is("Full") || this.mode.is("Spin 360");
    }

    public boolean laysOnGround() {
        return this.mode.is("Full") || this.mode.is("Laying");
    }
}
