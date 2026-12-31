package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.type.SwingAnimationComponent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.SwingAnimationType;
import net.minecraft.util.math.RotationAxis;
import org.joml.Quaternionfc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.features.cosmetic.melee.MeleeRenderer;
import zelesta.topka.features.module.impl.render.ItemChams;
import zelesta.topka.features.module.impl.render.ItemReplacer;
import zelesta.topka.features.module.impl.render.Removals;
import zelesta.topka.features.module.impl.render.SwingAnimation;
import zelesta.topka.features.module.impl.render.ViewModel;
import zelesta.topka.other.manager.event_impl.GlassHandsRenderEvent;
import zelesta.topka.other.screen.HandsEditor;
import zelesta.topka.other.utils.render.HandEchoRenderer;

@Environment(EnvType.CLIENT)
@Mixin({HeldItemRenderer.class})
public abstract class HeldItemRendererMixin {
    @WrapWithCondition(
        method = "renderMapInOneHand(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;IFLnet/minecraft/util/Arm;FLnet/minecraft/item/ItemStack;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;multiply(Lorg/joml/Quaternionfc;)V", ordinal = 1)
    )
    private boolean cancelMapRotationX(MatrixStack matrices, Quaternionfc quaternionfc) {
        return false;
    }

    @WrapWithCondition(
        method = "renderMapInOneHand(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;IFLnet/minecraft/util/Arm;FLnet/minecraft/item/ItemStack;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;multiply(Lorg/joml/Quaternionfc;)V", ordinal = 2)
    )
    private boolean cancelMapRotationY(MatrixStack matrices, Quaternionfc quaternionfc) {
        return false;
    }

    @WrapOperation(
        method = "renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/network/ClientPlayerEntity;I)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;multiply(Lorg/joml/Quaternionfc;)V", ordinal = 0),
        slice = @Slice(
            from = @At(
                value = "INVOKE",
                target = "Lnet/minecraft/client/render/item/HeldItemRenderer;getHandRenderType(Lnet/minecraft/client/network/ClientPlayerEntity;)Lnet/minecraft/client/render/item/HeldItemRenderer$HandRenderType;"
            ),
            to = @At(value = "FIELD", target = "Lnet/minecraft/client/render/item/HeldItemRenderer$HandRenderType;renderMainHand:Z")
        )
    )
    private void replacePitchRotation(MatrixStack matrices, Quaternionfc quaternionfc, Operation<Void> original, @Local(ordinal = 3) float f) {
        if (!Removals.hides("Hand sway")) {
            float pitch = MinecraftClient.getInstance().gameRenderer.getCamera().getPitch();
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees((pitch - f) * 0.1F));
        }
    }

    @WrapOperation(
        method = "renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/network/ClientPlayerEntity;I)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;multiply(Lorg/joml/Quaternionfc;)V", ordinal = 1),
        slice = @Slice(
            from = @At(
                value = "INVOKE",
                target = "Lnet/minecraft/client/render/item/HeldItemRenderer;getHandRenderType(Lnet/minecraft/client/network/ClientPlayerEntity;)Lnet/minecraft/client/render/item/HeldItemRenderer$HandRenderType;"
            ),
            to = @At(value = "FIELD", target = "Lnet/minecraft/client/render/item/HeldItemRenderer$HandRenderType;renderMainHand:Z")
        )
    )
    private void replaceYawRotation(MatrixStack matrices, Quaternionfc quaternionfc, Operation<Void> original, @Local(ordinal = 4) float f) {
        if (!Removals.hides("Hand sway")) {
            float yaw = MinecraftClient.getInstance().gameRenderer.getCamera().getYaw();
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((yaw - f) * 0.1F));
        }
    }

    @Inject(
        method = {"renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/network/ClientPlayerEntity;I)V"},
        at = {@At("HEAD")}
    )
    private void onRenderItemPre(
        float tickDelta, MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, ClientPlayerEntity player, int i, CallbackInfo ci
    ) {
        if (isHandCaptureActive()) {
            new GlassHandsRenderEvent(GlassHandsRenderEvent.Phase.PRE, matrices, tickDelta).hook();
        }
    }

    private static boolean isHandCaptureActive() {
        return ItemChams.get().isGlassActive();
    }

    @Inject(
        method = {"renderFirstPersonItem(Lnet/minecraft/client/network/AbstractClientPlayerEntity;FFLnet/minecraft/util/Hand;FLnet/minecraft/item/ItemStack;FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void zelesta$hideHandTexture(
        AbstractClientPlayerEntity player,
        float f,
        float f2,
        Hand hand,
        float f3,
        ItemStack stack,
        float f4,
        MatrixStack matrices,
        OrderedRenderCommandQueue orderedRenderCommandQueue,
        int i,
        CallbackInfo ci
    ) {
        if (ItemChams.get().shouldHideHandsTexture() && !HandEchoRenderer.isRenderingMask() && !MeleeRenderer.handlesFirstPerson()) {
            ci.cancel();
        }
    }

    @Inject(
        method = "renderFirstPersonItem(Lnet/minecraft/client/network/AbstractClientPlayerEntity;FFLnet/minecraft/util/Hand;FLnet/minecraft/item/ItemStack;FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;push()V", shift = Shift.AFTER, ordinal = 0)
    )
    private void onRenderFirstPersonItem(
        AbstractClientPlayerEntity player,
        float f,
        float f2,
        Hand hand,
        float f3,
        ItemStack stack,
        float f4,
        MatrixStack matrices,
        OrderedRenderCommandQueue orderedRenderCommandQueue,
        int i,
        CallbackInfo ci
    ) {
        Arm arm = hand == Hand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        if (!MeleeRenderer.handlesFirstPerson()) {
            ViewModel viewModel = ViewModel.get();
            if (viewModel != null && viewModel.shouldApplyTransforms()) {
                HandsEditor.getInstance().capturePoseAxes(arm, matrices);
                viewModel.applyHandTranslation(matrices, arm);
            }
        }
    }

    @Inject(
        method = {"renderArmHoldingItem(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;IFFLnet/minecraft/util/Arm;)V"},
        at = {@At("HEAD")}
    )
    private void zelesta$viewModelArm(
        MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int i, float f, float f2, Arm arm, CallbackInfo ci
    ) {
        ViewModel viewModel = ViewModel.get();
        if (viewModel != null && viewModel.shouldApplyTransforms() && !MeleeRenderer.handlesFirstPerson()) {
            viewModel.applyArmScale(matrices, arm);
            float f3 = arm == Arm.RIGHT ? 1.0F : -1.0F;
            matrices.push();
            matrices.translate(f3 * 0.64F, -0.6F, -0.72F);
            HandsEditor.getInstance().updateHandBounds(arm, matrices);
            matrices.pop();
        }
    }

    @WrapOperation(
        method = {"renderFirstPersonItem(Lnet/minecraft/client/network/AbstractClientPlayerEntity;FFLnet/minecraft/util/Hand;FLnet/minecraft/item/ItemStack;FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/item/HeldItemRenderer;swingArm(FLnet/minecraft/client/util/math/MatrixStack;ILnet/minecraft/util/Arm;)V"
        )},
        require = 1
    )
    private void zelesta$holdSwingWhileEditing(
        HeldItemRenderer heldItemRenderer, float f, MatrixStack matrices, int i, Arm arm, Operation<Void> original
    ) {
        original.call(heldItemRenderer, HandsEditor.isEditing() ? 0.0F : f, matrices, i, arm);
    }

    @WrapOperation(
        method = {"renderFirstPersonItem(Lnet/minecraft/client/network/AbstractClientPlayerEntity;FFLnet/minecraft/util/Hand;FLnet/minecraft/item/ItemStack;FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/component/type/SwingAnimationComponent;type()Lnet/minecraft/util/SwingAnimationType;"
        )},
        require = 1
    )
    private SwingAnimationType zelesta$replaceHeldSwing(
        SwingAnimationComponent swingAnimationComponent,
        Operation<SwingAnimationType> original,
        @Local(argsOnly = true) AbstractClientPlayerEntity player,
        @Local(argsOnly = true) Hand hand,
        @Local(argsOnly = true) ItemStack stack,
        @Local(argsOnly = true) MatrixStack matrices,
        @Local(argsOnly = true,ordinal = 2) float f,
        @Local(argsOnly = true,ordinal = 3) float f2,
        @Local Arm arm
    ) {
        if (HandsEditor.isEditing()) {
            return SwingAnimationType.NONE;
        } else {
            SwingAnimation swingAnimation = SwingAnimation.get();
            if (swingAnimation != null && swingAnimation.replacesSwing(player, hand, stack)) {
                swingAnimation.applyPose(matrices, arm, f, f2);
                return SwingAnimationType.NONE;
            } else {
                return original.call(swingAnimationComponent);
            }
        }
    }

    @WrapOperation(
        method = {"renderFirstPersonItem(Lnet/minecraft/client/network/AbstractClientPlayerEntity;FFLnet/minecraft/util/Hand;FLnet/minecraft/item/ItemStack;FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/item/HeldItemRenderer;renderArmHoldingItem(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;IFFLnet/minecraft/util/Arm;)V"
        )},
        require = 1
    )
    private void zelesta$holdArmSwingWhileEditing(
        HeldItemRenderer heldItemRenderer,
        MatrixStack matrices,
        OrderedRenderCommandQueue orderedRenderCommandQueue,
        int i,
        float f,
        float f2,
        Arm arm,
        Operation<Void> original
    ) {
        original.call(heldItemRenderer, matrices, orderedRenderCommandQueue, i, f, HandsEditor.isEditing() ? 0.0F : f2, arm);
    }

    @Inject(
        method = {"renderFirstPersonItem(Lnet/minecraft/client/network/AbstractClientPlayerEntity;FFLnet/minecraft/util/Hand;FLnet/minecraft/item/ItemStack;FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/item/HeldItemRenderer;renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemDisplayContext;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V",
            ordinal = 0
        )}
    )
    public void injectBeforeRenderCrossBowItem(
        AbstractClientPlayerEntity player,
        float f,
        float f2,
        Hand hand,
        float f3,
        ItemStack stack,
        float f4,
        MatrixStack matrices,
        OrderedRenderCommandQueue orderedRenderCommandQueue,
        int i,
        CallbackInfo ci
    ) {
        ViewModel viewModel = ViewModel.get();
        if (viewModel.shouldApplyTransforms() && !MeleeRenderer.handlesFirstPerson()) {
            boolean flag = hand == Hand.MAIN_HAND;
            Arm arm = flag ? player.getMainArm() : player.getMainArm().getOpposite();
            viewModel.applyHandScale(matrices, arm);
            HandsEditor.getInstance().updateHandBounds(arm, matrices);
        }
    }

    @Inject(
        method = {"renderFirstPersonItem(Lnet/minecraft/client/network/AbstractClientPlayerEntity;FFLnet/minecraft/util/Hand;FLnet/minecraft/item/ItemStack;FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/item/HeldItemRenderer;renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemDisplayContext;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V",
            ordinal = 1
        )}
    )
    public void injectBeforeRenderItem(
        AbstractClientPlayerEntity player,
        float f,
        float f2,
        Hand hand,
        float f3,
        ItemStack stack,
        float f4,
        MatrixStack matrices,
        OrderedRenderCommandQueue orderedRenderCommandQueue,
        int i,
        CallbackInfo ci
    ) {
        ViewModel viewModel = ViewModel.get();
        if (viewModel.shouldApplyTransforms() && !MeleeRenderer.handlesFirstPerson()) {
            boolean flag = hand == Hand.MAIN_HAND;
            Arm arm = flag ? player.getMainArm() : player.getMainArm().getOpposite();
            viewModel.applyHandScale(matrices, arm);
            HandsEditor.getInstance().updateHandBounds(arm, matrices);
        }
    }

    @WrapOperation(
        method = {"renderFirstPersonItem(Lnet/minecraft/client/network/AbstractClientPlayerEntity;FFLnet/minecraft/util/Hand;FLnet/minecraft/item/ItemStack;FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/item/HeldItemRenderer;renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemDisplayContext;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V"
        )}
    )
    private void renderFirstPersonItemOrCosmetic(
        HeldItemRenderer heldItemRenderer,
        LivingEntity entity,
        ItemStack stack,
        ItemDisplayContext itemDisplayContext,
        MatrixStack matrices,
        OrderedRenderCommandQueue orderedRenderCommandQueue,
        int i,
        Operation<Void> original,
        @Local(ordinal = 0,argsOnly = true) AbstractClientPlayerEntity player,
        @Local(ordinal = 0,argsOnly = true) float f
    ) {
        ItemReplacer itemReplacer = ItemReplacer.get();
        if (itemReplacer != null && itemReplacer.isEnabled() && itemReplacer.shouldReplace(player, stack)) {
            itemReplacer.renderCustomWeapon(player, stack, itemDisplayContext, matrices, orderedRenderCommandQueue, i);
        } else {
            original.call(heldItemRenderer, entity, stack, itemDisplayContext, matrices, orderedRenderCommandQueue, i);
        }
    }

    @Inject(
        method = {"renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemDisplayContext;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void onItemReplacerRender(
        LivingEntity entity,
        ItemStack stack,
        ItemDisplayContext itemDisplayContext,
        MatrixStack matrices,
        OrderedRenderCommandQueue orderedRenderCommandQueue,
        int i,
        CallbackInfo ci
    ) {
        ItemReplacer itemReplacer = ItemReplacer.get();
        if (itemReplacer != null && itemReplacer.isEnabled() && itemReplacer.shouldReplace(entity, stack)) {
            itemReplacer.renderCustomWeapon(entity, stack, itemDisplayContext, matrices, orderedRenderCommandQueue, i);
            ci.cancel();
        }
    }
}
