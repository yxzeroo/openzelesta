package zelesta.topka.features.module.impl.player.basefinder;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.Angerable;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import org.jspecify.annotations.Nullable;
import zelesta.engine.Client;

@Environment(EnvType.CLIENT)
public final class BaseGuard {
    private static final double WARDEN_RANGE = 48.0;
    private static final int LOW_AIR = 70;
    private static final double THREAT_SEARCH_RANGE = 3.4;
    private static final int STRANGER_ALARM_TICKS = 12;
    private static final int MAX_EAT_TICKS = 120;
    private final List<Type> alarms = new ArrayList<>();
    private String who = "";
    @Nullable
    private UUID strangerId;
    private boolean below;
    private boolean hadTotem;
    private int ticks;
    private int strangerTicks;
    private int fightTicks;
    private int nextEatTick;
    private int nextSwapTick;
    private int swapAttempts;
    private boolean wardenNearby;
    private int burnTicks;
    private boolean feeding;
    private int eatTicks;
    private int eatSlot = -1;
    private int eatStackCount;
    private int foodLevel;
    private int failedMeals;
    @Nullable
    private MobEntity foe;
    private boolean holdingUseKey;

    public void reset() {
        this.alarms.clear();
        this.hadTotem = false;
        this.wardenNearby = false;
        this.strangerTicks = 0;
        this.strangerId = null;
        this.below = false;
        this.fightTicks = 0;
        this.foe = null;
    }

    public List<Type> alarms() {
        return this.alarms;
    }

    public String who() {
        return this.who;
    }

    public boolean below() {
        return this.below;
    }

    public boolean feeding() {
        return this.feeding;
    }

    @Nullable
    public MobEntity foe() {
        return this.foe;
    }

    public boolean burning() {
        return this.burnTicks > 0;
    }

    public void stop(MinecraftClient client) {
        if (this.feeding) {
            this.feeding = false;
            this.releaseUseKey(client);
        }

        this.foe = null;
    }

    private void releaseUseKey(MinecraftClient pressedInternal) {
        if (this.holdingUseKey) {
            this.holdingUseKey = false;
            pressedInternal.options.useKey.setPressed(false);
        }
    }

    public static boolean eligible(double d, double d2, double d3, boolean flag4, boolean flag5) {
        return flag5 && d < 0.0 || flag4 && d2 <= d3 * d3;
    }

    public void look(MinecraftClient client, ClientPlayerEntity player, BaseKit baseKit, GuardSettings data) {
        this.ticks++;
        this.updateAlarms(client, player, baseKit, data);
    }

    public boolean tick(
        MinecraftClient client, ClientPlayerEntity player, BaseKit baseKit, GuardSettings data, boolean flag4, BaseControls baseControls
    ) {
        this.ticks++;
        this.updateAlarms(client, player, baseKit, data);
        if (!baseKit.totemReady && baseKit.totemSlot != -1 && !this.feeding && this.ticks >= this.nextSwapTick && (flag4 || player.isOnGround())) {
            baseControls.keys(false, false, false, false, false, false);
            if (this.trackTotemSwap(BaseInventory.toOffhand(client, player, baseKit.totemSlot))) {
                return true;
            }
        }

        return this.tickEating(client, player, baseKit, flag4, baseControls) ? true : !flag4 && data.fight() && this.fightFoe(client, player, baseKit, baseControls);
    }

    private boolean trackTotemSwap(boolean flag4) {
        if (flag4) {
            this.swapAttempts = 0;
            return true;
        } else if (++this.swapAttempts > 14) {
            this.swapAttempts = 0;
            this.nextSwapTick = this.ticks + 80;
            return false;
        } else {
            return true;
        }
    }

    public boolean burns(ClientPlayerEntity player) {
        if (player.isInLava()) {
            this.burnTicks = 30;
        } else if (this.burnTicks <= 0 || !player.isOnGround() && !player.isTouchingWater()) {
            this.burnTicks = Math.max(0, this.burnTicks - 1);
        } else {
            this.burnTicks = 0;
        }

        return this.burnTicks > 0;
    }

    public boolean endure(MinecraftClient client, ClientPlayerEntity player, BaseKit baseKit, BaseControls baseControls) {
        return !this.feeding
                && !baseKit.totemReady
                && baseKit.totemSlot != -1
                && this.ticks >= this.nextSwapTick
                && this.trackTotemSwap(BaseInventory.toOffhand(client, player, baseKit.totemSlot))
            ? true
            : (this.feeding || baseKit.appleSlot != -1 && chooseFoodSlot(player, baseKit) == baseKit.appleSlot) && this.tickEating(client, player, baseKit, true, baseControls);
    }

