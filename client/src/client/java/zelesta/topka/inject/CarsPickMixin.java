package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import zelesta.topka.features.module.impl.render.cars.PickHelper;

@Environment(EnvType.CLIENT)
@Mixin({GameRenderer.class})
public abstract class CarsPickMixin {
    @WrapOperation(
        method = {"updateCrosshairTarget(F)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/network/ClientPlayerEntity;getCrosshairTarget(FLnet/minecraft/entity/Entity;)Lnet/minecraft/util/hit/HitResult;"
        )}
    )
    private HitResult zelesta$cars_pickFromDriver(ClientPlayerEntity player, float delta, Entity entity, Operation<HitResult> original) {
        return PickHelper.pick(entity, delta, () -> original.call(player, delta, entity));
    }
}
