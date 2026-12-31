package zelesta.topka.features.module.impl.combat;

import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPosition;
import net.minecraft.entity.TrackedPosition;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.s2c.common.DisconnectS2CPacket;
import net.minecraft.network.packet.s2c.common.KeepAliveS2CPacket;
import net.minecraft.network.packet.s2c.play.BundleS2CPacket;
import net.minecraft.network.packet.s2c.play.ChatMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.EnterReconfigurationS2CPacket;
import net.minecraft.network.packet.s2c.play.EntitiesDestroyS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityAnimationS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityDamageS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityPositionS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityPositionSyncS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityTrackerUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.GameJoinS2CPacket;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.HealthUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ParticleS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundFromEntityS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import zelesta.engine.PreLaunch;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.inject.PlayerInteractEntityC2SPacketAccessor;
import zelesta.topka.other.manager.event_impl.AttackEvent;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.render.BoxRenderer;

@ModuleInfo(
    name = "BackTrack",
    desc = "Delays target positions",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class BackTrack extends Module {
    private static volatile boolean nativeModuleGate = false;

    static {
        PreLaunch.confirmNativeTrust(BackTrack.class);
    }

    private static final Logger LOGGER = LoggerFactory.getLogger("client/BackTrack");
    private static final float MAX_TARGET_DISTANCE_SQUARED = 400.0F;
    private static final long RESYNC_PAUSE_MS = 2000L;
    private static final long TARGET_REMOVED_PAUSE_MS = 200L;
    private static final long MAX_HOLD_MS = 1500L;
    private static final double DELAY_JITTER = 0.1;
    private static final double DISTANCE_EPSILON = 1.0E-4;
    private static final long FLUSH_COOLDOWN_MS = 50L;
    private static final float INFINITE_DELAY_THRESHOLD = 30000.0F;
    public final SliderSetting minRange = new SliderSetting(this, "Min range", 0.0F, 0.0F, 10.0F, 0.1F);
    public final SliderSetting maxRange = new SliderSetting(this, "Max range", 6.0F, 0.0F, 10.0F, 0.1F);
    public final SliderSetting delay = new SliderSetting(this, "Delay", 30000.0F, 0.0F, 30000.0F, 10.0F);
    public final BooleanSetting onlyWhenAhead = new BooleanSetting(this, "Only when ahead", false);
    public final ColorSetting boxColor = new ColorSetting(this, "Box color", -4806145);
    private final ArrayDeque<HeldPacket> heldPackets = new ArrayDeque<>();
    private final TrackedPosition trackedPosition = new TrackedPosition();
    private final BufferAllocator bufferAllocator = new BufferAllocator(16384);
    private volatile int targetId = -1;
    private volatile TargetSnapshot targetSnapshot;
    private volatile long cooldownUntil;
    private volatile long pausedUntil;
    private volatile long currentDelayMs;
    private volatile boolean targetAttacked;
    private long lastRenderNanos;
    private float renderAlpha;
    private Vec3d renderPosition;

    public static BackTrack get() {
        return Instance.get(BackTrack.class);
    }

    @Override
    protected void onEnable() {
        super.onEnable();
        this.reset();
        this.renderAlpha = 0.0F;
        this.lastRenderNanos = 0L;
    }

    @Override
    public void onDisable() {
        this.flushAndCooldown(0L);
        this.reset();
        this.renderAlpha = 0.0F;
        super.onDisable();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.reset();
        this.renderAlpha = 0.0F;
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (!nativeModuleGate) {
            return;
        }

        ClientPlayerEntity player = mc.player;
        if (player != null && mc.world != null) {
            Packet packet = event.getPacket();
            if (!event.isSend()) {
                if (packet instanceof EntityVelocityUpdateS2CPacket && ((EntityVelocityUpdateS2CPacket)packet).getEntityId() == player.getId()) {
                    event.cancel();
                } else if (!this.isPassThroughPacket(packet, player)) {
                    long pauseDurationFor = this.pauseDurationFor(packet);
                    if (pauseDurationFor <= 0L) {
                        ArrayDeque<HeldPacket> arrayDeque = this.heldPackets;
                        synchronized (arrayDeque) {
                            if (!this.heldPackets.isEmpty() || this.shouldHold(packet)) {
                                Vec3d pos = this.decodeTargetPosition(packet, this.targetId);
                                if (pos != null) {
                                    this.trackedPosition.setPos(pos);
                                }

                                this.heldPackets.addLast(new HeldPacket(packet, System.currentTimeMillis()));
                                event.cancel();
                            }
                        }
                    } else {
                        this.pausedUntil = System.currentTimeMillis() + pauseDurationFor;
                        this.targetAttacked = false;
                        ArrayDeque<HeldPacket> heldPackets = this.heldPackets;
                        synchronized (heldPackets) {
                            if (this.heldPackets.isEmpty()) {
                                return;
                            }

                            ArrayDeque<HeldPacket> arrayDeque4 = this.heldPackets;
                            arrayDeque4.addLast(new HeldPacket(packet, System.currentTimeMillis()));
                            event.cancel();
                        }

                        mc.execute(()->this.flushAndCooldown(0L));
                    }
                }
            } else if (packet instanceof PlayerInteractEntityC2SPacket playerInteractEntityC2SPacket) {
                this.trackTarget(mc.world.getEntityById(((PlayerInteractEntityC2SPacketAccessor)playerInteractEntityC2SPacket).getEntityId()));
            }
        } else {
            this.reset();
        }
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (mc.player != null && mc.world != null) {
            this.trackTarget(event.getTarget());
            if (event.getTarget().getId() == this.targetId) {
                this.targetAttacked = true;
            }
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (nativeModuleGate) {
            if (mc.player != null && mc.world != null) {
                AttackAura attackAura = AttackAura.get();
                if (attackAura != null && attackAura.isEnabled() && AttackAura.target != null) {
                    this.trackTarget(AttackAura.target);
                }

                this.releaseDuePackets();
            } else {
                this.reset();
            }
        }
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (mc.player != null && mc.world != null) {
            this.releaseDuePackets();
            long nanoTime = System.nanoTime();
            float f = this.lastRenderNanos > 0L ? (float)(nanoTime - this.lastRenderNanos) / 1.0E9F : 0.016F;
            this.lastRenderNanos = nanoTime;
            f = Math.clamp(f, 0.001F, 0.05F);
            TargetSnapshot targetSnapshot = this.targetSnapshot;
            boolean flag2 = this.isHoldingPackets() && targetSnapshot != null;
            float f2 = flag2 ? 1.0F : 0.0F;
            float f3 = flag2 ? 20.0F : 14.0F;
            this.renderAlpha = this.renderAlpha + (f2 - this.renderAlpha) * Math.min(1.0F, f * f3);
            if (!(this.renderAlpha <= 0.002F) && targetSnapshot != null) {
                float f4 = MathHelper.clamp(this.renderAlpha, 0.0F, 1.0F);
                float f5 = f4 * f4 * (3.0F - 2.0F * f4);
                Vec3d pos = this.trackedPosition.getPos();
                if (this.renderPosition == null) {
                    this.renderPosition = pos;
                } else {
                    this.renderPosition = this.renderPosition.lerp(pos, 1.0 - Math.exp(-32.0 * f));
                }

                Box offset = targetSnapshot.box().offset(this.renderPosition.subtract(targetSnapshot.entityPosition()));
                if (!(offset.squaredMagnitude(mc.player.getEntityPos()) > 400.0)) {
                    float f6 = 0.94F + 0.06F * f5;
                    if (f6 < 0.999F) {
                        Vec3d center = offset.getCenter();
                        offset = new Box(
                            center.x + (offset.minX - center.x) * f6,
                            center.y + (offset.minY - center.y) * f6,
                            center.z + (offset.minZ - center.z) * f6,
                            center.x + (offset.maxX - center.x) * f6,
                            center.y + (offset.maxY - center.y) * f6,
                            center.z + (offset.maxZ - center.z) * f6
                        );
                    }

                    int i = (int)(55.0F * f5);
                    int i2 = (int)(225.0F * f5);
                    if (i > 0 || i2 > 0) {
                        BoxRenderer.draw(
                            event,
                            this.bufferAllocator,
                            offset,
                            this.boxColor.getValue(),
                            true,
                            true,
                            true,
                            0.45F,
                            1.6F * f5,
                            i,
                            i2
                        );
                    }
                }
            }
        }
    }

    private boolean isHoldingPackets() {
        ArrayDeque<HeldPacket> arrayDeque = this.heldPackets;
        synchronized (arrayDeque) {
            ArrayDeque<HeldPacket> heldPackets = this.heldPackets;
            return !heldPackets.isEmpty();
        }
    }

    private boolean isPassThroughPacket(Packet<?> packet, ClientPlayerEntity player) {
        if (packet instanceof PlaySoundS2CPacket) {
            return true;
        }

        if (packet instanceof PlaySoundFromEntityS2CPacket) {
            return true;
        }

        if (packet instanceof ParticleS2CPacket) {
            return true;
        }

        if (packet instanceof EntityAnimationS2CPacket) {
            return true;
        }

        if (packet instanceof GameMessageS2CPacket) {
            return true;
        }

        if (packet instanceof ChatMessageS2CPacket) {
            return true;
        }

        return packet instanceof HealthUpdateS2CPacket
            || packet instanceof EntityTrackerUpdateS2CPacket && ((EntityTrackerUpdateS2CPacket)packet).id() != player.getId()
            || packet instanceof KeepAliveS2CPacket && this.isHoldForever()
            || packet instanceof EntityDamageS2CPacket && ((EntityDamageS2CPacket)packet).entityId() != player.getId();
    }

    private long pauseDurationFor(Packet<?> packet) {
        if (packet instanceof PlayerPositionLookS2CPacket) {
            return 2000L;
        }

        if (packet instanceof DisconnectS2CPacket) {
            return 2000L;
        }

        if (packet instanceof GameJoinS2CPacket) {
            return 2000L;
        }

        if (packet instanceof PlayerRespawnS2CPacket) {
            return 2000L;
        }

        if (packet instanceof EnterReconfigurationS2CPacket) {
            return 2000L;
        }

        if (packet instanceof EntitiesDestroyS2CPacket) {
            return ((EntitiesDestroyS2CPacket)packet).getEntityIds().contains(this.targetId) ? TARGET_REMOVED_PAUSE_MS : 0L;
        }

        return 0L;
    }

    private boolean shouldHold(Packet<?> packet) {
        TargetSnapshot targetSnapshot = this.targetSnapshot;
        long currentTimeMillis = System.currentTimeMillis();
        if (!this.targetAttacked) {
            return false;
        }

        if (targetSnapshot == null) {
            return false;
        }

        if (currentTimeMillis < this.cooldownUntil) {
            return false;
        }

        if (currentTimeMillis < this.pausedUntil) {
            return false;
        }

        if (this.delay.getValue() <= 0.0F) {
            return false;
        }

        if (this.onlyWhenAhead.getValue()) {
            Vec3d snapshotPosition = this.decodeSnapshotPosition(packet, targetSnapshot);
            if (snapshotPosition == null) {
                return false;
            }

            double d = squaredDistanceToBox(targetSnapshot.eye(), targetSnapshot.box().offset(snapshotPosition.subtract(targetSnapshot.entityPosition())));
            if (!this.isInRange(d)) {
                return false;
            }

            if (d <= squaredDistanceToBox(targetSnapshot.eye(), targetSnapshot.box()) + 1.0E-4) {
                return false;
            }
        }

        this.trackedPosition.setPos(targetSnapshot.trackedPosition());
        float delay = this.delay.getValue();
        this.currentDelayMs = (long)(((ThreadLocalRandom.current().nextDouble() * 2.0 - 1.0) * DELAY_JITTER + 1.0) * delay);
        return true;
    }

    private Vec3d decodeSnapshotPosition(Packet<?> packet, TargetSnapshot data) {
        Vec3d pos = this.trackedPosition.getPos();
        this.trackedPosition.setPos(data.trackedPosition());
        Vec3d targetPosition = this.decodeTargetPosition(packet, data.id());
        this.trackedPosition.setPos(pos);
        return targetPosition;
    }

    private Vec3d decodeTargetPosition(Packet<?> packet, int i) {
        if (i == -1) {
            return null;
        }

        Vec3d vec;
        if (packet instanceof BundleS2CPacket bundleS2CPacket) {
            Vec3d pos = this.trackedPosition.getPos();
            Iterator<Packet<? super ClientPlayPacketListener>> iterator = bundleS2CPacket.getPackets().iterator();
            vec = null;

            while (iterator.hasNext()) {
                Vec3d targetPosition = this.decodeTargetPosition((Packet<?>)iterator.next(), i);
                if (targetPosition != null) {
                    this.trackedPosition.setPos(targetPosition);
                    vec = targetPosition;
                }
            }

            this.trackedPosition.setPos(pos);
            return vec;
        }

        EntityPosition entityPosition;
        if (packet instanceof EntityPositionS2CPacket entityPositionS2CPacket && entityPositionS2CPacket.entityId() == i) {
            entityPosition = entityPositionS2CPacket.change();
        } else {
            if (!(packet instanceof EntityPositionSyncS2CPacket entityPositionSyncS2CPacket && entityPositionSyncS2CPacket.id() == i)) {
                if (!(packet instanceof EntityS2CPacket entityS2CPacket)) {
                    return null;
                }

                if (entityS2CPacket.id != i) {
                    return null;
                }

                if (entityS2CPacket.isPositionChanged()) {
                    return this.trackedPosition.withDelta(entityS2CPacket.getDeltaX(), entityS2CPacket.getDeltaY(), entityS2CPacket.getDeltaZ());
                }

                return null;
            }

            entityPosition = entityPositionSyncS2CPacket.values();
        }

        return entityPosition.position();
    }

    private void releaseDuePackets() {
        this.updateSnapshot();
        synchronized (this.heldPackets) {
            if (this.heldPackets.isEmpty()) {
                return;
            }

            long now = System.currentTimeMillis();
            boolean isHoldForever = this.isHoldForever();
            if (!this.canKeepHolding(now) || !isHoldForever && now - this.heldPackets.peekFirst().timestamp() >= MAX_HOLD_MS) {
                this.targetAttacked = false;
                this.flushAndCooldown(FLUSH_COOLDOWN_MS);
                return;
            }

            if (!isHoldForever) {
                while (!this.heldPackets.isEmpty() && now - this.heldPackets.peekFirst().timestamp() >= this.currentDelayMs) {
                    this.applyPacket(this.heldPackets.pollFirst().packet());
                }
            }
        }
    }

    private void updateSnapshot() {
        Entity entity = mc.world == null ? null : mc.world.getEntityById(this.targetId);
        TargetSnapshot targetSnapshot;
        if (this.isValidTarget(entity)) {
            targetSnapshot = new TargetSnapshot(
                entity.getId(),
                entity.getBoundingBox(),
                entity.getEntityPos(),
                entity.getTrackedPosition().getPos(),
                mc.player.getEyePos()
            );
        } else {
            targetSnapshot = null;
        }

        this.targetSnapshot = targetSnapshot;
    }

    private boolean canKeepHolding(long l) {
        TargetSnapshot targetSnapshot = this.targetSnapshot;
        if (targetSnapshot == null) {
            return false;
        }

        if (l < this.pausedUntil) {
            return false;
        }

        if (mc.player.isDead()) {
            return false;
        }

        double d = squaredDistanceToBox(targetSnapshot.eye(), targetSnapshot.box().offset(this.trackedPosition.getPos().subtract(targetSnapshot.entityPosition())));
        return this.isInRange(d) && (!this.onlyWhenAhead.getValue() || d > squaredDistanceToBox(targetSnapshot.eye(), targetSnapshot.box()) + 1.0E-4);
    }

    private void flushAndCooldown(long l) {
        ArrayDeque<HeldPacket> arrayDeque = this.heldPackets;
        synchronized (arrayDeque) {
            while (!this.heldPackets.isEmpty()) {
                Packet packet = this.heldPackets.pollFirst().packet();
                this.applyPacket(packet);
            }
        }

        this.cooldownUntil = (long)((ThreadLocalRandom.current().nextDouble() * 0.5 + 0.75) * l) + System.currentTimeMillis();
    }

    private void reset() {
        ArrayDeque<HeldPacket> arrayDeque = this.heldPackets;
        synchronized (arrayDeque) {
            ArrayDeque<HeldPacket> heldPackets = this.heldPackets;
            heldPackets.clear();
        }

        this.targetId = -1;
        this.targetAttacked = false;
        this.targetSnapshot = null;
        this.renderPosition = null;
    }

    private void trackTarget(Entity entity) {
        if (this.isValidTarget(entity) && entity.getId() != this.targetId) {
            if (this.isHoldingPackets()) {
                mc.execute(()->this.flushAndCooldown(0L));
            }

            this.targetId = entity.getId();
            this.targetAttacked = false;
            this.updateSnapshot();
        }
    }

    private boolean isValidTarget(Entity entity) {
        return entity instanceof PlayerEntity && entity != mc.player && entity.isAlive();
    }

    private boolean isHoldForever() {
        return this.delay.getValue() >= 30000.0F;
    }

    private boolean isInRange(double d) {
        float minRange = this.minRange.getValue();
        float maxRange = this.maxRange.getValue();
        return d >= (double)minRange * minRange && d <= (double)maxRange * maxRange;
    }

    private void applyPacket(Packet<?> packet) {
        if (mc.getNetworkHandler() != null && mc.world != null) {
            if (mc.isOnThread()) {
                try {
                    ClientPlayNetworkHandler networkHandler = mc.getNetworkHandler();
                    ((Packet<ClientPlayPacketListener>)packet).apply(networkHandler);
                } catch (RuntimeException exception) {
                    LOGGER.warn("Failed to apply held packet {}", packet.getPacketType(), exception);
                }
            } else {
                mc.execute(()->this.applyPacket(packet));
            }
        }
    }

    public boolean isHoldingTarget() {
        return this.isHoldingPackets();
    }

    private static double squaredDistanceToBox(Vec3d vec, Box box) {
        return new Vec3d(
            MathHelper.clamp(vec.x, box.minX, box.maxX),
            MathHelper.clamp(vec.y, box.minY, box.maxY),
            MathHelper.clamp(vec.z, box.minZ, box.maxZ)
        ).squaredDistanceTo(vec);
    }

    @Environment(EnvType.CLIENT)
    private record TargetSnapshot(int id, Box box, Vec3d entityPosition, Vec3d trackedPosition, Vec3d eye) {
    }

    @Environment(EnvType.CLIENT)
    private record HeldPacket(Packet<?> packet, long timestamp) {
    }
}
