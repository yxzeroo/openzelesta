package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zelesta.topka.features.module.impl.render.cars.PickHelper;

@Environment(EnvType.CLIENT)
@Mixin({Entity.class})
public abstract class CarsEntityViewMixin {
    @Inject(method = "getRotationVec(F)Lnet/minecraft/util/math/Vec3d;", at = @At("HEAD"), cancellable = true)
    private void zelesta$cars_driverView(float f, CallbackInfoReturnable<Vec3d> cir) {
        Entity thisValue = (Entity)(Object)this;
        if (PickHelper.applies(thisValue)) {
            cir.setReturnValue(PickHelper.view(thisValue));
        }
    }

    @Inject(method = "getHeadRotationVector()Lnet/minecraft/util/math/Vec3d;", at = @At("HEAD"), cancellable = true)
    private void zelesta$cars_driverHeadView(CallbackInfoReturnable<Vec3d> cir) {
        Entity thisValue = (Entity)(Object)this;
        if (PickHelper.applies(thisValue)) {
            cir.setReturnValue(PickHelper.view(thisValue));
        }
    }

    @Inject(method = "getCameraPosVec(F)Lnet/minecraft/util/math/Vec3d;", at = @At("RETURN"), cancellable = true)
    private void zelesta$cars_driverEye(float f, CallbackInfoReturnable<Vec3d> cir) {
        Entity thisValue = (Entity)(Object)this;
        if (PickHelper.applies(thisValue)) {
            cir.setReturnValue(PickHelper.eye(thisValue, cir.getReturnValue()));
        }
    }

    @Inject(method = "getEyePos()Lnet/minecraft/util/math/Vec3d;", at = @At("RETURN"), cancellable = true)
    private void zelesta$cars_driverEyeNow(CallbackInfoReturnable<Vec3d> cir) {
        Entity thisValue = (Entity)(Object)this;
        if (PickHelper.applies(thisValue)) {
            cir.setReturnValue(PickHelper.eye(thisValue, cir.getReturnValue()));
        }
    }
}
