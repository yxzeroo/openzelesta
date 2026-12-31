package zelesta.topka.features.module.impl.movement;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import lombok.Getter;
import lombok.experimental.Accessors;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Items;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.Full;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.LookAndOnGround;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.combat.AttackAura;
import zelesta.topka.other.manager.event_impl.EventMoveInput;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.MoveEvent;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.ArmorUtil;

@ModuleInfo(
    name = "Air Stuck",
    category = Category.MOVEMENT,
    desc = "Freeze in mid-air"
)
@Environment(EnvType.CLIENT)
@Getter
@Accessors(fluent = true)
public class AirStuck extends Module {
    private final ModeSetting mode = new ModeSetting(this, "Mode", "Default", "Elytra");
    private final BooleanSetting catchMoment = new BooleanSetting(this, "Catch moment", false).setVisible(() -> this.mode.is("Default"));
    private final BooleanSetting timingStuck = new BooleanSetting(this, "Timing stuck", false).setVisible(() -> this.mode.is("Default"));
    private final BooleanSetting rotationBypass = new BooleanSetting(this, "Rotation bypass", true);
    private final BooleanSetting flushOnDisable = new BooleanSetting(this, "Flush on disable", false)
        .setVisible(() -> this.mode.is("Default"));
    private final SliderSetting autoDisable = new SliderSetting(this, "Auto disable", 0.0F, 0.0F, 30.0F, 1.0F)
        .setVisible(() -> this.mode.is("Default"));
    private final BooleanSetting autoSwap = new BooleanSetting(this, "Swap elytra", false).setVisible(() -> this.mode.is("Elytra"));
    private final SliderSetting speed = new SliderSetting(this, "Speed", 2.0F, 0.1F, 10.0F, 0.1F).setVisible(() -> this.mode.is("Elytra"));
    private static final double TARGET_RANGE = 6.0;
    private static final double TARGET_HEIGHT_TOLERANCE = 0.25;
    private static final int MAX_HELD_PACKETS = 120;
    private static final long SWAP_COOLDOWN_MILLIS = 600L;
    private final Object packetLock = new Object();
    private final Deque<Packet<?>> heldPackets = new ArrayDeque<>();
    private volatile boolean flushing;
    private volatile boolean resyncRequested;
    private long enabledAt;
    private long lastSwapAt;
    private boolean swappedToChestplate;
    private ClientPlayerEntity boundPlayer;
    private ClientWorld boundWorld;
    private volatile Vec3d stuckPos;
    private Vec3d savedVelocity;
    private double peakY = Double.NaN;
    private volatile boolean stuck;

    public static AirStuck getInstance() {
        return Instance.get(AirStuck.class);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.resetState();
        this.enabledAt = System.currentTimeMillis();
        if (mc.player != null && mc.world != null) {
            this.boundPlayer = mc.player;
            this.boundWorld = mc.world;
            if (this.mode.is("Default") && this.catchMoment.getValue()) {
                this.peakY = mc.player.isOnGround() ? Double.NaN : mc.player.getY();
            }
        }
    }

