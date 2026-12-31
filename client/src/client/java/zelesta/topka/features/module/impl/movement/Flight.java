package zelesta.topka.features.module.impl.movement;

import java.util.Queue;
import java.util.Random;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.PaneBlock;
import net.minecraft.client.input.Input;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.ShulkerEntity;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.common.CommonPongC2SPacket;
import net.minecraft.network.packet.c2s.common.KeepAliveC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket.Mode;
import net.minecraft.network.packet.c2s.play.ClientStatusC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket.Action;
import net.minecraft.network.packet.c2s.play.PlayerInputC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.Full;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.PositionAndOnGround;
import net.minecraft.network.packet.c2s.play.TeleportConfirmC2SPacket;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.MotionEvent;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.manager.rotation.RotationComponent;
import zelesta.topka.other.utils.aura.CombatUtil;
import zelesta.topka.other.utils.aura.ReloadTimer;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.MoveUtil;
import zelesta.topka.other.utils.player.PlacementUtil;
import zelesta.topka.other.utils.player.TargetPlaceUtil;
import zelesta.topka.other.utils.player.TimerSpeed;

@ModuleInfo(
    name = "Flight",
    category = Category.MOVEMENT,
    desc = "Creative-like flight"
)
@Environment(EnvType.CLIENT)
public class Flight extends Module {
    private final ModeSetting mode = new ModeSetting(
            this,
            "Mode",
            "Vanilla",
            "Velocity",
            "Glide",
            "RW Dragon",
            "Damage",
            "Grim",
            "Matrix",
            "GrimEntity",
            "BlockFly",
            "Levitation",
            "Ground",
            "FunTime",
            "Polar",
            "Vulcan"
        )
        .onAction(this::releaseBlinkOutsideBlockFly);
    private final SliderSetting vulcanSpeed = new SliderSetting(this, "Vulcan speed", 0.27F, 0.15F, 0.32F, 0.01F)
        .setVisible(() -> this.mode.is("Vulcan"));
    private final SliderSetting vulcanLift = new SliderSetting(this, "Vulcan lift", 0.06F, 0.02F, 0.08F, 0.005F)
        .setVisible(() -> this.mode.is("Vulcan"));
    private final BooleanSetting setbackDisable = new BooleanSetting(this, "Setback disable", true)
        .setVisible(() -> this.mode.is("Vulcan"));
    private final SliderSetting speed = new SliderSetting(this, "Speed", 1.0F, 0.1F, 5.0F, 0.1F);
    private final SliderSetting verticalSpeed = new SliderSetting(this, "Vertical speed", 0.5F, 0.1F, 2.0F, 0.05F);
    private final BooleanSetting onlyInWeb = new BooleanSetting(this, "Only in web", false);
    private final BooleanSetting antiKick = new BooleanSetting(this, "Anti kick", true).setVisible(() -> this.mode.is("Velocity"));
    private final SliderSetting boostTicks = new SliderSetting(this, "Boost ticks", 8.0F, 1.0F, 40.0F, 1.0F)
        .setVisible(() -> this.mode.is("Damage"));
    private final SliderSetting matrixSpeed = new SliderSetting(this, "Matrix speed", 1.0F, 0.1F, 5.0F, 0.1F)
        .setVisible(() -> this.mode.is("Matrix"));
    private final SliderSetting divide = new SliderSetting(this, "Divide", 2.0F, 1.0F, 4.0F, 0.5F).setVisible(() -> this.mode.is("Matrix"));
    private final SliderSetting packets = new SliderSetting(this, "Packets", 5.0F, 1.0F, 20.0F, 1.0F)
        .setVisible(() -> this.mode.is("Matrix"));
    private final SliderSetting timerSpeed = new SliderSetting(this, "Timer speed", 0.5F, 0.1F, 1.0F, 0.05F)
        .setVisible(() -> this.mode.is("Matrix"));
    private final BooleanSetting rotationFix = new BooleanSetting(this, "Rotation fix", true).setVisible(() -> this.mode.is("Matrix"));
    private final SliderSetting entityHSpeed = new SliderSetting(this, "Entity H speed", 0.6F, 0.1F, 1.1F, 0.05F)
        .setVisible(() -> this.mode.is("GrimEntity"));
    private final SliderSetting entityVSpeed = new SliderSetting(this, "Entity V speed", 0.3F, 0.05F, 1.1F, 0.05F)
        .setVisible(() -> this.mode.is("GrimEntity"));
    private final SliderSetting entityRange = new SliderSetting(this, "Entity range", 1.0F, 0.5F, 1.0F, 0.1F)
        .setVisible(() -> this.mode.is("GrimEntity"));
    private final BooleanSetting smart = new BooleanSetting(this, "Smart", true).setVisible(() -> this.mode.is("BlockFly"));
    private final SliderSetting interval = new SliderSetting(this, "Interval", 500.0F, 50.0F, 5000.0F, 10.0F)
        .setVisible(() -> this.mode.is("BlockFly") && !this.smart.getValue());
    private final SliderSetting maxQueue = new SliderSetting(this, "Max queue", 1000.0F, 100.0F, 5000.0F, 10.0F)
        .setVisible(() -> this.mode.is("BlockFly"));
    private final BooleanSetting airPlace = new BooleanSetting(this, "AirPlace", false).setVisible(() -> this.mode.is("BlockFly"));
    private final SliderSetting levitationSpeed = new SliderSetting(this, "Levitation speed", 0.6F, 0.1F, 1.5F, 0.05F)
        .setVisible(() -> this.mode.is("Levitation"));
    private static final int ELYTRA_START_DELAY_TICKS = 8;
    private static final double MAX_ENTITY_FLY_SPEED = 1.1;
    private static final double ENTITY_MODE_DAMPING = 0.65;
    private static final int MIN_BLINK_MILLIS = 150;
    private static final int MAX_BLINK_MILLIS = 250;
    private static final int LEVITATION_DURATION_TICKS = 1999;
    private static final int LEVITATION_AMPLIFIER = 1;
    private static final double LEVITATION_HORIZONTAL_FACTOR = 1.01;
    private static final double JUMP_VELOCITY = 0.42;
    private static final float FUNTIME_SPEED = 0.1F;
    private static final float PANE_JUMP_DELAY_MILLIS = 80.0F;
    private static final float PANE_PLACE_DELAY_MILLIS = 40.0F;
    private static final double POLAR_SPEED = 6.8;
    private static final double POLAR_UP_SPEED = 8.25;
    private static final double POLAR_BOB_SPEED = 0.1;
    private final Queue<Packet<?>> heldPackets = new ConcurrentLinkedQueue<>();
    private final Queue<Packet<?>> blinkPackets = new ConcurrentLinkedQueue<>();
    private final AtomicInteger pendingTeleports = new AtomicInteger();
    private final ReloadTimer reloadTimer = new ReloadTimer();
    private final ReloadTimer teleportTimer = new ReloadTimer();
    private final ReloadTimer blinkTimer = new ReloadTimer();
    private final Random blinkRandom = new Random();
    private final ReloadTimer paneJumpTimer = new ReloadTimer();
    private final ReloadTimer panePlaceTimer = new ReloadTimer();
    private final Random delayRandom = new Random();
    private boolean polarBobUp = true;
    private int antiKickTicks;
    private int damageBoostTicks;
    private double damageBoostY;
    private int elytraStartTicks;
    private boolean elytraStartPending;
    private boolean holdingPongs;
    private boolean releasingPongs;
    private boolean timerModified;
    private int blinkIntervalMillis;
    private boolean releasingBlink;
    private int groundModeTicks;
    private int teleportId;
    private int matrixCoastTicks;
    private int matrixBurstCount;
    private double x;
    private double y;
    private double z;
    private double spoofX;
    private double spoofZ;
    private float yaw;
    private float pitch;
    private int vulcanTicks;
    private int vulcanPauseTicks;
    private boolean vulcanDescending;

