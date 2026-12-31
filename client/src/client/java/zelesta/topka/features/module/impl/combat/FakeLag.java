package zelesta.topka.features.module.impl.combat;

import java.util.Iterator;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.common.CommonPongC2SPacket;
import net.minecraft.network.packet.c2s.common.KeepAliveC2SPacket;
import net.minecraft.network.packet.c2s.play.ClickSlotC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientStatusC2SPacket;
import net.minecraft.network.packet.c2s.play.HandSwingC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.TeleportConfirmC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.network.packet.s2c.play.EntityDamageS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.network.packet.s2c.play.GameJoinS2CPacket;
import net.minecraft.network.packet.s2c.play.HealthUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.render.BabyMod;
import zelesta.topka.features.module.impl.render.Ghosted;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.render.BoxRenderer;
import zelesta.topka.other.utils.render.GlowSceneRenderer;

@ModuleInfo(
    name = "FakeLag",
    desc = "Delays outgoing packets",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class FakeLag extends Module {
    private static final long RESYNC_PAUSE_MS = 2000L;
    private static final long POSITION_RESET_PAUSE_MS = 500L;
    private static final long ATTACK_PASS_MS = 60L;
    private static final double ENEMY_DETECT_RANGE = 10.0;
    private static final double DYNAMIC_ENEMY_RANGE = 6.0;
    private static final int MAX_HELD_MOVES = 12;
    private static final long REHOLD_DELAY_MS = 60L;
    private static final float GLOW_SPREAD = 0.45F;
    private static final float GLOW_STRENGTH = 1.8F;
    public final SliderSetting minDelay = new SliderSetting(this, "Min delay", 200.0F, 0.0F, 1000.0F, 10.0F);
    public final SliderSetting maxDelay = new SliderSetting(this, "Max delay", 400.0F, 0.0F, 1000.0F, 10.0F);
    public final SliderSetting damageHold = new SliderSetting(this, "Damage hold", 120.0F, 0.0F, 1000.0F, 10.0F);
    public final ModeSetting mode = new ModeSetting(this, "Mode", "Smart", "Classic");
    public final ModeSetting activeWhen = new ModeSetting(this, "Active when", "Near player", "Always", "Dynamic")
        .setVisible(() -> this.mode.is("Smart"));
    public final ModeSetting renderMode = new ModeSetting(this, "Render", "Ghost", "Box");
    public final BooleanSetting glow = new BooleanSetting(this, "Glow", true);
    public final ColorSetting color = new ColorSetting(this, "Color", -4806145);
    private final Queue<Packet<?>> heldPackets = new ConcurrentLinkedQueue<>();
    private final BufferAllocator bufferAllocator = new BufferAllocator(16384);
    private volatile long suppressedUntil;
    private volatile long peekHoldUntil;
    private long nextHoldTime;
    private long holdStartTime;
    private long holdDurationMs;
    private boolean flushing;
    private long attackPassUntil;
    private int heldMoveCount;
    private Vec3d serverPos = Vec3d.ZERO;
    private float[] ghostPose;
    private long lastRenderNanos;
    private float renderAlpha;
    private Vec3d entityPos;

    public static FakeLag get() {
        return Instance.get(FakeLag.class);
    }

    @Override
    protected void onEnable() {
        super.onEnable();
        this.heldPackets.clear();
        this.heldMoveCount = 0;
        this.holdDurationMs = this.randomDelay();
        this.renderAlpha = 0.0F;
        this.lastRenderNanos = 0L;
        if (mc.player != null) {
            this.serverPos = mc.player.getEntityPos();
            this.entityPos = this.serverPos;
        }
    }

    @Override
    public void onDisable() {
        this.release();
        this.renderAlpha = 0.0F;
        this.entityPos = null;
        super.onDisable();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.heldPackets.clear();
        this.renderAlpha = 0.0F;
        this.entityPos = null;
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player == null || mc.world == null) {
            this.heldPackets.clear();
        } else if (!this.heldPackets.isEmpty()) {
            if (!this.mode.is("Classic")) {
                if (this.mustRelease() || !this.isPeekHoldRequested() && System.currentTimeMillis() - this.holdStartTime >= this.holdDurationMs) {
                    this.release();
                }
            } else if (mc.player.isDead() || System.currentTimeMillis() - this.holdStartTime >= this.holdDurationMs) {
                this.release();
            }
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (this.flushing) {
            return;
        }

        Packet packet = event.getPacket();
        if (event.isSend()) {
            if (mc.player != null && mc.world != null) {
                if (mc.isOnThread()) {
                    if (this.mode.is("Classic")) {
                        this.queueClassicOutgoing(event, packet);
                    } else if (this.shouldHold(packet)) {
                        event.cancel();
                        if (this.heldPackets.isEmpty()) {
                            this.holdStartTime = System.currentTimeMillis();
                            this.ghostPose = Ghosted.poseOrNeutral(mc.player);
                        }

                        if (packet instanceof PlayerMoveC2SPacket) {
                            this.heldMoveCount++;
                        }

                        this.heldPackets.add(packet);
                    } else {
                        this.updateServerPosition(packet);
                    }
                } else if (!this.heldPackets.isEmpty()) {
                    event.cancel();
                    this.heldPackets.add(packet);
                }
            }
        } else {
            this.handleIncoming(packet);
        }
    }

    private void queueClassicOutgoing(EventPacket event, Packet<?> packet) {
        if (!(packet instanceof TeleportConfirmC2SPacket) && !isActionPacket(packet)) {
            if (System.currentTimeMillis() >= this.suppressedUntil && !mc.player.isDead()) {
                event.cancel();
                if (this.heldPackets.isEmpty()) {
                    this.holdStartTime = System.currentTimeMillis();
                    this.ghostPose = Ghosted.poseOrNeutral(mc.player);
                }

                this.heldPackets.add(packet);
                return;
            }
        } else {
            this.release();
        }

        this.updateServerPosition(packet);
    }

    private static boolean isActionPacket(Packet<?> packet) {
        return packet instanceof PlayerInteractEntityC2SPacket
            || packet instanceof UpdateSelectedSlotC2SPacket
            || packet instanceof HandSwingC2SPacket
            || packet instanceof PlayerInteractBlockC2SPacket
            || packet instanceof PlayerInteractItemC2SPacket
            || packet instanceof ClickSlotC2SPacket;
    }

    private void handleClassicIncoming(Packet<?> packet) {
        if (!(packet instanceof PlayerPositionLookS2CPacket) && !(packet instanceof PlayerRespawnS2CPacket)) {
            if (packet instanceof ExplosionS2CPacket
                || mc.player != null && packet instanceof EntityVelocityUpdateS2CPacket && ((EntityVelocityUpdateS2CPacket)packet).getEntityId() == mc.player.getId()
            ) {
                mc.execute(this::release);
            }
        } else {
            this.suppressedUntil = System.currentTimeMillis() + POSITION_RESET_PAUSE_MS;
            mc.execute(()->{
                this.heldPackets.removeIf(packet2 -> !(packet2 instanceof KeepAliveC2SPacket) && !(packet2 instanceof CommonPongC2SPacket));
                this.release();
            });
        }
    }

    private void handleIncoming(Packet<?> packet) {
        if (this.mode.is("Classic")) {
            this.handleClassicIncoming(packet);
        } else {
            long pauseDurationFor = this.pauseDurationFor(packet);
            if (pauseDurationFor > 0L) {
                this.suppressedUntil = pauseDurationFor + System.currentTimeMillis();
                mc.execute(this::release);
            }
        }
    }

    public void requestPeekHold(long l) {
        this.peekHoldUntil = System.currentTimeMillis() + l;
    }

    private boolean isPeekHoldRequested() {
        return System.currentTimeMillis() < this.peekHoldUntil;
    }

    private boolean isHoldingPackets() {
        return !this.heldPackets.isEmpty();
    }

    private long pauseDurationFor(Packet<?> packet) {
        long longValue = this.damageHold.getValue().longValue();
        if (packet instanceof PlayerPositionLookS2CPacket) {
            return 2000L;
        }

        if (packet instanceof GameJoinS2CPacket) {
            return 2000L;
        }

        if (packet instanceof PlayerRespawnS2CPacket) {
            return 2000L;
        }

        if (packet instanceof ExplosionS2CPacket || packet instanceof HealthUpdateS2CPacket) {
            return longValue;
        }

        if (mc.player == null) {
            return 0L;
        }

        if (packet instanceof EntityDamageS2CPacket && ((EntityDamageS2CPacket)packet).entityId() == mc.player.getId()) {
            return longValue;
        }

        if (!(packet instanceof EntityVelocityUpdateS2CPacket entityVelocityUpdateS2CPacket)) {
            return 0L;
        }

        if (entityVelocityUpdateS2CPacket.getEntityId() == mc.player.getId()) {
            return entityVelocityUpdateS2CPacket.getVelocity().equals(Vec3d.ZERO) ? 0L : longValue;
        }

        return 0L;
    }

    private boolean shouldHold(Packet<?> packet) {
        if (!this.isPeekHoldRequested()) {
            long currentTimeMillis = System.currentTimeMillis();
            if (packet instanceof PlayerInteractEntityC2SPacket) {
                this.flushQueue();
                this.attackPassUntil = currentTimeMillis + 60L;
                return false;
            }

            if (currentTimeMillis < this.attackPassUntil) {
                return false;
            }
        }

        if (!(packet instanceof TeleportConfirmC2SPacket) && !this.isInteractionPacket(packet) && !this.mustRelease()) {
            int heldMoveCount = this.heldMoveCount;
            if (heldMoveCount < MAX_HELD_MOVES) {
                return !this.heldPackets.isEmpty() || this.canStartHolding();
            }
        }

        this.release();
        return false;
    }

    private boolean canStartHolding() {
        return this.holdDurationMs > 0L && System.currentTimeMillis() >= this.nextHoldTime && !this.mustRelease();
    }

    private boolean mustRelease() {
        return mc.player.isUsingItem()
            || mc.player.isDead()
            || System.currentTimeMillis() < this.suppressedUntil
            || (mc.player.isGliding() || mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)) && !this.isPeekHoldRequested()
            || !this.isActivationMet();
    }

    private boolean isActivationMet() {
        return switch (this.activeWhen.getValue()) {
            case "Always" -> true;
            case "Dynamic" -> this.isLagAdvantageous();
            default -> this.isEnemyNearby();
        };
    }

    private boolean isLagAdvantageous() {
        PlayerEntity playerEntity = this.getNearestEnemy(DYNAMIC_ENEMY_RANGE);
        if (playerEntity == null) {
            return false;
        }

        Vec3d entityPos = playerEntity.getEntityPos();
        Box boxAt = mc.player.getDimensions(mc.player.getPose()).getBoxAt(this.serverPos);
        return entityPos.distanceTo(this.serverPos) >= entityPos.distanceTo(mc.player.getEntityPos()) && !playerEntity.getBoundingBox().intersects(boxAt);
    }

    private void updateServerPosition(Packet<?> packet) {
        if (packet instanceof PlayerMoveC2SPacket playerMoveC2SPacket && playerMoveC2SPacket.changesPosition()) {
            this.serverPos = new Vec3d(playerMoveC2SPacket.getX(this.serverPos.x), playerMoveC2SPacket.getY(this.serverPos.y), playerMoveC2SPacket.getZ(this.serverPos.z));
        }
    }

    private boolean isEnemyNearby() {
        return this.getNearestEnemy(ENEMY_DETECT_RANGE) != null;
    }

    private PlayerEntity getNearestEnemy(double d) {
        double d2 = d * d;
        PlayerEntity player = null;

        for (PlayerEntity player2 : mc.world.getPlayers()) {
            if (player2 != mc.player && player2.isAlive() && !Client.get().friendManager().isFriend(player2.getName().getString())) {
                double getX = player2.getX();
                double getX2 = mc.player.getX();
                double getZ = player2.getZ();
                double getZ2 = mc.player.getZ();
                double d7 = (getX - getX2) * (getX - getX2) + (getZ - getZ2) * (getZ - getZ2);
                if (d7 <= d2) {
                    d2 = d7;
                    player = player2;
                }
            }
        }

        return player;
    }

    private boolean isInteractionPacket(Packet<?> packet) {
        return packet instanceof PlayerInteractBlockC2SPacket
            || packet instanceof PlayerInteractItemC2SPacket
            || packet instanceof PlayerActionC2SPacket
            || packet instanceof ClickSlotC2SPacket
            || packet instanceof ClientStatusC2SPacket;
    }

    private void release() {
        if (mc.player != null) {
            boolean flag2 = !this.heldPackets.isEmpty();
            this.flushQueue();
            this.holdDurationMs = this.randomDelay();
            if (flag2) {
                this.nextHoldTime = System.currentTimeMillis() + (long)((ThreadLocalRandom.current().nextDouble() + 0.5) * 60.0);
            }
        } else {
            this.heldPackets.clear();
        }
    }

    private void flushQueue() {
        this.flushing = true;

        Packet<?> packet;
        while ((packet = this.heldPackets.poll()) != null) {
            mc.player.networkHandler.sendPacket(packet);
            this.updateServerPosition(packet);
        }

        this.flushing = false;
        this.ghostPose = null;
        this.heldMoveCount = 0;
    }

    private long randomDelay() {
        float minDelay = this.minDelay.getValue();
        return (long)((Math.max(minDelay, this.maxDelay.getValue()) - minDelay) * ThreadLocalRandom.current().nextDouble() + minDelay);
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (mc.player != null) {
            long nanoTime = System.nanoTime();
            float f = this.lastRenderNanos > 0L ? (float)(nanoTime - this.lastRenderNanos) / 1.0E9F : 0.016F;
            this.lastRenderNanos = nanoTime;
            f = Math.clamp(f, 0.001F, 0.05F);
            boolean flag2 = this.isHoldingPackets() && this.serverPos != null && this.serverPos != Vec3d.ZERO;
            float f2 = flag2 ? 1.0F : 0.0F;
            float f3 = flag2 ? 20.0F : 14.0F;
            this.renderAlpha = this.renderAlpha + (f2 - this.renderAlpha) * Math.min(1.0F, f * f3);
            if (!(this.renderAlpha <= 0.002F)) {
                float f4 = Math.clamp(this.renderAlpha, 0.0F, 1.0F);
                float f5 = f4 * f4 * (3.0F - 2.0F * f4);
                if (this.entityPos != null && this.entityPos != Vec3d.ZERO) {
                    if (this.serverPos != null && this.serverPos != Vec3d.ZERO) {
                        double delta = 1.0 - Math.exp(-32.0 * f);
                        this.entityPos = this.entityPos.lerp(this.serverPos, delta);
                    }
                } else {
                    this.entityPos = this.serverPos != null && this.serverPos != Vec3d.ZERO ? this.serverPos : mc.player.getEntityPos();
                }

                boolean flag3 = this.renderMode.is("Ghost");
                boolean flag4 = this.renderMode.is("Box");
                int color = this.color.getValue();
                if (flag3) {
                    Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
                    MatrixStack matrixStack = event.getMatrixStack();
                    Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
                    GlowSceneRenderer glowSceneRenderer = null;
                    if (this.glow.getValue()) {
                        glowSceneRenderer = GlowSceneRenderer.getInstance();
                        glowSceneRenderer.captureBefore();
                    }

                    int i2 = (int)(180.0F * f5);
                    if (i2 > 0) {
                        float[] floats = this.ghostPose != null ? this.ghostPose : Ghosted.poseOrNeutral(mc.player);
                        Ghosted.drawPose(matrixStack, immediate, cameraPos, this.entityPos, floats, BabyMod.scaleFor(true), color, i2, true, true);
                        immediate.draw();
                        if (glowSceneRenderer != null) {
                            glowSceneRenderer.finishSolid(color, 0.45F, 1.8F * f5, 1.2F, 1.0F);
                        }
                    }
                }

                if (flag4) {
                    float f6 = 0.94F + 0.06F * f5;
                    float f7 = mc.player.getWidth() * 0.5F * f6;
                    float f8 = mc.player.getHeight() * f6;
                    Box box = new Box(
                        this.entityPos.x - f7,
                        this.entityPos.y,
                        this.entityPos.z - f7,
                        this.entityPos.x + f7,
                        this.entityPos.y + f8,
                        this.entityPos.z + f7
                    );
                    int i3 = (int)(60.0F * f5);
                    int i4 = (int)(210.0F * f5);
                    if (i3 > 0 || i4 > 0) {
                        BoxRenderer.draw(
                            event, this.bufferAllocator, box, color, true, true, this.glow.getValue(), 0.45F, 1.8F * f5, i3, i4
                        );
                    }
                }
            }
        }
    }
}
