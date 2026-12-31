package zelesta.topka.features.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.MoveUtil;

@ModuleInfo(
    name = "No Clip",
    desc = "Walk inside blocks",
    category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class NoClip extends Module {
    private final BooleanSetting onlyInBlocks = new BooleanSetting(this, "Only in blocks", true);
    private final BooleanSetting customSpeed = new BooleanSetting(this, "Custom speed", false);
    private final SliderSetting speed = new SliderSetting(this, "Speed", 1.0F, 0.5F, 5.0F, 0.5F).setVisible(this.customSpeed::getValue);

    public static NoClip get() {
        return Instance.get(NoClip.class);
    }

    public boolean passesWalls() {
        return this.isEnabled()
            && mc.player != null
            && mc.world != null
            && (!this.onlyInBlocks.getValue() || this.isInsideBlock());
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            if (this.customSpeed.getValue() && MoveUtil.isMoving() && this.isInsideBlock()) {
                MoveUtil.setSpeed(this.speed.getValue().floatValue() / 10.0);
            }
        }
    }

    private boolean isInsideBlock() {
        return mc.world.getBlockCollisions(mc.player, mc.player.getBoundingBox()).iterator().hasNext();
    }
}
