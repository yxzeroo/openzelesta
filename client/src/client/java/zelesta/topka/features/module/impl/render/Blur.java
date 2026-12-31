package zelesta.topka.features.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventDisplay;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.render.RenderUtil;

@ModuleInfo(
    name = "Blur",
    desc = "Blurs the game behind menus",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class Blur extends Module {
    public final SliderSetting strength = new SliderSetting(this, "Strength", 60.0F, 10.0F, 100.0F, 1.0F);
    public final BooleanSetting darken = new BooleanSetting(this, "Darken", true);

    @EventHandler
    public void onBackground(EventDisplay event) {
        if (mc.player != null && mc.currentScreen != null) {
            RenderUtil.Blur.blur(
                0.0F,
                0.0F,
                mc.getWindow().getScaledWidth(),
                mc.getWindow().getScaledHeight(),
                this.strength.getValue() / 100.0F,
                this.darken.getValue() ? 1342177280 : 0
            );
        }
    }
}
