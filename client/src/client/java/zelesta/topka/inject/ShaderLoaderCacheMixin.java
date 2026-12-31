package zelesta.topka.inject;

import com.mojang.blaze3d.shaders.ShaderType;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.ShaderLoader.Cache;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zelesta.topka.other.utils.render.shader.ShaderSourceProvider;

@Environment(EnvType.CLIENT)
@Mixin({Cache.class})
public class ShaderLoaderCacheMixin {
    @Inject(
        method = {"getSource(Lnet/minecraft/util/Identifier;Lcom/mojang/blaze3d/shaders/ShaderType;)Ljava/lang/String;"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void white$provideEmbeddedSource(Identifier identifier, ShaderType shaderType, CallbackInfoReturnable<String> cir) {
        String source = ShaderSourceProvider.getSource(identifier, shaderType);
        if (source != null) {
            cir.setReturnValue(source);
        }
    }
}
