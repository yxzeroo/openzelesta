package zelesta.topka.features.module.impl.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.option.Perspective;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInputC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.s2c.play.GameJoinS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.CameraPositionEvent;
import zelesta.topka.other.manager.event_impl.EventLook;
import zelesta.topka.other.manager.event_impl.EventMoveInput;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventRotation;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.MoveEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "FreeCam",
    desc = "Detached flying camera",
    category = Category.PLAYER
)
@Environment(EnvType.CLIENT)
public class FreeCam extends Module {
    private static final double SMOOTHING = 14.0;
    private static final double BASE_SPEED = 20.0;
    private static final float MIN_SPEED_MULTIPLIER = 0.2F;
    private static final float MAX_SPEED_MULTIPLIER = 5.0F;
    private static final float SPEED_SCROLL_FACTOR = 1.15F;
    public final SliderSetting speedXZ = new SliderSetting(this, "XZ speed", 1.0F, 0.1F, 5.0F, 0.1F);
    public final SliderSetting speedY = new SliderSetting(this, "Y speed", 1.0F, 0.1F, 5.0F, 0.1F);
    public final BooleanSetting freezePackets = new BooleanSetting(this, "Freeze packets in flight", true);
    public final BooleanSetting scrollSpeed = new BooleanSetting(this, "Scroll wheel speed", true);
    public final BooleanSetting interact = new BooleanSetting(this, "Interact from camera", true);
    public final BooleanSetting disableOnDamage = new BooleanSetting(this, "Disable on damage", false);
    public final BooleanSetting disableOnDeath = new BooleanSetting(this, "Disable on death", true);
    public final BooleanSetting reloadChunks = new BooleanSetting(this, "Reload chunks", false);
    private Vec3d eyePos;
    private Vec3d velocity = Vec3d.ZERO;
    private Perspective perspective;
    private float yaw;
    private float pitch;
    private float speedMultiplier;
    private long lastFrameNanos;
    private int lastHurtTime;
    private boolean startedAirborne;
    private boolean previousChunkCulling;

    public static FreeCam get() {
        return Instance.get(FreeCam.class);
    }

    public static boolean isActive() {
        FreeCam freeCam = get();
        return freeCam != null && freeCam.isEnabled() && freeCam.eyePos != null;
    }

