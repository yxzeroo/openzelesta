package zelesta.topka.other.manager.rotation;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import zelesta.topka.features.module.impl.combat.AttackAura;
import zelesta.topka.other.manager.event_impl.EventMoveInput;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.animation.Animation;
import zelesta.topka.other.utils.aura.GcdUtil;
import zelesta.topka.other.utils.math.ServerUtil;
import zelesta.topka.other.utils.player.MoveUtil;

@Environment(EnvType.CLIENT)
public class RotationComponent extends Component {
    public static State currentTask = State.IDLE;
    public static float currentYawSpeed;
    public static float currentPitchSpeed;
    public static float currentYawReturnSpeed;
    public static float currentPitchReturnSpeed;
    public static int currentPriority;
    public static int currentTimeout;
    public static int idleTicks;
    public static Rotation targetRotation;
    public LivingEntity target = null;
    public Animation alpha = new Animation();

    public static boolean isRotating() {
        return !currentTask.equals(State.IDLE);
    }

    private void returnToFreeLook() {
        Rotation rotation = new Rotation(FreeLookUtil.freeYaw, FreeLookUtil.freePitch);
        if (ServerUtil.isHolyWorld() || currentYawReturnSpeed <= 0.001F || currentPitchReturnSpeed <= 0.001F) {
            this.stopRotation();
        } else if (updateRotation(rotation, currentYawReturnSpeed, currentPitchReturnSpeed)) {
            this.stopRotation();
        }
    }

    public static void resetParentTimeout() {
        currentTimeout = 0;
        currentTask = State.IDLE;
        currentPriority = 0;
        idleTicks = 0;
        FreeLookUtil.forced = false;
        FreeLookUtil.setActive(false);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.stopRotation();
        resetParentTimeout();
    }

    @EventHandler
    public void onEventMovement(EventMoveInput event) {
        if (currentTask.equals(State.RESET)) {
            MoveUtil.fixMovement(event, mc.player.getYaw(), mc.gameRenderer.getCamera().getYaw());
        }
    }

    @EventHandler
    public void onEvent(EventTick event) {
        if (currentTask.equals(State.AIM) && idleTicks > currentTimeout) {
            currentTask = State.RESET;
        }

        if (currentTask.equals(State.RESET)) {
            if (!ServerUtil.isHolyWorld() && !ServerUtil.isCopyTime()) {
                this.returnToFreeLook();
            } else {
                this.stopRotation();
            }
        }

        idleTicks++;
    }

    public static void update(Rotation rotation, float currentYawSpeed2, float currentPitchSpeed2, float currentYawReturnSpeed2, float currentPitchReturnSpeed2, int currentTimeout2, int currentPriority2, boolean flag) {
        if (currentPriority <= currentPriority2) {
            if (currentTask.equals(State.IDLE) && !flag) {
                if (!FreeLookUtil.active && mc.player != null) {
                    FreeLookUtil.lock(mc.player.getYaw(), mc.player.getPitch());
                } else {
                    FreeLookUtil.active = true;
                }
            }

            currentYawSpeed = currentYawSpeed2;
            currentPitchSpeed = currentPitchSpeed2;
            currentYawReturnSpeed = currentYawReturnSpeed2;
            currentPitchReturnSpeed = currentPitchReturnSpeed2;
            currentTimeout = currentTimeout2;
            currentPriority = currentPriority2;
            currentTask = State.AIM;
            targetRotation = rotation;
            updateRotation(rotation, currentYawSpeed2, currentPitchSpeed2);
        }
    }

    public static float easedSpeed(float f, float min, float f2) {
        return MathHelper.clamp(f * f2, min, 180.0F);
    }

    public static void update(Rotation rotation, float f, float f2, int i, int i2) {
        update(rotation, f, f, f2, f2, i, i2, false);
    }

    static boolean updateRotation(Rotation rotation, float f, float f2) {
        if (mc.player == null) {
            return false;
        } else {
            Rotation rotation2 = new Rotation(mc.player);
            float value = rotation.pitch - rotation2.pitch;
            float value2 = MathHelper.wrapDegrees(rotation.yaw - rotation2.yaw);
            float max = Math.min(Math.abs(value2), f);
            float max2 = Math.min(Math.abs(value), f2);
            float yaw = mc.player.getYaw() + GcdUtil.getSensitivity(MathHelper.clamp(value2, -max, max));
            mc.player.setYaw(yaw);
            mc.player.setHeadYaw(yaw);
            mc.player
                .setPitch(
                    MathHelper.clamp(mc.player.getPitch() + GcdUtil.getSensitivity(MathHelper.clamp(value, -max2, max2)), -90.0F, 90.0F)
                );
            idleTicks = 0;
            return new Rotation(mc.player).getDelta(rotation) < 1.0F;
        }
    }

    public void stopRotation() {
        currentTask = State.IDLE;
        currentPriority = 0;
        currentTimeout = 0;
        idleTicks = 0;
        FreeLookUtil.forced = false;
        FreeLookUtil.setActive(false);
    }

    @EventHandler(
        priority = -250
    )
    public void onEventMovement(EventRender3D event) {
        LivingEntity target = AttackAura.target;
        if (target != null) {
            this.target = target;
        }
    }

    @Environment(EnvType.CLIENT)
    public static enum State {
        AIM,
        RESET,
        IDLE;
    }
}
