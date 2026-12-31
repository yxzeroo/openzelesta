package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.nio.ByteBuffer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.fog.FogRenderer;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import zelesta.topka.features.module.impl.render.CustomFog;
import zelesta.topka.other.utils.render.ShaderSkyRenderer;

@Environment(EnvType.CLIENT)
@Mixin({FogRenderer.class})
public class BackgroundRendererMixin {
    @ModifyReturnValue(
        method = {"getFogColor(Lnet/minecraft/client/render/Camera;FLnet/minecraft/client/world/ClientWorld;IF)Lorg/joml/Vector4f;"},
        at = {@At("RETURN")}
    )
    private Vector4f tintFogColor(Vector4f vector4f) {
        Vector4f shaderFogColor = ShaderSkyRenderer.shaderFogColor(vector4f);
        CustomFog customFog = CustomFog.get();
        if (customFog != null && customFog.overridesColor()) {
            shaderFogColor = customFog.applyToVanilla(vector4f);
        }

        return shaderFogColor;
    }

    @WrapOperation(
        method = {"applyFog(Lnet/minecraft/client/render/Camera;ILnet/minecraft/client/render/RenderTickCounter;FLnet/minecraft/client/world/ClientWorld;)Lorg/joml/Vector4f;"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/fog/FogRenderer;applyFog(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V"
        )}
    )
    private void scaleFogDistance(
        FogRenderer fogRenderer,
        ByteBuffer byteBuffer,
        int i,
        Vector4f vector4f,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        Operation<Void> original
    ) {
        CustomFog customFog = CustomFog.get();
        if (customFog != null && customFog.paintsVanilla()) {
            float distance = customFog.distance.getValue();
            f4 = Math.min(f4, Math.max(4.0F, distance));
            f3 = Math.min(customFog.fogStart(f4, distance), f4 - 1.0F);
        }

        original.call(fogRenderer, byteBuffer, i, vector4f, f, f2, f3, f4, f5, f6);
    }
}