    @Override
    public void onEnable() {
        super.onEnable();
        if (mc.player != null && mc.world != null) {
            this.eyePos = mc.player.getEyePos();
            this.velocity = Vec3d.ZERO;
            this.yaw = mc.player.getYaw();
            this.pitch = mc.player.getPitch();
            this.speedMultiplier = 1.0F;
            this.lastFrameNanos = System.nanoTime();
            this.lastHurtTime = mc.player.hurtTime;
            this.startedAirborne = !mc.player.isOnGround();
            this.perspective = mc.options.getPerspective();
            mc.options.setPerspective(Perspective.FIRST_PERSON);
            this.previousChunkCulling = mc.chunkCullingEnabled;
            mc.chunkCullingEnabled = false;
            if (this.reloadChunks.getValue()) {
                mc.worldRenderer.reload();
            } else {
                mc.worldRenderer.scheduleTerrainUpdate();
            }
        } else {
            this.setEnabled(false);
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        if (this.eyePos != null) {
            this.eyePos = null;
            mc.options.setPerspective(this.perspective);
            mc.chunkCullingEnabled = this.previousChunkCulling;
            mc.worldRenderer.scheduleTerrainUpdate();
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        switch (event.getPacket()) {
            case PlayerRespawnS2CPacket playerRespawnS2CPacket:
                mc.execute(() -> {
                    if (this.isEnabled()) {
                        this.setEnabled(false);
                    }
                });
                break;
            case GameJoinS2CPacket gameJoinS2CPacket:
                mc.execute(() -> {
                    if (this.isEnabled()) {
                        this.setEnabled(false);
                    }
                });
                break;
            case PlayerMoveC2SPacket playerMoveC2SPacket:
                this.cancelIfFrozen(event);
                break;
            case PlayerInputC2SPacket playerInputC2SPacket:
                this.cancelIfFrozen(event);
                break;
            case ClientCommandC2SPacket clientCommandC2SPacket:
                this.cancelIfFrozen(event);
                break;
            default:
        }
    }

    private void cancelIfFrozen(EventPacket event) {
        if (this.isFreezingPackets()) {
            event.cancel();
        }
    }

    private boolean isFreezingPackets() {
        return this.eyePos != null && this.startedAirborne && this.freezePackets.getValue() && mc.player != null && mc.player.isAlive();
    }

    @EventHandler
    public void onMove(MoveEvent event) {
        if (this.isFreezingPackets()) {
            event.setMovement(Vec3d.ZERO);
        }
    }

    @EventHandler(
        priority = -500
    )
    public void onMoveInput(EventMoveInput event) {
        event.setForward(0.0F);
        event.setStrafe(0.0F);
        event.setInput(PlayerInput.DEFAULT);
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && this.eyePos != null) {
            boolean flag3 = mc.player.hurtTime > this.lastHurtTime;
            this.lastHurtTime = mc.player.hurtTime;
            if ((!this.disableOnDeath.getValue() || mc.player.isAlive()) && (!this.disableOnDamage.getValue() || !flag3)) {
                if (!mc.options.getPerspective().isFirstPerson()) {
                    mc.options.setPerspective(Perspective.FIRST_PERSON);
                }

                if (this.isFreezingPackets()) {
                    mc.player.setVelocity(Vec3d.ZERO);
                }
            } else {
                this.setEnabled(false);
            }
        }
    }

    @EventHandler(
        priority = 500
    )
    public void onLook(EventLook event) {
        this.yaw = this.yaw + (float)(event.getYaw() * 0.15);
        this.pitch = MathHelper.clamp(this.pitch + (float)(event.getPitch() * 0.15), -90.0F, 90.0F);
        event.cancel();
    }

    @EventHandler(
        priority = -500
    )
    public void onRotation(EventRotation event) {
        if (this.eyePos != null) {
            this.updateCamera();
            event.setYaw(this.yaw);
            event.setPitch(this.pitch);
        }
    }

    @EventHandler
    public void onCameraPosition(CameraPositionEvent event) {
        if (this.eyePos != null) {
            event.setPos(this.eyePos);
        }
    }

    private void updateCamera() {
        long nanoTime = System.nanoTime();
        double d = Math.min((nanoTime - this.lastFrameNanos) / 1.0E9, 0.1);
        this.lastFrameNanos = nanoTime;
        Vec3d zero = Vec3d.ZERO;
        if (mc.currentScreen == null) {
            double d2 = axis(mc.options.forwardKey.isPressed(), mc.options.backKey.isPressed());
            double d3 = axis(mc.options.leftKey.isPressed(), mc.options.rightKey.isPressed());
            double d4 = axis(mc.options.jumpKey.isPressed(), mc.options.sneakKey.isPressed());
            double radians = Math.toRadians(this.yaw);
            double d5 = Math.max(1.0, Math.sqrt(d2 * d2 + d3 * d3));
            double d6 = this.speedXZ.getValue() * this.speedMultiplier / d5;
            zero = new Vec3d(
                (d3 * Math.cos(radians) - d2 * Math.sin(radians)) * d6,
                d4 * this.speedY.getValue().floatValue() * this.speedMultiplier,
                (d2 * Math.cos(radians) + d3 * Math.sin(radians)) * d6
            );
        }

        this.velocity = this.velocity.lerp(zero, 1.0 - Math.exp(-d * SMOOTHING));
        this.eyePos = this.eyePos.add(this.velocity.multiply(d * BASE_SPEED));
    }

    private static double axis(boolean flag3, boolean flag4) {
        return (flag3 ? 1.0 : 0.0) - (flag4 ? 1.0 : 0.0);
    }

    public boolean onMouseScroll(double d) {
        if (isActive() && this.scrollSpeed.getValue() && mc.currentScreen == null && d != 0.0) {
            this.speedMultiplier = MathHelper.clamp(this.speedMultiplier * (d > 0.0 ? SPEED_SCROLL_FACTOR : 0.86956525F), MIN_SPEED_MULTIPLIER, 5.0F);
            return true;
        } else {
            return false;
        }
    }

    public HitResult cameraTarget() {
        if (mc.player != null && mc.world != null && mc.player.isAlive()) {
            Vec3d vec = Vec3d.fromPolar(this.pitch, this.yaw);
            Vec3d end = this.eyePos.add(vec.multiply(mc.player.getBlockInteractionRange()));
            if (this.interact.getValue()) {
                BlockHitResult blockHitResult = mc.world
                    .raycast(new RaycastContext(this.eyePos, end, ShapeType.OUTLINE, FluidHandling.NONE, mc.player));
                if (blockHitResult.getType() == Type.BLOCK && mc.player.canInteractWithBlockAt(blockHitResult.getBlockPos(), 1.0)) {
                    return blockHitResult;
                }
            }

            return BlockHitResult.createMissed(end, Direction.getFacing(vec), BlockPos.ofFloored(end));
        } else {
            return null;
        }
    }
}
