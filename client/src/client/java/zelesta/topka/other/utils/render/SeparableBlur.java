package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;

@Environment(EnvType.CLIENT)
public class SeparableBlur {
    private static final KawaseBlur KAWASE_BLUR = new KawaseBlur();
    private static GpuTextureView blurredView = null;
    private static int cachedWidth = 0;
    private static int cachedHeight = 0;
    private static long cachedFrameToken = -1L;
    private static int cachedIterations = -1;
    private static float cachedRadius = -1.0F;

    public static void capture() {
        refreshBlur(3, 2.0F);
    }

    public static void capture(int i) {
        refreshBlur(i, i);
    }

    public static void ensure() {
        if (!isReady()) {
            refreshBlur(3, 2.0F);
        }
    }

    private static void refreshBlur(int cachedIterations2, float cachedRadius2) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null) {
            Framebuffer framebuffer = client.getFramebuffer();
            if (framebuffer != null) {
                int textureWidth = framebuffer.textureWidth;
                int textureHeight = framebuffer.textureHeight;
                if (textureWidth > 0 && textureHeight > 0) {
                    long frameToken = SceneSnapshot.getFrameToken();
                    if (blurredView == null
                        || blurredView.isClosed()
                        || textureWidth != cachedWidth
                        || textureHeight != cachedHeight
                        || cachedFrameToken != frameToken
                        || cachedIterations2 != cachedIterations
                        || cachedRadius2 != cachedRadius) {
                        DrawBatcher.flushPending();

                        try {
                            GpuTexture colorAttachment = framebuffer.getColorAttachment();
                            GpuTextureView colorAttachmentView = framebuffer.getColorAttachmentView();
                            if (colorAttachment == null || colorAttachmentView == null) {
                                blurredView = null;
                                return;
                            }

                            blurredView = KAWASE_BLUR.blur(colorAttachment, colorAttachmentView, textureWidth, textureHeight, cachedIterations2, cachedRadius2);
                            if (blurredView != null) {
                                cachedWidth = textureWidth;
                                cachedHeight = textureHeight;
                                cachedFrameToken = frameToken;
                                cachedIterations = cachedIterations2;
                                cachedRadius = cachedRadius2;
                            }
                        } catch (Exception exception) {
                            blurredView = null;
                        }
                    }
                } else {
                    blurredView = null;
                }
            }
        }
    }

    public static boolean isReady() {
        return blurredView != null;
    }

    public static GpuTextureView getBlurredView() {
        return blurredView;
    }

    public static int getCachedWidth() {
        return cachedWidth;
    }

    public static int getCachedHeight() {
        return cachedHeight;
    }

    public static void invalidate() {
        blurredView = null;
        cachedFrameToken = -1L;
    }

    public static void close() {
        blurredView = null;
        cachedFrameToken = -1L;
        KAWASE_BLUR.close();
    }
}
