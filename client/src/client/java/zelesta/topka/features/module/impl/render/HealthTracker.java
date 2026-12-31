package zelesta.topka.features.module.impl.render;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.ConsumableComponent;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.DamageUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.thrown.PotionEntity;
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.consume.ApplyEffectsConsumeEffect;
import net.minecraft.item.consume.ClearAllEffectsConsumeEffect;
import net.minecraft.item.consume.ConsumeEffect;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.EntityAnimationS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityDamageS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.network.packet.s2c.play.WorldEventS2CPacket;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.explosion.ExplosionImpl;

@Environment(EnvType.CLIENT)
final class HealthTracker {
    private static final MinecraftClient MINECRAFT_CLIENT = MinecraftClient.getInstance();
    private static final int SWING_ANIMATION_ID = 0;
    private static final int CRIT_ANIMATION_ID = 4;
    private static final int SPLASH_POTION_EVENT = 2002;
    private static final int INSTANT_SPLASH_POTION_EVENT = 2007;
    private final Map<Integer, PlayerState> playerStates = new HashMap<>();
    private final Map<Integer, TrackedProjectile> projectiles = new HashMap<>();
    private final Queue<Object> pendingEvents = new ConcurrentLinkedQueue<>();
    private long tickCounter;
    private OwnHit ownHit;

    void clear() {
        this.playerStates.clear();
        this.projectiles.clear();
        this.pendingEvents.clear();
        this.ownHit = null;
    }

    float[] get(LivingEntity entity) {
        PlayerState helper = this.playerStates.get(entity.getId());
        return helper != null && !helper.trusted ? new float[]{helper.hp, helper.abs} : null;
    }

    void onPacket(Packet<?> packet) {
        if (packet instanceof EntityDamageS2CPacket entityDamageS2CPacket) {
            this.pendingEvents
                .add(
                    new Spot(
                        entityDamageS2CPacket.entityId(), entityDamageS2CPacket.sourceType(), entityDamageS2CPacket.sourceCauseId(), entityDamageS2CPacket.sourceDirectId(), entityDamageS2CPacket.sourcePosition()
                    )
                );
        } else if (packet instanceof EntityAnimationS2CPacket entityAnimationS2CPacket) {
            this.pendingEvents.add(new EntityAnimation(entityAnimationS2CPacket.getEntityId(), entityAnimationS2CPacket.getAnimationId()));
        } else if (packet instanceof EntityStatusS2CPacket entityStatusS2CPacket && entityStatusS2CPacket.getStatus() == 35 && MINECRAFT_CLIENT.world != null) {
            Entity entity = entityStatusS2CPacket.getEntity(MINECRAFT_CLIENT.world);
            if (entity != null) {
                this.pendingEvents.add(new TotemPop(entity.getId()));
            }
        } else if (packet instanceof WorldEventS2CPacket worldEventS2CPacket && (worldEventS2CPacket.getEventId() == SPLASH_POTION_EVENT || worldEventS2CPacket.getEventId() == INSTANT_SPLASH_POTION_EVENT)) {
            this.pendingEvents.add(new PotionSplash(Vec3d.ofCenter(worldEventS2CPacket.getPos())));
        }
    }

    void onOwnAttack(LivingEntity entity) {
        if (MINECRAFT_CLIENT.player != null) {
            float attackCooldownProgress = MINECRAFT_CLIENT.player.getAttackCooldownProgress(0.5F);
            boolean flag = attackCooldownProgress > 0.9F
                && MINECRAFT_CLIENT.player.fallDistance > 0.0
                && !MINECRAFT_CLIENT.player.isOnGround()
                && !MINECRAFT_CLIENT.player.isClimbing()
                && !MINECRAFT_CLIENT.player.isTouchingWater()
                && !MINECRAFT_CLIENT.player.hasVehicle()
                && !MINECRAFT_CLIENT.player.isSprinting();
            ItemStack mainHandStack = MINECRAFT_CLIENT.player.getMainHandStack();
            float attributeValue = (float)MINECRAFT_CLIENT.player.getAttributeValue(EntityAttributes.ATTACK_DAMAGE);
            float raw = meleeDamage(attributeValue, mainHandStack, attackCooldownProgress, flag) + maceBonusDamage(mainHandStack, (float)MINECRAFT_CLIENT.player.fallDistance);
            this.ownHit = new OwnHit(entity.getId(), raw, this.tickCounter);
        }
    }

