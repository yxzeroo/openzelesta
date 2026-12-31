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
public class PolarRotation implements AuraRotation {
    private static final float MAX_ATTACK_YAW_STEP = 95.0F;
    private static final float EXTRA_ATTACK_RANGE = 0.3F;
    private static final int HOLD_TICKS = 8;
    private static final float MIN_IDLE_YAW_STEP = 25.0F;
    private static final float MAX_IDLE_YAW_STEP = 45.0F;
    private static final float YAW_AMPLITUDE = 15.0F;
    private static final float PITCH_AMPLITUDE = 6.0F;
    private static final int LOOK_UP_PERIOD_TICKS = 400;
    private static final int LOOK_UP_TICKS = 11;
    private int ticksSinceAttack;
    private float anchorYaw;
    private float pitch;
    private boolean anchored;

    @Override
    public void onRotation(AttackAura attackAura, LivingEntity entity, Vec3d vec, boolean flag2) {
        ThreadLocalRandom current = ThreadLocalRandom.current();
        float yaw = mc.player.getYaw();
        if (!this.anchored) {
            this.anchorYaw = yaw;
            this.pitch = mc.player.getPitch();
            this.anchored = true;
        }

        this.ticksSinceAttack++;
        float aimPitch = this.wobble(false, current.nextFloat() * 0.2F - 0.1F) + this.pitch;
        boolean flag3 = flag2 && mc.player.getEyePos().distanceTo(entity.getEyePos()) <= attackAura.range.getValue() + EXTRA_ATTACK_RANGE;
        float anchorYaw;
        if (flag3) {
            this.ticksSinceAttack = 0;
            anchorYaw = yaw + MathHelper.clamp(MathHelper.wrapDegrees(attackAura.aimYaw - yaw), -95.0F, MAX_ATTACK_YAW_STEP);
            aimPitch = attackAura.aimPitch;
            this.anchorYaw = anchorYaw;
            this.pitch = aimPitch;
        } else {
            if (this.ticksSinceAttack > HOLD_TICKS) {
                float max = MIN_IDLE_YAW_STEP + current.nextFloat() * 20.0F;
                float value = MathHelper.wrapDegrees(this.wobble(true, current.nextFloat() * 0.2F - 0.1F) + Rotation.cameraYaw() - yaw);
                AuraRotation.rotate(yaw + MathHelper.clamp(value, -max, max), aimPitch);
                return;
            }

            anchorYaw = this.wobble(true, current.nextFloat() * 0.2F - 0.1F) + this.anchorYaw;
        }

        int i = mc.player.age % LOOK_UP_PERIOD_TICKS;
        if (i < LOOK_UP_TICKS) {
            aimPitch = -90.0F + (18.0F + current.nextFloat() * 2.0F) * (i / 10.0F) + (current.nextFloat() * 2.0F - 1.0F);
        }

        AuraRotation.rotate(anchorYaw, aimPitch);
    }

    private float wobble(boolean flag2, float f) {
        if (flag2) {
            return ((float)Math.sin(mc.player.age) + f) * YAW_AMPLITUDE;
        } else {
            float f2 = mc.player.age + 2.0F;
            double d = 0.2 * Math.sin(0.4 * f2 * 0.7 + 1.23);
            double d2 = 1.0 + 0.3 * Math.sin(0.4 * f2 * 0.5 + 2.45);
            return (float)(d2 * Math.sin(f2) + d) * PITCH_AMPLITUDE;
        }
    }

    @Override
    public void reset() {
        this.ticksSinceAttack = 0;
        this.anchored = false;
    }

    public static float calcPolarDelta(float f, float f2, float f3, float f4) {
        return PreLaunch.invokeNativeF4(31504, f, f2, f3, f4);
    }

    public static float polarSpeed(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(31505, f, f2, f3);
    }

    public static float polarSmooth(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(31506, f, f2, f3);
    }

    public static float polarDecel(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(31507, f, f2, f3);
    }

    public static float polarAccel(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(31508, f, f2, f3);
    }
}
