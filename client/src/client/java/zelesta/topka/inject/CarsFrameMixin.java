package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.features.module.impl.render.cars.FovEffect;

@Environment(EnvType.CLIENT)
@Mixin({GameRenderer.class})
public abstract class CarsFrameMixin {
    @Inject(
        method = {"render(Lnet/minecraft/client/render/RenderTickCounter;Z)V"},
        at = {@At("HEAD")}
    )
    private void zelesta$cars_frame(RenderTickCounter renderTickCounter, boolean flag, CallbackInfo ci) {
        FovEffect.frame();
    }

    @ModifyReturnValue(
        method = {"getFov(Lnet/minecraft/client/render/Camera;FZ)F"},
        at = {@At("RETURN")}
    )
    private float zelesta$cars_fov(float f, @Local(argsOnly = true) boolean flag) {
        return flag ? FovEffect.fov(f) : f;
    }
}
