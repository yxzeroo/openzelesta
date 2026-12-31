package zelesta.topka.features.module.impl.combat.aura;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.impl.combat.AttackAura;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.manager.rotation.RotationComponent;
import zelesta.topka.other.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public interface AuraRotation extends IMinecraft {
    int AURA_PRIORITY = 15;

    void onRotation(AttackAura attackAura, LivingEntity entity, Vec3d vec, boolean flag);

    default boolean allowsAttack(AttackAura attackAura, LivingEntity entity) {
        return true;
    }

    default boolean canHit(AttackAura attackAura) {
        return true;
    }

    default boolean silent() {
        return false;
    }

    default void beforeAttack(AttackAura attackAura) {
    }

    default void afterAttack(AttackAura attackAura) {
    }

    default void onAttack() {
    }

    default void onFrame(AttackAura attackAura, LivingEntity entity) {
    }

    default void onIdle(AttackAura attackAura) {
    }

    default boolean consumeExtraAttack() {
        return false;
    }

    default void reset() {
    }

    static void rotate(float f, float f2) {
        rotate(f, f2, 1);
    }

    static void rotate(float yaw, float value, int i) {
        RotationComponent.update(new Rotation(yaw, MathHelper.clamp(value, -90.0F, 90.0F)), 180.0F, 180.0F, 45.0F, 45.0F, i, 15, false);
    }

    static void rotate(float yaw, float value, float f2, float f3, float f4) {
        RotationComponent.update(new Rotation(yaw, MathHelper.clamp(value, -90.0F, 90.0F)), f2, f3, f4, f4, 1, 15, false);
    }
}
