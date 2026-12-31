package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.WrapWithCondition;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.util.collection.WeightedPool;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import zelesta.topka.features.module.impl.render.Removals;

@Environment(EnvType.CLIENT)
@Mixin({ClientPlayNetworkHandler.class})
public class ExplosionParticlesMixin {
    @WrapWithCondition(
        method = {"onExplosion(Lnet/minecraft/network/packet/s2c/play/ExplosionS2CPacket;)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/world/ClientWorld;addParticleClient(Lnet/minecraft/particle/ParticleEffect;DDDDDD)V"
        )}
    )
    private boolean zelesta$explosionParticle(
        ClientWorld clientWorld, ParticleEffect particleEffect, double d, double d2, double d3, double d4, double d5, double d6
    ) {
        return !Removals.hides("Explosions");
    }

    @WrapWithCondition(
        method = {"onExplosion(Lnet/minecraft/network/packet/s2c/play/ExplosionS2CPacket;)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/world/ClientWorld;addBlockParticleEffects(Lnet/minecraft/util/math/Vec3d;FILnet/minecraft/util/collection/WeightedPool;)V"
        )}
    )
    private boolean zelesta$explosionBlockParticles(ClientWorld clientWorld, Vec3d vec, float f, int i, WeightedPool<?> weightedPool) {
        return !Removals.hides("Explosions");
    }
}
