package zelesta.topka.features.module.impl.combat.aura.neuro;

import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.impl.combat.AttackAura;
import zelesta.topka.features.module.impl.combat.aura.AuraRotation;
import zelesta.topka.features.module.impl.combat.aura.neuro.NeuroBrain.Style;
import zelesta.topka.other.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public final class NeuroController implements IMinecraft {
    private static final double MAX_TARGET_STEP = 1.0;
    private static final double MIN_HORIZONTAL_DISTANCE = 0.3;
    private static final float MAX_ROTATION_DRIFT = 30.0F;
    private static final int MAX_TICK_GAP = 3;
    private static final int MAX_OFF_TARGET_TICKS = 4;
    private static final float OFF_TARGET_BOOST = 0.12F;
    private static final float STEP_MOMENTUM = 0.55F;
    private static final float ERROR_FOLLOW_GAIN = 0.75F;
    static final float HEAD_HEIGHT = 0.85F;
    private static final float BOOST_PEAK_MULTIPLE = 2.0F;
    private static final float MAX_STYLE_BOOST = 3.0F;
    private final NeuroFeatures neuroFeatures = new NeuroFeatures();
    private final NeuroMotor neuroMotor = new NeuroMotor(new Random());
    private final float[] rotationSteps = new float[2];
    private NeuroBrain neuroBrain;
    private NeuroPolicy neuroPolicy;
    private int targetId = Integer.MIN_VALUE;
    private int observedTick = Integer.MIN_VALUE;
    private int lastAttackCheckAge = Integer.MIN_VALUE;
    private int heldAttackTicks;
    private int offTargetTicks;
    private boolean justAttacked;
    private float lastYaw = Float.NaN;
    private float lastPitch = Float.NaN;
    private Vec3d lastTargetPos = Vec3d.ZERO;
    private Vec3d targetDelta = Vec3d.ZERO;

    void rotate(AttackAura attackAura, LivingEntity entity, boolean flag2) {
        NeuroBrain brain = NeuroStore.brain();
        NeuroFrame neuroFrame = NeuroCapture.frame(entity, this.justAttacked);
        this.justAttacked = false;
        float f = neuroFrame.yaw();
        float pitch = neuroFrame.pitch();
        int elapsed = neuroFrame.tick() - this.observedTick;
        if (entity.getId() != this.targetId || elapsed < 1 || elapsed > MAX_TICK_GAP || this.wasRotationOverridden(f, pitch)) {
            this.resetTracking(entity.getId(), entity);
        }

        this.observedTick = neuroFrame.tick();
        this.neuroFeatures.observe(neuroFrame);
        float[] policyInputs = this.neuroFeatures.policyInputs();
        float aimLateral;
        float f4;
        if (brain != null) {
            NeuroPolicy policyFor = this.policyFor(brain);
            policyFor.observe(policyInputs);
            f4 = Math.max(policyFor.aimHeight(), HEAD_HEIGHT);
            aimLateral = policyFor.aimLateral();
        } else {
            aimLateral = 0.0F;
            f4 = 0.9F;
        }

        Vec3d entityPos = entity.getEntityPos();
        Vec3d targetDelta = entityPos.subtract(this.lastTargetPos);
        if (targetDelta.horizontalLength() <= 1.0 && Math.abs(targetDelta.y) <= 1.0) {
            this.targetDelta = targetDelta;
        }

        this.lastTargetPos = entityPos;
        float[] aimAngles = computeAimAngles(entity.getBoundingBox().offset(this.targetDelta), f4, aimLateral);
        float f5;
        Style style;
        float f6;
        if (Float.isNaN(aimAngles[0])) {
            float f7 = aimAngles[1];
            int offTargetTicks;
            if (flag2) {
                offTargetTicks = attackAura.cursorOnTarget(f, pitch) ? 0 : Math.min(this.offTargetTicks + 1, 4);
            } else {
                offTargetTicks = 0;
            }

            this.offTargetTicks = offTargetTicks;
            f6 = f7 - pitch;
            if (brain != null) {
                f5 = 0.0F;
                style = brain.style();
            } else {
                f5 = 0.0F;
                style = NeuroBrain.DEFAULT_STYLE;
            }
        } else {
            f5 = NeuroFeatures.wrap(aimAngles[0] - f);
            float f8 = aimAngles[1];
            int offTargetTicks2;
            if (flag2) {
                offTargetTicks2 = attackAura.cursorOnTarget(f, pitch) ? 0 : Math.min(this.offTargetTicks + 1, 4);
            } else {
                offTargetTicks2 = 0;
            }

            this.offTargetTicks = offTargetTicks2;
            f6 = f8 - pitch;
            style = brain == null ? NeuroBrain.DEFAULT_STYLE : brain.style();
        }

        float f9 = Math.max(Math.clamp(Math.abs(f5) / (style.yawPeak() * 2.0F), 1.0F, MAX_STYLE_BOOST), 1.0F + this.offTargetTicks * OFF_TARGET_BOOST);
        if (f9 != 1.0F) {
            style = style.scaled(f9);
        }

        float gridStep = NeuroLimits.gridStep(NeuroCapture.sensitivity());
        float[] fallbackStep;
        if (brain != null) {
            NeuroMotor neuroMotor = this.neuroMotor;
            NeuroPolicy neuroPolicy = this.neuroPolicy;
            float errorYaw = this.neuroFeatures.errorYaw();
            float errorPitch = this.neuroFeatures.errorPitch();
            fallbackStep = neuroMotor.choose(neuroPolicy, f, pitch, errorYaw, errorPitch, f5, f6, style, gridStep, flag2, attackAura::cursorOnTarget);
        } else {
            fallbackStep = this.computeFallbackStep(f5, f6, style, gridStep);
        }

        float f11 = fallbackStep[0];
        float lastPitch = Math.clamp(pitch + fallbackStep[1], -90.0F, 90.0F);
        float lastYaw = f + f11;
        this.lastYaw = lastYaw;
        this.lastPitch = lastPitch;
        AuraRotation.rotate(lastYaw, lastPitch);
    }

    boolean allowsAttack() {
        NeuroBrain brain = NeuroStore.brain();
        if (brain == null) {
            return true;
        }

        if (this.neuroPolicy == null) {
            return true;
        }

        if (mc.player == null) {
            return true;
        }

        if (this.observedTick != mc.player.age) {
            return true;
        }

        if (mc.player.age - this.lastAttackCheckAge > 1) {
            this.heldAttackTicks = 0;
        }

        this.lastAttackCheckAge = mc.player.age;
        boolean flag2 = this.heldAttackTicks >= brain.style().maxAttackDelay() || Math.random() < this.neuroPolicy.attackProbability();
        if (flag2) {
            return flag2;
        }

        this.heldAttackTicks++;
        return flag2;
    }

    void onAttack() {
        this.justAttacked = true;
        this.heldAttackTicks = 0;
    }

    void reset() {
        this.resetTracking(Integer.MIN_VALUE, null);
        this.lastYaw = Float.NaN;
        this.lastPitch = Float.NaN;
        this.heldAttackTicks = 0;
        this.justAttacked = false;
    }

    private static float[] computeAimAngles(Box box, float f, float f2) {
        Vec3d vec = mc.player.getEyePos().add(mc.player.getVelocity().x, 0.0, mc.player.getVelocity().z);
        Vec3d center = box.getCenter();
        double x = center.x;
        double x2 = vec.x;
        double z = center.z;
        double z2 = vec.z;
        double d = x - x2;
        double d2 = z - z2;
        double d3 = Math.hypot(d, d2);
        double d4 = d3 < 0.3 ? 0.0 : box.getLengthX() * f2 / d3;
        double minY = box.minY;
        double lengthY = box.getLengthY();
        double y = vec.y;
        double d5 = d - d4 * d2;
        double d6 = d4 * d + d2;
        float f3 = d3 < 0.3 ? Float.NaN : (float)Math.toDegrees(Math.atan2(d6, d5)) - 90.0F;
        double degrees = Math.toDegrees(Math.atan2(minY + f * lengthY - y, Math.hypot(d5, d6)));
        return new float[]{f3, (float)-degrees};
    }

    private float[] computeFallbackStep(float f, float f2, NeuroBrain.Style style, float f3) {
        float lastYawStep = NeuroLimits.quantize(
            NeuroLimits.limit(
                f * 0.75F + this.neuroMotor.lastYawStep() * 0.55F,
                f,
                style.yawPeak(),
                style.yawAccel(),
                this.neuroMotor.lastYawStep(),
                this.neuroMotor.lastYawAccel()
            ),
            f3
        );
        float lastPitchStep = NeuroLimits.quantize(
            NeuroLimits.limit(
                f2 * 0.75F + this.neuroMotor.lastPitchStep() * 0.55F,
                f2,
                style.pitchPeak(),
                style.pitchAccel(),
                this.neuroMotor.lastPitchStep(),
                this.neuroMotor.lastPitchAccel()
            ),
            f3
        );
        this.neuroMotor.remember(lastYawStep, lastPitchStep);
        this.rotationSteps[0] = lastYawStep;
        this.rotationSteps[1] = lastPitchStep;
        return this.rotationSteps;
    }

    private void resetTracking(int targetId, LivingEntity entity) {
        if (this.neuroPolicy != null) {
            this.neuroPolicy.reset();
        }

        this.neuroMotor.reset();
        this.neuroFeatures.reset();
        this.offTargetTicks = 0;
        this.targetId = targetId;
        this.targetDelta = Vec3d.ZERO;
        this.lastTargetPos = entity == null ? Vec3d.ZERO : entity.getEntityPos();
    }

    private NeuroPolicy policyFor(NeuroBrain neuroBrain) {
        if (neuroBrain != this.neuroBrain) {
            this.neuroBrain = neuroBrain;
            this.neuroPolicy = new NeuroPolicy(neuroBrain);
        }

        return this.neuroPolicy;
    }

    private boolean wasRotationOverridden(float f, float f2) {
        return !Float.isNaN(this.lastYaw) && (Math.abs(NeuroFeatures.wrap(f - this.lastYaw)) > 30.0F || Math.abs(f2 - this.lastPitch) > 30.0F);
    }
}
