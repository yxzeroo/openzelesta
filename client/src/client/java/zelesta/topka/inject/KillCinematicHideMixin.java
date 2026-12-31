package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zelesta.topka.features.module.impl.render.KillEffect;

@Environment(EnvType.CLIENT)
@Mixin({EntityRenderManager.class})
public class KillCinematicHideMixin {
    @Inject(
        method = {"shouldRender(Lnet/minecraft/entity/Entity;Lnet/minecraft/client/render/Frustum;DDD)Z"},
        at = {@At("HEAD")},
        cancellable = true,
        require = 1
    )
    private void zelesta$hideKillVictim(
        Entity entity, Frustum frustum, double d, double d2, double d3, CallbackInfoReturnable<Boolean> cir
    ) {
        if (KillEffect.hidesEntity(entity)) {
            cir.setReturnValue(false);
        }
    }
}
