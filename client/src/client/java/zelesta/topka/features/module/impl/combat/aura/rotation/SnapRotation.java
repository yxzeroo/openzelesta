package zelesta.topka.features.module.impl.combat.aura.rotation;

import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import zelesta.engine.PreLaunch;
import zelesta.topka.features.module.impl.combat.AttackAura;
import zelesta.topka.features.module.impl.combat.aura.AuraRotation;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.manager.rotation.RotationComponent;

@Environment(EnvType.CLIENT)
public class SnapRotation implements AuraRotation {
    private static final long SNAP_WINDOW_MILLIS = 50L;

    private static float nativeSnapSpeed(float f) {
        return PreLaunch.invokeNativeF1(32259, f);
    }

    @Override
    public void onRotation(AttackAura attackAura, LivingEntity entity, Vec3d vec, boolean flag) {
        if (flag || attackAura.msSinceAttack() < SNAP_WINDOW_MILLIS) {
            float nativeSnapSpeed2 = nativeSnapSpeed(ThreadLocalRandom.current().nextFloat());
            RotationComponent.update(new Rotation(attackAura.aimYaw, attackAura.aimPitch), 180.0F, 180.0F, nativeSnapSpeed2, nativeSnapSpeed2, 1, 15, false);
        }
    }
}
