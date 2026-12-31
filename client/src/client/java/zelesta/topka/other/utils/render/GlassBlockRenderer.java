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
public class GlassBlockRenderer {
    private static GlassBlockRenderer glassBlockRenderer;
    private final MinecraftClient minecraftClient;
    private KawaseBlur kawaseBlur;
    private GlassCompositor glassCompositor;
    private MaskPass maskPass;
    private GlassOutlineRenderer glassOutlineRenderer;
    private GpuTexture sceneTexture;
    private GpuTextureView sceneTextureView;
    private GpuTexture sceneAfterTexture;
    private GpuTextureView sceneAfterView;
    private GpuTexture depthBeforeTexture;
    private GpuTextureView depthBeforeView;
    private GpuTexture depthAfterTexture;
    private GpuTextureView depthAfterView;
    private GpuTexture maskTexture;
    private GpuTextureView maskView;
    private int textureWidth = 0;
    private int textureHeight = 0;
    private boolean sceneCaptured = false;
    private boolean enabled = false;
    private boolean initialized = false;
    private boolean blurEnabled = true;
    private float blurRadius = 2.5F;
    private int blurIterations = 3;
    private float saturation = 0.0F;
    private boolean reflect = true;
    private int tintColor = 0;
    private float tintIntensity = 0.0F;
    private boolean outlineEnabled = true;
    private float outlineGlowStrength = 4.0F;
    private int outlineColor = -1;
    private int activeOutlineColor = -1;
    private int outlineWidth = 1;
    private int outlineGlowMode = 2;

    public GlassBlockRenderer() {
        this.minecraftClient = MinecraftClient.getInstance();
        glassBlockRenderer = this;
    }

    public static GlassBlockRenderer getInstance() {
        if (glassBlockRenderer == null) {
            glassBlockRenderer = new GlassBlockRenderer();
        }

        return glassBlockRenderer;
    }

    private void ensureInitialized() {
        if (!this.initialized) {
            if (this.kawaseBlur != null) {
                this.kawaseBlur.close();
            }

            if (this.glassCompositor != null) {
                this.glassCompositor.close();
            }

            if (this.maskPass != null) {
                this.maskPass.close();
            }

            if (this.glassOutlineRenderer != null) {
                this.glassOutlineRenderer.close();
            }

            this.kawaseBlur = new KawaseBlur();
            this.glassCompositor = new GlassCompositor();
            this.maskPass = new MaskPass();
            this.glassOutlineRenderer = new GlassOutlineRenderer();
            this.textureWidth = 0;
            this.textureHeight = 0;
            this.initialized = true;
        }
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (enabled) {
            this.ensureInitialized();
        }
    }

    public void setBlurEnabled(boolean blurEnabled) {
        this.blurEnabled = blurEnabled;
    }

    public void setBlurRadius(float blurRadius) {
        this.blurRadius = blurRadius;
    }

    public void setBlurIterations(int blurIterations) {
        this.blurIterations = Math.max(1, Math.min(8, blurIterations));
    }

    public void setSaturation(float saturation) {
        this.saturation = saturation;
    }

    public void setReflect(boolean reflect) {
        this.reflect = reflect;
    }

    public void setTintColor(int tintColor) {
        this.tintColor = tintColor;
    }

    public void setTintIntensity(float tintIntensity) {
        this.tintIntensity = tintIntensity;
    }

    public void setOutlineEnabled(boolean outlineEnabled) {
        this.outlineEnabled = outlineEnabled;
    }

    public void setOutlineGlowStrength(float outlineGlowStrength) {
        this.outlineGlowStrength = outlineGlowStrength;
    }

    public void setOutlineColor(int outlineColor) {
        this.outlineColor = outlineColor;
        this.activeOutlineColor = outlineColor;
    }

    public void setOutlineWidth(int outlineWidth) {
        this.outlineWidth = outlineWidth;
    }

    public void setOutlineGlowMode(int outlineGlowMode) {
        this.outlineGlowMode = outlineGlowMode;
    }

    public void setShimmerEnabled(boolean shimmerEnabled) {
        if (this.glassOutlineRenderer != null) {
            this.glassOutlineRenderer.setShimmerEnabled(shimmerEnabled);
        }
    }

