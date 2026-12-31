package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.ProjectionMatrix3;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.render.fog.FogRenderer.FogType;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.engine.Client;
import zelesta.topka.features.module.impl.combat.BackTrack;
import zelesta.topka.features.module.impl.player.FreeCam;
import zelesta.topka.features.module.impl.render.AspectRatio;
import zelesta.topka.features.module.impl.render.EchoHand;
import zelesta.topka.features.module.impl.render.ItemChams;
import zelesta.topka.features.module.impl.render.KillEffect;
import zelesta.topka.features.module.impl.render.MotionBlur;
import zelesta.topka.features.module.impl.render.Removals;
import zelesta.topka.features.module.impl.render.Zoom;
import zelesta.topka.other.inventorypreset.PresetOverlay;
import zelesta.topka.other.manager.event_impl.GlassHandsRenderEvent;
import zelesta.topka.other.screen.HandsEditor;
import zelesta.topka.other.utils.dialog.PopupManager;
import zelesta.topka.other.utils.player.RegionLoader;
import zelesta.topka.other.utils.render.HandEchoRenderer;
import zelesta.topka.other.utils.render.RenderUtil;

@Environment(EnvType.CLIENT)
@Mixin({GameRenderer.class})
public abstract class GameRendererEventsMixin {
    @Shadow
    @Final
    private MinecraftClient client;
    @Shadow
    @Final
    private GuiRenderer guiRenderer;
    @Shadow
    @Final
    private FogRenderer fogRenderer;
    @Shadow
    @Final
    GuiRenderState guiState;
    @Shadow
    @Final
    private Camera camera;
    @Unique
    private boolean zelesta$capturingHands;

    @Inject(
        method = {"close()V"},
        at = {@At("RETURN")}
    )
    private void onClose(CallbackInfo ci) {
        if (Client.get() != null && Client.get().render2D() != null) {
            Client.get().render2D().close();
        }
    }

