package zelesta.topka.inject;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.ShaderLoader;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Environment(EnvType.CLIENT)
@Mixin({ShaderLoader.class})
public class ShaderLoaderMixin {
    @Unique
    private static final Logger ZELESTA_LOGGER = LoggerFactory.getLogger("zelesta");

    @Redirect(
        method = {"apply(Lnet/minecraft/client/gl/ShaderLoader$Definitions;Lnet/minecraft/resource/ResourceManager;Lnet/minecraft/util/profiler/Profiler;)V"},
        at = @At(
            value = "INVOKE",
            target = "Ljava/util/List;add(Ljava/lang/Object;)Z"
        )
    )
    private boolean zelesta$keepReloadAlive(List<Object> objects, Object object) {
        if (!(object instanceof Identifier identifier && ("client".equals(identifier.getNamespace()) || "zelesta".equals(identifier.getNamespace())))) {
            return objects.add(object);
        } else {
            ZELESTA_LOGGER.warn("[zelesta] shader {} does not work on this GPU, its effect stays off", identifier);
            return false;
        }
    }
}
