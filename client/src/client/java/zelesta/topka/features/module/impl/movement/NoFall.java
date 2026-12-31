package zelesta.topka.features.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.ShulkerEntity;
import net.minecraft.entity.passive.HappyGhastEntity;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket.Mode;
import net.minecraft.network.packet.c2s.play.ClientTickEndC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.Full;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.OnGroundOnly;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.PositionAndOnGround;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventMoveInput;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.InputEvent;
import zelesta.topka.other.manager.event_impl.MotionEvent;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.math.InvUtil;
import zelesta.topka.other.utils.math.StopWatchShadow;
import zelesta.topka.other.utils.notification.NotificationManager;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "No Fall",
    category = Category.MOVEMENT,
    desc = "Prevents fall damage"
)
@Environment(EnvType.CLIENT)
public class NoFall extends Module {
    private static final double MIN_FALL_STEP = 0.05;
    private static final double SPOOF_OFFSET_Y = 0.25;
    private static final double ENTITY_CHECK_RADIUS = 5.5;
    private static final int GRIM_TIMEOUT_TICKS = 12;
    private static final int GRIM_VELOCITY_WAIT_TICKS = 2;
    private static final int MAX_CANCELLED_TICKS = 4;
    private final ModeSetting mode = new ModeSetting(
        this, "Mode", "Packet", "Items", "Umgrimaxxing", "FunTime", "Grim Old", "Grim", "HolyWorld"
    );
    private final SliderSetting triggerDistance = new SliderSetting(this, "Trigger distance", 2.5F, 1.0F, 10.0F, 0.1F)
        .setVisible(() -> !this.mode.is("Umgrimaxxing") && !this.mode.is("Grim"));
    private final BooleanSetting waterBucket = new BooleanSetting(this, "Water bucket", true).setVisible(() -> this.mode.is("Items"));
    private final BooleanSetting enderPearl = new BooleanSetting(this, "Ender pearl", true).setVisible(() -> this.mode.is("Items"));
    private final BooleanSetting cobweb = new BooleanSetting(this, "Cobweb", true).setVisible(() -> this.mode.is("Items"));
    private final BooleanSetting powderSnowBucket = new BooleanSetting(this, "Powder snow bucket", true)
        .setVisible(() -> this.mode.is("Items"));
    private final BooleanSetting retrieveBucket = new BooleanSetting(this, "Retrieve bucket", true)
        .setVisible(() -> this.mode.is("Items") && this.waterBucket.getValue());
    private final StopWatchShadow stopWatchShadow = new StopWatchShadow();
    private boolean bucketPickupPending;
    private boolean lagbackReceived;
    private int airTicks;
    private boolean jumpQueued;
    private boolean jumpForced;
    private double lastFallDistance;
    private double lastY;
    private int grimWaitTicks = -1;
    private boolean grimSetbackReceived;
    private boolean grimVelocityReceived;
    private int grimVelocityWaitTicks;
    private int tickEndsToCancel;
    private boolean movePacketSent;
    private boolean onGround;

