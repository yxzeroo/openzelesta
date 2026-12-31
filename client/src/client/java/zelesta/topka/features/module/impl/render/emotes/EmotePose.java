package zelesta.topka.features.module.impl.render.emotes;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.util.math.MathHelper;

@Environment(EnvType.CLIENT)
public class EmotePose {
    public float headPitch;
    public float headYaw;
    public float headRoll;
    public float bodyPitch;
    public float bodyYaw;
    public float bodyRoll;
    public float leftArmPitch;
    public float leftArmYaw;
    public float leftArmRoll;
    public float rightArmPitch;
    public float rightArmYaw;
    public float rightArmRoll;
    public float leftLegPitch;
    public float leftLegYaw;
    public float leftLegRoll;
    public float rightLegPitch;
    public float rightLegYaw;
    public float rightLegRoll;
    public float rootX;
    public float rootUp;
    public float rootYaw;
    public float rootZ;
    public float rootPitch;

    public EmotePose arms(float rightArmPitch, float rightArmYaw, float rightArmRoll, float leftArmPitch, float leftArmYaw, float leftArmRoll) {
        this.rightArmPitch = rightArmPitch;
        this.rightArmYaw = rightArmYaw;
        this.rightArmRoll = rightArmRoll;
        this.leftArmPitch = leftArmPitch;
        this.leftArmYaw = leftArmYaw;
        this.leftArmRoll = leftArmRoll;
        return this;
    }

    public EmotePose legs(float rightLegPitch, float rightLegRoll, float leftLegPitch, float leftLegRoll) {
        this.rightLegPitch = rightLegPitch;
        this.rightLegRoll = rightLegRoll;
        this.leftLegPitch = leftLegPitch;
        this.leftLegRoll = leftLegRoll;
        return this;
    }

    public EmotePose head(float headPitch, float headYaw, float headRoll) {
        this.headPitch = headPitch;
        this.headYaw = headYaw;
        this.headRoll = headRoll;
        return this;
    }

    public EmotePose torso(float bodyPitch, float bodyYaw, float bodyRoll) {
        this.bodyPitch = bodyPitch;
        this.bodyYaw = bodyYaw;
        this.bodyRoll = bodyRoll;
        return this;
    }

    public EmotePose root(float rootX, float rootUp, float rootYaw) {
        this.rootX = rootX;
        this.rootUp = rootUp;
        this.rootYaw = rootYaw;
        return this;
    }

    public void reset() {
        this.headPitch = 0.0F;
        this.headYaw = 0.0F;
        this.headRoll = 0.0F;
        this.bodyPitch = 0.0F;
        this.bodyYaw = 0.0F;
        this.bodyRoll = 0.0F;
        this.leftArmPitch = 0.0F;
        this.leftArmYaw = 0.0F;
        this.leftArmRoll = 0.0F;
        this.rightArmPitch = 0.0F;
        this.rightArmYaw = 0.0F;
        this.rightArmRoll = 0.0F;
        this.leftLegPitch = 0.0F;
        this.leftLegYaw = 0.0F;
        this.leftLegRoll = 0.0F;
        this.rightLegPitch = 0.0F;
        this.rightLegYaw = 0.0F;
        this.rightLegRoll = 0.0F;
        this.rootX = 0.0F;
        this.rootUp = 0.0F;
        this.rootYaw = 0.0F;
        this.rootZ = 0.0F;
        this.rootPitch = 0.0F;
    }

    public void set(EmotePose emotePose) {
        this.blendToward(emotePose, 1.0F);
    }

    public void blendToward(EmotePose emotePose, float delta) {
        this.headPitch = MathHelper.lerp(delta, this.headPitch, emotePose.headPitch);
        this.headYaw = MathHelper.lerp(delta, this.headYaw, emotePose.headYaw);
        this.headRoll = MathHelper.lerp(delta, this.headRoll, emotePose.headRoll);
        this.bodyPitch = MathHelper.lerp(delta, this.bodyPitch, emotePose.bodyPitch);
        this.bodyYaw = MathHelper.lerp(delta, this.bodyYaw, emotePose.bodyYaw);
        this.bodyRoll = MathHelper.lerp(delta, this.bodyRoll, emotePose.bodyRoll);
        this.leftArmPitch = MathHelper.lerp(delta, this.leftArmPitch, emotePose.leftArmPitch);
        this.leftArmYaw = MathHelper.lerp(delta, this.leftArmYaw, emotePose.leftArmYaw);
        this.leftArmRoll = MathHelper.lerp(delta, this.leftArmRoll, emotePose.leftArmRoll);
        this.rightArmPitch = MathHelper.lerp(delta, this.rightArmPitch, emotePose.rightArmPitch);
        this.rightArmYaw = MathHelper.lerp(delta, this.rightArmYaw, emotePose.rightArmYaw);
        this.rightArmRoll = MathHelper.lerp(delta, this.rightArmRoll, emotePose.rightArmRoll);
        this.leftLegPitch = MathHelper.lerp(delta, this.leftLegPitch, emotePose.leftLegPitch);
        this.leftLegYaw = MathHelper.lerp(delta, this.leftLegYaw, emotePose.leftLegYaw);
        this.leftLegRoll = MathHelper.lerp(delta, this.leftLegRoll, emotePose.leftLegRoll);
        this.rightLegPitch = MathHelper.lerp(delta, this.rightLegPitch, emotePose.rightLegPitch);
        this.rightLegYaw = MathHelper.lerp(delta, this.rightLegYaw, emotePose.rightLegYaw);
        this.rightLegRoll = MathHelper.lerp(delta, this.rightLegRoll, emotePose.rightLegRoll);
        this.rootX = MathHelper.lerp(delta, this.rootX, emotePose.rootX);
        this.rootUp = MathHelper.lerp(delta, this.rootUp, emotePose.rootUp);
        this.rootYaw = MathHelper.lerp(delta, this.rootYaw, emotePose.rootYaw);
        this.rootZ = MathHelper.lerp(delta, this.rootZ, emotePose.rootZ);
        this.rootPitch = MathHelper.lerp(delta, this.rootPitch, emotePose.rootPitch);
    }