    private void updateAlarms(MinecraftClient client, ClientPlayerEntity entity, BaseKit baseKit, GuardSettings data) {
        this.alarms.clear();
        if (entity.getHealth() <= data.health() * 2.0 && !entity.isCreative()) {
            this.alarms.add(Type.HEALTH);
        }

        if (entity.isSubmergedInWater() && entity.getAir() < LOW_AIR && !entity.isCreative() && !entity.hasStatusEffect(StatusEffects.WATER_BREATHING)) {
            this.alarms.add(Type.AIR);
        }

        if (this.ticks % 5 == 0 && client.world != null) {
            this.wardenNearby = false;

            for (Entity entity2 : client.world.getEntities()) {
                this.wardenNearby = this.wardenNearby | (entity2 instanceof WardenEntity && entity2.squaredDistanceTo(entity) < 2304.0);
            }
        }

        if (this.wardenNearby && !entity.isCreative()) {
            this.alarms.add(Type.WARDEN);
        }

        if (baseKit.totems > 0) {
            this.hadTotem = true;
        } else if (this.hadTotem) {
            this.alarms.add(Type.TOTEM);
        }

        PlayerEntity player = null;
        if ((data.strangers() || data.underground()) && client.world != null) {
            for (PlayerEntity player2 : client.world.getPlayers()) {
                if (player2 != entity
                    && player2.isAlive()
                    && !player2.isSpectator()
                    && !Client.get().friendManager().isFriend(player2.getGameProfile().name())
                    && eligible(player2.getY(), player2.squaredDistanceTo(entity), data.range(), data.strangers(), data.underground())
                    && (
                        player == null
                            || data.underground() && player2.getY() < 0.0 && player.getY() >= 0.0
                            || (!data.underground() || player2.getY() < 0.0 == player.getY() < 0.0) && player2.getUuid().equals(this.strangerId)
                    )) {
                    player = player2;
                }
            }
        }

        this.strangerTicks = player == null ? 0 : (player.getUuid().equals(this.strangerId) ? this.strangerTicks + 1 : 1);
        this.strangerId = player == null ? null : player.getUuid();
        this.below = data.underground() && player != null && player.getY() < 0.0;
        if (player != null && this.strangerTicks >= STRANGER_ALARM_TICKS) {
            this.alarms.add(Type.PLAYER);
            this.who = player.getGameProfile().name();
        }
    }

    private static int chooseFoodSlot(ClientPlayerEntity player, BaseKit baseKit) {
        float health = player.getHealth();
        float maxHealth = player.getMaxHealth();
        int foodLevel = player.getHungerManager().getFoodLevel();
        if (baseKit.appleSlot != -1 && health <= maxHealth * 0.5F && !player.hasStatusEffect(StatusEffects.REGENERATION)) {
            return baseKit.appleSlot;
        } else {
            return baseKit.foodSlot == -1 || foodLevel > 14 && (!(health < maxHealth * 0.7F) || foodLevel >= 18) ? -1 : baseKit.foodSlot;
        }
    }

    public boolean needed(MinecraftClient client, ClientPlayerEntity player, BaseKit baseKit, GuardSettings data) {
        return this.feeding
            || this.foe != null
            || !baseKit.totemReady && baseKit.totemSlot != -1
            || this.ticks >= this.nextEatTick && chooseFoodSlot(player, baseKit) != -1
            || data.fight() && findThreat(client, player) != null;
    }

    private boolean tickEating(MinecraftClient client, ClientPlayerEntity player, BaseKit baseKit, boolean flag4, BaseControls baseControls) {
        if (this.feeding) {
            return this.continueEating(client, player);
        } else {
            int slot = this.ticks >= this.nextEatTick && !player.isUsingItem() && !player.isTouchingWater() && !player.isCreative()
                ? chooseFoodSlot(player, baseKit)
                : -1;
            if (slot != -1 && (flag4 || player.isOnGround()) && (slot < 9 || this.ticks >= this.nextSwapTick)) {
                baseControls.keys(false, false, false, false, false, false);
                if (slot >= 9) {
                    return this.trackTotemSwap(BaseInventory.toHotbar(client, player, slot, baseKit.hotbarRoom(player)));
                } else {
                    ItemStack stack = player.getInventory().getStack(slot);
                    if (!BaseKit.food(stack) && !stack.isOf(Items.GOLDEN_APPLE) && !stack.isOf(Items.ENCHANTED_GOLDEN_APPLE)) {
                        return false;
                    } else {
                        BaseInventory.select(player, slot);
                        if (player.getInventory().getSelectedSlot() != slot) {
                            return true;
                        } else {
                            this.eatSlot = slot;
                            this.eatStackCount = stack.getCount();
                            this.foodLevel = player.getHungerManager().getFoodLevel();
                            this.eatTicks = 0;
                            client.options.useKey.setPressed(true);
                            this.holdingUseKey = true;
                            this.feeding = true;
                            return true;
                        }
                    }
                }
            } else {
                return false;
            }
        }
    }

