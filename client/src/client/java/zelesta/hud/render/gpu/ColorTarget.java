package zelesta.hud.render.gpu;

import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.GpuSampler;
import org.jetbrains.annotations.Nullable;
import zelesta.topka.other.utils.render.GpuCompat;

@Environment(EnvType.CLIENT)
public final class ColorTarget implements AutoCloseable {
    public static boolean floatRequested;
    private final String label;
    private final boolean hdr;
    private final boolean withDepth;
    private GpuTexture texture;
    private GpuTextureView view;
    @Nullable
    private GpuTexture depthAttachment;
    @Nullable
    private GpuTextureView depthView;
    private int width;
    private int height;

    private ColorTarget(String label, boolean hdr, boolean withDepth) {
        this.label = label;
        this.hdr = hdr;
        this.withDepth = withDepth;
    }

    public static ColorTarget ensure(@Nullable ColorTarget colorTarget, String text2, int i, int i2, boolean flag3) {
        return ensure(colorTarget, text2, i, i2, flag3, false);
    }

    public static ColorTarget ensure(@Nullable ColorTarget colorTarget, String label, int i, int i2, boolean hdr, boolean withDepth) {
        ColorTarget colorTarget2 = colorTarget == null ? new ColorTarget(label, hdr, withDepth) : colorTarget;
        int i3 = Math.max(1, i);
        int i4 = Math.max(1, i2);
        if (colorTarget2.texture == null || colorTarget2.width != i3 || colorTarget2.height != i4) {
            colorTarget2.create(i3, i4);
        }

        return colorTarget2;
    }

    private void create(int i, int i2) {
        this.close();
        GpuCompat.logOnce();
        this.width = GpuCompat.clampTextureSize(i);
        this.height = GpuCompat.clampTextureSize(i2);
        GpuDevice device = RenderSystem.getDevice();
        int usage = 15;
        boolean floatRequested2 = this.hdr && GpuCompat.supportsHdrTargets();
        floatRequested = floatRequested2;

        try {
            this.texture = device.createTexture(() -> "zelesta " + this.label, usage, TextureFormat.RGBA8, this.width, this.height, 1, 1);
            this.view = device.createTextureView(this.texture);
        } catch (RuntimeException exception) {
            if (!floatRequested2) {
                throw exception;
            }

            this.close();
            this.width = GpuCompat.clampTextureSize(i);
            this.height = GpuCompat.clampTextureSize(i2);
            GpuCompat.disableHdrTargets(exception.getMessage());
            floatRequested = false;
            this.texture = device.createTexture(() -> "zelesta " + this.label, usage, TextureFormat.RGBA8, this.width, this.height, 1, 1);
            this.view = device.createTextureView(this.texture);
        } finally {
            floatRequested = false;
        }

        if (this.withDepth) {
            this.depthAttachment = device.createTexture(
                () -> "zelesta " + this.label + " depth", usage, TextureFormat.DEPTH32, this.width, this.height, 1, 1
            );
            this.depthView = device.createTextureView(this.depthAttachment);
        }
    }

    public GpuTexture texture() {
        return this.texture;
    }

    public GpuTextureView view() {
        return this.view;
    }

    @Nullable
    public GpuTexture depthAttachment() {
        return this.depthAttachment;
    }

    @Nullable
    public GpuTextureView depthView() {
        return this.depthView;
    }

    public int getWidth() {
        return this.width;
    }

    public int getHeight() {
        return this.height;
    }

    public static GpuSampler linear() {
        return RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
    }

    public void clear() {
        RenderSystem.getDevice().createCommandEncoder().clearColorTexture(this.texture, 0);
    }

    public void clearWithDepth() {
        if (this.depthAttachment == null) {
            this.clear();
        } else {
            RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(this.texture, 0, this.depthAttachment, 1.0);
        }
    }

    @Override
    public void close() {
        if (this.view != null) {
            this.view.close();
        }

        if (this.texture != null) {
            this.texture.close();
        }

        if (this.depthView != null) {
            this.depthView.close();
        }

        if (this.depthAttachment != null) {
            this.depthAttachment.close();
        }

        this.view = null;
        this.texture = null;
        this.depthView = null;
        this.depthAttachment = null;
    }
}
