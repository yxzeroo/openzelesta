package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zelesta.topka.features.module.impl.render.cars.SpecHelper;

@Environment(EnvType.CLIENT)
@Mixin({ClientPlayerEntity.class})
public abstract class CarsPlayerMixin {
    @Inject(
        method = {"applyMovementSpeedFactors(Lnet/minecraft/util/math/Vec2f;)Lnet/minecraft/util/math/Vec2f;"},
        at = {@At("RETURN")},
        cancellable = true
    )
    private void zelesta$cars_driveHeading(Vec2f vec2f, CallbackInfoReturnable<Vec2f> cir) {
        if (SpecHelper.driving()) {
            cir.setReturnValue(SpecHelper.drivingInput(cir.getReturnValue()));
        }
    }
}
