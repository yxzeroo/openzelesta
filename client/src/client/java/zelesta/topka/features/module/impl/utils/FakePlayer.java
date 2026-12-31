package zelesta.topka.features.module.impl.utils;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.WitherEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.CaveSpiderEntity;
import net.minecraft.entity.mob.DrownedEntity;
import net.minecraft.entity.mob.EndermiteEntity;
import net.minecraft.entity.mob.HuskEntity;
import net.minecraft.entity.mob.PhantomEntity;
import net.minecraft.entity.mob.SilverfishEntity;
import net.minecraft.entity.mob.SkeletonEntity;
import net.minecraft.entity.mob.SpiderEntity;
import net.minecraft.entity.mob.StrayEntity;
import net.minecraft.entity.mob.WitherSkeletonEntity;
import net.minecraft.entity.mob.ZoglinEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.mob.ZombieHorseEntity;
import net.minecraft.entity.mob.ZombieVillagerEntity;
import net.minecraft.entity.passive.BeeEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket.Handler;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.impl.render.TotemPop;
import zelesta.topka.inject.PlayerInteractEntityC2SPacketAccessor;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;

@ModuleInfo(
    name = "Fake Player",
    desc = "Spawns a fake test player",
    category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class FakePlayer extends Module {
    public static OtherClientPlayerEntity fakePlayer;
    private int regenerationTicks = 0;
    private long lastHitSoundMillis = 0L;

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        if (fakePlayer != null) {
            fakePlayer = null;
        }

        this.regenerationTicks = 0;
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player != null && mc.world != null && fakePlayer != null) {
            fakePlayer.setMainArm(mc.player.getMainArm());
            if (this.regenerationTicks > 0) {
                this.regenerationTicks--;
                if (this.regenerationTicks % 20 == 0) {
                    fakePlayer.setHealth(Math.min(fakePlayer.getHealth() + 1.0F, 20.0F));
                }
            }
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (mc.player != null && mc.world != null && fakePlayer != null) {
            if (!event.isSend() && event.getPacket() instanceof ExplosionS2CPacket explosionS2CPacket) {
                mc.execute(() -> {
                    if (fakePlayer != null) {
                        this.handleExplosion(explosionS2CPacket);
                    }
                });
            } else if (event.isSend()) {
                if (event.getPacket() instanceof PlayerInteractEntityC2SPacket playerInteractEntityC2SPacket
                    && ((PlayerInteractEntityC2SPacketAccessor)playerInteractEntityC2SPacket).getEntityId() == fakePlayer.getId()) {
                    event.cancel();
                    playerInteractEntityC2SPacket.handle(new Handler() {
                        @Override
                        public void attack() {
                            FakePlayer.this.attackFakePlayer();
                        }

                        @Override
                        public void interact(Hand hand) {
                        }

                        @Override
                        public void interactAt(Hand hand, Vec3d pos) {
                        }
                    });
                }
            }
        }
    }

    private void attackFakePlayer() {
        if (!(mc.player.squaredDistanceTo(fakePlayer) > 36.0)) {
            float attackCooldownProgress = mc.player.getAttackCooldownProgress(0.5F);
            boolean flag = attackCooldownProgress > 0.9F && mc.player.isCriticalHit(fakePlayer);
            float damage = this.calculateDamage(mc.player, fakePlayer, attackCooldownProgress, flag);
            long currentTimeMillis = System.currentTimeMillis();
            if (currentTimeMillis - this.lastHitSoundMillis >= 100L) {
                mc.player.playSound(flag ? SoundEvents.ENTITY_PLAYER_ATTACK_CRIT : SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 1.0F, 1.0F);
                this.lastHitSoundMillis = currentTimeMillis;
            }

            this.applyDamage(fakePlayer, damage);
        }
    }

    private float calculateDamage(PlayerEntity player, LivingEntity entity, float f, boolean flag) {
        ItemStack mainHandStack = player.getMainHandStack();
        double attributeValue = player.getAttributeValue(EntityAttributes.ATTACK_DAMAGE);
        float f2 = (float)(attributeValue * (0.2F + f * f * 0.8F));
        if (flag) {
            f2 *= 1.5F;
        }

        DynamicRegistryManager registryManager = player.getEntityWorld().getRegistryManager();
        Registry<Enchantment> orThrow = registryManager.getOrThrow(RegistryKeys.ENCHANTMENT);
        int i = orThrow.getEntry(Enchantments.SHARPNESS.getValue()).map(enchantment -> EnchantmentHelper.getLevel(enchantment, mainHandStack)).orElse(0);
        if (i > 0) {
            float f3 = 0.5F + 0.5F * i;
            f2 += f3;
        }

        int i2 = orThrow.getEntry(Enchantments.SMITE.getValue()).map(enchantment2 -> EnchantmentHelper.getLevel(enchantment2, mainHandStack)).orElse(0);
        if (i2 > 0 && this.isUndead(entity)) {
            float f4 = 2.5F * i2;
            f2 += f4;
        }

        int i3 = orThrow.getEntry(Enchantments.BANE_OF_ARTHROPODS.getValue())
            .map(enchantment3 -> EnchantmentHelper.getLevel(enchantment3, mainHandStack))
            .orElse(0);
        if (i3 > 0 && this.isArthropod(entity)) {
            float f5 = 2.5F * i3;
            f2 += f5;
        }

        return f2;
    }

    private boolean isUndead(Entity entity) {
        return entity instanceof ZombieEntity
            || entity instanceof SkeletonEntity
            || entity instanceof WitherSkeletonEntity
            || entity instanceof WitherEntity
            || entity instanceof ZoglinEntity
            || entity instanceof ZombieHorseEntity
            || entity instanceof ZombieVillagerEntity
            || entity instanceof HuskEntity
            || entity instanceof StrayEntity
            || entity instanceof DrownedEntity
            || entity instanceof PhantomEntity;
    }

    private boolean isArthropod(Entity entity) {
        return entity instanceof SpiderEntity
            || entity instanceof CaveSpiderEntity
            || entity instanceof SilverfishEntity
            || entity instanceof EndermiteEntity
            || entity instanceof BeeEntity;
    }

    private void applyDamage(OtherClientPlayerEntity otherClientPlayerEntity, float f) {
        float absorptionAmount = otherClientPlayerEntity.getAbsorptionAmount();
        if (absorptionAmount > 0.0F) {
            float f2 = Math.min(absorptionAmount, f);
            otherClientPlayerEntity.setAbsorptionAmount(absorptionAmount - f2);
            f -= f2;
        }

        if (f > 0.0F) {
            float health = otherClientPlayerEntity.getHealth();
            float health2 = Math.max(otherClientPlayerEntity.getHealth() - f, 0.5F);
            otherClientPlayerEntity.setHealth(health2);
        }

        otherClientPlayerEntity.hurtTime = 10;
        otherClientPlayerEntity.timeUntilRegen = 10;
        if (otherClientPlayerEntity.getHealth() <= 1.0F && otherClientPlayerEntity.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) {
            this.popTotem(otherClientPlayerEntity);
        }
    }

    private void popTotem(OtherClientPlayerEntity entity) {
        mc.player.playSound(SoundEvents.ITEM_TOTEM_USE, 1.0F, 1.0F);
        TotemPop totemPop = Client.get().moduleManager().get(TotemPop.class);
        if (totemPop != null) {
            totemPop.spawnGhost(entity);
        }

        mc.particleManager.addEmitter(entity, ParticleTypes.TOTEM_OF_UNDYING, 30);
        entity.clearStatusEffects();
        entity.setHealth(4.0F);
        entity.setAbsorptionAmount(12.0F);
        entity.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 900, 1));
        entity.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 100, 1));
        this.regenerationTicks = 1400;
    }

    private void handleExplosion(ExplosionS2CPacket explosionS2CPacket) {
        Vec3d center = explosionS2CPacket.center();
        double distanceTo = fakePlayer.getEntityPos().distanceTo(center);
        if (!(distanceTo > 11.0)) {
            float f = (float)((1.0 - distanceTo / 11.0) * 12.0);
            this.applyDamage(fakePlayer, f);
            mc.player.playSound(SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 0.7F, 1.0F);
        }
    }

    public void onToggled(boolean flag) {
        if (mc.player != null && mc.world != null) {
            if (!flag) {
                if (fakePlayer != null) {
                    fakePlayer.discard();
                    fakePlayer = null;
                }
            } else {
                GameProfile gameProfile = new GameProfile(UUID.fromString("32d0a964-137a-2c03-7cc9-df6700000000"), "zelesta");
                fakePlayer = new OtherClientPlayerEntity(mc.world, gameProfile);
                fakePlayer.refreshPositionAndAngles(
                    mc.player.getX(), mc.player.getY(), mc.player.getZ(), mc.player.getYaw(), mc.player.getPitch()
                );
                fakePlayer.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD));
                fakePlayer.setStackInHand(Hand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
                fakePlayer.setHealth(20.0F);
                fakePlayer.setAbsorptionAmount(0.0F);
                mc.world.addEntity(fakePlayer);
            }
        }
    }

    @Override
    public void onEnable() {
        this.onToggled(true);
        super.onEnable();
    }

    @Override
    public void onDisable() {
        this.onToggled(false);
        super.onDisable();
    }
}