    public static Flight get() {
        return Instance.get(Flight.class);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.resetGrim();
        this.resetMatrix();
        this.resetBlink();
        this.resetVulcan();
        this.groundModeTicks = 0;
        this.polarBobUp = true;
        if (this.mode.is("Polar") && mc.player != null) {
            mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(mc.player, Mode.START_FALL_FLYING));
            Vec3d velocity = mc.player.getVelocity();
            mc.player.setVelocity(velocity.x, 0.03, velocity.z);
            mc.player.fallDistance = 0.0;
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        if (mc.player != null) {
            mc.player.getAbilities().flying = false;
            mc.player.getAbilities().allowFlying = false;
            if (this.mode.is("GrimEntity")) {
                Vec3d velocity = mc.player.getVelocity();
                mc.player.setVelocity(velocity.x * 0.65, velocity.y, velocity.z * 0.65);
            }
        }

        if (this.mode.is("Polar") && mc.player != null) {
            Vec3d velocity2 = mc.player.getVelocity();
            mc.player.setVelocity(0.0, velocity2.y, 0.0);
        }

        this.antiKickTicks = 0;
        this.damageBoostTicks = 0;
        this.releaseHeldPongs();
        this.releaseBlinkPackets();
        this.resetGrim();
        if (this.timerModified) {
            TimerSpeed.resetSpeed();
            this.timerModified = false;
        }

        this.resetMatrix();
        this.resetVulcan();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.resetGrim();
        this.teleportId = 0;
        this.resetMatrix();
        this.resetBlink();
        this.resetVulcan();
        this.groundModeTicks = 0;
        this.polarBobUp = true;
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (mc.player != null) {
            if (this.mode.is("Vulcan")
                && this.setbackDisable.getValue()
                && this.vulcanPauseTicks <= 0
                && !event.isSend()
                && event.getPacket() instanceof PlayerPositionLookS2CPacket) {
                mc.execute(() -> {
                    if (this.isEnabled() && this.mode.is("Vulcan")) {
                        this.setEnabled(false);
                    }
                });
            }

            if (this.mode.is("BlockFly")) {
                this.onBlinkPacket(event);
            } else if (this.passesWebCheck()) {
                if (this.mode.is("Damage")) {
                    if (!event.isSend()) {
                        if (event.getPacket() instanceof EntityVelocityUpdateS2CPacket entityVelocityUpdateS2CPacket && entityVelocityUpdateS2CPacket.getEntityId() == mc.player.getId()) {
                            Vec3d velocity = entityVelocityUpdateS2CPacket.getVelocity();
                            double damageBoostY = velocity.y / 8000.0;
                            if (damageBoostY > 0.2) {
                                this.damageBoostY = damageBoostY;
                                this.damageBoostTicks = this.boostTicks.getValue().intValue() * 2;
                            }
                        }
                    }
                } else {
                    if (this.mode.is("Grim")) {
                        this.onGrimPacket(event);
                    }

                    if (this.mode.is("Matrix")) {
                        this.onMatrixPacket(event);
                    }
                }
            }
        }
    }

