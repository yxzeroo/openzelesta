package zelesta.topka.inject;

import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.ItemEntityRenderer;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.ItemEntity;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.features.module.impl.render.ItemPhysics;

@Environment(EnvType.CLIENT)
@Mixin({ItemEntityRenderer.class})
public class ItemEntityRendererMixin {
    @Unique
    private static final Map<ItemEntityRenderState, Boolean> zelesta$groundState = new WeakHashMap<>();

    @Inject(
        method = {"updateRenderState(Lnet/minecraft/entity/ItemEntity;Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;F)V"},
        at = {@At("TAIL")}
    )
    private void zelesta$captureGround(ItemEntity itemEntity, ItemEntityRenderState itemEntityRenderState, float f, CallbackInfo ci) {
        zelesta$groundState.put(itemEntityRenderState, itemEntity.isOnGround());
    }

    @ModifyArg(
        method = {"render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V"},
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/util/math/MatrixStack;translate(FFF)V"
        ),
        index = 1
    )
    private float zelesta$cancelBob(float f) {
        return zelesta$physicsOn() ? 0.0F : f;
    }

    @Redirect(
        method = {"render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V"},
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/entity/ItemEntity;getRotation(FF)F"
        )
    )
    private static float zelesta$cancelSpin(
        float f, float f2, ItemEntityRenderState itemEntityRenderState, MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, CameraRenderState cameraRenderState
    ) {
        return zelesta$physicsOn() ? 0.0F : ItemEntity.getRotation(f, f2);
    }

    @Inject(
        method = {"render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/entity/ItemEntityRenderer;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/client/render/entity/state/ItemStackEntityRenderState;Lnet/minecraft/util/math/random/Random;Lnet/minecraft/util/math/Box;)V"
        )}
    )
    private void zelesta$applyPhysics(
        ItemEntityRenderState itemEntityRenderState, MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, CameraRenderState cameraRenderState, CallbackInfo ci
    ) {
        if (zelesta$physicsOn()) {
            ItemPhysics itemPhysics = ItemPhysics.get();
            if (itemPhysics.reduceSize.getValue()) {
                float x = itemPhysics.groundScale.getValue();
                matrices.scale(x, x, x);
            }

            boolean flag = zelesta$groundState.getOrDefault(itemEntityRenderState, Boolean.FALSE);
            if (flag && itemPhysics.laysOnGround()) {
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90.0F));
            } else if (!flag && itemPhysics.spinsInAir()) {
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(itemEntityRenderState.age * 30.0F * itemPhysics.spinSpeed.getValue() % 360.0F));
            }
        }
    }

    @Unique
    private static boolean zelesta$physicsOn() {
        ItemPhysics itemPhysics = ItemPhysics.get();
        return itemPhysics != null && itemPhysics.isEnabled();
    }
}
