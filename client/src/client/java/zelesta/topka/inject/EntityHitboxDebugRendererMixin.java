package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.debug.EntityHitboxDebugRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import zelesta.topka.features.module.impl.movement.Speed;

@Environment(EnvType.CLIENT)
@Mixin({EntityHitboxDebugRenderer.class})
public abstract class EntityHitboxDebugRendererMixin {
    @ModifyExpressionValue(
        method = {"drawHitbox(Lnet/minecraft/entity/Entity;FZ)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/entity/Entity;getLerpedPos(F)Lnet/minecraft/util/math/Vec3d;"
        )},
        require = 1
    )
    private Vec3d moveClientHitbox(Vec3d vec, Entity entity, float f, boolean flag) {
        if (flag) {
            return vec;
        } else {
            double y = Speed.tpAuraRenderY(entity, vec.y);
            return y == vec.y ? vec : new Vec3d(vec.x, y, vec.z);
        }
    }
}
