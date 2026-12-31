package zelesta.topka.features.module.impl.combat.aura.rotation;

import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zelesta.engine.PreLaunch;
import zelesta.topka.features.module.impl.combat.AttackAura;
import zelesta.topka.features.module.impl.combat.aura.AuraRotation;
import zelesta.topka.other.manager.rotation.Rotation;

@Environment(EnvType.CLIENT)
public class ReallyworldRotation implements AuraRotation {
    private static final float SMOOTHING = 0.45F;
    private static final float ATTACK_SMOOTHING = 0.7F;
    private static final float YAW_JITTER = 0.6F;
    private static final float PITCH_JITTER = 0.4F;
    private static final float JITTER_BLEND = 0.15F;
    private static final float ATTACK_JITTER_SCALE = 0.35F;
    private int targetId = Integer.MIN_VALUE;
    private float yawJitter;
    private float pitchJitter;
    private float aimHeightRatio;
    private float offsetX;
    private float offsetZ;

    @Override
    public void onRotation(AttackAura attackAura, LivingEntity entity, Vec3d vec, boolean flag) {
        ThreadLocalRandom current = ThreadLocalRandom.current();
        if (this.targetId != entity.getId()) {
            this.targetId = entity.getId();
            this.aimHeightRatio = 0.42F + current.nextFloat() * 0.3F;
            this.offsetX = (current.nextBoolean() ? 1.0F : -1.0F) * current.nextFloat() * 0.05F;
            this.offsetZ = (current.nextBoolean() ? 1.0F : -1.0F) * (0.03F + current.nextFloat() * 0.02F);
        }

        float yaw = mc.player.getYaw();
        float pitch = mc.player.getPitch();
        float y = flag ? entity.getStandingEyeHeight() * 0.92F : entity.getHeight() * this.aimHeightRatio;
        Vec3d vec2 = entity.getEntityPos().add(this.offsetX, y, this.offsetZ);
        if (flag) {
            vec2 = vec2.add(attackAura.targetMotion);
        }

        Rotation rotation = Rotation.between(mc.player.getEyePos(), vec2);
        float f = flag ? ATTACK_SMOOTHING : SMOOTHING;
        float f2 = flag ? ATTACK_JITTER_SCALE : 1.0F;
        this.yawJitter = this.yawJitter + ((float)current.nextDouble(-0.6F, YAW_JITTER) - this.yawJitter) * 0.15F;
        this.pitchJitter = this.pitchJitter + ((float)current.nextDouble(-0.4F, PITCH_JITTER) - this.pitchJitter) * 0.15F;
        float aimYaw = yaw + MathHelper.wrapDegrees(rotation.yaw - yaw) * f + this.yawJitter * f2;
        float aimPitch = MathHelper.clamp(pitch + (rotation.pitch - pitch) * f + this.pitchJitter * f2, -89.9F, 89.9F);
        if (flag && !attackAura.lookHits(aimYaw, aimPitch)) {
            aimYaw = attackAura.aimYaw;
            aimPitch = attackAura.aimPitch;
        }

        AuraRotation.rotate(aimYaw, aimPitch);
    }

    @Override
    public void reset() {
        this.targetId = Integer.MIN_VALUE;
        this.yawJitter = 0.0F;
        this.pitchJitter = 0.0F;
    }

    public static float rwAngle(float f, float f2, float f3, float f4) {
        return PreLaunch.invokeNativeF4(32048, f, f2, f3, f4);
    }

    public static float rwSpeed(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(32049, f, f2, f3);
    }

    public static float rwCurve(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(32050, f, f2, f3);
    }

    public static float rwJitter(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(32051, f, f2, f3);
    }

    public static float rwSmooth(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(32052, f, f2, f3);
    }
}
