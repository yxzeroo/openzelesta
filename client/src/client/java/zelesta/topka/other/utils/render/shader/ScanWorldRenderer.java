package zelesta.topka.other.utils.render.shader;

import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import java.awt.Color;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

@Environment(EnvType.CLIENT)
public final class ScanWorldRenderer {
    private static ScanWorldRenderer scanWorldRenderer;
    private final MinecraftClient minecraftClient = MinecraftClient.getInstance();
    private final ScanWorldPass scanWorldPass = new ScanWorldPass();
    private GpuTexture depthCopyTexture;
    private GpuTextureView depthCopyView;
    private int copyWidth;
    private int copyHeight;
    private static final int MAX_SCANS = 12;
    private final List<Scan> scans = new CopyOnWriteArrayList<>();
    private float duration = 2.5F;
    private float width = 10.0F;
    private float maxRadius = 80.0F;
    private float fadeOutPortion = 0.25F;
    private Color outerColor = new Color(0, 0, 0, 255);
    private Color midColor = new Color(0, 0, 0, 255);
    private Color innerColor = new Color(80, 220, 255, 180);
    private Color scanlineColor = new Color(120, 255, 255, 120);

    private ScanWorldRenderer() {
    }

    public static ScanWorldRenderer getInstance() {
        if (scanWorldRenderer == null) {
            scanWorldRenderer = new ScanWorldRenderer();
        }

        return scanWorldRenderer;
    }

    public void startScan(Vec3d center) {
        if (this.scans.size() >= MAX_SCANS) {
            this.scans.remove(0);
        }

        this.scans.add(new Scan(center, System.currentTimeMillis()));
    }

    public void stopScan() {
        this.scans.clear();
    }

    public void setDuration(float duration) {
        this.duration = duration;
    }

    public void setFadeOutPortion(float fadeOutPortion) {
        this.fadeOutPortion = fadeOutPortion;
    }

    public void setWidth(float width) {
        this.width = width;
    }

    public void setMaxRadius(float maxRadius) {
        this.maxRadius = maxRadius;
    }

    public void setOuterColor(Color outerColor) {
        this.outerColor = outerColor;
    }

    public void setMidColor(Color midColor) {
        this.midColor = midColor;
    }

    public void setInnerColor(Color innerColor) {
        this.innerColor = innerColor;
    }

    public void setScanlineColor(Color scanlineColor) {
        this.scanlineColor = scanlineColor;
    }

    public void render(Matrix4f matrix4f, Matrix4f matrix4f2) {
        if (!this.scans.isEmpty()) {
            long currentTimeMillis = System.currentTimeMillis();
            float f = Math.max(this.duration, 0.001F);
            this.scans.removeIf(data -> (float)(currentTimeMillis - data.startTime()) / 1000.0F > f);
            if (!this.scans.isEmpty()) {
                Framebuffer framebuffer = this.minecraftClient.getFramebuffer();
                if (framebuffer != null && framebuffer.getDepthAttachment() != null && framebuffer.getColorAttachmentView() != null) {
                    int textureWidth = framebuffer.textureWidth;
                    int height = framebuffer.textureHeight;
                    this.ensureDepthTexture(textureWidth, height);
                    CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
                    commandEncoder.copyTextureToTexture(framebuffer.getDepthAttachment(), this.depthCopyTexture, 0, 0, 0, 0, 0, textureWidth, height);
                    Matrix4f invert = new Matrix4f(matrix4f).invert();
                    Matrix4f invert2 = new Matrix4f(matrix4f2).invert();
                    Vec3d cameraPos = this.minecraftClient.gameRenderer.getCamera().getCameraPos();
                    float f2 = 1.0F - Math.max(0.01F, Math.min(this.fadeOutPortion, 0.95F));

                    for (Scan scan : this.scans) {
                        float f3 = (float)(currentTimeMillis - scan.startTime()) / 1000.0F;
                        float f4 = f3 / f;
                        float f5 = f4 * this.maxRadius;
                        float f6 = 1.0F;
                        if (f4 >= f2) {
                            float f7 = (f4 - f2) / (1.0F - f2);
                            f7 = Math.max(0.0F, Math.min(f7, 1.0F));
                            f6 = 1.0F - f7;
                            f6 *= f6;
                        }

                        this.scanWorldPass
                            .render(
                                framebuffer.getColorAttachmentView(),
                                this.depthCopyView,
                                textureWidth,
                                height,
                                cameraPos,
                                scan.center(),
                                invert,
                                invert2,
                                f5,
                                this.width,
                                f6,
                                this.outerColor,
                                this.midColor,
                                this.innerColor,
                                this.scanlineColor
                            );
                    }
                }
            }
        }
    }

    private void ensureDepthTexture(int copyWidth, int height) {
        if (this.depthCopyTexture == null || copyWidth != this.copyWidth || height != this.copyHeight) {
            this.closeDepthCopy();
            this.depthCopyTexture = RenderSystem.getDevice()
                .createTexture(() -> "client:scanworld_depth_copy", 5, TextureFormat.DEPTH32, copyWidth, height, 1, 1);
            this.depthCopyView = RenderSystem.getDevice().createTextureView(this.depthCopyTexture);
            this.copyWidth = copyWidth;
            this.copyHeight = height;
        }
    }

    private void closeDepthCopy() {
        if (this.depthCopyView != null) {
            this.depthCopyView.close();
            this.depthCopyView = null;
        }

        if (this.depthCopyTexture != null) {
            this.depthCopyTexture.close();
            this.depthCopyTexture = null;
        }
    }

    public void close() {
        this.closeDepthCopy();
        this.scanWorldPass.close();
        this.scans.clear();
    }

    @Environment(EnvType.CLIENT)
    private record Scan(Vec3d center, long startTime) {
    }
}