    public void setShimmerWidth(float shimmerWidth) {
        if (this.glassOutlineRenderer != null) {
            this.glassOutlineRenderer.setShimmerWidth(shimmerWidth);
        }
    }

    public void setShimmerPeriodSec(float shimmerPeriodSec) {
        if (this.glassOutlineRenderer != null) {
            this.glassOutlineRenderer.setShimmerPeriodSec(shimmerPeriodSec);
        }
    }

    private void ensureTextures(int width, int height) {
        if (width != this.textureWidth || height != this.textureHeight || this.sceneTexture == null) {
            this.closeTextures();
            this.sceneTexture = RenderSystem.getDevice()
                .createTexture(() -> "minecraft:glass_block_scene_before", 13, TextureFormat.RGBA8, width, height, 1, 1);
            this.sceneTextureView = RenderSystem.getDevice().createTextureView(this.sceneTexture);
            this.sceneAfterTexture = RenderSystem.getDevice()
                .createTexture(() -> "minecraft:glass_block_scene_after", 13, TextureFormat.RGBA8, width, height, 1, 1);
            this.sceneAfterView = RenderSystem.getDevice().createTextureView(this.sceneAfterTexture);
            this.depthBeforeTexture = RenderSystem.getDevice()
                .createTexture(() -> "minecraft:glass_block_depth_before", 13, TextureFormat.DEPTH32, width, height, 1, 1);
            this.depthBeforeView = RenderSystem.getDevice().createTextureView(this.depthBeforeTexture);
            this.depthAfterTexture = RenderSystem.getDevice()
                .createTexture(() -> "minecraft:glass_block_depth_after", 13, TextureFormat.DEPTH32, width, height, 1, 1);
            this.depthAfterView = RenderSystem.getDevice().createTextureView(this.depthAfterTexture);
            this.maskTexture = RenderSystem.getDevice()
                .createTexture(() -> "minecraft:glass_block_mask", 13, TextureFormat.RGBA8, width, height, 1, 1);
            this.maskView = RenderSystem.getDevice().createTextureView(this.maskTexture);
            this.textureWidth = width;
            this.textureHeight = height;
        }
    }

    private void closeTextures() {
        if (this.sceneTextureView != null) {
            this.sceneTextureView.close();
            this.sceneTextureView = null;
        }

        if (this.sceneTexture != null) {
            this.sceneTexture.close();
            this.sceneTexture = null;
        }

        if (this.sceneAfterView != null) {
            this.sceneAfterView.close();
            this.sceneAfterView = null;
        }

        if (this.sceneAfterTexture != null) {
            this.sceneAfterTexture.close();
            this.sceneAfterTexture = null;
        }

        if (this.depthBeforeView != null) {
            this.depthBeforeView.close();
            this.depthBeforeView = null;
        }

        if (this.depthBeforeTexture != null) {
            this.depthBeforeTexture.close();
            this.depthBeforeTexture = null;
        }

        if (this.depthAfterView != null) {
            this.depthAfterView.close();
            this.depthAfterView = null;
        }

        if (this.depthAfterTexture != null) {
            this.depthAfterTexture.close();
            this.depthAfterTexture = null;
        }

        if (this.maskView != null) {
            this.maskView.close();
            this.maskView = null;
        }

        if (this.maskTexture != null) {
            this.maskTexture.close();
            this.maskTexture = null;
        }
    }

    public boolean captureSceneBeforeBlock() {
        if (!this.enabled) {
            return false;
        } else {
            this.ensureInitialized();
            Framebuffer framebuffer = this.minecraftClient.getFramebuffer();
            if (framebuffer != null && framebuffer.getColorAttachment() != null) {
                int width = framebuffer.textureWidth;
                int height = framebuffer.textureHeight;
                this.ensureTextures(width, height);
                CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
                commandEncoder.copyTextureToTexture(framebuffer.getColorAttachment(), this.sceneTexture, 0, 0, 0, 0, 0, width, height);
                if (framebuffer.getDepthAttachment() != null) {
                    commandEncoder.copyTextureToTexture(framebuffer.getDepthAttachment(), this.depthBeforeTexture, 0, 0, 0, 0, 0, width, height);
                }

                this.sceneCaptured = true;
                return true;
            } else {
                return false;
            }
        }
    }

