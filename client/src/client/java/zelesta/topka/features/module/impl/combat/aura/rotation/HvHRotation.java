package zelesta.topka.features.module.impl.combat.aura.rotation;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import zelesta.engine.PreLaunch;
import zelesta.topka.features.module.impl.combat.AttackAura;
import zelesta.topka.features.module.impl.combat.aura.AuraRotation;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.manager.rotation.RotationComponent;
import zelesta.topka.other.utils.aura.BodyPointUtil;
import zelesta.topka.other.utils.aura.CombatUtil;

@Environment(EnvType.CLIENT)
public class HvHRotation implements AuraRotation {
    private static final int GROUND_PRIORITY = 15;
    private static final int GLIDE_PRIORITY = 17;
    private static final float MAX_TURN_SPEED = 180.0F;
    private static final double EDGE_INSET = 0.04;
    private static final double CENTER_INSET = 0.2;

    @Override
    public void onRotation(AttackAura attackAura, LivingEntity entity, Vec3d vec, boolean flag) {
        this.aim(attackAura, entity, mc.player.isGliding() ? attackAura.aimEye : mc.player.getEyePos());
    }

    public void aim(AttackAura attackAura, LivingEntity entity, Vec3d pos) {
        int i = mc.player.isGliding() ? GLIDE_PRIORITY : GROUND_PRIORITY;
        Rotation rotation = new Rotation(attackAura.aimYaw, attackAura.aimPitch);
        double floatValue = attackAura.range.getValue().floatValue();
        boolean throughWalls = attackAura.throughWalls.getValue();
        Box boundingBox = entity.getBoundingBox();
        if (!mc.player.isGliding()) {
            Rotation rotation2 = rotationToInsetBox(pos, boundingBox, 0.2, rotation);
            rotation = BodyPointUtil.hits(pos, entity, rotation2.yaw, rotation2.pitch, floatValue, throughWalls) ? rotation2 : rotationToInsetBox(pos, boundingBox, 0.04, rotation);
        }

        if (!throughWalls && boundingBox.squaredMagnitude(pos) <= floatValue * floatValue && !BodyPointUtil.hits(pos, entity, rotation.yaw, rotation.pitch, floatValue, false)) {
            Rotation rotation3 = BodyPointUtil.nearestHitRotation(entity, pos, rotation.yaw, rotation.pitch, floatValue, false, 0.04);
            if (rotation3 != null) {
                rotation = rotation3;
            }
        }

        attackAura.aimYaw = rotation.yaw;
        attackAura.aimPitch = rotation.pitch;
        RotationComponent.update(rotation, 180.0F, 180.0F, 180.0F, 180.0F, 1, i, false);
    }

    private static float nativeInset(float f) {
        return PreLaunch.invokeNativeF1(32258, f);
    }

    private static Rotation rotationToInsetBox(Vec3d vec, Box box, double d, Rotation rotation) {
        Box box2 = d == 0.2
            ? box.expand(
                -Math.min(d, box.getLengthX() / 3.0),
                -Math.min(d, box.getLengthY() / 4.0),
                -Math.min(d, box.getLengthZ() / 3.0)
            )
            : box.expand(
                -nativeInset((float)box.getLengthX()),
                -nativeInset((float)box.getLengthY()),
                -nativeInset((float)box.getLengthZ())
            );
        Vec3d closestVec = CombatUtil.getClosestVec(vec, box2);
        return closestVec.squaredDistanceTo(vec) > 1.0E-6 ? Rotation.between(vec, closestVec) : rotation;
    }
}
