package zelesta.topka.features.module.impl.combat;

import com.mojang.datafixers.util.Pair;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BlocksAttacksComponent;
import net.minecraft.component.type.WeaponComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.s2c.play.EntityAnimationS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityEquipmentUpdateS2CPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import zelesta.engine.Client;
import zelesta.engine.PreLaunch;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.UsingItemEvent;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.TeamUtil;

@ModuleInfo(
    name = "Shield Desync",
    desc = "Lowers your shield before axe hits",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class ShieldDesync extends Module {
    private static volatile boolean nativeModuleGate = false;

    static {
        PreLaunch.confirmNativeTrust(ShieldDesync.class);
    }

    private static final int ATTACKER_SEARCH_RANGE = 10;
    private static final int AXE_MEMORY_TICKS = 600;
    private static final int ATTACKER_MEMORY_TICKS = 700;
    private static final int SWING_ATTRIBUTION_TICKS = 4;
    private static final int MAX_LATENCY_TICKS = 8;
    private static final int RAISE_MARGIN_TICKS = 3;
    private static final int MAX_SWING_INTERVAL_TICKS = 60;
    private static final int TICKS_PER_SECOND = 20;
    private static final int INTERVAL_SAFETY_TICKS = 3;
    private static final double ATTACK_CHARGE_FRACTION = 0.6;
    private static final double DEFAULT_ATTACK_DELAY_TICKS = 20.0;
    private static final double SLOW_WEAPON_DELAY_TICKS = 15.0;
    private static final double REACH_MARGIN = 0.5;
    private static final double MOB_REACH = 1.4;
    private static final double POINT_BLANK_DISTANCE = 1.5;
    private static final double FACING_DOT_THRESHOLD = Math.cos(Math.toRadians(60.0));
    private static final double MAX_VELOCITY_SQUARED = 4.0;
    public final ModeSetting mode = new ModeSetting(this, "Mode", "Between hits", "Stay down")
        .alias("Smart", "Between hits")
        .alias("Reactive", "Between hits")
        .alias("Cycle", "Between hits");
    private final BooleanSetting rememberAxeSwaps = new BooleanSetting(this, "Remember axe swaps", true);
    private final MultiBooleanSetting teammates = new MultiBooleanSetting(
        this,
        "Threats",
        new BooleanSetting("Players", true),
        new BooleanSetting("Mobs", true),
        new BooleanSetting("Friends", false),
        new BooleanSetting("Teammates", false)
    );
    private final Queue<Integer> swingEntityIds = new ConcurrentLinkedQueue<>();
    private final Queue<Integer> disablerIds = new ConcurrentLinkedQueue<>();
    private final Map<Integer, AttackerState> attackers = new HashMap<>();
    private int tickCounter;
    private boolean shieldLowered;
    private boolean raisingShield;
    private boolean wasBlocking;
    private Hand shieldHand = Hand.OFF_HAND;

    public static ShieldDesync get() {
        return Instance.get(ShieldDesync.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.reset();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.reset();
    }

    private void reset() {
        this.swingEntityIds.clear();
        this.disablerIds.clear();
        this.attackers.clear();
        this.shieldLowered = false;
        this.wasBlocking = false;
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (!nativeModuleGate || event.isSend()) {
            return;
        }

        if (event.getPacket() instanceof EntityAnimationS2CPacket entityAnimationS2CPacket) {
            if (entityAnimationS2CPacket.getAnimationId() == 0) {
                this.swingEntityIds.add(entityAnimationS2CPacket.getEntityId());
            }
        } else if (event.getPacket() instanceof EntityEquipmentUpdateS2CPacket entityEquipmentUpdateS2CPacket) {
            for (Pair pair : entityEquipmentUpdateS2CPacket.getEquipmentList()) {
                if (pair.getFirst() == EquipmentSlot.MAINHAND && disablesBlocking((ItemStack)pair.getSecond())) {
                    this.disablerIds.add(entityEquipmentUpdateS2CPacket.getEntityId());
                }
            }
        }
    }

    @EventHandler
    public void onUsingItem(UsingItemEvent event) {
        if (event.getType() == -1
            && this.shieldLowered
            && !this.raisingShield
            && mc.player != null
            && event.getHand() != null
            && isShield(mc.player.getStackInHand(event.getHand()))
        ) {
            event.cancel();
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (!nativeModuleGate) {
            return;
        }

        if (mc.player == null || mc.world == null || mc.interactionManager == null) {
            this.reset();
            return;
        }

        this.tickCounter++;

        Integer id;
        while ((id = this.swingEntityIds.poll()) != null) {
            this.track(id).swing(this.tickCounter);
        }

        while ((id = this.disablerIds.poll()) != null) {
            this.track(id).lastAxe = this.tickCounter;
        }

        this.attackers.values().removeIf(helper -> this.tickCounter - Math.max(helper.lastSwing, helper.lastAxe) > ATTACKER_MEMORY_TICKS);
        boolean blocking = mc.player.isUsingItem() && isShield(mc.player.getActiveItem());
        if (this.wasBlocking && this.isShieldDisabled()) {
            this.recordShieldDisabler();
        }

        this.wasBlocking = blocking || this.shieldLowered;
        if (mc.currentScreen != null || !mc.options.useKey.isPressed() || mc.player.isUsingItem() && !blocking) {
            this.shieldLowered = false;
            return;
        }

        if (!blocking && !this.shieldLowered) {
            return;
        }

        if (blocking) {
            this.shieldHand = mc.player.getActiveHand();
        }

        if (this.shouldLowerShield(mc.player.getStackInHand(this.shieldHand))) {
            if (blocking) {
                mc.interactionManager.stopUsingItem(mc.player);
                this.shieldLowered = true;
            }
        } else if (this.shieldLowered) {
            this.shieldLowered = false;
            ItemStack stack = mc.player.getStackInHand(this.shieldHand);
            if (isShield(stack) && !mc.player.getItemCooldownManager().isCoolingDown(stack)) {
                this.raisingShield = true;

                try {
                    mc.interactionManager.interactItem(mc.player, this.shieldHand);
                } finally {
                    this.raisingShield = false;
                }
            }
        }
    }

    private AttackerState track(int i) {
        return this.attackers.computeIfAbsent(i, i2 -> new AttackerState());
    }

    private boolean isShieldDisabled() {
        ItemStack stackInHand = mc.player.getStackInHand(this.shieldHand);
        return isShield(stackInHand) && mc.player.getItemCooldownManager().isCoolingDown(stackInHand);
    }

    private void recordShieldDisabler() {
        LivingEntity entity = null;

        for (LivingEntity nearbyAttacker : this.getNearbyAttackers()) {
            AttackerState helper = this.attackers.get(nearbyAttacker.getId());
            if (helper != null && this.tickCounter - helper.lastSwing <= SWING_ATTRIBUTION_TICKS) {
                if (entity != null) {
                    if (nearbyAttacker.squaredDistanceTo(mc.player) < entity.squaredDistanceTo(mc.player)) {
                        entity = nearbyAttacker;
                    }
                } else {
                    entity = nearbyAttacker;
                }
            }
        }

        if (entity != null) {
            this.track(entity.getId()).lastAxe = this.tickCounter;
        }
    }

    private Iterable<LivingEntity> getNearbyAttackers() {
        ClientWorld world = mc.world;
        Box expand = mc.player.getBoundingBox().expand(10.0);
        return world.getEntitiesByClass(LivingEntity.class, expand, this::isEligibleAttacker);
    }

    private boolean isEligibleAttacker(LivingEntity entity) {
        if (entity == mc.player) {
            return false;
        }

        if (!entity.isAlive()) {
            return false;
        }

        if (entity.isSpectator()) {
            return false;
        }

        if (entity instanceof MobEntity) {
            return this.teammates.getValue("Mobs");
        }

        return entity instanceof PlayerEntity player
            && this.teammates.getValue("Players")
            && (this.teammates.getValue("Friends") || !Client.get().friendManager().isFriend(player.getName().getString()))
            && (this.teammates.getValue("Teammates") || !TeamUtil.isTeammate(mc.player, player));
    }

    private boolean shouldLowerShield(ItemStack stack) {
        BlocksAttacksComponent blocksAttacksComponent = stack.get(DataComponentTypes.BLOCKS_ATTACKS);
        int i = blocksAttacksComponent == null ? 5 : blocksAttacksComponent.getBlockDelayTicks();
        int latencyTicks = getLatencyTicks();

        for (LivingEntity entity : this.getNearbyAttackers()) {
            if (!this.canDisableShield(entity) || !isThreatening(entity, latencyTicks) || this.isBetweenHits(entity, i, latencyTicks)) {
                continue;
            }

            return true;
        }

        return false;
    }

    private boolean canDisableShield(LivingEntity entity) {
        if (entity.getWeaponDisableBlockingForSeconds() > 0.0F) {
            return true;
        }

        if (disablesBlocking(entity.getMainHandStack())) {
            return true;
        }

        AttackerState helper = this.attackers.get(entity.getId());
        return this.rememberAxeSwaps.getValue() && entity instanceof PlayerEntity && helper != null && this.tickCounter - helper.lastAxe <= AXE_MEMORY_TICKS;
    }

    private boolean isBetweenHits(LivingEntity entity, int i, int i2) {
        AttackerState helper = this.attackers.get(entity.getId());
        if (helper == null) {
            return false;
        }

        if (!this.mode.is("Between hits")) {
            return false;
        }

        int i3 = getAttackIntervalTicks(entity, helper) - i2;
        return i3 >= i + 3 && this.tickCounter - helper.lastSwing < i3;
    }

    private static int getAttackIntervalTicks(LivingEntity entity, AttackerState helper) {
        int interval = helper.interval;
        boolean flag4 = entity instanceof PlayerEntity;
        int i2 = interval - 3;
        if (!flag4) {
            return Math.min(17, i2);
        }

        PlayerEntity player = (PlayerEntity)entity;
        double d = 20.0 / Math.max(0.1, player.getAttributeValue(EntityAttributes.ATTACK_SPEED));
        if (d < SLOW_WEAPON_DELAY_TICKS && disablesBlocking(player.getMainHandStack())) {
            d = 20.0;
        }

        int interval2 = helper.interval;
        int i4 = (int)(d * ATTACK_CHARGE_FRACTION);
        return interval2 == 0 ? i4 : Math.min(i4, i2);
    }

    private static int getLatencyTicks() {
        PlayerListEntry playerListEntry = mc.player.networkHandler.getPlayerListEntry(mc.player.getUuid());
        return Math.min(MAX_LATENCY_TICKS, MathHelper.ceil((playerListEntry == null ? 0 : Math.max(0, playerListEntry.getLatency())) / 50.0F) + 1);
    }

    private static boolean isThreatening(LivingEntity entity, int i) {
        Box boundingBox = mc.player.getBoundingBox();
        Vec3d vec = getHorizontalVelocity(entity).subtract(getHorizontalVelocity(mc.player));
        Box serverBox = AttackAura.serverBox(entity);
        boolean flag4 = !(entity instanceof PlayerEntity);
        double d = flag4 ? MOB_REACH : ((PlayerEntity)entity).getAttributeValue(EntityAttributes.ENTITY_INTERACTION_RANGE) + REACH_MARGIN;
        int i2 = i + 1;
        double d2;
        if (i2 >= 0) {
            int value = 0;
            d2 = Double.MAX_VALUE;

            do {
                Box offset = serverBox.offset(vec.multiply(value));
                Vec3d vec2 = new Vec3d(offset.getCenter().x, offset.minY + entity.getStandingEyeHeight(), offset.getCenter().z);
                d2 = Math.min(d2, flag4 ? boxDistance(offset, boundingBox) : closestPointInBox(vec2, boundingBox).distanceTo(vec2));
            }         while (++value <= i2);
        } else {
            d2 = Double.MAX_VALUE;
        }

        if (d2 > d) {
            return false;
        }

        Vec3d eyePos = entity.getEyePos();
        Vec3d vec3 = closestPointInBox(eyePos, boundingBox).subtract(eyePos);
        return flag4
            || vec3.length() < POINT_BLANK_DISTANCE
            || Vec3d.fromPolar(entity.getPitch(), entity.getHeadYaw()).dotProduct(vec3.normalize()) >= FACING_DOT_THRESHOLD && canSeePlayer(entity, eyePos);
    }

    private static boolean canSeePlayer(LivingEntity entity, Vec3d vec) {
        return isUnobstructed(entity, vec, mc.player.getEyePos()) || isUnobstructed(entity, vec, mc.player.getBoundingBox().getCenter());
    }

    private static boolean isUnobstructed(LivingEntity entity, Vec3d vec, Vec3d vec2) {
        return mc.world.raycast(new RaycastContext(vec, vec2, ShapeType.COLLIDER, FluidHandling.NONE, entity)).getType() == Type.MISS;
    }

    private static Vec3d getHorizontalVelocity(LivingEntity entity) {
        Vec3d vec = new Vec3d(entity.getX() - entity.lastX, 0.0, entity.getZ() - entity.lastZ);
        return vec.lengthSquared() > MAX_VELOCITY_SQUARED ? Vec3d.ZERO : vec;
    }

    private static Vec3d closestPointInBox(Vec3d vec, Box box) {
        return new Vec3d(
            MathHelper.clamp(vec.x, box.minX, box.maxX),
            MathHelper.clamp(vec.y, box.minY, box.maxY),
            MathHelper.clamp(vec.z, box.minZ, box.maxZ)
        );
    }

    private static double boxDistance(Box box, Box box2) {
        double d = Math.max(0.0, Math.max(box.minX - box2.maxX, box2.minX - box.maxX));
        double d2 = Math.max(0.0, Math.max(box.minY - box2.maxY, box2.minY - box.maxY));
        double d3 = Math.max(0.0, Math.max(box.minZ - box2.maxZ, box2.minZ - box.maxZ));
        return Math.sqrt(d2 * d2 + d * d + d3 * d3);
    }

    private static boolean isShield(ItemStack stack) {
        return stack.contains(DataComponentTypes.BLOCKS_ATTACKS);
    }

    private static boolean disablesBlocking(ItemStack stack) {
        WeaponComponent weaponComponent = stack.get(DataComponentTypes.WEAPON);
        return weaponComponent != null && weaponComponent.disableBlockingForSeconds() > 0.0F;
    }

    @Environment(EnvType.CLIENT)
    private static final class AttackerState {
        int lastSwing = -1073741824;
        int lastAxe = -1073741824;
        int interval;

        void swing(int lastSwing) {
        int interval = lastSwing - this.lastSwing;
        if (interval >= 2) {
            if (interval > MAX_SWING_INTERVAL_TICKS) {
                interval = 0;
            }

            this.interval = interval;
            this.lastSwing = lastSwing;
        }
    }
    }
}
