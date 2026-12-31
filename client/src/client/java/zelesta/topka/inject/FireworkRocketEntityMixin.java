package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import zelesta.topka.features.module.impl.combat.MaceElytraTarget;
import zelesta.topka.features.module.impl.movement.ElytraBoost;
import zelesta.topka.features.module.impl.movement.SuperFirework;

@Environment(EnvType.CLIENT)
@Mixin({FireworkRocketEntity.class})
public class FireworkRocketEntityMixin {
    @Shadow
    private LivingEntity shooter;

    @Redirect(
        method = "tick()V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/Vec3d;add(DDD)Lnet/minecraft/util/math/Vec3d;", ordinal = 0)
    )
    private Vec3d zelesta$boostFirework(Vec3d vec, double x, double y, double z) {
        Vec3d rocketVelocity = vec.add(x, y, z);
        if (this.shooter != null && this.shooter == MinecraftClient.getInstance().player) {
            ElytraBoost elytraBoost = ElytraBoost.get();
            MaceElytraTarget maceElytraTarget = MaceElytraTarget.get();
            if (maceElytraTarget != null && maceElytraTarget.controlsBoost()) {
                rocketVelocity = maceElytraTarget.rocketVelocity(vec);
            } else if (elytraBoost != null && elytraBoost.isEnabled()) {
                rocketVelocity = elytraBoost.getFireworkBoost(rocketVelocity);
            }

            SuperFirework superFirework = SuperFirework.get();
            if (superFirework != null && superFirework.isEnabled()) {
                rocketVelocity = superFirework.limitFireworkBoost(rocketVelocity);
            }

            return rocketVelocity;
        } else {
            return rocketVelocity;
        }
    }
}