    public static NoFall get() {
        return Instance.get(NoFall.class);
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (event.isSend()) {
            if (this.mode.is("Grim")) {
                if (event.getPacket() instanceof PlayerMoveC2SPacket) {
                    this.movePacketSent = true;
                } else if (event.getPacket() instanceof ClientTickEndC2SPacket) {
                    if (!this.movePacketSent && this.tickEndsToCancel > 0) {
                        this.tickEndsToCancel--;
                        event.cancel();
                    }

                    this.movePacketSent = false;
                }
            }
        } else if (mc.player != null) {
            if (event.getPacket() instanceof PlayerPositionLookS2CPacket) {
                this.lagbackReceived = true;
                if (this.mode.is("Grim") && this.grimWaitTicks >= 0) {
                    this.grimSetbackReceived = true;
                }
            } else if (this.mode.is("Grim")
                && this.grimSetbackReceived
                && event.getPacket() instanceof EntityVelocityUpdateS2CPacket entityVelocityUpdateS2CPacket
                && entityVelocityUpdateS2CPacket.getEntityId() == mc.player.getId()) {
                this.grimVelocityReceived = true;
            }
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null && mc.player.isAlive()) {
            if (this.grimWaitTicks >= 0) {
                if (!this.grimSetbackReceived || !this.grimVelocityReceived && ++this.grimVelocityWaitTicks <= 2) {
                    if (++this.grimWaitTicks > GRIM_TIMEOUT_TICKS) {
                        this.resetGrim();
                    }
                } else {
                    this.onGround = mc.player.isOnGround();
                    this.resetGrim();
                }
            }

            this.lastFallDistance = mc.player.fallDistance;
            this.lastY = mc.player.getY();
            if (!mc.player.getAbilities().flying && !mc.player.isGliding()) {
                boolean flag8 = mc.player.fallDistance > this.triggerDistance.getValue().floatValue() && !mc.player.isOnGround();
                if (this.mode.is("Items")) {
                    if (this.bucketPickupPending) {
                        this.pickUpWater();
                    } else if (flag8 && !this.lagbackReceived) {
                        this.useClutchItem();
                    } else {
                        this.lagbackReceived = false;
                    }
                } else {
                    if (flag8 && this.mode.is("Packet")) {
                        mc.player
                            .networkHandler
                            .sendPacket(
                                new Full(
                                    mc.player.getEntityPos().x,
                                    mc.player.getEntityPos().y,
                                    mc.player.getEntityPos().z,
                                    mc.player.getYaw(),
                                    mc.player.getPitch(),
                                    true,
                                    mc.player.horizontalCollision
                                )
                            );
                        mc.player.fallDistance = 0.0;
                    }

                    if (this.mode.is("FunTime") && mc.player.fallDistance > 2.0) {
                        Vec3d velocity = mc.player.getVelocity();
                        mc.player.setVelocity(velocity.x, 0.005, velocity.z);
                    }

                    if (this.mode.is("Grim Old") && mc.player.fallDistance > this.triggerDistance.getValue().floatValue()) {
                        mc.player
                            .networkHandler
                            .sendPacket(
                                new PositionAndOnGround(
                                    mc.player.getX(), mc.player.getY(), mc.player.getZ(), true, mc.player.horizontalCollision
                                )
                            );
                        Vec3d velocity2 = mc.player.getVelocity();
                        mc.player.setVelocity(velocity2.x, velocity2.y - 0.91231425, velocity2.z);
                    }

                    if (this.mode.is("HolyWorld") && mc.player.fallDistance > this.triggerDistance.getValue().floatValue()) {
                        mc.player
                            .networkHandler
                            .sendPacket(
                                new PositionAndOnGround(
                                    mc.player.getX(), mc.player.getY() + 1.0E-7, mc.player.getZ(), false, mc.player.horizontalCollision
                                )
                            );
                        mc.player.fallDistance = 0.0;
                    }
                }
            }
        } else {
            this.resetGrim();
        }
    }

    @EventHandler
    public void onMotion(MotionEvent event) {
        if (mc.player != null) {
            if (this.mode.is("Grim")) {
                if (this.grimWaitTicks >= 0) {
                    event.cancel();
                } else {
                    if (this.needsFallProtection()) {
                        this.startGrimLanding();
                    }
                }
            } else if (this.mode.is("Umgrimaxxing")) {
                if (mc.player.getAbilities().flying || mc.player.isGliding()) {
                    this.airTicks = 0;
                } else if (!mc.player.isOnGround()) {
                    this.airTicks++;
                } else {
                    if (mc.player.verticalCollision && this.airTicks > 0) {
                        Vec3d velocity = mc.player.getVelocity();
                        if (velocity.x == 0.0 && velocity.z == 0.0) {
                            this.jumpQueued = true;
                            return;
                        }

                        mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(mc.player, Mode.START_FALL_FLYING));
                        this.airTicks = 0;
                    }
                }
            }
        }
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (this.onGround) {
            event.setJumping(true);
            this.onGround = false;
        }

