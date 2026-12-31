package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.features.module.impl.render.cars.CompositeHelper;
import zelesta.topka.features.module.impl.render.cars.NamesHelper;
import zelesta.topka.features.module.impl.render.cars.SpecHelper;

@Environment(EnvType.CLIENT)
@Mixin({BipedEntityModel.class})
public abstract class CarsBipedModelMixin {
    @Shadow
    @Final
    public ModelPart rightArm;
    @Shadow
    @Final
    public ModelPart leftArm;
    @Shadow
    @Final
    public ModelPart rightLeg;
    @Shadow
    @Final
    public ModelPart leftLeg;

    @Inject(
        method = {"setAngles(Lnet/minecraft/client/render/entity/state/BipedEntityRenderState;)V"},
        at = {@At("TAIL")}
    )
    private void zelesta$cars_mountPose(BipedEntityRenderState bipedEntityRenderState, CallbackInfo ci) {
        if (bipedEntityRenderState instanceof PlayerEntityRenderState playerEntityRenderState && CompositeHelper.isRider(playerEntityRenderState)) {
            float partialTick = CompositeHelper.partialTick();
            float delta = SpecHelper.boarding(partialTick);
            NamesHelper.Spec spec = SpecHelper.spec();
            boolean bike = spec.bike();
            boolean flag = spec.kind() == NamesHelper.CarKind.BICYCLE;
            boolean flag2 = spec.kind() == NamesHelper.CarKind.QUAD;
            float f = flag ? SpecHelper.crank(partialTick) : 0.0F;
            float f2 = flag ? (float)Math.sin(f) * 0.42F : 0.0F;
            float f3 = flag ? -((float)Math.sin(f)) * 0.42F : 0.0F;
            float end = flag ? 0.28F : (bike ? 0.22F : (flag2 ? 0.26F : 0.08F));
            float f4 = flag ? -1.05F : (bike ? -1.1F : (flag2 ? -1.05F : -1.3F));
            this.rightLeg.pitch = MathHelper.lerp(delta, this.rightLeg.pitch, f4 + f2);
            this.leftLeg.pitch = MathHelper.lerp(delta, this.leftLeg.pitch, f4 + f3);
            this.rightLeg.yaw = MathHelper.lerp(delta, this.rightLeg.yaw, end);
            this.leftLeg.yaw = MathHelper.lerp(delta, this.leftLeg.yaw, -end);
            this.rightLeg.roll = MathHelper.lerp(delta, this.rightLeg.roll, 0.04F);
            this.leftLeg.roll = MathHelper.lerp(delta, this.leftLeg.roll, -0.04F);
            if (!bipedEntityRenderState.isUsingItem && bipedEntityRenderState.handSwingProgress <= 0.0F) {
                float reach = spec.reach();
                float f5 = SpecHelper.steering(partialTick) * (bike ? 0.16F : 0.22F);
                this.rightArm.pitch = MathHelper.lerp(delta, this.rightArm.pitch, reach + f5);
                this.leftArm.pitch = MathHelper.lerp(delta, this.leftArm.pitch, reach - f5);
                this.rightArm.yaw = MathHelper.lerp(delta, this.rightArm.yaw, bike ? 0.1F : -0.18F);
                this.leftArm.yaw = MathHelper.lerp(delta, this.leftArm.yaw, bike ? -0.1F : 0.18F);
                this.rightArm.roll = MathHelper.lerp(delta, this.rightArm.roll, 0.02F);
                this.leftArm.roll = MathHelper.lerp(delta, this.leftArm.roll, -0.02F);
            }
        }
    }
}