    @Inject(
        method = {"render(Lnet/minecraft/client/render/RenderTickCounter;Z)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screen/Screen;renderWithTooltip(Lnet/minecraft/client/gui/DrawContext;IIF)V"
        )},
        require = 1
    )
    private void zelesta$flushHudBelowScreen(RenderTickCounter renderTickCounter, boolean flag, CallbackInfo ci) {
        if (this.client.world != null) {
            this.guiRenderer.render(this.fogRenderer.getFogBuffer(FogType.NONE));
        }
    }

    @Inject(
        method = {"render(Lnet/minecraft/client/render/RenderTickCounter;Z)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/render/GuiRenderer;render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V",
            shift = Shift.AFTER
        )}
    )
    private void afterGuiRender(RenderTickCounter renderTickCounter, boolean flag, CallbackInfo ci) {
        boolean active = PopupManager.isActive();
        if (!active) {
            if (this.client.world == null || this.client.player == null) {
                return;
            }

            if (this.client.getOverlay() != null) {
                return;
            }

            if (!(this.client.currentScreen instanceof InventoryScreen)) {
                return;
            }
        }

        this.guiState.clear();
        int scaledX = (int)this.client.mouse.getScaledX(this.client.getWindow());
        int scaledY = (int)this.client.mouse.getScaledY(this.client.getWindow());
        float tickProgress = renderTickCounter.getTickProgress(false);
        DrawContext context = new DrawContext(this.client, this.guiState, scaledX, scaledY);
        if (this.client.currentScreen instanceof InventoryScreen) {
            PresetOverlay.render(context, scaledX, scaledY);
        }

        if (active) {
            PopupManager.renderOverlay();
        }

        this.guiRenderer.render(this.fogRenderer.getFogBuffer(FogType.NONE));
    }

    @Inject(method = "updateCrosshairTarget(F)V", at = @At("TAIL"), require = 1)
    private void zelesta$freeCamTarget(float f, CallbackInfo ci) {
        if (FreeCam.isActive()) {
            HitResult cameraTarget = FreeCam.get().cameraTarget();
            if (cameraTarget != null) {
                this.client.crosshairTarget = cameraTarget;
                this.client.targetedEntity = null;
            }
        }
    }

    @Inject(method = "tiltViewWhenHurt(Lnet/minecraft/client/util/math/MatrixStack;F)V", at = @At("HEAD"), cancellable = true)
    private void zelesta$hurtCam(MatrixStack matrices, float f, CallbackInfo ci) {
        if (Removals.hides("Hurt cam") || BackTrack.get() != null && BackTrack.get().isEnabled() && BackTrack.get().isHoldingTarget()) {
            ci.cancel();
        }
    }

    @WrapOperation(
        method = "renderWorld(Lnet/minecraft/client/render/RenderTickCounter;)V",
        at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F", ordinal = 0),
        require = 1
    )
    private float onScreenDistortion(float f, float f2, Operation<Float> original) {
        return original.call(Removals.hides("Portal overlay") ? 0.0F : f, Removals.hides("Nausea") ? 0.0F : f2);
    }

    @Inject(method = "showFloatingItem(Lnet/minecraft/item/ItemStack;)V", at = @At("HEAD"), cancellable = true)
    private void onShowFloatingItem(ItemStack stack, CallbackInfo ci) {
        if (stack.isOf(Items.TOTEM_OF_UNDYING) && Removals.hides("Totem pop animation")) {
            ci.cancel();
        }
    }

    @Shadow
    public abstract float getFov(Camera camera, float f, boolean flag);

    @Shadow
    public abstract float getFarPlaneDistance();

    @ModifyReturnValue(
        method = {"getBasicProjectionMatrix(F)Lorg/joml/Matrix4f;"},
        at = {@At("RETURN")}
    )
    private Matrix4f zelesta$aspectRatio(Matrix4f matrix4f, float f) {
        AspectRatio aspectRatio = AspectRatio.get();
        return aspectRatio != null && aspectRatio.isEnabled()
            ? new Matrix4f().perspective((float)(f * (Math.PI / 180.0)), aspectRatio.getRatio(), 0.05F, this.getFarPlaneDistance())
            : matrix4f;
    }

    @Inject(method = "renderHand(FZLorg/joml/Matrix4f;)V", at = @At("HEAD"), cancellable = true)
    private void spectator$hideHand(CallbackInfo ci) {
        if (RegionLoader.isActive() || KillEffect.holdsCamera() || FreeCam.isActive()) {
            ci.cancel();
        }
    }

    @Shadow
    protected abstract void renderHand(float f, boolean flag, Matrix4f matrix4f);

    @WrapOperation(
        method = {"renderWorld(Lnet/minecraft/client/render/RenderTickCounter;)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/ProjectionMatrix3;set(IIF)Lcom/mojang/blaze3d/buffers/GpuBufferSlice;"
        )},
        require = 1
    )
    private GpuBufferSlice zelesta$captureHandProjection(
        ProjectionMatrix3 projectionMatrix, int i, int i2, float f, Operation<GpuBufferSlice> original
    ) {
        HandsEditor.getInstance().beginFrame(i, i2, f);
        return original.call(projectionMatrix, i, i2, f);
    }

    @ModifyReturnValue(
        method = {"getFov(Lnet/minecraft/client/render/Camera;FZ)F"},
        at = {@At("RETURN")}
    )
    private float zelesta$zoomFov(float f) {
        Zoom zoom = Zoom.get();
        return zoom != null && zoom.isEnabled() ? zoom.apply(f) : f;
    }

    @Inject(
        method = {"renderHand(FZLorg/joml/Matrix4f;)V"},
        at = {@At("RETURN")}
    )
    private void zelesta$handEffectsPost(float f, boolean flag, Matrix4f matrix4f, CallbackInfo ci) {
        if ((ItemChams.get().usesPatternPipeline() || EchoHand.get().isEnabled())
            && !this.zelesta$capturingHands
            && this.client.options.getPerspective().isFirstPerson()) {
            this.zelesta$capturingHands = true;

            try {
                HandEchoRenderer.renderMask(() -> this.renderHand(f, flag, matrix4f));
            } finally {
                this.zelesta$capturingHands = false;
            }
        }
    }

    @Inject(
        method = "renderWorld(Lnet/minecraft/client/render/RenderTickCounter;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/VertexConsumerProvider$Immediate;draw()V", shift = Shift.AFTER)
    )
    private void afterHandsDrawn(RenderTickCounter renderTickCounter, CallbackInfo ci) {
        if (ItemChams.get().isGlassActive()) {
            new GlassHandsRenderEvent(GlassHandsRenderEvent.Phase.POST, new MatrixStack(), renderTickCounter.getTickProgress(true)).hook();
        }

        if (HandEchoRenderer.consumeMask()) {
            EchoHand echoHand = EchoHand.get();
            if (echoHand.isEnabled()) {
                echoHand.drawPostEffect();
            }

            ItemChams itemChams = ItemChams.get();
            if (itemChams.usesPatternPipeline()) {
                itemChams.drawPostEffect();
            }
        }
    }

    @Inject(
        method = "renderWorld(Lnet/minecraft/client/render/RenderTickCounter;)V",
        at = @At(value = "INVOKE_STRING", target = "Lnet/minecraft/util/profiler/Profiler;swap(Ljava/lang/String;)V", args = "ldc=hand")
    )
    public void hookWorldRender(
        RenderTickCounter renderTickCounter,
        CallbackInfo ci,
        @Local(ordinal = 0) Matrix4f matrix4f,
        @Local(ordinal = 1) Matrix4f matrix4f2,
        @Local(ordinal = 0) float f,
        @Local MatrixStack matrices
    ) {
        if (this.client.world != null && this.client.player != null) {
            MatrixStack matrices2 = new MatrixStack();
            matrices2.multiply(RotationAxis.POSITIVE_X.rotationDegrees(this.camera.getPitch()));
            matrices2.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(this.camera.getYaw() + 180.0F));
            RenderUtil.Matrices.lastProjMat.set(this.client.gameRenderer.getBasicProjectionMatrix(this.getFov(this.camera, f, true)));
            RenderUtil.Matrices.lastModMat.set(RenderSystem.getModelViewMatrix());
            RenderUtil.Matrices.lastWorldSpaceMatrix.set(matrices2.peek().getPositionMatrix());
            MotionBlur motionBlur = MotionBlur.get();
            if (motionBlur != null) {
                motionBlur.renderWorld(this.camera, RenderUtil.Matrices.lastProjMat);
            }
        }
    }
}