    @EventHandler
    public void onMotion(MotionEvent event) {
        if (mc.player != null) {
            if (this.mode.is("Ground")) {
                if (this.groundModeTicks % 2 == 0) {
                    event.ground(true);
                    mc.player.setOnGround(true);
                }
            } else if (this.mode.is("FunTime")) {
                this.jumpUpPanes(event);
            } else if (this.passesWebCheck()) {
                if (this.mode.is("Matrix")) {
                    event.cancel();
                }
            }
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (!this.mode.is("Matrix") && this.timerModified) {
            TimerSpeed.resetSpeed();
            this.timerModified = false;
        }

        if (mc.player != null && mc.world != null) {
            if (this.mode.is("GrimEntity")) {
                this.updateGrimEntity();
            } else if (this.mode.is("BlockFly")) {
                this.tickBlockFly();
            } else if (this.mode.is("Levitation")) {
                this.tickLevitation();
            } else if (this.mode.is("Ground")) {
                this.tickGround();
            } else if (this.mode.is("FunTime")) {
                this.tickFunTime();
            } else if (this.mode.is("Polar")) {
                this.tickPolar();
            } else if (this.mode.is("Vulcan")) {
                this.tickVulcan();
            } else if (!this.passesWebCheck()) {
                if (this.mode.is("Vanilla")) {
                    mc.player.getAbilities().flying = false;
                    mc.player.getAbilities().allowFlying = false;
                }

                if (this.mode.is("Damage")) {
                    this.damageBoostTicks = 0;
                }

                if (this.mode.is("Grim") && this.elytraStartPending) {
                    this.releaseHeldPongs();
                }

                if (this.timerModified) {
                    TimerSpeed.resetSpeed();
                    this.timerModified = false;
                }
            } else if (this.mode.is("Vanilla")) {
                mc.player.getAbilities().allowFlying = true;
                mc.player.getAbilities().setFlySpeed(this.speed.getValue() / 5.0F);
            } else if (this.mode.is("Glide")) {
                Vec3d vec3d = this.inputVelocity(this.speed.getValue().floatValue());
                mc.player.setVelocity(vec3d.x, 0.023, vec3d.z);
            } else if (this.mode.is("RW Dragon")) {
                this.tickRwDragon();
            } else if (!this.mode.is("Damage")) {
                if (this.mode.is("Matrix")) {
                    this.tickMatrix();
                } else {
                    if (this.mode.is("Grim")) {
                        this.tickElytraStart();
                    }

                    Vec3d inputVelocity = this.inputVelocity(this.speed.getValue().floatValue());
                    boolean keyPressed = InputUtil.isKeyPressed(mc.getWindow(), mc.options.jumpKey.getDefaultKey().getCode());
                    boolean isKeyPressed = InputUtil.isKeyPressed(mc.getWindow(), mc.options.sneakKey.getDefaultKey().getCode());
                    double y2 = 0.0;
                    if (keyPressed) {
                        y2 += this.verticalSpeed.getValue().floatValue();
                    }

                    if (isKeyPressed) {
                        y2 -= this.verticalSpeed.getValue().floatValue();
                    }

                    mc.player.setVelocity(inputVelocity.x, y2, inputVelocity.z);
                    mc.player.fallDistance = 0.0;
                    if (this.mode.is("Velocity") && this.antiKick.getValue()) {
                        this.antiKickTicks++;
                        if (this.antiKickTicks >= 15) {
                            mc.player.setVelocity(inputVelocity.x, -0.04, inputVelocity.z);
                            this.antiKickTicks = 0;
                        }
                    }
                }
            } else {
                if (this.damageBoostTicks > 0 && this.damageBoostY > 0.0) {
                    this.damageBoostTicks--;
                    Vec3d vec3d3 = this.inputVelocity(this.speed.getValue().floatValue());
                    mc.player.setVelocity(vec3d3.x, this.damageBoostY, vec3d3.z);
                    mc.player.fallDistance = 0.0;
                } else {
                    this.damageBoostTicks = 0;
                }
            }
        }
    }

    private void tickMatrix() {
        this.x = mc.player.getX();
        this.y = mc.player.getY();
        this.z = mc.player.getZ();
        this.yaw = mc.player.getYaw();
        this.pitch = mc.player.getPitch();
        Vec3d vec3d = this.inputVelocity(1.0);
        double d = Math.sqrt(vec3d.x * vec3d.x + vec3d.z * vec3d.z);
        boolean flag8 = d > 1.0E-4;
        double d2 = 0.0;
        double d3 = 0.0;
        if (flag8) {
            d2 = vec3d.x / d;
            d3 = vec3d.z / d;
        }

        double matrixSpeed = 0.0;
        double matrixSpeed2 = 0.0;
        boolean pressed = mc.options.jumpKey.isPressed();
        boolean isPressed = mc.options.sneakKey.isPressed();
        if (!pressed && !isPressed) {
            if (flag8) {
                matrixSpeed = this.matrixSpeed.getValue().floatValue();
            }
        } else if (pressed) {
            matrixSpeed2 = this.matrixSpeed.getValue().floatValue();
            if (flag8) {
                matrixSpeed2 = this.matrixSpeed.getValue().floatValue() / Math.sqrt(2.0) / this.divide.getValue().floatValue();
                matrixSpeed = this.matrixSpeed.getValue().floatValue() / Math.sqrt(2.0) / this.divide.getValue().floatValue();
            }
        } else {
            matrixSpeed2 = -this.matrixSpeed.getValue();
            if (flag8) {
                matrixSpeed2 = -this.matrixSpeed.getValue() / Math.sqrt(2.0) / this.divide.getValue().floatValue();
                matrixSpeed = this.matrixSpeed.getValue().floatValue() / Math.sqrt(2.0) / this.divide.getValue().floatValue();
            }
        }

        int intValue = this.packets.getValue().intValue();
        if (this.reloadTimer.finished(4000.0)) {
            this.matrixCoastTicks = 3;
        }

        if (this.matrixCoastTicks > 0) {
            intValue = 1;
            matrixSpeed = 0.0;
            matrixSpeed2 = 0.0;
        }

        if (this.pendingTeleports.get() > 0 && this.teleportTimer.finished(1000.0)) {
            this.pendingTeleports.set(0);
        }

        if ((matrixSpeed != 0.0 || matrixSpeed2 != 0.0 || this.matrixCoastTicks > 0) && this.pendingTeleports.get() <= 0) {
            if (this.rotationFix.getValue()) {
                mc.player.networkHandler.sendPacket(new PositionAndOnGround(this.spoofX, this.y, this.spoofZ, false, false));
                this.teleportId++;
                mc.player.networkHandler.sendPacket(new TeleportConfirmC2SPacket(this.teleportId));
                this.pendingTeleports.incrementAndGet();
            }

            this.reloadTimer.reset();

            for (int i = 0; i < intValue; i++) {
                this.spoofX = this.x + 90.0 + Math.random() * 90.0;
                this.spoofZ = this.z + 90.0 + Math.random() * 90.0;
                if (this.matrixBurstCount > 0) {
                    mc.player
                        .networkHandler
                        .sendPacket(new PositionAndOnGround(this.x + d2 * matrixSpeed, this.y + matrixSpeed2, this.z + d3 * matrixSpeed, false, false));
                }

                mc.player.networkHandler.sendPacket(new Full(this.spoofX, this.y, this.spoofZ, this.yaw, this.pitch, false, false));
                this.teleportId++;
                mc.player.networkHandler.sendPacket(new TeleportConfirmC2SPacket(this.teleportId));
                this.pendingTeleports.incrementAndGet();
                if (this.matrixBurstCount > 0) {
                    mc.player.setPosition(this.x + d2 * matrixSpeed, this.y + matrixSpeed2, this.z + d3 * matrixSpeed);
                    this.x = mc.player.getX();
                    this.y = mc.player.getY();
                    this.z = mc.player.getZ();
                }
            }

            if (this.rotationFix.getValue()) {
                mc.player.networkHandler.sendPacket(new Full(this.x, this.y, this.z, this.yaw, this.pitch, false, false));
            }

            this.matrixBurstCount++;
        }

        mc.player.setVelocity(Vec3d.ZERO);
        mc.player.fallDistance = 0.0;
        TimerSpeed.setSpeed(this.timerSpeed.getValue());
        this.timerModified = true;
        if (this.matrixCoastTicks > 0) {
            this.matrixCoastTicks--;
        }
    }

    private void onMatrixPacket(EventPacket event) {
        if (!event.isSend()) {
            if (event.getPacket() instanceof PlayerPositionLookS2CPacket playerPositionLookS2CPacket) {
                event.cancel();
                this.teleportId = playerPositionLookS2CPacket.teleportId();
                mc.player.networkHandler.sendPacket(new TeleportConfirmC2SPacket(playerPositionLookS2CPacket.teleportId()));
                if (this.pendingTeleports.get() > 0) {
                    this.pendingTeleports.decrementAndGet();
                    this.teleportTimer.reset();
                }
            }
        }
    }

    private void resetMatrix() {
        this.pendingTeleports.set(0);
        this.matrixCoastTicks = 0;
        this.matrixBurstCount = 0;
        this.spoofX = 0.0;
        this.spoofZ = 0.0;
        this.reloadTimer.reset();
        this.teleportTimer.reset();
    }

    private void onGrimPacket(EventPacket event) {
        if (!this.releasingPongs) {
            Packet<?> packet = event.getPacket();
            if (event.isSend()) {
                if (packet instanceof CommonPongC2SPacket && this.holdingPongs) {
                    event.cancel();
                    if (this.heldPackets.isEmpty()) {
                        this.elytraStartPending = true;
                    }

                    this.heldPackets.add(packet);
                } else {
                    if (packet instanceof PlayerInteractEntityC2SPacket && this.holdingPongs && !this.heldPackets.isEmpty()) {
                        this.releaseHeldPongs();
                    }
                }
            } else if (packet instanceof PlayerPositionLookS2CPacket && this.holdingPongs && !this.heldPackets.isEmpty()) {
                this.releaseHeldPongs();
            } else {
                if (packet instanceof EntityVelocityUpdateS2CPacket entityVelocityUpdateS2CPacket && entityVelocityUpdateS2CPacket.getEntityId() == mc.player.getId()) {
                    if (this.holdingPongs || !this.heldPackets.isEmpty()) {
                        return;
                    }

                    this.elytraStartTicks = 0;
                    this.holdingPongs = true;
                    event.cancel();
                }
            }
        }
    }

    private void tickElytraStart() {
        if (this.elytraStartPending) {
            this.elytraStartTicks++;
            if (this.elytraStartTicks >= 8) {
                mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(mc.player, Mode.START_FALL_FLYING));
                this.elytraStartTicks = 0;
                this.elytraStartPending = false;
            }
        }
    }

