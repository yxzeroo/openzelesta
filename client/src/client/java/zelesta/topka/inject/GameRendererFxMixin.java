package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.features.module.impl.render.KillEffect;
import zelesta.topka.features.module.impl.render.Removals;

@Environment(EnvType.CLIENT)
@Mixin({GameRenderer.class})
public class GameRendererFxMixin {
    @ModifyReturnValue(
        method = {"getFov(Lnet/minecraft/client/render/Camera;FZ)F"},
        at = {@At("RETURN")}
    )
    private float zelesta$killZoomFov(float f) {
        KillEffect killEffect = KillEffect.get();
        return killEffect != null && killEffect.isEnabled() ? f * Math.min(1.0F, killEffect.zoomFactor()) : f;
    }

    @ModifyReturnValue(
        method = {"getBasicProjectionMatrix(F)Lorg/joml/Matrix4f;"},
        at = {@At("RETURN")}
    )
    private Matrix4f zelesta$killCameraShake(Matrix4f matrix4f, float f) {
        if (matrix4f == null) {
            return matrix4f;
        } else {
            KillEffect killEffect = KillEffect.get();
            float f2 = killEffect == null ? 0.0F : killEffect.shakeDegrees();
            return f2 == 0.0F ? matrix4f : new Matrix4f(matrix4f).rotateZ((float)Math.toRadians(f2));
        }
    }

    @Inject(method = "bobView(Lnet/minecraft/client/util/math/MatrixStack;F)V", at = @At("HEAD"), cancellable = true, require = 1)
    private void zelesta$noViewBobbing(MatrixStack matrices, float f, CallbackInfo ci) {
        if (Removals.hides("View bobbing")) {
            ci.cancel();
        }
    }
}
