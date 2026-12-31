package zelesta.topka.features.module.impl.player.basefinder;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.other.manager.event_impl.EventMoveInput;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.manager.rotation.RotationComponent;

@Environment(EnvType.CLIENT)
public final class BaseControls {
    private static final float TURN_SPEED = 38.0F;
    private static final int ROTATION_TIMEOUT = 5;
    private boolean forward;
    private boolean back;
    private boolean left;
    private boolean right;
    private boolean jump;
    private boolean sneak;
    private boolean sprint;
    private boolean taken;

    public void clear() {
        this.forward = this.back = this.left = this.right = this.jump = this.sneak = this.sprint = false;
    }

    public void keys(boolean forward, boolean back, boolean left, boolean right, boolean jump, boolean sneak) {
        this.forward = forward;
        this.back = back;
        this.left = left;
        this.right = right;
        this.jump = jump;
        this.sneak = sneak;
        this.sprint = forward && !sneak;
    }

    public void sprint(boolean sprint) {
        this.sprint = sprint;
    }

    public void take(boolean taken) {
        this.taken = taken;
        if (!taken) {
            this.clear();
        }
    }

    public boolean taken() {
        return this.taken;
    }

    public void apply(EventMoveInput event) {
        if (this.taken) {
            float strafe = (this.left ? 1.0F : 0.0F) - (this.right ? 1.0F : 0.0F);
            float forward = (this.forward ? 1.0F : 0.0F) - (this.back ? 1.0F : 0.0F);
            event.setInput(new PlayerInput(this.forward, this.back, this.left, this.right, this.jump, this.sneak, this.sprint));
            event.setForward(forward);
            event.setStrafe(strafe);
        }
    }

    public void look(float yaw, float value) {
        RotationComponent.update(new Rotation(yaw, MathHelper.clamp(value, -90.0F, 90.0F)), 38.0F, 38.0F, 2, 5);
    }

    public void lookFast(float yaw, float value) {
        RotationComponent.update(new Rotation(yaw, MathHelper.clamp(value, -90.0F, 90.0F)), 180.0F, 180.0F, 2, 5);
    }

    public void lookAt(ClientPlayerEntity player, Vec3d vec, boolean flag7) {
        Vec3d eyePos = player.getEyePos();
        double d = vec.x - eyePos.x;
        double d2 = vec.y - eyePos.y;
        double d3 = vec.z - eyePos.z;
        float degrees = (float)Math.toDegrees(Math.atan2(-d, d3));
        float f = (float)(-Math.toDegrees(Math.atan2(d2, Math.hypot(d, d3))));
        if (flag7) {
            this.lookFast(degrees, f);
        } else {
            this.look(degrees, f);
        }
    }

    public static float yawTo(double d, double d2, double d3, double d4) {
        return (float)Math.toDegrees(Math.atan2(-(d3 - d), d4 - d2));
    }

    public static float offYaw(ClientPlayerEntity player, float f) {
        return Math.abs(MathHelper.wrapDegrees(f - player.getYaw()));
    }

    public void walk(ClientPlayerEntity player, float f, boolean jump, boolean sneak) {
        float f2 = MathHelper.wrapDegrees(f - player.getYaw());
        boolean forward = Math.abs(f2) < 67.5F;
        boolean back = Math.abs(f2) > 112.5F;
        boolean right = f2 > 22.5F && f2 < 157.5F;
        boolean left = f2 < -22.5F && f2 > -157.5F;
        this.keys(forward, back, left, right, jump, sneak);
        this.sprint = forward && !sneak && !player.isTouchingWater();
    }
}