    private void releaseHeldPongs() {
        if (mc.player == null) {
            this.heldPackets.clear();
        } else {
            this.releasingPongs = true;

            Packet<?> packet;
            try {
                while ((packet = this.heldPackets.poll()) != null) {
                    mc.player.networkHandler.sendPacket(packet);
                }
            } finally {
                this.releasingPongs = false;
            }
        }
    }

    private void resetGrim() {
        this.elytraStartTicks = 0;
        this.elytraStartPending = false;
        this.holdingPongs = false;
        this.heldPackets.clear();
    }

    private void releaseBlinkOutsideBlockFly() {
        if (!this.mode.is("BlockFly")) {
            this.releaseBlinkPackets();
        }
    }

    private void updateGrimEntity() {
        if (!mc.world
            .getOtherEntities(
                mc.player,
                mc.player.getBoundingBox().expand(this.entityRange.getValue().floatValue()),
                entity -> entity instanceof AbstractBoatEntity || entity instanceof ShulkerEntity
            )
            .isEmpty()) {
            Vec3d vec3d = this.inputVelocity(this.entityHSpeed.getValue().floatValue());
            double d = Math.hypot(vec3d.x, vec3d.z);
            if (d > this.entityHSpeed.getValue().floatValue()) {
                vec3d = vec3d.multiply(this.entityHSpeed.getValue().floatValue() / d);
            }

            double y2 = 0.0;
            if (mc.options.jumpKey.isPressed()) {
                y2 += this.entityVSpeed.getValue().floatValue();
            }

            if (mc.options.sneakKey.isPressed()) {
                y2 -= this.entityVSpeed.getValue().floatValue();
            }

            double d2 = Math.sqrt(vec3d.x * vec3d.x + y2 * y2 + vec3d.z * vec3d.z);
            if (d2 > 1.1) {
                double value4 = 1.1 / d2;
                vec3d = vec3d.multiply(value4);
                y2 *= value4;
            }

            mc.player.setVelocity(vec3d.x, y2, vec3d.z);
            mc.player.fallDistance = 0.0;
        }
    }

