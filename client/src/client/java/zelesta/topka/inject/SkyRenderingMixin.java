package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.SkyRendering;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.world.MoonPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.features.module.impl.render.ShaderSky;

@Environment(EnvType.CLIENT)
@Mixin({SkyRendering.class})
public class SkyRenderingMixin {
    @Inject(method = "renderSkyDark()V", at = @At("HEAD"), cancellable = true)
    private void cvCancelDarkDisc(CallbackInfo ci) {
        if (ShaderSky.replacesVanilla()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderTopSky(I)V", at = @At("HEAD"), cancellable = true)
    private void cvCancelTopSky(int i, CallbackInfo ci) {
        if (ShaderSky.replacesVanilla()) {
            ci.cancel();
        }
    }

    @Inject(
        method = {"renderCelestialBodies(Lnet/minecraft/client/util/math/MatrixStack;FFFLnet/minecraft/world/MoonPhase;FF)V"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void cvCancelCelestialBodies(
        MatrixStack matrices, float f, float f2, float f3, MoonPhase moonPhase, float f4, float f5, CallbackInfo ci
    ) {
        if (ShaderSky.replacesVanilla()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderGlowingSky(Lnet/minecraft/client/util/math/MatrixStack;FI)V", at = @At("HEAD"), cancellable = true)
    private void cvCancelGlowingSky(MatrixStack matrices, float f, int i, CallbackInfo ci) {
        if (ShaderSky.replacesVanilla()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderEndSky()V", at = @At("HEAD"), cancellable = true)
    private void cvCancelEndSky(CallbackInfo ci) {
        if (ShaderSky.replacesVanilla()) {
            ci.cancel();
        }
    }
}
