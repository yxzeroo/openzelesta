package zelesta.topka.features.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.CameraPositionEvent;
import zelesta.topka.other.manager.event_impl.EventRotation;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.manager.rotation.FreeLookUtil;
import zelesta.topka.other.manager.rotation.RotationComponent;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Smooth Camera",
    desc = "Smooth third-person camera",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class SmoothCamera extends Module {
    private static final float INTRO_ZOOM_RATE = 0.26F;
    private static final float ZOOM_RATE = 0.13F;
    private static final float SNEAK_DROP = 0.5F;
    private static final float SNEAK_RATE = 0.13F;
    private static final double SNAP_DISTANCE_SQ = 64.0;
    private static final double TELEPORT_DISTANCE_SQ = 4096.0;
    private static final double MAX_JUMP_OFFSET = 1.6;
    private static final int FOV_HOLD_TICKS = 10;
    public final ModeSetting style = new ModeSetting(this, "Style", "Zelesta", "Helsing").onAction(() -> this.needsReset = true);
    private final SliderSetting followSpeed = new SliderSetting(this, "Follow speed", 0.08F, 0.01F, 0.3F, 0.01F)
        .setVisible(() -> this.style.is("Helsing"));
    public SliderSetting distance = new SliderSetting(this, "Distance", 4.1F, 2.0F, 8.0F, 0.1F);
    public SliderSetting rotationSmoothing = new SliderSetting(this, "Snap smoothing", 0.12F, 0.0F, 0.4F, 0.01F)
        .setVisible(() -> this.style.is("Zelesta"));
    public SliderSetting horizontalSmoothing = new SliderSetting(this, "Horizontal smoothing", 0.12F, 0.0F, 0.4F, 0.01F)
        .setVisible(() -> this.style.is("Zelesta"));
    public SliderSetting verticalSmoothing = new SliderSetting(this, "Vertical smoothing", 0.2F, 0.0F, SNEAK_DROP, 0.01F)
        .setVisible(() -> this.style.is("Zelesta"));
    public SliderSetting jumpDampening = new SliderSetting(this, "Jump dampening", 0.6F, 0.0F, 1.0F, 0.05F)
        .setVisible(() -> this.style.is("Zelesta"));
    public BooleanSetting stableFov = new BooleanSetting(this, "Stable FOV", true);
    private float zoomDistance;
    private float prevZoomDistance;
    private float cameraYaw;
    private float cameraPitch;
    private float yawVelocity;
    private float pitchVelocity;
    private float lastTargetYaw;
    private float lastTargetPitch;
    private boolean wasFreeLooking;
    private boolean wasRotationDriven;
    private boolean rotationInitialized;
    private long lastFrameNanos;
    private float frameSeconds;
    private Vec3d smoothedPos;
    private final double[] springVelocities = new double[3];
    private boolean positionPending;
    private double groundY = Double.NaN;
    private double prevGroundY = Double.NaN;
    private float sneakOffset;
    private float prevSneakOffset;
    private float heldFov;
    private int fovHeldAge;
    private boolean zoomingIn;
    private boolean wasThirdPerson;
    private boolean needsReset = true;

    public static SmoothCamera get() {
        return Instance.get(SmoothCamera.class);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.needsReset = true;
        this.wasThirdPerson = false;
        if (mc.player != null && !mc.options.getPerspective().isFirstPerson()) {
            this.resetCamera(true);
            this.wasThirdPerson = true;
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.needsReset = true;
        this.zoomingIn = false;
        this.wasThirdPerson = false;
        this.positionPending = false;
        this.smoothedPos = null;
        this.groundY = this.prevGroundY = Double.NaN;
        this.sneakOffset = 0.0F;
        this.prevSneakOffset = 0.0F;
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.needsReset = true;
        this.wasThirdPerson = false;
        this.positionPending = false;
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player != null && mc.world != null) {
            this.updateGroundHeight(mc.player);
            boolean wasThirdPerson = !mc.options.getPerspective().isFirstPerson();
            if (wasThirdPerson && !this.wasThirdPerson) {
                this.resetCamera(true);
            }

            if (!wasThirdPerson && this.wasThirdPerson) {
                this.needsReset = true;
                this.zoomingIn = false;
            }

            this.wasThirdPerson = wasThirdPerson;
            if (wasThirdPerson) {
                this.tickZoom();
            }
        }
    }

    @EventHandler(
        priority = -250
    )
    public void onRotation(EventRotation event) {
        this.positionPending = false;
        if (mc.player != null && mc.world != null && !mc.options.getPerspective().isFirstPerson()) {
            if (this.needsReset) {
                this.resetCamera(true);
            }

            long nanoTime = System.nanoTime();
            this.frameSeconds = this.lastFrameNanos == 0L ? 0.0F : MathHelper.clamp((float)(nanoTime - this.lastFrameNanos) / 1.0E9F, 0.0F, 0.1F);
            this.lastFrameNanos = nanoTime;
            this.positionPending = true;
            float yaw = event.getYaw();
            float pitch = event.getPitch();
            if (this.style.is("Helsing")) {
                float delta = this.followFactor();
                this.cameraYaw = this.rotationInitialized ? this.cameraYaw + MathHelper.wrapDegrees(yaw - this.cameraYaw) * delta : yaw;
                this.cameraPitch = this.rotationInitialized ? MathHelper.lerp(delta, this.cameraPitch, pitch) : pitch;
                this.rotationInitialized = true;
                event.setYaw(this.cameraYaw);
                event.setPitch(this.cameraPitch);
            } else {
                boolean active = FreeLookUtil.active;
                boolean wasRotationDriven = RotationComponent.isRotating() && !active;
                float rotationSmoothing = this.rotationSmoothing.getValue();
                if (!this.rotationInitialized || rotationSmoothing <= 0.001F) {
                    this.cameraYaw = yaw;
                    this.cameraPitch = pitch;
                    this.yawVelocity = this.pitchVelocity = 0.0F;
                } else if (wasRotationDriven) {
                    float f2 = this.cameraYaw + MathHelper.wrapDegrees(yaw - this.cameraYaw);
                    this.cameraYaw = this.smoothDampYaw(f2, rotationSmoothing, this.frameSeconds);
                    this.cameraPitch = MathHelper.clamp(this.smoothDampPitch(pitch, rotationSmoothing, this.frameSeconds), -90.0F, 90.0F);
                } else {
                    boolean flag9 = active != this.wasFreeLooking || this.wasRotationDriven;
                    float f3 = flag9 ? yaw : this.lastTargetYaw;
                    float f4 = flag9 ? pitch : this.lastTargetPitch;
                    float f5 = (float)Math.exp(-this.frameSeconds / rotationSmoothing);
                    float f6 = MathHelper.wrapDegrees(this.cameraYaw - f3) * f5;
                    float f7 = (this.cameraPitch - f4) * f5;
                    this.cameraYaw = yaw + (Math.abs(f6) < 0.01F ? 0.0F : f6);
                    this.cameraPitch = MathHelper.clamp(pitch + (Math.abs(f7) < 0.01F ? 0.0F : f7), -90.0F, 90.0F);
                    this.yawVelocity = this.pitchVelocity = 0.0F;
                }

                this.lastTargetYaw = yaw;
                this.lastTargetPitch = pitch;
                this.wasFreeLooking = active;
                this.wasRotationDriven = wasRotationDriven;
                this.rotationInitialized = true;
                event.setYaw(this.cameraYaw);
                event.setPitch(this.cameraPitch);
            }
        }
    }

    @EventHandler
    public void onCameraPosition(CameraPositionEvent event) {
        if (this.positionPending) {
            this.positionPending = false;
            if (mc.player != null && mc.world != null && !mc.options.getPerspective().isFirstPerson()) {
                Vec3d pos = event.getPos();
                if (this.style.is("Helsing")) {
                    this.smoothedPos = this.smoothedPos != null && !(this.smoothedPos.squaredDistanceTo(pos) > TELEPORT_DISTANCE_SQ)
                        ? this.smoothedPos.lerp(pos, this.followFactor())
                        : pos;
                    event.setPos(this.smoothedPos);
                } else {
                    float tickProgress = mc.getRenderTickCounter().getTickProgress(true);
                    if (mc.getCameraEntity() == mc.player) {
                        pos = pos.subtract(0.0, this.jumpOffset(mc.player, tickProgress), 0.0);
                    }

                    if (this.smoothedPos != null && !(this.smoothedPos.squaredDistanceTo(pos) > SNAP_DISTANCE_SQ)) {
                        float horizontalSmoothing = this.horizontalSmoothing.getValue();
                        float verticalSmoothing = this.verticalSmoothing.getValue();
                        this.smoothedPos = new Vec3d(
                            this.smoothDamp(this.smoothedPos.x, pos.x, 0, horizontalSmoothing, this.frameSeconds),
                            this.smoothDamp(this.smoothedPos.y, pos.y, 1, verticalSmoothing, this.frameSeconds),
                            this.smoothDamp(this.smoothedPos.z, pos.z, 2, horizontalSmoothing, this.frameSeconds)
                        );
                    } else {
                        this.smoothedPos = pos;
                        this.springVelocities[0] = this.springVelocities[1] = this.springVelocities[2] = 0.0;
                    }

                    event.setPos(this.smoothedPos.add(0.0, this.getInterpolatedHeightOffset(tickProgress), 0.0));
                }
            }
        }
    }

    private float followFactor() {
        return (float)(-Math.expm1(Math.log1p(-this.followSpeed.getValue()) * this.frameSeconds * 60.0));
    }

    public float stabilizeFov(float heldFov) {
        ClientPlayerEntity player = mc.player;
        if (this.isEnabled()
            && this.stableFov.getValue()
            && player != null
            && !mc.options.getPerspective().isFirstPerson()
            && !player.isUsingItem()) {
            if (heldFov >= this.heldFov) {
                this.heldFov = heldFov;
                this.fovHeldAge = player.age;
            } else if (player.age - this.fovHeldAge > FOV_HOLD_TICKS) {
                this.heldFov = heldFov;
            }

            return this.heldFov;
        } else {
            this.heldFov = heldFov;
            this.fovHeldAge = player != null ? player.age : 0;
            return heldFov;
        }
    }

    private void updateGroundHeight(ClientPlayerEntity player) {
        double getY = player.getY();
        this.prevGroundY = Double.isNaN(this.groundY) ? getY : this.groundY;
        if (Double.isNaN(this.groundY)
            || player.isOnGround()
            || player.isTouchingWater()
            || player.isClimbing()
            || player.isGliding()
            || player.getAbilities().flying
            || player.hasVehicle()
            || getY < this.groundY) {
            this.groundY = getY;
        }
    }

    private double jumpOffset(ClientPlayerEntity player, float f) {
        float jumpDampening = this.jumpDampening.getValue();
        if (!(jumpDampening <= 0.0F) && !Double.isNaN(this.groundY)) {
            double d = MathHelper.lerp((double)f, player.lastY, player.getY());
            double d2 = MathHelper.lerp((double)f, this.prevGroundY, this.groundY);
            double d3 = d - d2;
            return d3 <= 0.0 ? 0.0 : Math.min(d3, MAX_JUMP_OFFSET) * jumpDampening;
        } else {
            return 0.0;
        }
    }

    private double smoothDamp(double d, double d2, int i, float f, float f2) {
        if (f <= 0.001F) {
            this.springVelocities[i] = 0.0;
            return d2;
        } else {
            double d3 = 2.0 / f;
            double d4 = d3 * f2;
            double d5 = 1.0 / (1.0 + d4 + 0.48 * d4 * d4 + 0.235 * d4 * d4 * d4);
            double d6 = d - d2;
            double d7 = (this.springVelocities[i] + d3 * d6) * f2;
            this.springVelocities[i] = (this.springVelocities[i] - d3 * d7) * d5;
            return d2 + (d6 + d7) * d5;
        }
    }

    private float smoothDampYaw(float f, float f2, float f3) {
        float f4 = 2.0F / f2;
        float f5 = f4 * f3;
        float f6 = 1.0F / (1.0F + f5 + 0.48F * f5 * f5 + 0.235F * f5 * f5 * f5);
        float f7 = this.cameraYaw - f;
        float f8 = (this.yawVelocity + f4 * f7) * f3;
        this.yawVelocity = (this.yawVelocity - f4 * f8) * f6;
        return f + (f7 + f8) * f6;
    }

    private float smoothDampPitch(float f, float f2, float f3) {
        float f4 = 2.0F / f2;
        float f5 = f4 * f3;
        float f6 = 1.0F / (1.0F + f5 + 0.48F * f5 * f5 + 0.235F * f5 * f5 * f5);
        float f7 = this.cameraPitch - f;
        float f8 = (this.pitchVelocity + f4 * f7) * f3;
        this.pitchVelocity = (this.pitchVelocity - f4 * f8) * f6;
        return f + (f7 + f8) * f6;
    }

    private void resetCamera(boolean zoomingIn) {
        if (mc.player != null) {
            this.cameraYaw = this.targetYaw();
            this.cameraPitch = this.targetPitch();
            this.yawVelocity = this.pitchVelocity = 0.0F;
            this.rotationInitialized = false;
            this.lastFrameNanos = 0L;
            this.frameSeconds = 0.0F;
            this.smoothedPos = null;
            this.springVelocities[0] = this.springVelocities[1] = this.springVelocities[2] = 0.0;
            this.groundY = this.prevGroundY = mc.player.getY();
            float distance = this.distance.getValue();
            this.zoomDistance = this.prevZoomDistance = zoomingIn ? 0.0F : distance;
            this.sneakOffset = this.prevSneakOffset = 0.0F;
            this.zoomingIn = zoomingIn;
            this.needsReset = false;
        }
    }

    private void tickZoom() {
        if (mc.player != null) {
            if (this.needsReset) {
                this.resetCamera(true);
            } else {
                this.prevZoomDistance = this.zoomDistance;
                this.prevSneakOffset = this.sneakOffset;
                float distance = this.distance.getValue();
                float f2 = this.zoomingIn ? INTRO_ZOOM_RATE : 0.13F;
                this.zoomDistance = this.zoomDistance + (distance - this.zoomDistance) * f2;
                if (this.zoomingIn && Math.abs(distance - this.zoomDistance) <= 0.02F) {
                    this.zoomDistance = distance;
                    this.zoomingIn = false;
                }

                float f3 = mc.player.isSneaking() ? -0.5F : 0.0F;
                this.sneakOffset = this.sneakOffset + (f3 - this.sneakOffset) * 0.13F;
            }
        }
    }

    private float targetYaw() {
        return FreeLookUtil.active ? FreeLookUtil.freeYaw : mc.player.getYaw();
    }

    private float targetPitch() {
        return FreeLookUtil.active ? FreeLookUtil.freePitch : mc.player.getPitch();
    }

    public float getInterpolatedDistance(float f) {
        return this.prevZoomDistance + (this.zoomDistance - this.prevZoomDistance) * f;
    }

    public float getInterpolatedHeightOffset(float f) {
        return this.prevSneakOffset + (this.sneakOffset - this.prevSneakOffset) * f;
    }
}
