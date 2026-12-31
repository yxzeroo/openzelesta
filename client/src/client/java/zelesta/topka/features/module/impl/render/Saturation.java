package zelesta.topka.features.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.render.SaturationPass;

@ModuleInfo(
    name = "Saturation",
    desc = "Screen color grading",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class Saturation extends Module {
    public final SliderSetting saturation = new SliderSetting(this, "Saturation", 1.0F, 0.0F, 3.0F, 0.05F);
    public final SliderSetting brightness = new SliderSetting(this, "Brightness", 0.0F, -0.4F, 0.4F, 0.01F);
    public final SliderSetting contrast = new SliderSetting(this, "Contrast", 1.0F, 0.0F, 2.0F, 0.05F);
    public final SliderSetting redTint = new SliderSetting(this, "Red tint", 1.0F, 0.0F, 2.0F, 0.05F);
    public final SliderSetting greenTint = new SliderSetting(this, "Green tint", 1.0F, 0.0F, 2.0F, 0.05F);
    public final SliderSetting blueTint = new SliderSetting(this, "Blue tint", 1.0F, 0.0F, 2.0F, 0.05F);
    private final SaturationPass saturationPass = new SaturationPass();

    public static Saturation get() {
        return Instance.get(Saturation.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.saturationPass.close();
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (mc.player != null && mc.world != null) {
            this.saturationPass
                .draw(
                    this.saturation.getValue(),
                    this.brightness.getValue(),
                    this.contrast.getValue(),
                    this.redTint.getValue(),
                    this.greenTint.getValue(),
                    this.blueTint.getValue()
                );
        }
    }
}