    void tick(Iterable<? extends PlayerEntity> iterable) {
        if (MINECRAFT_CLIENT.world != null && MINECRAFT_CLIENT.player != null) {
            this.tickCounter++;
            this.trackWorldEntities();
            Set<Integer> set = new HashSet<>();

            for (PlayerEntity player : iterable) {
                if (player != MINECRAFT_CLIENT.player) {
                    set.add(player.getId());
                    PlayerState ifAbsent = this.playerStates.computeIfAbsent(player.getId(), i -> {
                        PlayerState helper = new PlayerState();
                        helper.hp = player.getHealth();
                        helper.abs = player.getAbsorptionAmount();
                        helper.peakY = player.getY();
                        helper.prevX = player.getX();
                        helper.prevZ = player.getZ();
                        return helper;
                    });
                    this.syncServerHealth(player, ifAbsent);
                }
            }

            this.playerStates.keySet().retainAll(set);
            this.processEvents();

            for (PlayerEntity player2 : iterable) {
                PlayerState playerState = this.playerStates.get(player2.getId());
                if (playerState != null) {
                    this.simulateTick(player2, playerState);
                }
            }
        }
    }

    private void syncServerHealth(PlayerEntity player, PlayerState helper) {
        float health = player.getHealth();
        if (helper.lastServerHp >= 0.0F && health != helper.lastServerHp || health > 0.0F && health < player.getMaxHealth() - 0.01F) {
            helper.trusted = true;
        }

        helper.lastServerHp = health;
        float absorptionAmount = player.getAbsorptionAmount();
        if (helper.lastServerAbs >= 0.0F && absorptionAmount != helper.lastServerAbs) {
            helper.absTrusted = true;
        }

        helper.lastServerAbs = absorptionAmount;
        if (helper.absTrusted) {
            helper.abs = absorptionAmount;
        }
    }

    private void trackWorldEntities() {
        for (Entity entity : MINECRAFT_CLIENT.world.getEntities()) {
            if (entity instanceof EndCrystalEntity
                || entity instanceof TntEntity
                || entity instanceof TntMinecartEntity
                || entity instanceof CreeperEntity
                || entity instanceof PersistentProjectileEntity
                || entity instanceof PotionEntity) {
                this.projectiles.put(entity.getId(), new TrackedProjectile(entity, entity.getEntityPos(), entity.getVelocity(), this.tickCounter));
            }
        }

        this.projectiles.values().removeIf(spot -> this.tickCounter - spot.seen() > 10L);
    }

    private void processEvents() {
        Set<Integer> set = new HashSet<>();

        for (Object pendingEvent : this.pendingEvents) {
            if (pendingEvent instanceof EntityAnimation data2 && data2.id() == 4) {
                set.add(data2.entity());
            }
        }

        Iterator<Object> iterator = this.pendingEvents.iterator();

        while (iterator.hasNext()) {
            Object object2 = iterator.next();
            iterator.remove();
            if (object2 instanceof Spot spot) {
                this.applyDamage(spot, set.contains(spot.target()));
            } else if (object2 instanceof EntityAnimation data22 && data22.id() == 0) {
                PlayerState helper = this.playerStates.get(data22.entity());
                if (helper != null) {
                    helper.lastSwing = this.tickCounter;
                }
            } else if (object2 instanceof TotemPop data) {
                this.applyTotemPop(data.entity());
            } else if (object2 instanceof PotionSplash spot2) {
                this.applyPotionSplash(spot2.pos());
            }
        }
    }

    private void applyDamage(Spot spot, boolean flag) {
        PlayerState helper = this.playerStates.get(spot.target());
        if (helper != null && MINECRAFT_CLIENT.world.getEntityById(spot.target()) instanceof PlayerEntity player) {
            Entity attacker = spot.cause() >= 0 ? MINECRAFT_CLIENT.world.getEntityById(spot.cause()) : null;
            TrackedProjectile projectile = this.projectiles.get(spot.direct());
            Entity source = projectile != null ? projectile.entity() : (spot.direct() >= 0 ? MINECRAFT_CLIENT.world.getEntityById(spot.direct()) : null);
            DamageSource damageSource = new DamageSource(spot.type(), source, attacker);
            float damageAmount = this.rawDamage(spot, helper, player, attacker, projectile, flag);
            float f2 = this.reduceDamage(player, helper, damageSource, damageAmount);
            this.subtractHealth(helper, f2);
            this.addExhaustion(helper, 0.1F);
        }
    }

