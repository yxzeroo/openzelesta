package zelesta.hud.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat.IndexType;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.ItemGuiElementRenderState;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import zelesta.hud.render.gpu.GuiDraws;
import zelesta.hud.render.gpu.HudItemBlit;

@Environment(EnvType.CLIENT)
@Mixin({GuiRenderer.class})
public abstract class HudItemMixin {
    @Unique
    private static final RenderPipeline MINEE_HUD_ITEM = RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
        .withLocation(Identifier.of("client", "pipeline/hud_item"))
        .withFragmentShader(Identifier.of("client", "core/hud_item"))
        .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
        .build();
    @Shadow
    @Final
    private List<?> preparations;

    @Inject(
        method = {"endBuffer(Lnet/minecraft/client/render/BufferBuilder;Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/client/texture/TextureSetup;Lnet/minecraft/client/gui/ScreenRect;)V"},
        at = {@At("HEAD")}
    )
    private void minee$rememberMarkers(
        BufferBuilder bufferBuilder, RenderPipeline renderPipeline, TextureSetup textureSetup, @Nullable ScreenRect screenRect, CallbackInfo ci
    ) {
        GuiDraws.onRecordMesh(renderPipeline, this.preparations.size());
    }

    @WrapOperation(
        method = {"renderPreparedDraws(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/render/GuiRenderer;render(Ljava/util/function/Supplier;Lnet/minecraft/client/gl/Framebuffer;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lcom/mojang/blaze3d/buffers/GpuBuffer;Lcom/mojang/blaze3d/vertex/VertexFormat$IndexType;II)V"
        )}
    )
    private void minee$drawAroundMarkers(
        GuiRenderer guiRenderer,
        Supplier<String> supplier,
        Framebuffer framebuffer,
        GpuBufferSlice gpuBufferSlice,
        GpuBufferSlice gpuBufferSlice2,
        GpuBuffer gpuBuffer,
        IndexType indexType,
        int i,
        int i2,
        Operation<Void> original
    ) {
        if (!GuiDraws.hasRuns()) {
            original.call(guiRenderer, supplier, framebuffer, gpuBufferSlice, gpuBufferSlice2, gpuBuffer, indexType, i, i2);
        } else {
            int i3 = i;
            GuiDraws.beginSharedPass(i, i2);

            try {
                for (int j = i; j < i2; j++) {
                    List<GuiDraws.QueuedDraw> helpers = GuiDraws.runAt(j);
                    if (helpers != null) {
                        if (i3 < j) {
                            original.call(guiRenderer, supplier, framebuffer, gpuBufferSlice, gpuBufferSlice2, gpuBuffer, indexType, i3, j);
                        }

                        GuiDraws.renderRun(helpers, framebuffer);
                        i3 = j + 1;
                    }
                }

                if (i3 < i2) {
                    original.call(guiRenderer, supplier, framebuffer, gpuBufferSlice, gpuBufferSlice2, gpuBuffer, indexType, i3, i2);
                }
            } finally {
                GuiDraws.endSharedPass();
            }
        }
    }

    @WrapOperation(
        method = {"render(Ljava/util/function/Supplier;Lnet/minecraft/client/gl/Framebuffer;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lcom/mojang/blaze3d/buffers/GpuBuffer;Lcom/mojang/blaze3d/vertex/VertexFormat$IndexType;II)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/CommandEncoder;createRenderPass(Ljava/util/function/Supplier;Lcom/mojang/blaze3d/textures/GpuTextureView;Ljava/util/OptionalInt;Lcom/mojang/blaze3d/textures/GpuTextureView;Ljava/util/OptionalDouble;)Lcom/mojang/blaze3d/systems/RenderPass;"
        )},
        require = 1
    )
    private RenderPass minee$openSharedPass(
        CommandEncoder commandEncoder,
        Supplier<String> supplier,
        GpuTextureView gpuTextureView,
        OptionalInt optionalInt,
        GpuTextureView gpuTextureView2,
        OptionalDouble optionalDouble,
        Operation<RenderPass> original
    ) {
        return GuiDraws.sharedPass(() -> original.call(commandEncoder, supplier, gpuTextureView, optionalInt, gpuTextureView2, optionalDouble));
    }

    @WrapWithCondition(
        method = {"render(Ljava/util/function/Supplier;Lnet/minecraft/client/gl/Framebuffer;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lcom/mojang/blaze3d/buffers/GpuBuffer;Lcom/mojang/blaze3d/vertex/VertexFormat$IndexType;II)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/RenderPass;close()V"
        )},
        require = 1
    )
    private boolean minee$keepSharedPass(RenderPass renderPass) {
        return !GuiDraws.isShared(renderPass);
    }

    @ModifyArgs(
        method = {"prepareItem(Lnet/minecraft/client/gui/render/state/ItemGuiElementRenderState;FFII)V"},
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/render/state/TexturedQuadGuiElementRenderState;<init>(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/client/texture/TextureSetup;Lorg/joml/Matrix3x2f;IIIIFFFFILnet/minecraft/client/gui/ScreenRect;Lnet/minecraft/client/gui/ScreenRect;)V"
        )
    )
    private void minee$prepareHudItem(Args args, @Local(argsOnly = true) ItemGuiElementRenderState itemGuiElementRenderState) {
        float f = ((HudItemBlit.AlphaCarrier)(Object)itemGuiElementRenderState).minee$alpha();
        if (!(f < 0.0F)) {
            if (f < 0.999F) {
                args.set(11, HudItemBlit.blitColor(f));
            }

            Matrix3x2f pose = itemGuiElementRenderState.pose();
            if (Math.abs(pose.m00() - 1.0F) > 0.001F || Math.abs(pose.m11() - 1.0F) > 0.001F) {
                TextureSetup textureSetup = args.get(1);
                args.set(0, MINEE_HUD_ITEM);
                args.set(1, TextureSetup.of(textureSetup.texure0(), RenderSystem.getSamplerCache().get(FilterMode.LINEAR)));
            }
        }
    }

    @Inject(
        method = {"render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V"},
        at = {@At("TAIL")}
    )
    private void minee$frameDrawn(GpuBufferSlice gpuBufferSlice, CallbackInfo ci) {
        GuiDraws.onGuiRendered();
    }
}
