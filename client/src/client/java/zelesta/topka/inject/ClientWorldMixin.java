package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.client.world.ClientWorld.Properties;
import net.minecraft.entity.Entity;
import net.minecraft.entity.Entity.RemovalReason;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.collection.WeightedPool;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World.ExplosionSourceType;
import net.minecraft.world.explosion.ExplosionBehavior;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.features.module.impl.combat.PearlFeint;
import zelesta.topka.features.module.impl.render.EndCrystals;
import zelesta.topka.features.module.impl.render.ExplosionWave;
import zelesta.topka.features.module.impl.render.HitSound;
import zelesta.topka.features.module.impl.render.PotionEffects;
import zelesta.topka.features.module.impl.render.Removals;
import zelesta.topka.other.manager.event_impl.ClientBlockChangeEvent;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;

@Environment(EnvType.CLIENT)
@Mixin({ClientWorld.class})
public class ClientWorldMixin {
    @Shadow
    @Final
    private Properties clientWorldProperties;

    @Inject(
        method = {"addBlockBreakParticles(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;)V", "spawnBlockBreakingParticle(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/math/Direction;)V"},
        at = {@At("HEAD")},
        cancellable = true,
        require = 2
    )
    private void zelesta$hideBreakParticles(CallbackInfo ci) {
        if (Removals.hides("Break particles")) {
            ci.cancel();
        }
    }

    @Inject(
        method = {"<init>(Lnet/minecraft/client/network/ClientPlayNetworkHandler;Lnet/minecraft/client/world/ClientWorld$Properties;Lnet/minecraft/registry/RegistryKey;Lnet/minecraft/registry/entry/RegistryEntry;IILnet/minecraft/client/render/WorldRenderer;ZJI)V"},
        at = {@At("RETURN")}
    )
    public void initHook(CallbackInfo ci) {
        new WorldLoadEvent().hook();
    }

    @Inject(
        method = {"updateListeners(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;Lnet/minecraft/block/BlockState;I)V"},
        at = {@At("HEAD")},
        require = 1
    )
    private void zelesta$publishBlockChange(BlockPos pos, BlockState state, BlockState after, int i, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (state != after && client.world == (Object)this && client.isOnThread()) {
            new ClientBlockChangeEvent(pos, state, after).hook();
        }
    }

    @Inject(method = "addEntity(Lnet/minecraft/entity/Entity;)V", at = @At("RETURN"), require = 1)
    private void zelesta$trackPearl(Entity entity, CallbackInfo ci) {
        if (entity instanceof EnderPearlEntity enderPearlEntity) {
            PearlFeint pearlFeint = PearlFeint.get();
            if (pearlFeint != null && pearlFeint.isEnabled()) {
                pearlFeint.observeSpawn(enderPearlEntity);
            }
        }
    }

    @ModifyVariable(
        method = {"playSound(DDDLnet/minecraft/sound/SoundEvent;Lnet/minecraft/sound/SoundCategory;FFZJ)V"},
        at = @At("HEAD"),
        argsOnly = true,
        ordinal = 0
    )
    private float zelesta$modifyHitSoundVolume(float f, double d, double d2, double d3, SoundEvent soundEvent) {
        HitSound hitSound = HitSound.get();
        if (hitSound != null && hitSound.isEnabled()) {
            boolean flag = soundEvent == SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP
                || soundEvent == SoundEvents.ENTITY_PLAYER_ATTACK_CRIT
                || soundEvent == SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK
                || soundEvent == SoundEvents.ENTITY_PLAYER_ATTACK_STRONG;
            if (flag && hitSound.suppressVanilla.getValue()) {
                return 0.0F;
            } else if (soundEvent == SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP) {
                return f * hitSound.sweepVolume.getValue();
            } else if (soundEvent == SoundEvents.ENTITY_PLAYER_ATTACK_CRIT) {
                return f * hitSound.critVolume.getValue();
            } else {
                return soundEvent == SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK ? f * hitSound.knockbackVolume.getValue() : f;
            }
        } else {
            return f;
        }
    }

    @Inject(
        method = {"removeEntity(ILnet/minecraft/entity/Entity$RemovalReason;)V"},
        at = {@At("HEAD")}
    )
    private void zelesta$onRemoveEntity(int i, RemovalReason removalReason, CallbackInfo ci) {
        EndCrystals endCrystals = EndCrystals.get();
        if (endCrystals != null && endCrystals.isEnabled()) {
            endCrystals.checkRemovedEntity(i);
        }
    }

    @Inject(method = "syncWorldEvent(Lnet/minecraft/entity/Entity;ILnet/minecraft/util/math/BlockPos;I)V", at = @At("HEAD"), require = 1)
    private void zelesta$onPotionSplash(Entity entity, int i, BlockPos vec, int i2, CallbackInfo ci) {
        if (i == 2002 || i == 2007) {
            PotionEffects potionEffects = PotionEffects.get();
            if (potionEffects != null && potionEffects.isEnabled()) {
                potionEffects.onPotionSplash(vec, i2);
            }
        }
    }

    @Inject(
        method = {"disconnect(Lnet/minecraft/text/Text;)V"},
        at = {@At("HEAD")}
    )
    private void zelesta$onDisconnect(Text text, CallbackInfo ci) {
        EndCrystals endCrystals = EndCrystals.get();
        if (endCrystals != null) {
            endCrystals.clearTracking();
        }
    }

    @Inject(
        method = {"createExplosion(Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/damage/DamageSource;Lnet/minecraft/world/explosion/ExplosionBehavior;DDDFZLnet/minecraft/world/World$ExplosionSourceType;Lnet/minecraft/particle/ParticleEffect;Lnet/minecraft/particle/ParticleEffect;Lnet/minecraft/util/collection/WeightedPool;Lnet/minecraft/registry/entry/RegistryEntry;)V"},
        at = {@At("HEAD")}
    )
    private void zelesta$onClientExplosion(
        Entity entity,
        DamageSource damageSource,
        ExplosionBehavior explosionBehavior,
        double d,
        double d2,
        double d3,
        float f,
        boolean flag,
        ExplosionSourceType explosionSourceType,
        ParticleEffect particleEffect,
        ParticleEffect particleEffect2,
        WeightedPool<?> weightedPool,
        RegistryEntry<SoundEvent> registryEntry,
        CallbackInfo ci
    ) {
        ExplosionWave explosionWave = ExplosionWave.get();
        if (explosionWave != null && explosionWave.isEnabled()) {
            if (entity != null) {
                explosionWave.onExplosion(d, d2, d3, f);
            }
        }
    }
}
