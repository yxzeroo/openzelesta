package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;

@Environment(EnvType.CLIENT)
public final class SceneSnapshot {
    private static GpuTexture texture;
    private static GpuTextureView snapshotView;
    private static int snapshotWidth;
    private static int snapshotHeight;
    private static long frameToken = 0L;
    private static long snapshotFrameToken = -1L;

    private SceneSnapshot() {
    }

    public static void markNewFrame() {
        frameToken++;
    }

    public static long getFrameToken() {
        return frameToken;
    }

    public static GpuTextureView ensureSnapshot(MinecraftClient client) {
        if (client == null) {
            return null;
        } else {
            Framebuffer framebuffer = client.getFramebuffer();
            if (framebuffer != null && framebuffer.getColorAttachment() != null) {
                int width = framebuffer.textureWidth;
                int height = framebuffer.textureHeight;
                if (width <= 0 || height <= 0) {
                    return null;
                } else if (snapshotView != null && !snapshotView.isClosed() && width == snapshotWidth && height == snapshotHeight && snapshotFrameToken == frameToken) {
                    return snapshotView;
                } else {
                    if (snapshotView != null && (width != snapshotWidth || height != snapshotHeight)) {
                        close();
                    }

                    if (texture == null) {
                        texture = RenderSystem.getDevice()
                            .createTexture(() -> "client:global_scene_snapshot", 5, TextureFormat.RGBA8, width, height, 1, 1);
                        snapshotView = RenderSystem.getDevice().createTextureView(texture);
                        snapshotWidth = width;
                        snapshotHeight = height;
                    }

                    CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
                    commandEncoder.copyTextureToTexture(framebuffer.getColorAttachment(), texture, 0, 0, 0, 0, 0, width, height);
                    snapshotFrameToken = frameToken;
                    return snapshotView;
                }
            } else {
                return null;
            }
        }
    }

    public static GpuTexture getTexture() {
        return texture;
    }

    public static void close() {
        if (snapshotView != null) {
            if (!snapshotView.isClosed()) {
                snapshotView.close();
            }

            snapshotView = null;
        }

        if (texture != null) {
            if (!texture.isClosed()) {
                texture.close();
            }

            texture = null;
        }

        snapshotWidth = 0;
        snapshotHeight = 0;
        snapshotFrameToken = -1L;
    }
}
