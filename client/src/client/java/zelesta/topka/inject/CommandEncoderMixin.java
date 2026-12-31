package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.WrapWithCondition;
import com.mojang.blaze3d.systems.RenderPass;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.GlCommandEncoder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zelesta.topka.other.utils.render.DrawBatcher;

@Environment(EnvType.CLIENT)
@Mixin({GlCommandEncoder.class})
public abstract class CommandEncoderMixin {
    @Inject(
        method = {"createRenderPass(Ljava/util/function/Supplier;Lcom/mojang/blaze3d/textures/GpuTextureView;Ljava/util/OptionalInt;Lcom/mojang/blaze3d/textures/GpuTextureView;Ljava/util/OptionalDouble;)Lcom/mojang/blaze3d/systems/RenderPass;"},
        at = {@At("HEAD")},
        require = 1
    )
    private void zelesta$drawQueuedLayersBeforePass(CallbackInfoReturnable<RenderPass> cir) {
        DrawBatcher.flushRuns();
    }

    @WrapWithCondition(
        method = {"closePass()V"},
        at = {@At(
            value = "INVOKE",
            target = "Lcom/mojang/blaze3d/opengl/GlStateManager;_glBindFramebuffer(II)V"
        )},
        require = 1
    )
    private boolean zelesta$keepTargetBound(int i, int i2) {
        return false;
    }

    @Inject(
        method = {"copyTextureToTexture(Lcom/mojang/blaze3d/textures/GpuTexture;Lcom/mojang/blaze3d/textures/GpuTexture;IIIIIII)V", "copyTextureToBuffer(Lcom/mojang/blaze3d/textures/GpuTexture;Lcom/mojang/blaze3d/buffers/GpuBuffer;JLjava/lang/Runnable;IIIII)V", "clearColorTexture(Lcom/mojang/blaze3d/textures/GpuTexture;I)V", "clearColorAndDepthTextures(Lcom/mojang/blaze3d/textures/GpuTexture;ILcom/mojang/blaze3d/textures/GpuTexture;D)V", "clearColorAndDepthTextures(Lcom/mojang/blaze3d/textures/GpuTexture;ILcom/mojang/blaze3d/textures/GpuTexture;DIIII)V", "presentTexture(Lcom/mojang/blaze3d/textures/GpuTextureView;)V"},
        at = {@At("HEAD")},
        require = 6
    )
    private void zelesta$drawQueuedLayers(CallbackInfo ci) {
        DrawBatcher.flushRuns();
    }
}