        if (this.mode.is("Umgrimaxxing") && this.jumpQueued) {
            event.setJumping(true);
            this.jumpForced = true;
        }
    }

    @EventHandler
    public void onMoveInput(EventMoveInput event) {
        if (this.mode.is("Umgrimaxxing") && (this.jumpQueued || this.jumpForced)) {
            event.cancel();
            if (this.jumpForced) {
                this.setEnabled(false);
            }
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.airTicks = 0;
        this.jumpQueued = false;
        this.jumpForced = false;
        this.resetGrim();
        this.tickEndsToCancel = 0;
        this.onGround = false;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.airTicks = 0;
        this.jumpQueued = false;
        this.jumpForced = false;
        this.resetGrim();
        this.tickEndsToCancel = 0;
        this.onGround = false;
    }

    private boolean needsFallProtection() {
        return mc.player.isOnGround()
            && !mc.player.hasVehicle()
            && !mc.player.isGliding()
            && !mc.player.isTouchingWater()
            && !mc.player.isInLava()
            && !mc.player.getAbilities().flying
            && !mc.player.isInvulnerable()
            && this.lastFallDistance > mc.player.getAttributeValue(EntityAttributes.SAFE_FALL_DISTANCE)
            && this.lastY - mc.player.getY() > MIN_FALL_STEP;
    }

    private boolean isNearSolidEntity() {
        Box expand = mc.player.getBoundingBox().expand(ENTITY_CHECK_RADIUS);

        for (Entity otherEntity : mc.world.getOtherEntities(mc.player, expand)) {
            if (otherEntity instanceof AbstractBoatEntity || otherEntity instanceof ShulkerEntity || otherEntity instanceof HappyGhastEntity) {
                return true;
            }
        }

        return false;
    }

    private void startGrimLanding() {
        if (this.isNearSolidEntity()) {
            mc.player
                .networkHandler
                .sendPacket(
                    new Full(
                        mc.player.getX(),
                        mc.player.getY() + SPOOF_OFFSET_Y,
                        mc.player.getZ(),
                        mc.player.getYaw(),
                        mc.player.getPitch(),
                        true,
                        mc.player.horizontalCollision
                    )
                );
        } else {
            mc.player.networkHandler.sendPacket(new OnGroundOnly(true, mc.player.horizontalCollision));
            mc.player.networkHandler.sendPacket(ClientTickEndC2SPacket.INSTANCE);
            mc.player
                .networkHandler
                .sendPacket(
                    new PositionAndOnGround(mc.player.getX(), mc.player.getY(), mc.player.getZ(), true, mc.player.horizontalCollision)
                );
            this.tickEndsToCancel = Math.min(MAX_CANCELLED_TICKS, this.tickEndsToCancel + 1);
        }

        this.grimWaitTicks = 0;
        this.grimSetbackReceived = false;
        this.grimVelocityReceived = false;
        this.grimVelocityWaitTicks = 0;
    }

    private void resetGrim() {
        this.grimWaitTicks = -1;
        this.grimSetbackReceived = false;
        this.grimVelocityReceived = false;
        this.grimVelocityWaitTicks = 0;
    }

    private boolean hasReplaceableSpace(BlockPos pos) {
        return mc.world.getBlockState(pos).isReplaceable() && mc.world.getBlockState(pos.down()).isReplaceable();
    }

    private void useClutchItem() {
        BlockPos down = mc.player.getBlockPos().down();
        if (this.waterBucket.getValue() && this.hasReplaceableSpace(down) && this.placeClutchItem(Items.WATER_BUCKET, down)) {
            if (this.retrieveBucket.getValue() && InvUtil.getItemInHotBar(Items.BUCKET) != -1) {
                this.bucketPickupPending = true;
            }
        } else if (this.enderPearl.getValue()
            && this.stopWatchShadow.finished(5000.0)
            && !mc.player.getItemCooldownManager().isCoolingDown(Items.ENDER_PEARL.getDefaultStack())) {
            this.useHotbarItem(Items.ENDER_PEARL);
            this.stopWatchShadow.reset();
        } else if (!this.cobweb.getValue() || !this.hasReplaceableSpace(down) || !this.placeClutchItem(Items.COBWEB, down)) {
            if (this.powderSnowBucket.getValue() && this.hasReplaceableSpace(down)) {
                this.placeClutchItem(Items.POWDER_SNOW_BUCKET, down);
            }
        }
    }

    private boolean placeClutchItem(Item item, BlockPos vec) {
        int itemInHotBar = InvUtil.getItemInHotBar(item);
        if (itemInHotBar == -1) {
            return false;
        } else {
            int selectedSlot = mc.player.getInventory().getSelectedSlot();
            mc.player.getInventory().setSelectedSlot(itemInHotBar);
            mc.interactionManager.syncSelectedSlot();
            Vec3d pos = Vec3d.ofCenter(vec);
            BlockHitResult hitResult = new BlockHitResult(pos, Direction.UP, vec, false);
            mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hitResult);
            mc.player.swingHand(Hand.MAIN_HAND);
            mc.player.getInventory().setSelectedSlot(selectedSlot);
            mc.interactionManager.syncSelectedSlot();
            mc.player.fallDistance = 0.0;
            return true;
        }
    }

    private void useHotbarItem(Item item) {
        int itemInHotBar = InvUtil.getItemInHotBar(item);
        if (itemInHotBar != -1) {
            int selectedSlot = mc.player.getInventory().getSelectedSlot();
            mc.player.getInventory().setSelectedSlot(itemInHotBar);
            mc.interactionManager.syncSelectedSlot();
            mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
            mc.player.swingHand(Hand.MAIN_HAND);
            mc.player.getInventory().setSelectedSlot(selectedSlot);
            mc.interactionManager.syncSelectedSlot();
        }
    }

    private void pickUpWater() {
        this.bucketPickupPending = false;
        int itemInHotBar = InvUtil.getItemInHotBar(Items.BUCKET);
        if (itemInHotBar != -1) {
            this.useHotbarItem(Items.BUCKET);
            NotificationManager.send("No Fall: bucket retrieved", NotificationManager.Type.INFO, 2000L);
        }
    }
}
