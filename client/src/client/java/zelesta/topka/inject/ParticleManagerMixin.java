package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.particle.ParticleManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.features.module.impl.render.Removals;
import zelesta.topka.features.module.impl.utils.FpsOptimizer;

@Environment(EnvType.CLIENT)
@Mixin({ParticleManager.class})
public class ParticleManagerMixin {
    @Inject(
        method = {"addToBatch(Lnet/minecraft/client/render/SubmittableBatch;Lnet/minecraft/client/render/Frustum;Lnet/minecraft/client/render/Camera;F)V"},
        at = {@At("HEAD")},
        cancellable = true,
        require = 1
    )
    private void zelesta$hideParticles(CallbackInfo ci) {
        if (Removals.hides("All particles") || FpsOptimizer.shouldHideParticles()) {
            ci.cancel();
        }
    }
}
