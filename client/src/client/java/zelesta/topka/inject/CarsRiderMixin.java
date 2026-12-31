package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zelesta.topka.features.module.impl.render.RealisticCars;
import zelesta.topka.features.module.impl.render.cars.CompositeHelper;
import zelesta.topka.features.module.impl.render.cars.NamesHelper;
import zelesta.topka.features.module.impl.render.cars.SpecHelper;

@Environment(EnvType.CLIENT)
@Mixin({PlayerEntityRenderer.class})
public abstract class CarsRiderMixin {
    @Inject(
        method = {"updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V"},
        at = {@At("TAIL")}
    )
    private void zelesta$cars_mountState(PlayerLikeEntity playerLikeEntity, PlayerEntityRenderState playerEntityRenderState, float f, CallbackInfo ci) {
        if (CompositeHelper.isRider(playerEntityRenderState)) {
            float delta = SpecHelper.boarding(f);
            float f2 = playerEntityRenderState.bodyYaw + playerEntityRenderState.relativeHeadYaw;
            if (SpecHelper.mounted()) {
                f2 += SpecHelper.cameraYawOffset(f);
            }

            playerEntityRenderState.bodyYaw = MathHelper.lerpAngleDegrees(delta, playerEntityRenderState.bodyYaw, SpecHelper.yaw(f));
            playerEntityRenderState.relativeHeadYaw = Math.clamp(MathHelper.wrapDegrees(f2 - playerEntityRenderState.bodyYaw), -80.0F, 80.0F);
            playerEntityRenderState.limbSwingAmplitude *= 1.0F - delta;
            playerEntityRenderState.isInSneakingPose = false;
        }
    }

    @Inject(
        method = {"getPositionOffset(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;)Lnet/minecraft/util/math/Vec3d;"},
        at = {@At("RETURN")},
        cancellable = true
    )
    private void zelesta$cars_mountSeat(PlayerEntityRenderState playerEntityRenderState, CallbackInfoReturnable<Vec3d> cir) {
        if (CompositeHelper.isRider(playerEntityRenderState)) {
            cir.setReturnValue(cir.getReturnValue().add(CompositeHelper.riderOffset(CompositeHelper.partialTick())));
        }
    }

    @Inject(
        method = {"setupTransforms(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;FF)V"},
        at = {@At("TAIL")}
    )
    private void zelesta$cars_mountAttitude(PlayerEntityRenderState playerEntityRenderState, MatrixStack matrices, float f, float f2, CallbackInfo ci) {
        if (CompositeHelper.isRider(playerEntityRenderState)) {
            float partialTick = CompositeHelper.partialTick();
            float boarding = SpecHelper.boarding(partialTick);
            float y = 0.70406246F;
            matrices.translate(0.0F, y, 0.0F);
            matrices.multiply(RotationAxis.POSITIVE_X.rotation(-CompositeHelper.riderPitch(partialTick) * boarding + CompositeHelper.riderForward() * boarding));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotation(-CompositeHelper.riderBank(partialTick) * boarding));
            NamesHelper.Spec spec = SpecHelper.spec();
            float riderScale = spec.riderScale();
            if (spec.car()) {
                float f4 = (spec.height() - spec.seat().y - 0.04F) / 1.17F;
                riderScale = Math.min(f4, riderScale * 1.04F) * RealisticCars.get().carScale();
            }

            float x = 1.0F + (riderScale - 1.0F) * boarding;
            matrices.scale(x, x, x);
            matrices.translate(0.0F, -y, 0.0F);
        }
    }
}