    private float rawDamage(
        Spot spot, PlayerState helper, PlayerEntity player, Entity entity, TrackedProjectile spot3, boolean flag
    ) {
        RegistryEntry<DamageType> type = spot.type();
        OwnHit ownHit = this.ownHit;
        if (entity == MINECRAFT_CLIENT.player && ownHit != null && ownHit.target() == spot.target() && this.tickCounter - ownHit.at() <= 6L) {
            this.ownHit = null;
            return ownHit.raw();
        } else if (!type.matchesKey(DamageTypes.PLAYER_ATTACK) && !type.matchesKey(DamageTypes.MACE_SMASH)) {
            if (type.isIn(DamageTypeTags.IS_EXPLOSION)) {
                return this.explosionDamage(player, spot, spot3);
            } else if (type.isIn(DamageTypeTags.IS_FALL)) {
                return Math.max(1.0F, (float)MathHelper.ceil(this.fallDistanceOf(player, helper) - 3.0));
            } else if (type.matchesKey(DamageTypes.TRIDENT)) {
                return 8.0F;
            } else if (type.isIn(DamageTypeTags.IS_PROJECTILE)) {
                if (spot3 != null && spot3.entity() instanceof PersistentProjectileEntity persistentProjectileEntity) {
                    float f = 2.0F;
                    if (entity instanceof LivingEntity entity2) {
                        int i = enchantmentLevel(entity2.getMainHandStack(), "power");
                        if (i > 0) {
                            f += 0.5F * i + 0.5F;
                        }
                    }

                    float f2 = MathHelper.ceil(MathHelper.clamp(spot3.velocity().length() * f, 0.0, 2.147483647E9));
                    return persistentProjectileEntity.isCritical() ? f2 + (f2 / 2.0F + 2.0F) / 2.0F : f2;
                } else {
                    return 4.0F;
                }
            } else if (type.matchesKey(DamageTypes.INDIRECT_MAGIC) && spot3 != null && spot3.entity() instanceof PotionEntity potionEntity) {
                float f3 = splashIntensity(spot3.pos(), player);
                float[] floats = new float[]{0.0F};
                PotionContentsComponent potionContentsComponent = potionEntity.getStack().get(DataComponentTypes.POTION_CONTENTS);
                if (potionContentsComponent != null) {
                    potionContentsComponent.getEffects().forEach(statusEffectInstance -> {
                        if (statusEffectInstance.getEffectType().equals(StatusEffects.INSTANT_DAMAGE)) {
                            floats[0] += (int)(f3 * (6 << statusEffectInstance.getAmplifier()) + 0.5);
                        }
                    });
                }

                return floats[0];
            } else if (type.matchesKey(DamageTypes.LAVA)) {
                return 4.0F;
            } else if (type.matchesKey(DamageTypes.MOB_ATTACK)) {
                return 3.0F;
            } else if (type.matchesKey(DamageTypes.THORNS) || type.matchesKey(DamageTypes.DROWN)) {
                return 2.0F;
            } else if (type.matchesKey(DamageTypes.CRAMMING)) {
                return 6.0F;
            } else {
                return type.matchesKey(DamageTypes.FIREWORKS) ? 5.0F : 1.0F;
            }
        } else if (entity instanceof PlayerEntity player2) {
            PlayerState playerState = this.playerStates.get(player2.getId());
            ItemStack mainHandStack = player2.getMainHandStack();
            AttributeModifiersComponent attributeModifiersComponent = mainHandStack.getOrDefault(
                DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT
            );
            float f4 = (float)attributeModifiersComponent.applyOperations(EntityAttributes.ATTACK_DAMAGE, 1.0, EquipmentSlot.MAINHAND) + strengthBonus(playerState);
            float f5 = 1.0F;
            if (playerState != null && playerState.lastSwing != Long.MIN_VALUE) {
                float f6 = 20.0F / (float)attributeModifiersComponent.applyOperations(EntityAttributes.ATTACK_SPEED, 4.0, EquipmentSlot.MAINHAND);
                f5 = MathHelper.clamp(((float)(this.tickCounter - playerState.lastSwing) + 0.5F) / f6, 0.2F, 1.0F);
            }

            if (flag) {
                f5 = Math.max(f5, 0.95F);
            }

            float f7 = playerState == null ? 0.0F : (float)this.fallDistanceOf(player2, playerState);
            return meleeDamage(f4, mainHandStack, f5, flag) + (type.matchesKey(DamageTypes.MACE_SMASH) ? maceBonusDamage(mainHandStack, f7) : 0.0F);
        } else {
            return 4.0F;
        }
    }

