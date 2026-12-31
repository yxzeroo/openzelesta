package zelesta.topka.features.module.impl.render.piesek;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

@Environment(EnvType.CLIENT)
public class PiesekBone {
    private Phase phase = Phase.GIVEN;
    private Vec3d throwStart = Vec3d.ZERO;
    private Vec3d throwTarget = Vec3d.ZERO;
    private Vec3d pos = Vec3d.ZERO;
    private Vec3d prevPos = Vec3d.ZERO;
    private long thrownAt;
    private long flightMillis = 900L;
    private long landedAt;
    private long deliveredAt;
    private double arcHeight = 1.4;
    private float spin;

    public void throwTo(Vec3d vec3d, Vec3d throwTarget) {
        this.phase = Phase.FLY;
        this.throwStart = vec3d;
        this.throwTarget = throwTarget;
        this.pos = vec3d;
        this.prevPos = vec3d;
        this.thrownAt = System.currentTimeMillis();
        this.flightMillis = 700L + (long)(vec3d.distanceTo(throwTarget) * 90.0);
        this.arcHeight = 1.1 + vec3d.y - throwTarget.y + vec3d.distanceTo(throwTarget) * 0.08;
        this.spin = 0.0F;
    }

    public void update() {
        this.prevPos = this.pos;
        long currentTimeMillis = System.currentTimeMillis();
        if (this.phase == Phase.FLY) {
            float f = MathHelper.clamp((float)(currentTimeMillis - this.thrownAt) / (float)this.flightMillis, 0.0F, 1.0F);
            this.pos = new Vec3d(
                MathHelper.lerp((double)f, this.throwStart.x, this.throwTarget.x),
                MathHelper.lerp((double)f, this.throwStart.y, this.throwTarget.y) + Math.sin(f * Math.PI) * this.arcHeight,
                MathHelper.lerp((double)f, this.throwStart.z, this.throwTarget.z)
            );
            this.spin += 22.0F * (1.0F - f * 0.6F);
            if (f >= 1.0F) {
                this.phase = Phase.IDLE;
                this.landedAt = currentTimeMillis;
                this.pos = this.throwTarget;
                this.prevPos = this.throwTarget;
            }
        } else if (this.phase == Phase.GIVEN) {
            this.pos = this.pos.add(0.0, 0.012, 0.0);
        }
    }

    public void hold(Vec3d pos) {
        this.phase = Phase.HELD;
        this.prevPos = this.pos;
        this.pos = pos;
    }

    public void deliver(Vec3d vec) {
        this.phase = Phase.GIVEN;
        this.pos = vec.add(0.0, 0.4, 0.0);
        this.prevPos = this.pos;
        this.deliveredAt = System.currentTimeMillis();
    }

    public boolean isDone() {
        return this.phase == Phase.GIVEN && System.currentTimeMillis() - this.deliveredAt > 1100L;
    }

    public boolean isLanded() {
        return this.phase == Phase.IDLE;
    }

    public boolean isHeld() {
        return this.phase == Phase.HELD;
    }

    public boolean isFlying() {
        return this.phase == Phase.FLY;
    }

    public boolean canBeFetched() {
        return this.phase == Phase.IDLE && System.currentTimeMillis() - this.landedAt > 350L;
    }

    public float getAlpha() {
        if (this.phase != Phase.GIVEN) {
            return 1.0F;
        } else {
            long l = System.currentTimeMillis() - this.deliveredAt;
            return MathHelper.clamp(1.0F - (float)l / 1100.0F, 0.0F, 1.0F);
        }
    }

    public float getSpin() {
        return this.spin;
    }

    public Vec3d getPos() {
        return this.pos;
    }

    public Vec3d getPos(float f) {
        return new Vec3d(
            MathHelper.lerp((double)f, this.prevPos.x, this.pos.x),
            MathHelper.lerp((double)f, this.prevPos.y, this.pos.y),
            MathHelper.lerp((double)f, this.prevPos.z, this.pos.z)
        );
    }

    @Environment(EnvType.CLIENT)
    public static enum Phase {
        FLY,
        IDLE,
        HELD,
        GIVEN;
    }
}
