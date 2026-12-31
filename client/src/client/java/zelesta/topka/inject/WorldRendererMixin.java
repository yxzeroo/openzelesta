package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.PostEffectProcessor;
import net.minecraft.client.gl.PostEffectProcessor.FramebufferSet;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.FrameGraphBuilder;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.SkyRendering;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.client.render.state.SkyRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.util.memory.ObjectAllocator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zelesta.hud.hud.WorldProjection;
import zelesta.topka.features.cosmetic.CosmeticFeatureRenderer;
import zelesta.topka.features.module.impl.render.Chams;
import zelesta.topka.features.module.impl.render.LiquidArmor;
import zelesta.topka.features.module.impl.render.Removals;
import zelesta.topka.features.module.impl.render.ShaderSky;
import zelesta.topka.features.module.impl.render.TextLyrics;
import zelesta.topka.features.module.impl.render.WetWorld;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.utils.render.ArmorGlassRenderer;
import zelesta.topka.other.utils.render.FogDomeRenderer;
import zelesta.topka.other.utils.render.HandPatternRenderer;
import zelesta.topka.other.utils.render.ModelCapture;
import zelesta.topka.other.utils.render.ShaderSkyRenderer;

@Environment(EnvType.CLIENT)
@Mixin({WorldRenderer.class})
public class WorldRendererMixin {
    @Shadow
    @Nullable
    private Framebuffer entityOutlineFramebuffer;

    @Inject(method = "drawEntityOutlinesFramebuffer()V", at = @At("HEAD"), cancellable = true, require = 0)
    private void espCancelOutlineDraw(CallbackInfo ci) {
        if (Chams.drawsOutlines()) {
            ci.cancel();
        }
    }

    @WrapWithCondition(
        method = {"render(Lnet/minecraft/client/util/memory/ObjectAllocator;Lnet/minecraft/client/render/RenderTickCounter;ZLnet/minecraft/client/render/Camera;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V"},
        at = {@At(
            value = "INVOKE",
            ordinal = 0,
            target = "Lnet/minecraft/client/gl/PostEffectProcessor;render(Lnet/minecraft/client/render/FrameGraphBuilder;IILnet/minecraft/client/gl/PostEffectProcessor$FramebufferSet;)V"
        )},
        require = 1
    )
    private boolean espReplaceOutlineBlur(PostEffectProcessor postEffectProcessor, FrameGraphBuilder frameGraphBuilder, int i, int i2, FramebufferSet framebufferSet) {
        return !Chams.drawsOutlines();
    }