    private void tickBlockFly() {
        if (this.airPlace.getValue()) {
            this.placeBlockBelow();
        }

        if (!this.blinkPackets.isEmpty() && this.blinkTimer.finished(this.blinkIntervalMillis)) {
            this.releaseBlinkPackets();
            this.blinkTimer.reset();
            this.blinkIntervalMillis = this.nextBlinkInterval();
        }
    }

    private void placeBlockBelow() {
        if (mc.interactionManager != null) {
            BlockPos down = BlockPos.ofFloored(mc.player.getEntityPos()).down();
            if (mc.world.getBlockState(down).isReplaceable()) {
                int slot = this.placeableHotbarSlot();
                if (slot != -1) {
                    BlockHitResult blockHitResult = new BlockHitResult(Vec3d.ofCenter(down).add(0.0, 0.5, 0.0), Direction.UP, down, false);
                    PlacementUtil.aimAt(blockHitResult.getPos());
                    TargetPlaceUtil.place(blockHitResult, slot, true);
                }
            }
        }
    }

    private int placeableHotbarSlot() {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.getItem() instanceof BlockItem blockItem && !blockItem.getBlock().getDefaultState().isReplaceable()) {
                return i;
            }
        }

        return -1;
    }

    private void onBlinkPacket(EventPacket event) {
        if (event.isSend() && !this.releasingBlink) {
            Packet<?> packet = event.getPacket();
            if (!isSentImmediately(packet) && this.blinkPackets.size() < this.maxQueue.getValue().intValue()) {
                event.cancel();
                this.blinkPackets.add(packet);
            }
        }
    }

    private void tickLevitation() {
        if (mc.player.hasStatusEffect(StatusEffects.LEVITATION)) {
            mc.player.addStatusEffect(new StatusEffectInstance(StatusEffects.LEVITATION, LEVITATION_DURATION_TICKS, 1));
            Vec3d velocity = mc.player.getVelocity();
            mc.player.setVelocity(velocity.x * LEVITATION_HORIZONTAL_FACTOR, this.levitationSpeed.getValue().floatValue(), velocity.z * LEVITATION_HORIZONTAL_FACTOR);
            mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
            mc.player
                .networkHandler
                .sendPacket(
                    new PlayerActionC2SPacket(Action.START_DESTROY_BLOCK, mc.player.getBlockPos().offset(Direction.UP), Direction.UP)
                );
            mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(mc.player, Mode.START_FALL_FLYING));
            mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(mc.player, Mode.STOP_SPRINTING));
        }
    }

    private void tickGround() {
        this.groundModeTicks++;
        if (this.groundModeTicks % 2 == 0) {
            if (this.groundModeTicks % 4 == 0) {
                mc.player.setVelocity(mc.player.getVelocity().x, JUMP_VELOCITY, mc.player.getVelocity().z);
            } else {
                mc.player.jump();
            }

            mc.player.fallDistance = 0.0;
        }
    }

    private void releaseBlinkPackets() {
        if (mc.player == null) {
            this.blinkPackets.clear();
        } else {
            this.releasingBlink = true;

            Packet<?> packet;
            try {
                while ((packet = this.blinkPackets.poll()) != null) {
                    mc.player.networkHandler.sendPacket(packet);
                }
            } finally {
                this.releasingBlink = false;
            }
        }
    }

    private static boolean isSentImmediately(Packet<?> packet) {
        return packet instanceof PlayerMoveC2SPacket
            || packet instanceof ClientCommandC2SPacket
            || packet instanceof PlayerInputC2SPacket
            || packet instanceof CommonPongC2SPacket
            || packet instanceof KeepAliveC2SPacket
            || packet instanceof ClientStatusC2SPacket;
    }

    private int nextBlinkInterval() {
        return !this.smart.getValue() ? this.interval.getValue().intValue() : MIN_BLINK_MILLIS + this.blinkRandom.nextInt(101);
    }

    private void resetBlink() {
        this.blinkPackets.clear();
        this.releasingBlink = false;
        this.blinkTimer.reset();
        this.blinkIntervalMillis = this.nextBlinkInterval();
    }

    private boolean passesWebCheck() {
        return !this.onlyInWeb.getValue() || CombatUtil.isPlayerInWeb();
    }

    private Vec3d inputVelocity(double d) {
        Vec3d vec = Vec3d.fromPolar(0.0F, mc.player.getYaw());
        Vec3d vec2 = Vec3d.fromPolar(0.0F, mc.player.getYaw() + 90.0F);
        double x2 = 0.0;
        double z2 = 0.0;
        Input input = mc.player.input;
        if (input != null) {
            if (input.playerInput.forward()) {
                x2 += vec.x * d;
                z2 += vec.z * d;
            }

            if (input.playerInput.backward()) {
                x2 -= vec.x * d;
                z2 -= vec.z * d;
            }

            if (input.playerInput.left()) {
                x2 -= vec2.x * d;
                z2 -= vec2.z * d;
            }

            if (input.playerInput.right()) {
                x2 += vec2.x * d;
                z2 += vec2.z * d;
            }
        }

        return new Vec3d(x2, 0.0, z2);
    }

    private void tickRwDragon() {
        if (mc.player.getAbilities().flying) {
            mc.player.setVelocity(Vec3d.ZERO);
            boolean keyPressed = InputUtil.isKeyPressed(mc.getWindow(), mc.options.jumpKey.getDefaultKey().getCode());
            boolean isKeyPressed = InputUtil.isKeyPressed(mc.getWindow(), mc.options.sneakKey.getDefaultKey().getCode());
            Input input = mc.player.input;
            boolean flag8 = input != null
                && (input.playerInput.forward() || input.playerInput.backward() || input.playerInput.left() || input.playerInput.right());
            if (flag8) {
                Vec3d vec3d = this.inputVelocity(!keyPressed && !isKeyPressed ? 1.09 : 0.7);
                mc.player.setVelocity(vec3d.x, mc.player.getVelocity().y, vec3d.z);
            }

            if (isKeyPressed && !flag8) {
                mc.player.setVelocity(0.0, -1.0, 0.0);
            } else if (keyPressed && !flag8) {
                mc.player.setVelocity(0.0, 1.0, 0.0);
            }

            if (isKeyPressed) {
                mc.player.setVelocity(mc.player.getVelocity().x, -0.74, mc.player.getVelocity().z);
            } else if (keyPressed) {
                mc.player.setVelocity(mc.player.getVelocity().x, 0.74, mc.player.getVelocity().z);
            }

            mc.player.fallDistance = 0.0;
        }
    }

    private void jumpUpPanes(MotionEvent event) {
        Direction horizontalFacing = mc.player.getHorizontalFacing();
        BlockPos offset = BlockPos.ofFloored(mc.player.getEntityPos()).offset(horizontalFacing);
        BlockPos ofFloored = BlockPos.ofFloored(mc.player.getEntityPos());
        if (this.isPaneAt(offset) || this.isPaneAt(ofFloored)) {
            float f = PANE_JUMP_DELAY_MILLIS + this.delayRandom.nextFloat(25.0F);
            if (this.paneJumpTimer.finished(f) && mc.player.horizontalCollision) {
                event.ground(true);
                mc.player.setOnGround(true);
                mc.player.jump();
                mc.player.fallDistance = 0.0;
                this.paneJumpTimer.reset();
            }
        }
    }

    private void tickFunTime() {
        if (MoveUtil.isMoving()) {
            MoveUtil.setSpeed(0.1F);
        }

        this.placePaneBelow();
    }

    private void placePaneBelow() {
        float f = 40.0F + this.delayRandom.nextFloat(20.0F);
        if (this.panePlaceTimer.finished(f)) {
            BlockPos ofFloored = BlockPos.ofFloored(mc.player.getEntityPos());
            BlockPos pos = ofFloored;
            BlockPos down = ofFloored.down();
            if (!mc.world.getBlockState(ofFloored).isAir()) {
                pos = ofFloored.up();
                down = pos.down();
            }

            if (mc.world.getBlockState(pos).isAir()) {
                BlockState blockState = mc.world.getBlockState(down);
                if (blockState.isSolidBlock(mc.world, down) || this.isPaneAt(down)) {
                    if (this.placePane(down, Direction.UP)) {
                        this.panePlaceTimer.reset();
                    }
                }
            }
        }
    }

    private boolean placePane(BlockPos blockPos, Direction direction) {
        if (mc.player.currentScreenHandler != mc.player.playerScreenHandler) {
            return false;
        } else {
            int slot = this.paneSlot(true);
            if (slot != -1) {
                int selectedSlot = mc.player.getInventory().getSelectedSlot();
                mc.player.getInventory().setSelectedSlot(slot);
                mc.interactionManager.syncSelectedSlot();
                boolean flag8 = this.placeAgainst(blockPos, direction);
                mc.player.getInventory().setSelectedSlot(selectedSlot);
                mc.interactionManager.syncSelectedSlot();
                return flag8;
            } else {
                int slotId = this.paneSlot(false);
                if (slotId == -1) {
                    return false;
                } else {
                    int button = this.emptyHotbarSlot();
                    if (button == -1) {
                        return false;
                    } else {
                        int selectedSlot2 = mc.player.getInventory().getSelectedSlot();
                        mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, slotId, button, SlotActionType.SWAP, mc.player);
                        mc.player.getInventory().setSelectedSlot(button);
                        mc.interactionManager.syncSelectedSlot();
                        boolean flag9 = this.placeAgainst(blockPos, direction);
                        mc.player.getInventory().setSelectedSlot(selectedSlot2);
                        mc.interactionManager.syncSelectedSlot();
                        mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, slotId, button, SlotActionType.SWAP, mc.player);
                        return flag9;
                    }
                }
            }
        }
    }

    private boolean placeAgainst(BlockPos blockPos, Direction side) {
        if (mc.interactionManager == null) {
            return false;
        } else {
            this.aimAtBlockFace(blockPos, side);
            BlockHitResult hitResult = new BlockHitResult(Vec3d.ofCenter(blockPos), side, blockPos, false);
            return mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hitResult).isAccepted();
        }
    }

    private void aimAtBlockFace(BlockPos vec, Direction direction) {
        Vec3d vec2 = Vec3d.ofCenter(vec).add(Vec3d.of(direction.getVector()).multiply(0.5));
        RotationComponent.update(this.rotationTo(vec2), 255.0F, 255.0F, 0, 50);
    }

    private Rotation rotationTo(Vec3d vec) {
        Vec3d vec2 = vec.subtract(mc.player.getEyePos());
        float degrees = (float)Math.toDegrees(Math.atan2(vec2.z, vec2.x)) - 90.0F;
        float pitch = (float)MathHelper.clamp(-Math.toDegrees(Math.atan2(vec2.y, Math.hypot(vec2.x, vec2.z))), -90.0, 90.0);
        return new Rotation(MathHelper.wrapDegrees(degrees), pitch);
    }

    private int paneSlot(boolean flag8) {
        int i = flag8 ? 0 : 9;
        int i2 = flag8 ? 9 : 36;

        for (int j = i; j < i2; j++) {
            ItemStack stack = mc.player.getInventory().getStack(j);
            if (this.isPaneItem(stack.getItem())) {
                return j;
            }
        }

        return -1;
    }

    private int emptyHotbarSlot() {
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).isEmpty()) {
                return i;
            }
        }

        return -1;
    }

    private boolean isPaneAt(BlockPos pos) {
        BlockState blockState = mc.world.getBlockState(pos);
        Block block = blockState.getBlock();
        return block instanceof PaneBlock && block != Blocks.IRON_BARS;
    }

    private boolean isPaneItem(Item item) {
        if (!(item instanceof BlockItem blockItem)) {
            return false;
        } else {
            Block block = blockItem.getBlock();
            return block instanceof PaneBlock && block != Blocks.IRON_BARS;
        }
    }

    private void tickPolar() {
        double radians = Math.toRadians(mc.player.getYaw());
        double x2 = 0.0;
        double z2 = 0.0;
        if (mc.options.forwardKey.isPressed()) {
            x2 -= Math.sin(radians) * 6.8;
            z2 += Math.cos(radians) * 6.8;
        }

        if (mc.options.backKey.isPressed()) {
            x2 += Math.sin(radians) * 6.8;
            z2 -= Math.cos(radians) * 6.8;
        }

        if (mc.options.leftKey.isPressed()) {
            x2 -= Math.cos(radians) * 6.8;
            z2 -= Math.sin(radians) * 6.8;
        }

        if (mc.options.rightKey.isPressed()) {
            x2 += Math.cos(radians) * 6.8;
            z2 += Math.sin(radians) * 6.8;
        }

        double y2;
        if (mc.options.jumpKey.isPressed()) {
            y2 = POLAR_UP_SPEED;
        } else if (mc.options.sneakKey.isPressed()) {
            y2 = -1.4;
        } else {
            if (this.polarBobUp) {
                y2 = POLAR_BOB_SPEED;
            } else {
                y2 = -0.1;
            }

            if (mc.player.age % 2 == 0) {
                this.polarBobUp = !this.polarBobUp;
            }
        }

        mc.player.fallDistance = 0.0;
        mc.player.setVelocity(x2, y2, z2);
    }

    private void tickVulcan() {
        if (this.vulcanPauseTicks > 0) {
            this.vulcanPauseTicks--;
        }

        if (mc.player.isTouchingWater() || mc.player.isInLava() || mc.player.isClimbing() || mc.player.isGliding()) {
            this.resetVulcan();
        } else if (mc.player.isOnGround()) {
            this.vulcanDescending = false;
            this.vulcanTicks = 0;
            this.vulcanPauseTicks = 8;
            mc.player.jump();
            this.moveHorizontally(Math.min(this.vulcanSpeed.getValue(), 0.22F), mc.player.getVelocity().y);
        } else if (!this.vulcanDescending) {
            this.moveHorizontally(Math.min(this.vulcanSpeed.getValue(), 0.22F), mc.player.getVelocity().y);
            if (mc.player.getVelocity().y <= 0.0) {
                this.vulcanDescending = true;
                this.vulcanTicks = 0;
            }
        } else {
            this.vulcanTicks++;
            float vulcanSpeed = this.vulcanSpeed.getValue();
            if (mc.player.horizontalCollision) {
                vulcanSpeed *= 0.55F;
            }

            if (this.vulcanTicks % 7 == 0) {
                vulcanSpeed *= 0.82F;
            }

            double d;
            if (mc.options.sneakKey.isPressed()) {
                d = -0.145;
            } else if (mc.options.jumpKey.isPressed()) {
                d = this.vulcanTicks % 3 == 0 ? this.vulcanLift.getValue().floatValue() : -0.018;
            } else {
                d = this.vulcanTicks % 5 == 0 ? -0.105 : -0.075;
            }

            this.moveHorizontally(vulcanSpeed, d);
        }
    }

    private void moveHorizontally(float f, double y2) {
        if (!MoveUtil.isMoving()) {
            mc.player.setVelocity(0.0, y2, 0.0);
        } else {
            float yaw = mc.player.getYaw();
            float forwardSpeed = mc.player.forwardSpeed;
            float sidewaysSpeed = mc.player.sidewaysSpeed;
            float f2 = yaw;
            if (forwardSpeed != 0.0F) {
                if (sidewaysSpeed > 0.0F) {
                    f2 = yaw + (forwardSpeed > 0.0F ? -45.0F : 45.0F);
                } else if (sidewaysSpeed < 0.0F) {
                    f2 = yaw + (forwardSpeed > 0.0F ? 45.0F : -45.0F);
                }

                sidewaysSpeed = 0.0F;
                forwardSpeed = forwardSpeed > 0.0F ? 1.0F : -1.0F;
            }

            double radians = Math.toRadians(f2 + 90.0F);
            double d = Math.cos(radians);
            double d2 = Math.sin(radians);
            double x2 = forwardSpeed * f * d + sidewaysSpeed * f * d2;
            double z2 = forwardSpeed * f * d2 - sidewaysSpeed * f * d;
            mc.player.setVelocity(x2, y2, z2);
        }
    }

    private void resetVulcan() {
        this.vulcanTicks = 0;
        this.vulcanPauseTicks = 8;
        this.vulcanDescending = false;
    }
}