    private float explosionDamage(PlayerEntity entity, Spot spot, TrackedProjectile spot3) {
        Vec3d vector = spot.pos().orElse(spot3 != null ? spot3.pos() : null);
        if (vector == null) {
            return 6.0F;
        } else {
            float f = 5.0F;
            if (spot3 != null) {
                Entity entity2 = spot3.entity();
                f = entity2 instanceof EndCrystalEntity
                    ? 6.0F
                    : (
                        entity2 instanceof TntEntity || entity2 instanceof TntMinecartEntity
                            ? 4.0F
                            : (entity2 instanceof CreeperEntity creeperEntity ? (creeperEntity.isCharged() ? 6.0F : 3.0F) : 5.0F)
                    );
            }

            float f2 = f * 2.0F;
            double d = Math.sqrt(entity.squaredDistanceTo(vector)) / f2;
            if (d > 1.0) {
                return 1.0F;
            } else {
                double d2 = (1.0 - d) * ExplosionImpl.calculateReceivedDamage(vector, entity);
                return (float)((d2 * d2 + d2) / 2.0 * 7.0 * f2 + 1.0);
            }
        }
    }

    private float reduceDamage(PlayerEntity armorWearer, PlayerState helper, DamageSource damageSource, float damageAmount) {
        if (damageSource.isScaledWithDifficulty()) {
            damageAmount = switch (MINECRAFT_CLIENT.world.getDifficulty()) {
                case PEACEFUL -> 0.0F;
                case EASY -> Math.min(damageAmount / 2.0F + 1.0F, damageAmount);
                case HARD -> damageAmount * 1.5F;
                default -> damageAmount;
            };
        }

        if (damageSource.isIn(DamageTypeTags.IS_FIRE) && helper.effects.containsKey(StatusEffects.FIRE_RESISTANCE)) {
            return 0.0F;
        } else {
            if (!damageSource.isIn(DamageTypeTags.BYPASSES_ARMOR)) {
                damageAmount = DamageUtil.getDamageLeft(
                    armorWearer, damageAmount, damageSource, armorWearer.getArmor(), (float)armorWearer.getAttributeValue(EntityAttributes.ARMOR_TOUGHNESS)
                );
            }

            int[] effect = helper.effects.get(StatusEffects.RESISTANCE);
            if (effect != null && !damageSource.isIn(DamageTypeTags.BYPASSES_RESISTANCE)) {
                damageAmount *= Math.max(0.0F, 1.0F - 0.2F * (effect[0] + 1));
            }

            if (!damageSource.isIn(DamageTypeTags.BYPASSES_ENCHANTMENTS)) {
                int i = 0;

                for (EquipmentSlot slot : new EquipmentSlot[]{
                    EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
                }) {
                    ItemStack equippedStack = armorWearer.getEquippedStack(slot);
                    i += enchantmentLevel(equippedStack, "protection");
                    if (damageSource.isIn(DamageTypeTags.IS_FIRE)) {
                        i += 2 * enchantmentLevel(equippedStack, "fire_protection");
                    }

                    if (damageSource.isIn(DamageTypeTags.IS_EXPLOSION)) {
                        i += 2 * enchantmentLevel(equippedStack, "blast_protection");
                    }

                    if (damageSource.isIn(DamageTypeTags.IS_PROJECTILE)) {
                        i += 2 * enchantmentLevel(equippedStack, "projectile_protection");
                    }

                    if (damageSource.isIn(DamageTypeTags.IS_FALL)) {
                        i += 3 * enchantmentLevel(equippedStack, "feather_falling");
                    }
                }

                damageAmount *= 1.0F - Math.min(i, 20) / 25.0F;
            }

            return Math.max(0.0F, damageAmount);
        }
    }

