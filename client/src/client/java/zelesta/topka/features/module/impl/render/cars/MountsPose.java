package zelesta.topka.features.module.impl.render.cars;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

@Environment(EnvType.CLIENT)
public final class MountsPose {
    private static final Vector3f NEEDLE_AXIS = new Vector3f(0.0F, 0.3798F, -0.9251F);
    private static final NamesHelper.Steering SPEEDOMETER_NEEDLE = new NamesHelper.Steering(new Vector3f(0.4843F, 1.1083F, 0.6564F), NEEDLE_AXIS, -3.274F);
    private static final NamesHelper.Steering TACHOMETER_NEEDLE = new NamesHelper.Steering(new Vector3f(0.3052F, 1.1083F, 0.6564F), NEEDLE_AXIS, 3.274F);
    private static final float SPEEDOMETER_MAX = 60.0F;
    public float yaw;
    public float groundPitch;
    public float groundRoll;
    public float bodyPitch;
    public float bodyRoll;
    public float heave;
    public float lean;
    public float wheelie;
    public float door;
    public float steer;
    public float wheelAngle;
    public float crank;
    public float swing;
    public float trainer;
    public final float[] spin = new float[4];
    public final float[] travel = new float[4];
    public float needleSpeed;
    public float needleRpm;
    public final Matrix4f[] parts = PipelineHelper.newParts();
    public final Matrix4f chassis = new Matrix4f();
    public final Matrix4f body = new Matrix4f();
    private final Matrix4f bodyMatrix = new Matrix4f();
    private final Vector3f gripOffset = new Vector3f();

    public void updateParts(Matrix4fc matrix4fc, NamesHelper.Spec spec) {
        this.chassis.set(matrix4fc).scale(SpecHelper.scale(spec)).rotateY((float)Math.toRadians(-this.yaw));
        this.chassis.rotateX(-this.groundPitch).rotateZ(this.groundRoll);
        if (spec.bike() && this.lean != 0.0F) {
            this.chassis.rotateZ(-this.lean);
        }

        if (this.wheelie != 0.0F) {
            float z = spec.wheels()[2].center().z;
            float f = 0.0F;
            this.chassis.translate(0.0F, f, z).rotateX(-this.wheelie).translate(0.0F, -f, -z);
        }

        this.body
            .set(this.chassis)
            .translate(0.0F, this.heave, 0.0F)
            .translate(0.0F, 0.45F, 0.0F)
            .rotateX(this.bodyPitch)
            .rotateZ(this.bodyRoll)
            .translate(0.0F, -0.45F, 0.0F);

        for (Matrix4f part : this.parts) {
            part.set(this.body);
        }

        NamesHelper.Steering steer = spec.steer();
        NamesHelper.Steering fork = spec.fork();
        NamesHelper.Steering swing = spec.swing();
        if (spec.bike()) {
            Matrix4f matrix4f = this.rotateAroundPivot(
                new Matrix4f(this.body), fork != null ? fork : steer, this.wheelAngle * (fork != null ? fork.ratio() : 1.0F)
            );
            if (fork != null) {
                this.parts[10]
                    .set(matrix4f)
                    .translate(fork.axis().x * -this.travel[0], fork.axis().y * -this.travel[0], fork.axis().z * -this.travel[0]);
            }

            if (steer != null) {
                this.rotateAroundPivot(this.parts[9].set(this.body), steer, this.wheelAngle * steer.ratio());
            }

            this.poseWheel(matrix4f, spec, 0, 0.0F, true, fork);
            Matrix4f matrix4f4 = new Matrix4f(this.body);
            if (swing != null) {
                this.rotateAroundPivot(matrix4f4, swing, this.swing);
                this.parts[11].set(matrix4f4);
            }

            this.poseWheel(matrix4f4, spec, 2, 0.0F, false, null);
            this.setHubParts(matrix4f, matrix4f4);
        } else {
            if (steer != null) {
                this.rotateAroundPivot(this.parts[9].set(this.body), steer, this.steer * steer.ratio());
            }

            for (int i = 0; i < 4; i++) {
                float f2 = i < 2 ? this.wheelAngle : 0.0F;
                if (f2 != 0.0F && spec.car()) {
                    float f3 = (float)Math.tan(f2) / spec.wheelbase();
                    f2 = (float)Math.atan2(f3 * spec.wheelbase(), 1.0F - spec.wheels()[i].center().x * f3);
                }

                this.poseWheel(this.chassis, spec, i, f2, false, null);
            }
        }

        if (spec.x5()) {
            float f4 = Math.copySign(0.949F, this.door);
            this.parts[this.door > 0.0F ? 18 : 19]
                .translate(f4, 0.0F, 0.907F)
                .rotateY(-this.door * 0.98F)
                .translate(-f4, 0.0F, -0.907F);
            this.rotateAroundPivot(this.parts[16], SPEEDOMETER_NEEDLE, Math.clamp(this.needleSpeed / SPEEDOMETER_MAX, 0.0F, 1.0F) * SPEEDOMETER_NEEDLE.ratio());
            this.rotateAroundPivot(this.parts[17], TACHOMETER_NEEDLE, Math.clamp(this.needleRpm, 0.0F, 1.0F) * TACHOMETER_NEEDLE.ratio());
        }

        if (spec.kind() == NamesHelper.CarKind.BICYCLE && spec.swing() != null) {
            this.rotateAroundPivot(this.parts[15].set(this.body), spec.swing(), this.spin[2] * spec.swing().ratio());
        }

        NamesHelper.Steering crank = spec.crank();
        if (crank != null) {
            this.rotateAroundPivot(this.parts[12].set(this.body), crank, this.crank);
            this.posePedal(13, crank, spec, 0.0F);
            this.posePedal(14, crank, spec, (float) Math.PI);
        }
    }

