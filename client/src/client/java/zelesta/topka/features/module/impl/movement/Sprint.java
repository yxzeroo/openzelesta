package zelesta.topka.features.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.impl.combat.AutoTotem;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.KeyUtil;

@ModuleInfo(
    name = "Sprint",
    desc = "Automatic sprint",
    category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class Sprint extends Module {
    public int tick;

    public static Sprint get() {
        return Instance.get(Sprint.class);
    }

    @EventHandler
    public void onEvent(WorldLoadEvent event) {
        this.tick += 4;
    }

    @EventHandler
    public void onEvent(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            if (!mc.player.isAlive()) {
                this.tick += 2;
            }

            if (this.tick == 0 && !AutoTotem.get().holdsSprint()) {
                boolean flag = mc.player.horizontalCollision && !mc.player.collidedSoftly;
                boolean flag2 = mc.player.isSneaking() && !mc.player.isSwimming();
                if (!flag && mc.player.forwardSpeed > 0.0F) {
                    boolean flag3 = true;
                } else {
                    boolean flag4 = false;
                }

                if (!flag2) {
                    mc.options.sprintKey.setPressed(true);
                }
            } else {
                mc.player.setSprinting(false);
                mc.options.sprintKey.setPressed(false);
                if (this.tick != 0) {
                    this.tick--;
                }
            }
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        if (mc.player != null) {
            mc.player.setSprinting(false);
            KeyUtil.restore(mc.options.sprintKey);
        }
    }
}