    private boolean continueEating(MinecraftClient client, ClientPlayerEntity player) {
        this.eatTicks++;
        ItemStack stack = this.eatSlot >= 0 ? player.getInventory().getStack(this.eatSlot) : ItemStack.EMPTY;
        boolean flag4 = stack.getCount() < this.eatStackCount || player.getHungerManager().getFoodLevel() > this.foodLevel;
        if (flag4 && !player.isUsingItem()) {
            this.feeding = false;
            this.releaseUseKey(client);
            this.failedMeals = 0;
            this.nextEatTick = this.ticks + 6;
            return true;
        } else if (this.eatTicks <= MAX_EAT_TICKS && player.getInventory().getSelectedSlot() == this.eatSlot) {
            client.options.useKey.setPressed(true);
            return true;
        } else {
            this.feeding = false;
            this.releaseUseKey(client);
            this.failedMeals++;
            if (this.failedMeals >= 4) {
                this.failedMeals = 0;
                this.nextEatTick = this.ticks + 600;
            }

            return true;
        }
    }

    private boolean fightFoe(MinecraftClient client, ClientPlayerEntity entity, BaseKit baseKit, BaseControls baseControls) {
        MobEntity foe = this.foe;
        if (foe == null
            || !isThreat(foe)
            || foe.getEntityWorld() != client.world
            || !entity.canSee(foe)
            || foe.squaredDistanceTo(entity) > 21.16
            || this.fightTicks > 200) {
            if (this.fightTicks > 200) {
                this.nextEatTick = this.ticks + 60;
            }

            this.fightTicks = 0;
            foe = this.ticks >= this.nextEatTick && this.ticks % 3 == 0 ? findThreat(client, entity) : null;
            this.foe = foe;
        }

        if (foe == null) {
            return false;
        } else {
            this.fightTicks++;
            Vec3d vec = foe.getBoundingBox().getCenter().add(0.0, foe.getHeight() * 0.2, 0.0);
            baseControls.lookAt(entity, vec, true);
            baseControls.keys(false, false, false, false, false, false);
            if (baseKit.sword >= 0 && baseKit.sword < 9) {
                BaseInventory.select(entity, baseKit.sword);
            }

            if (BaseControls.offYaw(entity, (float)Math.toDegrees(Math.atan2(-(vec.x - entity.getX()), vec.z - entity.getZ()))) < 25.0F
                && entity.getAttackCooldownProgress(0.5F) >= 1.0F
                && entity.canInteractWithEntity(foe, 0.0)
                && client.interactionManager != null) {
                client.interactionManager.attackEntity(entity, foe);
                entity.swingHand(Hand.MAIN_HAND);
            }

            return true;
        }
    }

    private static boolean isThreat(MobEntity mobEntity) {
        return mobEntity instanceof Monster && mobEntity.isAlive() && !mobEntity.isRemoved() && (!(mobEntity instanceof Angerable) || mobEntity.isAttacking());
    }

    @Nullable
    private static MobEntity findThreat(MinecraftClient client, ClientPlayerEntity except) {
        if (client.world == null) {
            return null;
        } else {
            MobEntity mobEntity = null;

            for (Entity otherEntity : client.world.getOtherEntities(except, except.getBoundingBox().expand(THREAT_SEARCH_RANGE))) {
                if (otherEntity instanceof MobEntity entity
                    && isThreat(entity)
                    && entity.squaredDistanceTo(except) < 11.56
                    && except.canSee(entity)
                    && (mobEntity == null || entity.squaredDistanceTo(except) < mobEntity.squaredDistanceTo(except))) {
                    mobEntity = entity;
                }
            }

            return mobEntity;
        }
    }

    @Environment(EnvType.CLIENT)
    public record GuardSettings(double health, boolean strangers, boolean underground, double range, boolean fight) {
    }

    @Environment(EnvType.CLIENT)
    public static enum Type {
        HEALTH,
        WARDEN,
        AIR,
        TOTEM,
        PLAYER;
    }
}