    private void setHubParts(Matrix4f matrix4f, Matrix4f matrix4f3) {
        this.parts[5].set(matrix4f);
        this.parts[7].set(matrix4f3);
    }

    private void posePedal(int i, NamesHelper.Steering data, NamesHelper.Spec spec, float f) {
        Matrix4f matrix4f = this.parts[i].set(this.body);
        Vector3f vector3f = spec.grip() != null ? spec.grip() : new Vector3f(0.0F, 0.0F, 0.0F);
        float crank = this.crank;
        float f2 = i == 13 ? vector3f.y : -vector3f.y;
        float f3 = i == 13 ? vector3f.z : -vector3f.z;
        float f4 = (float)Math.cos(crank);
        float f5 = (float)Math.sin(crank);
        float f6 = f2 * f4 - f3 * f5 - f2;
        float f7 = f2 * f5 + f3 * f4 - f3;
        matrix4f.translate(0.0F, f6, f7);
    }

    private void poseWheel(Matrix4f matrix4f, NamesHelper.Spec spec, int i, float f, boolean flag, NamesHelper.Steering data) {
        NamesHelper.Wheel data2 = spec.wheels()[i];
        if (data2 != null) {
            Vector3f center = data2.center();
            Matrix4f matrix4f3 = this.parts[1 + i];
            Matrix4f matrix4f4 = this.parts[5 + i];
            if (data != null) {
                matrix4f3.set(matrix4f)
                    .translate(data.axis().x * -this.travel[i], data.axis().y * -this.travel[i], data.axis().z * -this.travel[i])
                    .translate(center.x, center.y, center.z)
                    .rotate(this.spin[i], data2.axle().x, data2.axle().y, data2.axle().z)
                    .translate(-center.x, -center.y, -center.z);
                matrix4f4.set(matrix4f)
                    .translate(data.axis().x * -this.travel[i], data.axis().y * -this.travel[i], data.axis().z * -this.travel[i]);
            } else {
                matrix4f3.set(matrix4f).translate(center.x, center.y + this.travel[i], center.z);
                if (f != 0.0F) {
                    matrix4f3.rotateY(f);
                }

                matrix4f4.set(matrix4f3);
                matrix4f3.rotate(this.spin[i], data2.axle().x, data2.axle().y, data2.axle().z);
                matrix4f3.translate(-center.x, -center.y, -center.z);
                matrix4f4.translate(-center.x, -center.y, -center.z);
            }
        }
    }

    private Matrix4f rotateAroundPivot(Matrix4f matrix4f, NamesHelper.Steering data, float f) {
        Vector3f pivot = data.pivot();
        Vector3f axis = data.axis();
        return matrix4f.translate(pivot.x, pivot.y, pivot.z).rotate(f, axis.x, axis.y, axis.z).translate(-pivot.x, -pivot.y, -pivot.z);
    }

    public Vector3f bodyPoint(float f, float f2, float f3, Vector3f vector3f) {
        return this.body.transformPosition(f, f2, f3, vector3f);
    }
}
