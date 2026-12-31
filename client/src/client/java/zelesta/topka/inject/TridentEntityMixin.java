package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.TridentEntity;
import net.minecraft.util.hit.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.other.manager.event_impl.EventTridentHit;

@Environment(EnvType.CLIENT)
@Mixin({TridentEntity.class})
public class TridentEntityMixin {
    @Inject(
        method = {"onEntityHit(Lnet/minecraft/util/hit/EntityHitResult;)V"},
        at = {@At("HEAD")}
    )
    private void zelesta$onTridentEntityHit(EntityHitResult entityHitResult, CallbackInfo ci) {
        if (entityHitResult.getEntity() instanceof LivingEntity entity) {
            new EventTridentHit((TridentEntity)(Object)this, entity).hook();
        }
    }
}
