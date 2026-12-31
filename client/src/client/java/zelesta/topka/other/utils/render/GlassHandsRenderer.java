package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;

@Environment(EnvType.CLIENT)
public class GlassHandsRenderer {
    private static GlassHandsRenderer glassHandsRenderer;
    private final MinecraftClient minecraftClient;
    private KawaseBlur kawaseBlur;
    private GlassCompositor glassCompositor;
    private MaskPass maskPass;
    private GlassOutlineRenderer glassOutlineRenderer;
    private BurnTrailRenderer burnTrailRenderer;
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
    private GpuTexture burnGlowTexture;
    private GpuTextureView burnGlowView;
    private final GpuTexture[] passTextures = new GpuTexture[2];
    private final GpuTextureView[] passTextureViews = new GpuTextureView[2];
    private int trailIndex = 0;
    private int textureWidth = 0;
    private int textureHeight = 0;
    private boolean capturing = false;
    private boolean sceneCaptured = false;
    private boolean keepHandsResult = false;
    private boolean enabled = false;
    private boolean initialized = false;
    private boolean blurEnabled = true;
    private float blurRadius = 6.0F;
    private int blurIterations = 4;
    private float saturation = 1.0F;
    private boolean reflect = true;
    private int tintColor = 0;
    private float tintIntensity = 0.1F;
    private float edgeGlowIntensity = 0.3F;
    private float edgeSoftness = 0.0F;
    private float iceIntensity = 0.0F;
    private float frostScale = 18.0F;
    private float crackIntensity = 0.5F;
    private float smokeAmount = 0.0F;
    private float smokeScale = 6.0F;
    private float smokeSpeed = 0.25F;
    private float smokeReach = 40.0F;
    private boolean fireEnabled = false;
    private float fireRadius = 15.0F;
    private float fireStrength = 1.18F;
    private float fireSpeed = 1.1F;
    private float fireHeight = 28.0F;
    private float fireTrailDecay = 0.94F;
    private float fireTrailStrength = 1.16F;
    private int fireColor = 16744486;
    private float fireColorMix = 0.0F;
    private boolean fireFillMode = false;
    private boolean outlineEnabled = true;
    private float outlineGlowStrength = 20.0F;
    private int outlineColor = -1;
    private int outlineFillColor = -1;
    private int outlineWidth = 1;
    private int outlineGlowMode = 2;
    private boolean outlineUseItemColor = false;

    public GlassHandsRenderer() {
        this.minecraftClient = MinecraftClient.getInstance();
        glassHandsRenderer = this;
    }

    public static GlassHandsRenderer getInstance() {
        if (glassHandsRenderer == null) {
            glassHandsRenderer = new GlassHandsRenderer();
        }

        return glassHandsRenderer;
    }