    @Inject(
        method = "method_62215(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lnet/minecraft/client/render/state/SkyRenderState;Lnet/minecraft/client/render/SkyRendering;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/SkyRendering;renderTopSky(I)V", shift = Shift.AFTER),
        require = 0
    )
    private static void renderShaderSkyLayer(GpuBufferSlice gpuBufferSlice, SkyRenderState skyRenderState, SkyRendering skyRendering, CallbackInfo ci) {
        ShaderSky shaderSky = ShaderSky.getInstance();
        if (shaderSky != null && shaderSky.isEnabled()) {
            ShaderSkyRenderer.getInstance().renderSky(true, true);
            if (ShaderSkyRenderer.getInstance().defersFogDome()) {
                return;
            }
        }

        FogDomeRenderer.render(false);
    }

    @Inject(
        method = "method_62215(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lnet/minecraft/client/render/state/SkyRenderState;Lnet/minecraft/client/render/SkyRendering;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/SkyRendering;renderEndSky()V", shift = Shift.AFTER),
        require = 0
    )
    private static void renderShaderEndSkyLayer(GpuBufferSlice gpuBufferSlice, SkyRenderState skyRenderState, SkyRendering skyRendering, CallbackInfo ci) {
        ShaderSky shaderSky = ShaderSky.getInstance();
        if (shaderSky != null && shaderSky.isEnabled()) {
            ShaderSkyRenderer.getInstance().renderSky(skyRenderState.endFlashIntensity <= 0.0F, false);
        }
    }

    @Inject(
        method = {"method_62214(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lnet/minecraft/client/render/state/WorldRenderState;Lnet/minecraft/util/profiler/Profiler;Lorg/joml/Matrix4f;Lnet/minecraft/client/util/Handle;Lnet/minecraft/client/util/Handle;ZLnet/minecraft/client/util/Handle;Lnet/minecraft/client/util/Handle;)V"},
        at = {@At(
            value = "INVOKE",
            ordinal = 0,
            shift = Shift.AFTER,
            target = "Lnet/minecraft/client/render/SectionRenderState;renderSection(Lnet/minecraft/client/render/BlockRenderLayerGroup;Lnet/minecraft/client/gl/GpuSampler;)V"
        )},
        require = 1
    )
    private void renderShaderSkyBehindTerrain(CallbackInfo ci) {
        ShaderSkyRenderer.getInstance().renderBehindTerrain();
    }

    @Inject(
        method = {"method_62214(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lnet/minecraft/client/render/state/WorldRenderState;Lnet/minecraft/util/profiler/Profiler;Lorg/joml/Matrix4f;Lnet/minecraft/client/util/Handle;Lnet/minecraft/client/util/Handle;ZLnet/minecraft/client/util/Handle;Lnet/minecraft/client/util/Handle;)V"},
        at = {@At("HEAD")}
    )
    private void beginThirdPersonItemPattern(CallbackInfo ci) {
        ArmorGlassRenderer.beginWorldPass();
        HandPatternRenderer.beginWorldPass();
    }

    @Inject(
        method = {"method_62214(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lnet/minecraft/client/render/state/WorldRenderState;Lnet/minecraft/util/profiler/Profiler;Lorg/joml/Matrix4f;Lnet/minecraft/client/util/Handle;Lnet/minecraft/client/util/Handle;ZLnet/minecraft/client/util/Handle;Lnet/minecraft/client/util/Handle;)V"},
        at = {@At("RETURN")},
        require = 1
    )
    private void endArmorWorldPass(CallbackInfo ci) {
        ArmorGlassRenderer.endWorldPass();
    }

    @Inject(
        method = {"method_62214(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lnet/minecraft/client/render/state/WorldRenderState;Lnet/minecraft/util/profiler/Profiler;Lorg/joml/Matrix4f;Lnet/minecraft/client/util/Handle;Lnet/minecraft/client/util/Handle;ZLnet/minecraft/client/util/Handle;Lnet/minecraft/client/util/Handle;)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/TexturedRenderLayers;getBannerPatterns()Lnet/minecraft/client/render/RenderLayer;",
            ordinal = 0
        )}
    )
    private void drawThirdPersonItemPattern(CallbackInfo ci) {
        HandPatternRenderer.endWorldPass();
    }

    @Inject(
        method = "method_62214(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lnet/minecraft/client/render/state/WorldRenderState;Lnet/minecraft/util/profiler/Profiler;Lorg/joml/Matrix4f;Lnet/minecraft/client/util/Handle;Lnet/minecraft/client/util/Handle;ZLnet/minecraft/client/util/Handle;Lnet/minecraft/client/util/Handle;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/command/RenderDispatcher;render()V", ordinal = 0),
        require = 1
    )
    private void prepareArmorRendering(CallbackInfo ci) {
        ModelCapture.prepareArmorFramebuffer();
        ArmorGlassRenderer.captureScene();
    }

    @Inject(
        method = {"render(Lnet/minecraft/client/util/memory/ObjectAllocator;Lnet/minecraft/client/render/RenderTickCounter;ZLnet/minecraft/client/render/Camera;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V"},
        at = {@At("HEAD")},
        require = 1
    )
    private void beginModelPattern(
        ObjectAllocator objectAllocator,
        RenderTickCounter renderTickCounter,
        boolean flag,
        Camera camera,
        Matrix4f matrix4f,
        Matrix4f matrix4f2,
        Matrix4f matrix4f3,
        GpuBufferSlice gpuBufferSlice,
        Vector4f vector4f,
        boolean flag2,
        CallbackInfo ci
    ) {
        ModelCapture.beginFrame();
    }

    @Inject(
        method = {"render(Lnet/minecraft/client/util/memory/ObjectAllocator;Lnet/minecraft/client/render/RenderTickCounter;ZLnet/minecraft/client/render/Camera;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V"},
        at = {@At("RETURN")}
    )
    private void publishWorldRenderEvent(
        ObjectAllocator objectAllocator,
        RenderTickCounter renderTickCounter,
        boolean flag,
        Camera camera,
        Matrix4f matrix4f,
        Matrix4f matrix4f2,
        Matrix4f matrix4f3,
        GpuBufferSlice gpuBufferSlice,
        Vector4f vector4f,
        boolean flag2,
        CallbackInfo ci
    ) {
        MatrixStack matrices = new MatrixStack();
        Matrix4f matrix4f4 = new Matrix4f(matrix4f);
        matrices.multiplyPositionMatrix(new Matrix4f(matrix4f4));
        WetWorld wetWorld = WetWorld.getInstance();
        if (wetWorld != null && wetWorld.isEnabled()) {
            wetWorld.renderWetWorld(matrix4f2, vector4f, renderTickCounter.getTickProgress(true));
        }

        WorldProjection.capture(matrix4f, matrix4f2);
        new EventRender3D(matrices, new Matrix4f(matrix4f2), renderTickCounter.getTickProgress(true)).hook();
        Chams.getInstance().customFboReference = this.entityOutlineFramebuffer;
        if (Chams.getInstance().isEnabled()) {
            Chams.getInstance().onRender3D();
        }

        LiquidArmor liquidArmor = LiquidArmor.getInstance();
        if (liquidArmor != null && liquidArmor.isEnabled()) {
            liquidArmor.onRender3D();
        }

        CosmeticFeatureRenderer.drawCapeOverOutlines(matrix4f);
        TextLyrics.get().renderWorld(matrix4f4, matrix4f2, renderTickCounter.getTickProgress(true));
    }

    @Inject(method = "hasBlindnessOrDarkness(Lnet/minecraft/client/render/Camera;)Z", at = @At("HEAD"), cancellable = true)
    private void onHasBlindnessOrDarkness(Camera camera, CallbackInfoReturnable<Boolean> cir) {
        if (Removals.hides("Blindness and darkness")) {
            cir.setReturnValue(false);
        }
    }

    @WrapOperation(
        method = {"fillEntityRenderStates(Lnet/minecraft/client/render/Camera;Lnet/minecraft/client/render/Frustum;Lnet/minecraft/client/render/RenderTickCounter;Lnet/minecraft/client/render/state/WorldRenderState;)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/entity/EntityRenderManager;shouldRender(Lnet/minecraft/entity/Entity;Lnet/minecraft/client/render/Frustum;DDD)Z"
        )},
        require = 1
    )
    private boolean zelesta$filterEntityRender(
        EntityRenderManager entityRenderManager, Entity entity, Frustum frustum, double d, double d2, double d3, Operation<Boolean> original
    ) {
        EntityType<?> type = entity.getType();
        return (type == EntityType.ARMOR_STAND || type == EntityType.TEXT_DISPLAY) && Removals.hides("Holograms")
                || (type == EntityType.ITEM_FRAME || type == EntityType.GLOW_ITEM_FRAME) && Removals.hides("Item frames")
                || type == EntityType.EXPERIENCE_BOTTLE && Removals.hides("XP bottles")
                || type == EntityType.EXPERIENCE_ORB && Removals.hides("XP orbs")
            ? false
            : original.call(entityRenderManager, entity, frustum, d, d2, d3);
    }
}
