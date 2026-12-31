package zelesta.topka.features.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Edge Jump",
    category = Category.MOVEMENT,
    desc = "Jumps at block edges"
)
@Environment(EnvType.CLIENT)
public class EdgeJump extends Module {
    private final SliderSetting lookahead = new SliderSetting(this, "Lookahead", 0.3F, 0.1F, 1.0F, 0.05F);

    public static EdgeJump get() {
        return Instance.get(EdgeJump.class);
    }

    private boolean isEdgeAhead() {
        Vec3d velocity = mc.player.getVelocity();
        double d = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
        if (d < 0.03) {
            return false;
        } else {
            double d2 = this.lookahead.getValue().floatValue() / d;
            Vec3d vec = mc.player.getEntityPos().add(velocity.x * d2, 0.0, velocity.z * d2);
            BlockPos pos = BlockPos.ofFloored(vec.x, mc.player.getY() - 0.6, vec.z);
            return mc.world.getBlockState(pos).isAir();
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            if (mc.player.isAlive()) {
                if (mc.player.isOnGround() && this.isEdgeAhead()) {
                    mc.options.jumpKey.setPressed(true);
                } else if (!mc.player.isOnGround()) {
                    mc.options.jumpKey.setPressed(InputUtil.isKeyPressed(mc.getWindow(), mc.options.jumpKey.getDefaultKey().getCode()));
                }
            }
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        if (mc.player != null && mc.options != null) {
            mc.options.jumpKey.setPressed(InputUtil.isKeyPressed(mc.getWindow(), mc.options.jumpKey.getDefaultKey().getCode()));
        }
    }
}
