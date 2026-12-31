package zelesta.topka.features.module.impl.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.TimerUtil;

@ModuleInfo(
    name = "Fast Place",
    desc = "Fast block placing",
    category = Category.PLAYER
)
@Environment(EnvType.CLIENT)
public class FastPlace extends Module {
    public final SliderSetting delay = new SliderSetting(this, "Delay", 0.0F, 0.0F, 4.0F, 1.0F);
    private final TimerUtil timerUtil = new TimerUtil();

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            if (!mc.options.useKey.isPressed()) {
                this.timerUtil.reset();
            } else if (this.timerUtil.isReached(100L)) {
                if (mc.itemUseCooldown > this.delay.getValue()) {
                    mc.itemUseCooldown = this.delay.getValue().intValue();
                }
            }
        }
    }
}