    private void subtractHealth(PlayerState helper, float f) {
        float f2 = Math.min(helper.abs, f);
        helper.abs -= f2;
        helper.hp = Math.max(0.5F, helper.hp - (f - f2));
    }

    private void applyTotemPop(int i) {
        PlayerState helper = this.playerStates.get(i);
        if (helper != null) {
            helper.hp = 1.0F;
            helper.effects.clear();
            helper.abs = 0.0F;
            this.addEffect(helper, StatusEffects.REGENERATION, 1, 900);
            this.addEffect(helper, StatusEffects.ABSORPTION, 1, 100);
            this.addEffect(helper, StatusEffects.FIRE_RESISTANCE, 0, 800);
        }
    }

    private void applyPotionSplash(Vec3d vec) {
        TrackedProjectile spot = null;

        for (TrackedProjectile spot32 : this.projectiles.values()) {
            if (spot32.entity() instanceof PotionEntity
                && spot32.pos().squaredDistanceTo(vec) < 6.25
                && (spot == null || spot32.seen() > spot.seen())) {
                spot = spot32;
            }
        }

        if (spot != null) {
            PotionContentsComponent potionContentsComponent = ((PotionEntity)spot.entity()).getStack().get(DataComponentTypes.POTION_CONTENTS);
            if (potionContentsComponent != null) {
                for (Entry<Integer, PlayerState> entry : this.playerStates.entrySet()) {
                    if (MINECRAFT_CLIENT.world.getEntityById(entry.getKey()) instanceof PlayerEntity player) {
                        float f = splashIntensity(spot.pos(), player);
                        if (!(f <= 0.0F)) {
                            for (StatusEffectInstance effect : potionContentsComponent.getEffects()) {
                                if (!effect.getEffectType().equals(StatusEffects.INSTANT_DAMAGE)) {
                                    this.applyEffect(entry.getValue(), effect, f);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static float splashIntensity(Vec3d vector, PlayerEntity player) {
        double squaredDistanceTo = player.squaredDistanceTo(vector);
        return squaredDistanceTo >= 16.0 ? 0.0F : (float)(1.0 - Math.sqrt(squaredDistanceTo) / 4.0);
    }

    private void simulateTick(PlayerEntity player, PlayerState helper) {
        this.trackFall(player, helper);
        this.trackEating(player, helper);
        this.tickEffects(player, helper);
        this.regenerate(player, helper);
        helper.hp = MathHelper.clamp(helper.hp, 0.5F, player.getMaxHealth());
    }

    private void trackFall(PlayerEntity player, PlayerState helper) {
        boolean wasOnGround = player.isOnGround() || player.isTouchingWater() || player.isClimbing() || player.hasVehicle() || player.isGliding();
        if (wasOnGround) {
            if (helper.airborne) {
                helper.lastFall = Math.max(0.0, helper.peakY - player.getY());
                helper.landedAt = this.tickCounter;
            }

            helper.airborne = false;
            helper.peakY = player.getY();
        } else {
            if (!helper.airborne) {
                helper.airborne = true;
                helper.peakY = player.getY();
                if (helper.wasOnGround) {
                    this.addExhaustion(helper, player.isSprinting() ? 0.2F : 0.05F);
                }
            }

            helper.peakY = Math.max(helper.peakY, player.getY());
        }

        helper.wasOnGround = wasOnGround;
        if (player.isSprinting()) {
            double d = player.getX() - helper.prevX;
            double d2 = player.getZ() - helper.prevZ;
            this.addExhaustion(helper, 0.1F * (float)Math.min(1.0, Math.sqrt(d * d + d2 * d2)));
        }

        helper.prevX = player.getX();
        helper.prevZ = player.getZ();
    }

    private double fallDistanceOf(PlayerEntity player, PlayerState helper) {
        if (helper.airborne) {
            return Math.max(0.0, helper.peakY - player.getY());
        } else {
            return this.tickCounter - helper.landedAt <= 3L ? helper.lastFall : 0.0;
        }
    }

    private void trackEating(PlayerEntity player, PlayerState helper) {
        ItemStack right = player.isUsingItem() ? player.getActiveItem() : ItemStack.EMPTY;
        boolean flag = right.contains(DataComponentTypes.CONSUMABLE) && !right.isOf(Items.SHIELD);
        if (!flag) {
            if (!helper.eating.isEmpty()) {
                ConsumableComponent consumableComponent = helper.eating.get(DataComponentTypes.CONSUMABLE);
                if (consumableComponent != null && helper.eatTicks >= consumableComponent.getConsumeTicks() - 3) {
                    this.applyConsumable(helper, helper.eating, consumableComponent);
                }

                helper.eating = ItemStack.EMPTY;
                helper.eatTicks = 0;
            }
        } else {
            if (helper.eating.isEmpty() || !ItemStack.areItemsEqual(helper.eating, right)) {
                helper.eating = right.copy();
                helper.eatTicks = 0;
            }

            helper.eatTicks++;
        }
    }

    private void applyConsumable(PlayerState helper, ItemStack stack, ConsumableComponent consumableComponent) {
        FoodComponent foodComponent = stack.get(DataComponentTypes.FOOD);
        if (foodComponent != null) {
            helper.food = Math.min(20.0F, helper.food + foodComponent.nutrition());
            helper.saturation = Math.min(helper.food, helper.saturation + foodComponent.saturation());
        }

        for (ConsumeEffect onConsumeEffect : consumableComponent.onConsumeEffects()) {
            if (onConsumeEffect instanceof ApplyEffectsConsumeEffect applyEffectsConsumeEffect) {
                for (StatusEffectInstance effect : applyEffectsConsumeEffect.effects()) {
                    this.applyEffect(helper, effect, 1.0F);
                }
            } else if (onConsumeEffect instanceof ClearAllEffectsConsumeEffect) {
                helper.effects.clear();
                helper.abs = 0.0F;
            }
        }

        PotionContentsComponent potionContentsComponent = stack.get(DataComponentTypes.POTION_CONTENTS);
        if (potionContentsComponent != null) {
            for (StatusEffectInstance statusEffectInstance : potionContentsComponent.getEffects()) {
                this.applyEffect(helper, statusEffectInstance, 1.0F);
            }
        }
    }

    private void applyEffect(PlayerState helper, StatusEffectInstance statusEffectInstance, float f) {
        RegistryEntry<StatusEffect> effectType = statusEffectInstance.getEffectType();
        int amplifier = statusEffectInstance.getAmplifier();
        if (effectType.equals(StatusEffects.INSTANT_HEALTH)) {
            helper.hp += (int)(f * (4 << amplifier) + 0.5);
        } else if (effectType.equals(StatusEffects.INSTANT_DAMAGE)) {
            this.subtractHealth(helper, (int)(f * (6 << amplifier) + 0.5));
        } else {
            int i = statusEffectInstance.isInfinite() ? Integer.MAX_VALUE : (int)(f * statusEffectInstance.getDuration() + 0.5);
            if (i > 20) {
                this.addEffect(helper, effectType, amplifier, i);
            }
        }
    }

    private void addEffect(PlayerState helper, RegistryEntry<StatusEffect> registryEntry, int i, int i2) {
        int[] effect = helper.effects.get(registryEntry);
        if (effect == null || effect[0] <= i && (effect[0] != i || effect[1] < i2)) {
            helper.effects.put(registryEntry, new int[]{i, i2});
            if (registryEntry.equals(StatusEffects.ABSORPTION)) {
                helper.abs = Math.max(helper.abs, 4.0F * (i + 1));
            }
        }
    }

    private void tickEffects(PlayerEntity player, PlayerState helper) {
        Iterator<Entry<RegistryEntry<StatusEffect>, int[]>> iterator = helper.effects.entrySet().iterator();

        while (iterator.hasNext()) {
            Entry entry = (Entry)iterator.next();
            int[] ints = (int[])entry.getValue();
            if (((RegistryEntry)entry.getKey()).equals(StatusEffects.REGENERATION)) {
                int i = Math.max(1, 50 >> ints[0]);
                if (ints[1] % i == 0) {
                    helper.hp++;
                }
            }

            if (ints[1] != Integer.MAX_VALUE && --ints[1] <= 0) {
                iterator.remove();
                if (((RegistryEntry)entry.getKey()).equals(StatusEffects.ABSORPTION) && !helper.absTrusted) {
                    helper.abs = 0.0F;
                }
            }
        }
    }

    private void regenerate(PlayerEntity player, PlayerState helper) {
        if (helper.hp >= player.getMaxHealth()) {
            helper.regenTimer = 0;
        } else {
            helper.regenTimer++;
            if (helper.saturation > 0.0F && helper.food >= 20.0F) {
                if (helper.regenTimer >= 10) {
                    float f = Math.min(helper.saturation, 6.0F);
                    helper.hp += f / 6.0F;
                    this.addExhaustion(helper, f);
                    helper.regenTimer = 0;
                }
            } else if (helper.food >= 18.0F && helper.regenTimer >= 80) {
                helper.hp++;
                this.addExhaustion(helper, 6.0F);
                helper.regenTimer = 0;
            }
        }
    }

    private void addExhaustion(PlayerState helper, float f) {
        helper.exhaustion += f;

        while (helper.exhaustion >= 4.0F) {
            helper.exhaustion -= 4.0F;
            if (helper.saturation > 0.0F) {
                helper.saturation = Math.max(0.0F, helper.saturation - 1.0F);
            } else {
                helper.food = Math.max(0.0F, helper.food - 1.0F);
            }
        }
    }

    private static float strengthBonus(PlayerState helper) {
        int[] ints = helper == null ? null : helper.effects.get(StatusEffects.STRENGTH);
        return ints == null ? 0.0F : 3.0F * (ints[0] + 1);
    }

    private static float meleeDamage(float f, ItemStack stack, float f2, boolean flag) {
        float f3 = f * (0.2F + f2 * f2 * 0.8F);
        if (flag) {
            f3 *= 1.5F;
        }

        int i = enchantmentLevel(stack, "sharpness");
        return i > 0 ? f3 + (0.5F * i + 0.5F) * f2 : f3;
    }

    private static float maceBonusDamage(ItemStack stack, float f) {
        if (stack.isOf(Items.MACE) && !(f <= 1.5F)) {
            float f2 = f <= 3.0F ? 4.0F * f : (f <= 8.0F ? 12.0F + 2.0F * (f - 3.0F) : 22.0F + f - 8.0F);
            return f2 + 0.5F * enchantmentLevel(stack, "density") * f;
        } else {
            return 0.0F;
        }
    }

    private static int enchantmentLevel(ItemStack stack, String text) {
        if (stack.isEmpty()) {
            return 0;
        } else {
            ItemEnchantmentsComponent enchantments = stack.getEnchantments();

            for (RegistryEntry<Enchantment> enchantment : enchantments.getEnchantments()) {
                if (enchantment.getIdAsString().endsWith(":" + text)) {
                    return enchantments.getLevel(enchantment);
                }
            }

            return 0;
        }
    }

    @Environment(EnvType.CLIENT)
    private record TotemPop(int entity) {
    }

    @Environment(EnvType.CLIENT)
    private record EntityAnimation(int entity, int id) {
    }

    @Environment(EnvType.CLIENT)
    private record OwnHit(int target, float raw, long at) {
    }

    @Environment(EnvType.CLIENT)
    private static final class PlayerState {
        boolean trusted;
        boolean absTrusted;
        float hp;
        float abs;
        float lastServerHp = -1.0F;
        float lastServerAbs = -1.0F;
        float food = 20.0F;
        float saturation;
        float exhaustion;
        int regenTimer;
        int eatTicks;
        ItemStack eating = ItemStack.EMPTY;
        boolean airborne;
        boolean wasOnGround = true;
        double peakY;
        double lastFall;
        double prevX;
        double prevZ;
        long landedAt = Long.MIN_VALUE;
        long lastSwing = Long.MIN_VALUE;
        final Map<RegistryEntry<StatusEffect>, int[]> effects = new HashMap<>();
    }

    @Environment(EnvType.CLIENT)
    private record Spot(int target, RegistryEntry<DamageType> type, int cause, int direct, Optional<Vec3d> pos) {
    }

    @Environment(EnvType.CLIENT)
    private record PotionSplash(Vec3d pos) {
    }

    @Environment(EnvType.CLIENT)
    private record TrackedProjectile(Entity entity, Vec3d pos, Vec3d velocity, long seen) {
    }
}
