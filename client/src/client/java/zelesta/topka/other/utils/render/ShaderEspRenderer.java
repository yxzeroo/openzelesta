package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.textures.GpuTextureView;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;

@Environment(EnvType.CLIENT)
public class ShaderEspRenderer {
    private ShaderEspBlur shaderEspBlur;
    public final ShaderEspBlur.Settings params = new ShaderEspBlur.Settings();
    private static ShaderEspRenderer shaderEspRenderer;

    public ShaderEspRenderer() {
        shaderEspRenderer = this;
    }

    public static ShaderEspRenderer getInstance() {
        if (shaderEspRenderer == null) {
            shaderEspRenderer = new ShaderEspRenderer();
        }

        return shaderEspRenderer;
    }

    private void ensureBlur() {
        if (this.shaderEspBlur == null) {
            this.shaderEspBlur = new ShaderEspBlur();
        }
    }

    public void renderFromFbo(Framebuffer framebuffer, int i, int i2) {
        if (framebuffer != null) {
            this.ensureBlur();
            GpuTextureView colorAttachmentView = framebuffer.getColorAttachmentView();
            if (colorAttachmentView != null) {
                Framebuffer framebuffer2 = MinecraftClient.getInstance().getFramebuffer();
                if (framebuffer2 != null && framebuffer2.getColorAttachmentView() != null) {
                    this.shaderEspBlur.render(colorAttachmentView, framebuffer2.getColorAttachmentView(), i, i2, this.params);
                    this.params.resetPattern();
                }
            }
        }
    }

    public void invalidate() {
        if (this.shaderEspBlur != null) {
            this.shaderEspBlur.close();
            this.shaderEspBlur = null;
        }
    }

    public void close() {
        this.invalidate();
    }
}
