package zelesta.hud.render.gpu;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;

@Environment(EnvType.CLIENT)
public class TextureImage extends NativeImageBackedTexture {
    public TextureImage(String text, NativeImage image) {
        super(() -> "zelesta " + text, image);
        this.upload();
    }

    public TextureImage(String text, int width, int height) {
        super(() -> "zelesta " + text, width, height, true);
        this.upload();
    }

    @Override
    public GpuTextureView getGlTextureView() {
        if (super.getGlTextureView() == null && this.getImage() != null) {
            this.upload();
        }

        return super.getGlTextureView();
    }

    public TextureImage filter(boolean flag, boolean flag2) {
        FilterMode minFilterMode = flag ? FilterMode.LINEAR : FilterMode.NEAREST;
        AddressMode addressModeU = flag2 ? AddressMode.REPEAT : AddressMode.CLAMP_TO_EDGE;
        this.sampler = RenderSystem.getSamplerCache().get(addressModeU, addressModeU, minFilterMode, minFilterMode, false);
        return this;
    }

    public NativeImage image() {
        NativeImage image = this.getImage();
        if (image == null) {
            throw new IllegalStateException("Texture is closed");
        } else {
            return image;
        }
    }
}
