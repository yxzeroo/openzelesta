package zelesta.topka.features.module.impl.combat.aura.rotation;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.impl.combat.AttackAura;
import zelesta.topka.features.module.impl.combat.aura.AuraRotation;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.utils.aura.BodyPointUtil;

@Environment(EnvType.CLIENT)
public class GrimSilentRotation implements AuraRotation {
    @Override
    public void onRotation(AttackAura attackAura, LivingEntity entity, Vec3d vec, boolean flag) {
    }

    @Override
    public boolean silent() {
        return true;
    }

    public Rotation movementRotation(LivingEntity entity, double d, boolean flag) {
        Vec3d eyePos = mc.player.getEyePos();
        Vec3d aimPoint = BodyPointUtil.findAimPoint(entity, entity.getEntityPos(), d, flag, Vec3d.ZERO);
        return aimPoint == null ? null : Rotation.between(eyePos, aimPoint);
    }
}
