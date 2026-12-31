package zelesta.topka.features.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Direction.Type;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.events.orbit.EventHandler;

@ModuleInfo(
    name = "Step",
    desc = "Step up full blocks",
    category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class Step extends Module {
    private static final double DEFAULT_STEP_HEIGHT = 0.6;
    private static final double DOUBLE_NEG_3_0 = -3.0;
    private final SliderSetting height = new SliderSetting(this, "Height", 1.0F, 0.6F, 2.5F, 0.1F);
    private final BooleanSetting reverseStep = new BooleanSetting(this, "Reverse step", false);
    private final BooleanSetting stopInHoles = new BooleanSetting(this, "Stop in holes", false);
    private final BooleanSetting pauseInLiquids = new BooleanSetting(this, "Pause in liquids", true);
    private boolean onGround;

    @Override
    public void onDisable() {
        super.onDisable();
        this.setStepHeight(0.6);
        this.onGround = false;
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player != null && mc.world != null) {
            boolean flag = this.pauseInLiquids.getValue() && (mc.player.isTouchingWater() || mc.player.isInLava());
            boolean flag2 = !flag && !mc.player.isSneaking() && !mc.player.isGliding() && !mc.player.getAbilities().flying;
            this.setStepHeight(flag2 ? this.height.getValue().floatValue() : 0.6);
            if (flag2 && this.stopInHoles.getValue() && mc.player.isOnGround() && this.isInHole()) {
                Vec3d velocity = mc.player.getVelocity();
                mc.player.setVelocity(0.0, velocity.y, 0.0);
            }

            if (flag2
                && this.reverseStep.getValue()
                && this.onGround
                && !mc.player.isOnGround()
                && mc.player.getVelocity().y <= 0.0
                && !mc.options.jumpKey.isPressed()
                && this.hasGroundWithin(this.height.getValue().floatValue())) {
                Vec3d velocity2 = mc.player.getVelocity();
                mc.player.setVelocity(velocity2.x, -3.0, velocity2.z);
            }

            this.onGround = mc.player.isOnGround();
        }
    }

    private void setStepHeight(double baseValue) {
        EntityAttributeInstance entityAttributeInstance = mc.player == null ? null : mc.player.getAttributeInstance(EntityAttributes.STEP_HEIGHT);
        if (entityAttributeInstance != null && entityAttributeInstance.getBaseValue() != baseValue) {
            entityAttributeInstance.setBaseValue(baseValue);
        }
    }

    private boolean isInHole() {
        BlockPos pos = BlockPos.ofFloored(mc.player.getX(), mc.player.getY() - 0.5, mc.player.getZ());
        if (!mc.world.getBlockState(pos).isAir()) {
            return false;
        } else {
            for (Direction direction : Type.HORIZONTAL) {
                if (mc.world.getBlockState(pos.offset(direction)).isAir()) {
                    return false;
                }
            }

            return true;
        }
    }

    private boolean hasGroundWithin(double y) {
        return !mc.world.isSpaceEmpty(mc.player, mc.player.getBoundingBox().offset(0.0, -y, 0.0).stretch(0.0, y, 0.0));
    }
}
