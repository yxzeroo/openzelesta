package zelesta.topka.features.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.features.module.impl.combat.AttackAura;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Auto Jump",
    category = Category.MOVEMENT,
    desc = "Auto jumps on move"
)
@Environment(EnvType.CLIENT)
public class AutoJump extends Module {
    public final ModeSetting mode = new ModeSetting(this, "Mode", "Always", "Parkour");
    public final BooleanSetting onlyForward = new BooleanSetting(this, "Only moving forward", false);
    public final MultiBooleanSetting jumpIf = new MultiBooleanSetting(
        this, "Jump if", new BooleanSetting("Attack Aura active", false), new BooleanSetting("Slowness active", true)
    );

    public static AutoJump get() {
        return Instance.get(AutoJump.class);
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            if (!Speed.isTPAuraActive()) {
                if (mc.player.isAlive()) {
                    if (mc.player.isOnGround()) {
                        if (!mc.player.isUsingItem() && !mc.player.isSneaking()) {
                            if (!this.mode.is("Parkour")) {
                                boolean flag = mc.player.forwardSpeed > 0.0F
                                    || !this.onlyForward.getValue() && (mc.player.forwardSpeed != 0.0F || mc.player.sidewaysSpeed != 0.0F);
                                if (!flag
                                    && this.jumpIf.getValue("Attack Aura active")
                                    && AttackAura.get().isEnabled()
                                    && AttackAura.target != null) {
                                    flag = true;
                                }

                                if (!flag && this.jumpIf.getValue("Slowness active") && mc.player.hasStatusEffect(StatusEffects.SLOWNESS)) {
                                    flag = true;
                                }

                                if (flag) {
                                    mc.player.jump();
                                }
                            } else if (!(mc.player.forwardSpeed <= 0.0F)) {
                                if (this.isAtEdge()) {
                                    mc.player.jump();
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private boolean isAtEdge() {
        Vec3d velocity = mc.player.getVelocity();
        double value = mc.player.getX() + Math.signum(velocity.x) * 0.6;
        double value2 = mc.player.getZ() + Math.signum(velocity.z) * 0.6;
        int i = MathHelper.floor(value);
        int i2 = MathHelper.floor(value2);
        int getY = mc.player.getBlockPos().getY();
        return mc.world
                .getBlockState(new BlockPos(i, getY - 1, i2))
                .getCollisionShape(mc.world, new BlockPos(i, getY - 1, i2))
                .isEmpty()
            && mc.world
                .getBlockState(new BlockPos(i, getY - 2, i2))
                .getCollisionShape(mc.world, new BlockPos(i, getY - 2, i2))
                .isEmpty();
    }
}
