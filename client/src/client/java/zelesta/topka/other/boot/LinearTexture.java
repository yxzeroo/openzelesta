package zelesta.topka.other.boot;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;

@Environment(EnvType.CLIENT)
final class LinearTexture extends NativeImageBackedTexture {
    LinearTexture(Supplier<String> nameSupplier, NativeImage image) {
        super(nameSupplier, image);
        this.sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
    }
}