    public void captureSceneAfterBlock() {
        if (this.enabled && this.sceneCaptured) {
            Framebuffer framebuffer = this.minecraftClient.getFramebuffer();
            if (framebuffer != null && framebuffer.getColorAttachment() != null) {
                CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
                commandEncoder.copyTextureToTexture(framebuffer.getColorAttachment(), this.sceneAfterTexture, 0, 0, 0, 0, 0, this.textureWidth, this.textureHeight);
                if (framebuffer.getDepthAttachment() != null) {
                    commandEncoder.copyTextureToTexture(framebuffer.getDepthAttachment(), this.depthAfterTexture, 0, 0, 0, 0, 0, this.textureWidth, this.textureHeight);
                }
            }
        }
    }

    public void renderGlassEffect() {
        if (this.enabled && this.sceneCaptured) {
            Framebuffer framebuffer = this.minecraftClient.getFramebuffer();
            if (framebuffer != null && framebuffer.getColorAttachment() != null) {
                this.maskPass
                    .createMask(
                        this.maskView,
                        this.sceneTextureView,
                        this.sceneAfterView,
                        this.depthBeforeView,
                        this.depthAfterView,
                        this.textureWidth,
                        this.textureHeight
                    );
                GpuTextureView gpuTextureView = this.sceneTextureView;
                if (this.blurEnabled) {
                    gpuTextureView = this.kawaseBlur
                        .blur(this.sceneTexture, this.sceneTextureView, this.textureWidth, this.textureHeight, this.blurIterations, this.blurRadius);
                    if (gpuTextureView == null) {
                        this.sceneCaptured = false;
                        return;
                    }
                }

                this.glassCompositor
                    .composite(
                        framebuffer.getColorAttachmentView(),
                        this.sceneTextureView,
                        gpuTextureView,
                        this.maskView,
                        this.textureWidth,
                        this.textureHeight,
                        this.saturation,
                        this.reflect,
                        this.tintColor,
                        this.tintIntensity,
                        0.0F,
                        12.0F,
                        0.0F,
                        18.0F,
                        0.0F,
                        0.0F,
                        6.0F,
                        0.25F,
                        40.0F
                    );
                if (this.outlineEnabled) {
                    this.glassOutlineRenderer
                        .renderOutline(
                            this.maskView,
                            framebuffer.getColorAttachmentView(),
                            this.textureWidth,
                            this.textureHeight,
                            this.outlineGlowStrength,
                            this.outlineWidth,
                            this.outlineGlowMode,
                            this.activeOutlineColor,
                            this.outlineColor
                        );
                }

                this.sceneCaptured = false;
            } else {
                this.sceneCaptured = false;
            }
        }
    }

    public void invalidate() {
        this.closeTextures();
        if (this.kawaseBlur != null) {
            this.kawaseBlur.close();
        }

        if (this.glassCompositor != null) {
            this.glassCompositor.close();
        }

        if (this.maskPass != null) {
            this.maskPass.close();
        }

        if (this.glassOutlineRenderer != null) {
            this.glassOutlineRenderer.close();
        }

        this.kawaseBlur = null;
        this.glassCompositor = null;
        this.maskPass = null;
        this.glassOutlineRenderer = null;
        this.textureWidth = 0;
        this.textureHeight = 0;
        this.initialized = false;
        this.sceneCaptured = false;
    }

    public void close() {
        this.closeTextures();
        if (this.kawaseBlur != null) {
            this.kawaseBlur.close();
            this.kawaseBlur = null;
        }

        if (this.glassCompositor != null) {
            this.glassCompositor.close();
            this.glassCompositor = null;
        }

        if (this.maskPass != null) {
            this.maskPass.close();
            this.maskPass = null;
        }

        if (this.glassOutlineRenderer != null) {
            this.glassOutlineRenderer.close();
            this.glassOutlineRenderer = null;
        }

        this.textureWidth = 0;
        this.textureHeight = 0;
        this.initialized = false;
        this.sceneCaptured = false;
    }
}
