package zelesta.topka.features.module.impl.combat.aura.rotation;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zelesta.engine.PreLaunch;
import zelesta.topka.features.module.impl.combat.AttackAura;
import zelesta.topka.features.module.impl.combat.aura.AuraRotation;
import zelesta.topka.other.utils.aura.RayTraceUtil;

@Environment(EnvType.CLIENT)
public class GrimRotation implements AuraRotation {
    private static final float SPEED = 0.5F;
    private static final float ATTACK_SPEED = 0.75F;
    private static final float GLIDE_SPEED = 0.9F;
    private static final float STEP_SMOOTHING = 0.7F;
    private static final float MIN_YAW_STEP = 1.2F;
    private static final float MIN_PITCH_STEP = 0.8F;
    private static final double GLIDE_CLOSE_RANGE = 4.25;
    private static final float ON_TARGET_SPEED = 0.2F;
    private static final double CORE_SHRINK = 0.2;
    private static final double RAY_LENGTH = 8.0;
    private float yawStep;
    private float pitchStep;

    @Override
    public void onRotation(AttackAura attackAura, LivingEntity entity, Vec3d vec, boolean flag) {
        if (!mc.player.isBlocking()) {
            boolean gliding = mc.player.isGliding();
            float f = gliding && mc.player.getEyePos().distanceTo(vec) <= GLIDE_CLOSE_RANGE
                ? MathHelper.clamp(attackAura.aimPitch, -35.0F, 25.0F)
                : attackAura.aimPitch;
            float yaw = mc.player.getYaw();
            float pitch = mc.player.getPitch();
            float f2 = MathHelper.wrapDegrees(attackAura.aimYaw - yaw);
            float f3 = f - pitch;
            boolean flag2 = !gliding && isAimingAtCore(entity, yaw, pitch);
            float f4 = gliding ? GLIDE_SPEED : (flag2 ? ON_TARGET_SPEED : (flag ? ATTACK_SPEED : 0.5F));
            this.yawStep = MathHelper.lerp(0.7F, this.yawStep, towards(f2, f4, flag2 ? 0.0F : MIN_YAW_STEP));
            this.pitchStep = MathHelper.lerp(0.7F, this.pitchStep, towards(f3, f4, flag2 ? 0.0F : MIN_PITCH_STEP));
            float f5 = limitToRemaining(this.yawStep, f2);
            float f6 = limitToRemaining(this.pitchStep, f3);
            if (flag && !attackAura.lookHits(yaw + f5, pitch + f6)) {
                f5 = f2;
                f6 = f3;
            }

            AuraRotation.rotate(yaw + f5, pitch + f6);
        }
    }

    private static boolean isAimingAtCore(LivingEntity entity, float f, float f2) {
        Box boundingBox = entity.getBoundingBox();
        Box box = boundingBox.expand(-boundingBox.getLengthX() * 0.2, -boundingBox.getLengthY() * 0.2, -boundingBox.getLengthZ() * 0.2);
        Vec3d eyePos = mc.player.getEyePos();
        Vec3d to = eyePos.add(RayTraceUtil.getVectorForRotation(f2, f).multiply(RAY_LENGTH));
        return box.raycast(eyePos, to).isPresent();
    }

    private static float limitToRemaining(float value, float f) {
        return MathHelper.clamp(value, Math.min(0.0F, f), Math.max(0.0F, f));
    }

    public static float towards(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(20897, f, f2, f3);
    }

    @Override
    public void onAttack() {
        this.yawStep *= 0.5F;
        this.pitchStep *= 0.5F;
    }

    @Override
    public void reset() {
        this.yawStep = 0.0F;
        this.pitchStep = 0.0F;
    }

    public static float predictAngle(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(20898, f, f2, f3);
    }

    public static float calcStep(float f, float f2, float f3, float f4) {
        return PreLaunch.invokeNativeF4(20899, f, f2, f3, f4);
    }

    public static float accelerate(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(20900, f, f2, f3);
    }

    public static float jitter(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(20901, f, f2, f3);
    }
}