    public static void resetInstance() {
        if (glassHandsRenderer != null) {
            glassHandsRenderer.close();
            glassHandsRenderer.initialized = false;
        }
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

            if (this.burnTrailRenderer != null) {
                this.burnTrailRenderer.close();
            }

            this.kawaseBlur = new KawaseBlur();
            this.glassCompositor = new GlassCompositor();
            this.maskPass = new MaskPass();
            this.glassOutlineRenderer = new GlassOutlineRenderer();
            this.burnTrailRenderer = new BurnTrailRenderer();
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

    public boolean isEnabled() {
        return this.enabled;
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

    public void setEdgeGlowIntensity(float edgeGlowIntensity) {
        this.edgeGlowIntensity = edgeGlowIntensity;
    }

    public void setEdgeSoftness(float edgeSoftness) {
        this.edgeSoftness = Math.max(0.0F, edgeSoftness);
    }

    public void setIceIntensity(float iceIntensity) {
        this.iceIntensity = iceIntensity;
    }

    public void setFrostScale(float frostScale) {
        this.frostScale = frostScale;
    }

    public void setCrackIntensity(float crackIntensity) {
        this.crackIntensity = crackIntensity;
    }

    public void setSmokeAmount(float smokeAmount) {
        this.smokeAmount = smokeAmount;
    }

    public void setSmokeScale(float smokeScale) {
        this.smokeScale = smokeScale;
    }

    public void setSmokeSpeed(float smokeSpeed) {
        this.smokeSpeed = smokeSpeed;
    }

    public void setSmokeReach(float smokeReach) {
        this.smokeReach = smokeReach;
    }

    public void setFireEnabled(boolean fireEnabled) {
        this.fireEnabled = fireEnabled;
    }

    public void setFireRadius(float fireRadius) {
        this.fireRadius = fireRadius;
    }

    public void setFireStrength(float fireStrength) {
        this.fireStrength = fireStrength;
    }

    public void setFireSpeed(float fireSpeed) {
        this.fireSpeed = fireSpeed;
    }

    public void setFireHeight(float fireHeight) {
        this.fireHeight = fireHeight;
    }

    public void setFireTrailStrength(float fireTrailStrength) {
        this.fireTrailStrength = fireTrailStrength;
    }

    public void setFireColor(int fireColor) {
        this.fireColor = fireColor;
    }

    public void setFireColorMix(float fireColorMix) {
        this.fireColorMix = fireColorMix;
    }

    public void setFireFillMode(boolean fireFillMode) {
        this.fireFillMode = fireFillMode;
    }

    public void setOutlineEnabled(boolean outlineEnabled) {
        this.outlineEnabled = outlineEnabled;
    }

    public void setOutlineGlowStrength(float outlineGlowStrength) {
        this.outlineGlowStrength = outlineGlowStrength;
    }

    public void setOutlineColor(int outlineColor) {
        this.outlineColor = outlineColor;
        this.outlineFillColor = outlineColor;
    }

    public void setOutlineFillColor(int outlineFillColor) {
        this.outlineFillColor = outlineFillColor;
    }

    public void setKeepHandsResult(boolean keepHandsResult) {
        this.keepHandsResult = keepHandsResult;
    }

    public void setOutlineWidth(int outlineWidth) {
        this.outlineWidth = outlineWidth;
    }

    public void setOutlineGlowMode(int outlineGlowMode) {
        this.outlineGlowMode = outlineGlowMode;
    }

    public void setOutlineUseItemColor(boolean outlineUseItemColor) {
        this.outlineUseItemColor = outlineUseItemColor;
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
                .createTexture(() -> "minecraft:glass_scene_before", 13, TextureFormat.RGBA8, width, height, 1, 1);
            this.sceneTextureView = RenderSystem.getDevice().createTextureView(this.sceneTexture);
            this.sceneAfterTexture = RenderSystem.getDevice()
                .createTexture(() -> "minecraft:glass_scene_after", 13, TextureFormat.RGBA8, width, height, 1, 1);
            this.sceneAfterView = RenderSystem.getDevice().createTextureView(this.sceneAfterTexture);
            this.depthBeforeTexture = RenderSystem.getDevice()
                .createTexture(() -> "minecraft:glass_depth_before", 13, TextureFormat.DEPTH32, width, height, 1, 1);
            this.depthBeforeView = RenderSystem.getDevice().createTextureView(this.depthBeforeTexture);
            this.depthAfterTexture = RenderSystem.getDevice()
                .createTexture(() -> "minecraft:glass_depth_after", 13, TextureFormat.DEPTH32, width, height, 1, 1);
            this.depthAfterView = RenderSystem.getDevice().createTextureView(this.depthAfterTexture);
            this.maskTexture = RenderSystem.getDevice()
                .createTexture(() -> "minecraft:glass_mask", 13, TextureFormat.RGBA8, width, height, 1, 1);
            this.maskView = RenderSystem.getDevice().createTextureView(this.maskTexture);
            this.burnGlowTexture = RenderSystem.getDevice()
                .createTexture(() -> "minecraft:burn_glow", 13, TextureFormat.RGBA8, width, height, 1, 1);
            this.burnGlowView = RenderSystem.getDevice().createTextureView(this.burnGlowTexture);

            for (int i = 0; i < 2; i++) {
                int i2 = i;
                this.passTextures[i] = RenderSystem.getDevice()
                    .createTexture(() -> "minecraft:burn_trail_" + i2, 13, TextureFormat.RGBA8, width, height, 1, 1);
                this.passTextureViews[i] = RenderSystem.getDevice().createTextureView(this.passTextures[i]);
                CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
                RenderPass renderPass = commandEncoder.createRenderPass(
                    () -> "minecraft:burn_trail_clear", this.passTextureViews[i], OptionalInt.of(0)
                );
                if (renderPass != null) {
                    renderPass.close();
                }
            }

            this.trailIndex = 0;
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

        if (this.burnGlowView != null) {
            this.burnGlowView.close();
            this.burnGlowView = null;
        }

        if (this.burnGlowTexture != null) {
            this.burnGlowTexture.close();
            this.burnGlowTexture = null;
        }

        for (int i = 0; i < 2; i++) {
            if (this.passTextureViews[i] != null) {
                this.passTextureViews[i].close();
                this.passTextureViews[i] = null;
            }

            if (this.passTextures[i] != null) {
                this.passTextures[i].close();
                this.passTextures[i] = null;
            }
        }
    }

    public void captureSceneBeforeHands() {
        if (this.enabled) {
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

                this.capturing = true;
            }
        }
    }

    public void captureSceneAfterHands() {
        if (this.enabled && this.capturing) {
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
        if (this.enabled && this.capturing) {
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
                this.sceneCaptured = true;
                boolean flag3 = this.iceIntensity > 0.001F;
                boolean flag4 = this.smokeAmount > 0.001F;
                if (this.blurEnabled || flag3 || flag4) {
                    GpuTextureView gpuTextureView;
                    if (this.blurEnabled) {
                        gpuTextureView = this.kawaseBlur
                            .blur(this.sceneTexture, this.sceneTextureView, this.textureWidth, this.textureHeight, this.blurIterations, this.blurRadius);
                    } else {
                        gpuTextureView = this.sceneTextureView;
                    }

                    if (gpuTextureView == null) {
                        this.capturing = false;
                        return;
                    }

                    float f = this.blurEnabled ? this.saturation : 1.0F;
                    int i = this.blurEnabled ? this.tintColor : 0;
                    float f2 = this.blurEnabled ? this.tintIntensity : 0.0F;
                    this.glassCompositor
                        .composite(
                            framebuffer.getColorAttachmentView(),
                            this.sceneTextureView,
                            gpuTextureView,
                            this.maskView,
                            this.textureWidth,
                            this.textureHeight,
                            f,
                            this.reflect,
                            i,
                            f2,
                            0.0F,
                            this.edgeSoftness,
                            this.iceIntensity,
                            this.frostScale,
                            this.crackIntensity,
                            this.smokeAmount,
                            this.smokeScale,
                            this.smokeSpeed,
                            this.smokeReach
                        );
                }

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
                            this.outlineColor,
                            this.outlineFillColor,
                            this.sceneAfterView,
                            this.outlineUseItemColor
                        );
                }

                if (this.fireEnabled) {
                    this.burnTrailRenderer
                        .updateUniforms(
                            this.textureWidth,
                            this.textureHeight,
                            this.fireFillMode,
                            this.fireRadius,
                            this.fireStrength,
                            this.fireSpeed,
                            this.fireColorMix,
                            this.fireTrailDecay,
                            this.fireHeight,
                            this.fireSpeed,
                            this.fireTrailStrength,
                            this.fireColor,
                            this.fireStrength
                        );
                    this.burnTrailRenderer.renderGlow(this.burnGlowView, this.sceneAfterView, this.maskView);
                    int trailIndex = this.trailIndex;
                    int trailIndex2 = 1 - this.trailIndex;
                    this.burnTrailRenderer
                        .renderTrail(
                            this.passTextureViews[trailIndex2],
                            this.passTextureViews[trailIndex],
                            this.burnGlowView,
                            this.sceneAfterView,
                            this.maskView
                        );
                    this.trailIndex = trailIndex2;
                    this.burnTrailRenderer
                        .composite(
                            framebuffer.getColorAttachmentView(), this.maskView, this.burnGlowView, this.passTextureViews[trailIndex2]
                        );
                }

                if (this.keepHandsResult && this.sceneAfterTexture != null) {
                    RenderSystem.getDevice()
                        .createCommandEncoder()
                        .copyTextureToTexture(framebuffer.getColorAttachment(), this.sceneAfterTexture, 0, 0, 0, 0, 0, this.textureWidth, this.textureHeight);
                }

                this.capturing = false;
            } else {
                this.capturing = false;
            }
        }
    }

    public void restoreHandsAfterOverlay() {
        if (this.enabled
            && this.sceneCaptured
            && this.sceneTexture != null
            && this.sceneAfterView != null
            && this.maskView != null
            && this.glassCompositor != null) {
            Framebuffer framebuffer = this.minecraftClient.getFramebuffer();
            if (framebuffer != null && framebuffer.getColorAttachment() != null && framebuffer.getColorAttachmentView() != null) {
                DrawBatcher.flushPending();
                CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
                commandEncoder.copyTextureToTexture(framebuffer.getColorAttachment(), this.sceneTexture, 0, 0, 0, 0, 0, this.textureWidth, this.textureHeight);
                this.glassCompositor
                    .composite(
                        framebuffer.getColorAttachmentView(),
                        this.sceneTextureView,
                        this.sceneAfterView,
                        this.maskView,
                        this.textureWidth,
                        this.textureHeight,
                        1.0F,
                        false,
                        0,
                        0.0F,
                        0.0F,
                        this.edgeSoftness,
                        0.0F,
                        this.frostScale,
                        0.0F,
                        0.0F,
                        this.smokeScale,
                        this.smokeSpeed,
                        this.smokeReach
                    );
                if (this.outlineEnabled && this.glassOutlineRenderer != null) {
                    this.glassOutlineRenderer
                        .renderOutline(
                            this.maskView,
                            framebuffer.getColorAttachmentView(),
                            this.textureWidth,
                            this.textureHeight,
                            this.outlineGlowStrength,
                            this.outlineWidth,
                            this.outlineGlowMode,
                            this.outlineColor,
                            this.outlineFillColor,
                            this.sceneAfterView,
                            this.outlineUseItemColor
                        );
                }

                this.sceneCaptured = false;
            } else {
                this.sceneCaptured = false;
            }
        }
    }

    public boolean isCapturing() {
        return this.capturing;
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

        if (this.burnTrailRenderer != null) {
            this.burnTrailRenderer.close();
        }

        this.kawaseBlur = null;
        this.glassCompositor = null;
        this.maskPass = null;
        this.glassOutlineRenderer = null;
        this.burnTrailRenderer = null;
        this.textureWidth = 0;
        this.textureHeight = 0;
        this.initialized = false;
        this.capturing = false;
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

        if (this.burnTrailRenderer != null) {
            this.burnTrailRenderer.close();
            this.burnTrailRenderer = null;
        }

        this.textureWidth = 0;
        this.textureHeight = 0;
        this.initialized = false;
    }
}