    @Override
    public void onDisable() {
        boolean isSameSession = this.isSameSession();
        Vec3d velocity = isSameSession && this.mode.is("Default") && this.stuck && isFinite(this.savedVelocity) ? this.savedVelocity : null;
        boolean flag2 = isSameSession && this.mode.is("Elytra") && this.swappedToChestplate && this.autoSwap.getValue() && this.canSwapArmor();
        boolean flag3 = isSameSession && this.flushOnDisable.getValue();
        this.stuck = false;
        this.stuckPos = null;
        this.savedVelocity = null;
        if (flag2) {
            this.equipElytra();
        }

        if (flag3) {
            this.flushHeldPackets();
        } else {
            this.clearHeldPackets();
        }

        if (velocity != null && this.isSameSession()) {
            mc.player.setVelocity(velocity);
        }

        this.resetState();
        super.onDisable();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.resetState();
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            if (mc.player != this.boundPlayer || mc.world != this.boundWorld) {
                this.resetState();
                this.boundPlayer = mc.player;
                this.boundWorld = mc.world;
                this.enabledAt = System.currentTimeMillis();
            }

            if (mc.player.age >= 2 && !(mc.currentScreen instanceof LevelLoadingScreen)) {
                if (this.resyncRequested) {
                    this.resyncRequested = false;
                    this.unfreeze(false);
                    this.peakY = mc.player.isOnGround() ? Double.NaN : mc.player.getY();
                }

                if (this.mode.is("Elytra")) {
                    this.tickStuck();
                } else if (this.autoDisable.getValue() > 0.0F
                    && System.currentTimeMillis() - this.enabledAt >= this.autoDisable.getValue().longValue() * 1000L) {
                    this.setEnabled(false);
                } else {
                    if (this.shouldStick()) {
                        if (!this.stuck) {
                            this.freeze();
                        }

                        this.holdPosition();
                    } else {
                        if (this.stuck) {
                            this.unfreeze(true);
                        }

                        if (this.hasHeldPackets()) {
                            this.flushHeldPackets();
                        }
                    }
                }
            }
        } else {
            this.resetState();
        }
    }

    @EventHandler
    public void onMove(MoveEvent event) {
        if (this.stuck && this.isSameSession()) {
            event.setMovement(Vec3d.ZERO);
        }
    }

    @EventHandler
    public void onMoveInput(EventMoveInput event) {
        if (this.stuck && !this.mode.is("Elytra") && this.isSameSession()) {
            event.setForward(0.0F);
            event.setStrafe(0.0F);
            boolean sneak = event.getInput() != null && event.getInput().sneak();
            event.setInput(new PlayerInput(false, false, false, false, false, sneak, false));
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (!this.flushing) {
            if (!event.isSend()) {
                if (this.stuck && event.getPacket() instanceof PlayerPositionLookS2CPacket) {
                    this.resyncRequested = true;
                }
            } else if (this.stuck && this.isSameSession() && mc.player.networkHandler != null) {
                Packet<?> packet = event.getPacket();
                if (packet instanceof PlayerMoveC2SPacket playerMoveC2SPacket) {
                    if (this.rotationBypass.getValue() && playerMoveC2SPacket instanceof LookAndOnGround) {
                        Vec3d stuckPos = this.stuckPos;
                        if (stuckPos == null) {
                            stuckPos = new Vec3d(mc.player.getX(), mc.player.getY(), mc.player.getZ());
                        }

                        event.setPacket(
                            new Full(
                                stuckPos.x,
                                stuckPos.y,
                                stuckPos.z,
                                playerMoveC2SPacket.getYaw(mc.player.getYaw()),
                                playerMoveC2SPacket.getPitch(mc.player.getPitch()),
                                false,
                                mc.player.horizontalCollision
                            )
                        );
                    } else {
                        event.cancel();
                        if (this.mode.is("Default") && this.flushOnDisable.getValue() && !this.rotationBypass.getValue()) {
                            this.holdPacket(packet);
                        }
                    }
                }
            }
        }
    }

    private void tickStuck() {
        if (this.autoSwap.getValue()
            && ArmorUtil.isChestEquippedWith(Items.ELYTRA)
            && !this.swappedToChestplate
            && this.canSwapArmor()
            && System.currentTimeMillis() - this.lastSwapAt >= SWAP_COOLDOWN_MILLIS
            && ArmorUtil.releaseChest(Items.ELYTRA)) {
            this.swappedToChestplate = true;
            this.lastSwapAt = System.currentTimeMillis();
        }

        if (mc.player.isGliding()) {
            this.stuck = false;
            this.stuckPos = null;
            this.savedVelocity = null;
        } else {
            if (mc.options.forwardKey.isPressed()) {
                this.stuck = false;
                this.stuckPos = null;
                this.savedVelocity = null;
                double radians = Math.toRadians(mc.player.getYaw());
                double x = -Math.sin(radians) * this.speed.getValue().floatValue() * 0.1;
                double z = Math.cos(radians) * this.speed.getValue().floatValue() * 0.1;
                mc.player.setVelocity(x, 0.0, z);
                mc.player.fallDistance = 0.0;
            } else {
                if (!this.stuck) {
                    this.freeze();
                }

                this.holdPosition();
            }
        }
    }

    private void freeze() {
        if (mc.player != null) {
            this.savedVelocity = mc.player.getVelocity();
            this.stuckPos = new Vec3d(mc.player.getX(), mc.player.getY(), mc.player.getZ());
            this.peakY = this.stuckPos.y;
            this.stuck = true;
            if (mc.player.isSprinting()) {
                mc.player.setSprinting(false);
            }
        }
    }

    private void holdPosition() {
        if (mc.player != null && this.stuckPos != null) {
            mc.player.setVelocity(Vec3d.ZERO);
            mc.player.setPosition(this.stuckPos.x, this.stuckPos.y, this.stuckPos.z);
            mc.player.fallDistance = 0.0;
            if (mc.player.isSprinting()) {
                mc.player.setSprinting(false);
            }
        }
    }

    private void unfreeze(boolean velocityInternal) {
        if (velocityInternal && this.savedVelocity != null && this.isSameSession()) {
            mc.player.setVelocity(this.savedVelocity);
        }

        this.stuck = false;
        this.stuckPos = null;
        this.savedVelocity = null;
    }

    private boolean shouldStick() {
        if (this.mode.is("Elytra") || mc.player == null || mc.world == null) {
            return false;
        } else if (mc.player.isOnGround()) {
            this.peakY = Double.NaN;
            return false;
        } else {
            if (this.timingStuck.getValue()) {
                LivingEntity target = AttackAura.target;
                if (target == null || !target.isAlive()) {
                    return false;
                }

                if (mc.player.distanceTo(target) > TARGET_RANGE) {
                    return false;
                }

                if (target.getY() + target.getHeight() * 0.5 >= mc.player.getY() - TARGET_HEIGHT_TOLERANCE) {
                    return false;
                }
            }

            if (this.catchMoment.getValue() && !this.stuck) {
                double getY = mc.player.getY();
                if (Double.isNaN(this.peakY) || getY > this.peakY) {
                    this.peakY = getY;
                    return false;
                }

                if (getY >= this.peakY) {
                    return false;
                }
            }

            return true;
        }
    }

    private void holdPacket(Packet<?> packet) {
        synchronized (this.packetLock) {
            while (this.heldPackets.size() >= MAX_HELD_PACKETS) {
                this.heldPackets.pollFirst();
            }

            this.heldPackets.addLast(packet);
        }
    }

    private boolean hasHeldPackets() {
        synchronized (this.packetLock) {
            return !this.heldPackets.isEmpty();
        }
    }

    private void clearHeldPackets() {
        synchronized (this.packetLock) {
            this.heldPackets.clear();
        }
    }

    private List<Packet<?>> drainHeldPackets() {
        synchronized (this.packetLock) {
            if (this.heldPackets.isEmpty()) {
                return List.of();
            } else {
                List<Packet<?>> packets = new ArrayList<>(this.heldPackets);
                this.heldPackets.clear();
                return packets;
            }
        }
    }

    private void flushHeldPackets() {
        if (!this.flushing) {
            List<Packet<?>> drainHeldPackets = this.drainHeldPackets();
            if (!drainHeldPackets.isEmpty() && this.isSameSession() && mc.player.networkHandler != null) {
                ClientConnection connection = mc.player.networkHandler.getConnection();
                if (connection != null && connection.isOpen()) {
                    this.flushing = true;

                    try {
                        for (Packet packet : drainHeldPackets) {
                            if (!this.isSameSession() || mc.player.networkHandler == null || !connection.isOpen()) {
                                break;
                            }

                            connection.send(packet, null);
                        }
                    } finally {
                        this.flushing = false;
                    }
                }
            }
        }
    }

    private static boolean isFinite(Vec3d vec) {
        return vec != null && Double.isFinite(vec.x) && Double.isFinite(vec.y) && Double.isFinite(vec.z);
    }

    private boolean canSwapArmor() {
        return mc.player != null
            && mc.world != null
            && mc.interactionManager != null
            && mc.player.currentScreenHandler == mc.player.playerScreenHandler;
    }

    private void equipElytra() {
        if (!ArmorUtil.isChestEquippedWith(Items.ELYTRA)) {
            if (!ArmorUtil.equipChest(Items.ELYTRA)) {
                int slotId = this.elytraSlot();
                if (slotId != -1) {
                    int syncId = mc.player.playerScreenHandler.syncId;
                    mc.interactionManager.clickSlot(syncId, slotId, 0, SlotActionType.PICKUP, mc.player);
                    mc.interactionManager.clickSlot(syncId, 6, 0, SlotActionType.PICKUP, mc.player);
                    mc.interactionManager.clickSlot(syncId, slotId, 0, SlotActionType.PICKUP, mc.player);
                }
            }
        }
    }

    private int elytraSlot() {
        for (int i = 0; i < 36; i++) {
            if (mc.player.getInventory().getStack(i).isOf(Items.ELYTRA)) {
                return i < 9 ? i + 36 : i;
            }
        }

        return -1;
    }

    private boolean isSameSession() {
        return mc.player != null && mc.world != null && mc.player == this.boundPlayer && mc.world == this.boundWorld;
    }

    private void resetState() {
        this.clearHeldPackets();
        this.flushing = false;
        this.resyncRequested = false;
        this.swappedToChestplate = false;
        this.lastSwapAt = 0L;
        this.boundPlayer = null;
        this.boundWorld = null;
        this.stuckPos = null;
        this.savedVelocity = null;
        this.peakY = Double.NaN;
        this.stuck = false;
    }
}
