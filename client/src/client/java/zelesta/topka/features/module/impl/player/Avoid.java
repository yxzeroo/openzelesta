package zelesta.topka.features.module.impl.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;

@ModuleInfo(
    name = "Avoid",
    desc = "Void fall protection",
    category = Category.PLAYER
)
@Environment(EnvType.CLIENT)
public class Avoid extends Module {
    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            if (!mc.player.isSpectator()) {
                if (!(mc.player.getY() >= mc.world.getBottomY())) {
                    if (!mc.player.hasVehicle()) {
                        mc.player.setVelocity(mc.player.getVelocity().x, 0.0, mc.player.getVelocity().z);
                        mc.player.fallDistance = 0.0;
                    }
                }
            }
        }
    }
}