    public void mirror() {
        float leftArmPitch = this.leftArmPitch;
        float leftArmYaw = this.leftArmYaw;
        float leftArmRoll = this.leftArmRoll;
        this.leftArmPitch = this.rightArmPitch;
        this.leftArmYaw = -this.rightArmYaw;
        this.leftArmRoll = -this.rightArmRoll;
        this.rightArmPitch = leftArmPitch;
        this.rightArmYaw = -leftArmYaw;
        this.rightArmRoll = -leftArmRoll;
        leftArmPitch = this.leftLegPitch;
        leftArmYaw = this.leftLegYaw;
        leftArmRoll = this.leftLegRoll;
        this.leftLegPitch = this.rightLegPitch;
        this.leftLegYaw = -this.rightLegYaw;
        this.leftLegRoll = -this.rightLegRoll;
        this.rightLegPitch = leftArmPitch;
        this.rightLegYaw = -leftArmYaw;
        this.rightLegRoll = -leftArmRoll;
        this.headYaw = -this.headYaw;
        this.headRoll = -this.headRoll;
        this.bodyYaw = -this.bodyYaw;
        this.bodyRoll = -this.bodyRoll;
        this.rootX = -this.rootX;
        this.rootYaw = -this.rootYaw;
    }

    public void applyTo(BipedEntityModel<?> bipedEntityModel, float delta) {
        if (!(delta <= 0.001F)) {
            bipedEntityModel.head.pitch = MathHelper.lerp(delta, bipedEntityModel.head.pitch, this.headPitch);
            bipedEntityModel.head.yaw = MathHelper.lerp(delta, bipedEntityModel.head.yaw, this.headYaw);
            bipedEntityModel.head.roll = MathHelper.lerp(delta, bipedEntityModel.head.roll, this.headRoll);
            bipedEntityModel.body.pitch = MathHelper.lerp(delta, bipedEntityModel.body.pitch, this.bodyPitch);
            bipedEntityModel.body.yaw = MathHelper.lerp(delta, bipedEntityModel.body.yaw, this.bodyYaw);
            bipedEntityModel.body.roll = MathHelper.lerp(delta, bipedEntityModel.body.roll, this.bodyRoll);
            bipedEntityModel.leftArm.pitch = MathHelper.lerp(delta, bipedEntityModel.leftArm.pitch, this.leftArmPitch);
            bipedEntityModel.leftArm.yaw = MathHelper.lerp(delta, bipedEntityModel.leftArm.yaw, this.leftArmYaw);
            bipedEntityModel.leftArm.roll = MathHelper.lerp(delta, bipedEntityModel.leftArm.roll, this.leftArmRoll);
            bipedEntityModel.rightArm.pitch = MathHelper.lerp(delta, bipedEntityModel.rightArm.pitch, this.rightArmPitch);
            bipedEntityModel.rightArm.yaw = MathHelper.lerp(delta, bipedEntityModel.rightArm.yaw, this.rightArmYaw);
            bipedEntityModel.rightArm.roll = MathHelper.lerp(delta, bipedEntityModel.rightArm.roll, this.rightArmRoll);
            bipedEntityModel.leftLeg.pitch = MathHelper.lerp(delta, bipedEntityModel.leftLeg.pitch, this.leftLegPitch);
            bipedEntityModel.leftLeg.yaw = MathHelper.lerp(delta, bipedEntityModel.leftLeg.yaw, this.leftLegYaw);
            bipedEntityModel.leftLeg.roll = MathHelper.lerp(delta, bipedEntityModel.leftLeg.roll, this.leftLegRoll);
            bipedEntityModel.rightLeg.pitch = MathHelper.lerp(delta, bipedEntityModel.rightLeg.pitch, this.rightLegPitch);
            bipedEntityModel.rightLeg.yaw = MathHelper.lerp(delta, bipedEntityModel.rightLeg.yaw, this.rightLegYaw);
            bipedEntityModel.rightLeg.roll = MathHelper.lerp(delta, bipedEntityModel.rightLeg.roll, this.rightLegRoll);
            ModelPart rootPart = bipedEntityModel.getRootPart();
            rootPart.yaw = MathHelper.lerp(delta, rootPart.yaw, this.rootYaw);
            rootPart.pitch = MathHelper.lerp(delta, rootPart.pitch, this.rootPitch);
            rootPart.originX = rootPart.originX + this.rootX * delta;
            rootPart.originY = rootPart.originY - this.rootUp * delta;
            rootPart.originZ = rootPart.originZ + this.rootZ * delta;
        }
    }
}
