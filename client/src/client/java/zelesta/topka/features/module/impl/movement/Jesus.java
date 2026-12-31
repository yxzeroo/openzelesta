package zelesta.topka.features.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket.Mode;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.MoveUtil;

@ModuleInfo(
    name = "Jesus",
    desc = "Walk on water surface",
    category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class Jesus extends Module {
    public final ModeSetting mode = new ModeSetting(this, "Mode", "Matrix", "MetaHVH", "FunTime", "Solid", "Grim Old");
    public final SliderSetting funtimeSpeed = new SliderSetting(this, "FT speed", 0.08F, 0.01F, 0.2F, 0.01F)
        .setVisible(() -> this.mode.is("FunTime"));
    public final SliderSetting grimOldSpeed = new SliderSetting(this, "GO speed", 1.0F, 0.5F, 1.5F, 0.05F)
        .setVisible(() -> this.mode.is("Grim Old"));
    private int funtimeCycle;

    public static Jesus get() {
        return Instance.get(Jesus.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.funtimeCycle = 0;
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            boolean flag = mc.player.isTouchingWater() || mc.player.isInLava();
            if (!flag) {
                this.funtimeCycle = 0;
            } else if (this.mode.is("Solid")) {
                this.tickSolid();
            } else {
                switch (this.mode.getValue()) {
                    case "Matrix" -> this.tickMatrix();
                    case "MetaHVH" -> this.tickMetaHvh();
                    case "Grim Old" -> this.tickGrimOld();
                    case "FunTime" -> this.tickFunTime();
                }
            }
        }
    }

    private void tickGrimOld() {
        Vec3d velocity = mc.player.getVelocity();
        float grimOldSpeed = this.grimOldSpeed.getValue();
        mc.player.setVelocity(velocity.x * grimOldSpeed, 0.01, velocity.z * grimOldSpeed);
        velocity = mc.player.getVelocity();
        mc.player.setVelocity(velocity.x * grimOldSpeed, 0.0, velocity.z * grimOldSpeed);
        velocity = mc.player.getVelocity();
        mc.player.setVelocity(velocity.x * grimOldSpeed, -0.1, velocity.z * grimOldSpeed);
        velocity = mc.player.getVelocity();
        mc.player.setVelocity(velocity.x * grimOldSpeed, 0.035, velocity.z * grimOldSpeed);
        mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(mc.player, Mode.START_FALL_FLYING));
        mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(mc.player, Mode.STOP_SPRINTING));
    }

    private void tickSolid() {
        if (!mc.player.isInLava()) {
            if (!mc.options.sneakKey.isPressed()) {
                Vec3d velocity = mc.player.getVelocity();
                if (mc.options.jumpKey.isPressed()) {
                    mc.player.setVelocity(velocity.x, 0.28, velocity.z);
                } else if (mc.player.isTouchingWater()) {
                    mc.player.setVelocity(velocity.x, velocity.y > 0.0 ? velocity.y : 0.0, velocity.z);
                    mc.player.setOnGround(true);
                    mc.player.fallDistance = 0.0;
                }
            }
        }
    }

    private void tickMatrix() {
        float swimSpeed = this.swimSpeed(0.44F);
        if (MoveUtil.isMoving()) {
            MoveUtil.setSpeed(swimSpeed);
        } else {
            Vec3d velocity = mc.player.getVelocity();
            mc.player.setVelocity(0.0, velocity.y, 0.0);
        }

        float verticalVelocity = mc.options.jumpKey.isPressed() ? 0.019F : 0.003F;
        this.setVerticalVelocity(verticalVelocity);
    }

    private void tickMetaHvh() {
        float swimSpeed = this.swimSpeed(0.47F);
        if (MoveUtil.isMoving()) {
            MoveUtil.setSpeed(swimSpeed);
        } else {
            Vec3d velocity = mc.player.getVelocity();
            mc.player.setVelocity(0.0, velocity.y, 0.0);
        }

        float verticalVelocity = mc.options.jumpKey.isPressed() ? 0.025F : 0.005F;
        this.setVerticalVelocity(verticalVelocity);
    }

    private float swimSpeed(float f) {
        int effectLevel = this.effectLevel(StatusEffects.SPEED);
        float f2;
        if (this.isHoldingMelonSlice() && effectLevel >= 2) {
            f2 = 0.49254498F;
        } else if (effectLevel >= 2) {
            f2 = f * 1.15F;
        } else if (effectLevel == 1) {
            f2 = f;
        } else {
            f2 = f * 0.68F;
        }

        if (mc.player.hasStatusEffect(StatusEffects.SLOWNESS)) {
            f2 *= 0.85F;
        }

        return f2;
    }

    private void tickFunTime() {
        if (!MoveUtil.isMoving()) {
            mc.player.setVelocity(Vec3d.ZERO);
        } else {
            this.funtimeCycle = (this.funtimeCycle + 1) % 3;
            double floatValue = this.funtimeSpeed.getValue().floatValue();
            double radians = Math.toRadians(mc.player.getYaw());
            double x = -Math.sin(radians) * floatValue;
            double z = Math.cos(radians) * floatValue;

            double y = switch (this.funtimeCycle) {
                case 0 -> 0.05;
                case 2 -> -0.05;
                default -> 0.0;
            };
            mc.player.setVelocity(x, y, z);
        }
    }

    private void setVerticalVelocity(float y) {
        Vec3d velocity = mc.player.getVelocity();
        mc.player.setVelocity(velocity.x, y, velocity.z);
    }

    private int effectLevel(RegistryEntry<StatusEffect> effect) {
        StatusEffectInstance statusEffect = mc.player.getStatusEffect(effect);
        return statusEffect == null ? 0 : statusEffect.getAmplifier() + 1;
    }

    private boolean isHoldingMelonSlice() {
        String string = mc.player.getOffHandStack().getName().getString();
        return string.contains("Ломтик Дыни") || string.contains("Melon Slice");
    }
}
