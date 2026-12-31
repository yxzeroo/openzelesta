package zelesta.hud.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.GlBackend;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import zelesta.hud.render.gpu.ColorTarget;

@Environment(EnvType.CLIENT)
@Mixin({GlBackend.class})
public abstract class GlBackendMixin {
    @ModifyArg(
        method = {"createTexture(Ljava/lang/String;ILcom/mojang/blaze3d/textures/TextureFormat;IIII)Lcom/mojang/blaze3d/textures/GpuTexture;"},
        at = @At(
            value = "INVOKE",
            target = "Lcom/mojang/blaze3d/opengl/GlStateManager;_texImage2D(IIIIIIIILjava/nio/ByteBuffer;)V"
        ),
        index = 2
    )
    private int minee$floatFormat(int i) {
        return ColorTarget.floatRequested ? 34842 : i;
    }
}
