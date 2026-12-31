package zelesta.topka.other.manager.rotation;

import lombok.Getter;
import lombok.Setter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector2f;
import zelesta.topka.other.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
@Getter
@Setter
public class Rotation implements IMinecraft {
    public float yaw;
    public float pitch;

    public Rotation(Entity entity) {
        this.yaw = entity.getYaw();
        this.pitch = entity.getPitch();
    }

    public Rotation(float yaw, float pitch) {
        this.yaw = yaw;
        this.pitch = pitch;
    }

    public static Rotation between(Vec3d vec, Vec3d vec2) {
        Vec3d vec3 = vec2.subtract(vec);
        return new Rotation(
            (float)MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(vec3.z, vec3.x)) - 90.0),
            (float)MathHelper.clamp(-Math.toDegrees(Math.atan2(vec3.y, Math.hypot(vec3.x, vec3.z))), -89.5, 89.5)
        );
    }

    public float getDelta(Rotation rotation) {
        float f = MathHelper.wrapDegrees(rotation.yaw - this.yaw);
        float f2 = rotation.pitch - this.pitch;
        return (float)Math.hypot(Math.abs(f), Math.abs(f2));
    }

    public double getDeltaDouble(Rotation rotation) {
        double d = MathHelper.wrapDegrees(rotation.yaw - this.yaw);
        double d2 = MathHelper.wrapDegrees(rotation.pitch - this.pitch);
        return Math.hypot(d, d2);
    }

    public static Vector2f camera() {
        return new Vector2f(cameraYaw(), cameraPitch());
    }

    public static float cameraYaw() {
        return MathHelper.wrapDegrees(mc.gameRenderer.getCamera().getYaw() + (mc.options.getPerspective().isFrontView() ? 180 : 0));
    }

    public static float cameraPitch() {
        return (mc.options.getPerspective().isFrontView() ? -1 : 1) * mc.gameRenderer.getCamera().getPitch();
    }
}
