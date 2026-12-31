package zelesta.topka.features.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Air Jump",
    desc = "Jump in mid-air",
    category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class AirJump extends Module {
    private final BooleanSetting maintainLevel = new BooleanSetting(this, "Maintain level", true);
    private int jumpLevelY;

    public static AirJump get() {
        return Instance.get(AirJump.class);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.jumpLevelY = mc.player != null ? mc.player.getBlockY() : 0;
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null) {
            if (!mc.player.isOnGround()) {
                if (mc.options.jumpKey.isPressed() && (!this.maintainLevel.getValue() || mc.player.getBlockY() == this.jumpLevelY)) {
                    mc.player.jump();
                }
            }
        }
    }
}
