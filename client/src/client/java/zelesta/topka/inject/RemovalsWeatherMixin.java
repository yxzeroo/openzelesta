package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.WeatherRendering;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticleEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.features.module.impl.render.Removals;

@Environment(EnvType.CLIENT)
@Mixin({WeatherRendering.class})
public class RemovalsWeatherMixin {
    @Inject(
        method = {"renderPrecipitation(Lnet/minecraft/client/render/VertexConsumerProvider;Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/client/render/state/WeatherRenderState;)V"},
        at = {@At("HEAD")},
        cancellable = true,
        require = 1
    )
    private void zelesta$hideWeather(CallbackInfo ci) {
        if (Removals.hides("Weather")) {
            ci.cancel();
        }
    }

    @WrapWithCondition(
        method = {"addParticlesAndSound(Lnet/minecraft/client/world/ClientWorld;Lnet/minecraft/client/render/Camera;ILnet/minecraft/particle/ParticlesMode;I)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/world/ClientWorld;addParticleClient(Lnet/minecraft/particle/ParticleEffect;DDDDDD)V"
        )},
        require = 1
    )
    private boolean zelesta$showWeatherParticles(
        ClientWorld clientWorld, ParticleEffect particleEffect, double d, double d2, double d3, double d4, double d5, double d6
    ) {
        return !Removals.hides("Weather particles");
    }
}
