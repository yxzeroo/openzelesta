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
public final class GlowSceneRenderer {
    static final float DEFAULT_INSIDE_FADE = 0.55F;
    private static GlowSceneRenderer glowSceneRenderer;
    private final MaskPass maskPass = new MaskPass(true);
    private final ShaderEspBlur shaderEspBlur = new ShaderEspBlur();
    private final ShaderEspBlur.Settings settings = new ShaderEspBlur.Settings();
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

    private GlowSceneRenderer() {
    }

    public static GlowSceneRenderer getInstance() {
        if (glowSceneRenderer == null) {
            glowSceneRenderer = new GlowSceneRenderer();
        }

        return glowSceneRenderer;
    }

    public boolean captureBefore() {
        Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
        if (framebuffer == null || framebuffer.getColorAttachment() == null) {
            return false;
        } else if (framebuffer.textureWidth > 0 && framebuffer.textureHeight > 0) {
            this.ensureTextures(framebuffer.textureWidth, framebuffer.textureHeight);
            if (framebuffer.getDepthAttachment() == null) {
                return false;
            } else {
                CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
                commandEncoder.copyTextureToTexture(framebuffer.getColorAttachment(), this.sceneTexture, 0, 0, 0, 0, 0, this.textureWidth, this.textureHeight);
                commandEncoder.copyTextureToTexture(framebuffer.getDepthAttachment(), this.depthBeforeTexture, 0, 0, 0, 0, 0, this.textureWidth, this.textureHeight);
                this.sceneCaptured = true;
                return true;
            }
        } else {
            return false;
        }
    }

    public void finish(int i, float glowRadius, float glowStrength, float glowFalloff, float opacity) {
        this.render(i, glowRadius, glowStrength, glowFalloff, opacity, 0.55F, false, 1.0F);
    }

    public void finishSolid(int i, float glowRadius, float glowStrength, float glowFalloff, float opacity) {
        this.finishSolid(i, glowRadius, glowStrength, glowFalloff, opacity, 0.55F);
    }

    void finishSolid(int i, float glowRadius, float glowStrength, float glowFalloff, float opacity, float insideFade) {
        this.render(i, glowRadius, glowStrength, glowFalloff, opacity, insideFade, true, 1.0F);
    }

    void finishMixed(float glowRadius, float glowStrength, float glowFalloff, float opacity, float insideFade) {
        this.render(0, glowRadius, glowStrength, glowFalloff, opacity, insideFade, false, 0.0F);
    }

    private void render(int i, float glowRadius, float glowStrength, float glowFalloff, float opacity, float insideFade, boolean solidColor, float f) {
        if (this.sceneCaptured) {
            this.sceneCaptured = false;
            Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
            if (framebuffer != null && framebuffer.getColorAttachment() != null && framebuffer.getColorAttachmentView() != null) {
                CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
                commandEncoder.copyTextureToTexture(framebuffer.getColorAttachment(), this.sceneAfterTexture, 0, 0, 0, 0, 0, this.textureWidth, this.textureHeight);
                if (framebuffer.getDepthAttachment() != null) {
                    commandEncoder.copyTextureToTexture(framebuffer.getDepthAttachment(), this.depthAfterTexture, 0, 0, 0, 0, 0, this.textureWidth, this.textureHeight);
                }

                this.maskPass
                    .createMask(
                        this.maskView,
                        this.sceneTextureView,
                        this.sceneAfterView,
                        this.depthBeforeView,
                        this.depthAfterView,
                        this.textureWidth,
                        this.textureHeight,
                        i,
                        solidColor,
                        f
                    );
                this.settings.color = GlowStripRenderer.vivid(i);
                this.settings.friendEnabled = false;
                this.settings.sourceColor = true;
                this.settings.solidColor = solidColor;
                this.settings.insideFade = insideFade;
                this.settings.opacity = opacity;
                this.settings.saturation = 1.0F;
                this.settings.glowEnabled = true;
                this.settings.glowRadius = glowRadius;
                this.settings.glowStrength = glowStrength;
                this.settings.glowFalloff = glowFalloff;
                this.settings.fillEnabled = false;
                this.settings.fillOpacity = 0.0F;
                this.settings.innerGlow = 0.0F;
                this.settings.outlineEnabled = false;
                this.settings.outlineWidth = 1;
                this.settings.outlineMode = 0;
                this.settings.outlineStrength = 0.0F;
                this.settings.outlineWhite = 0.0F;
                this.settings.pulseEnabled = false;
                this.settings.pulseSpeed = 1.0F;
                this.settings.pulseAmount = 0.0F;
                this.settings.shimmerEnabled = false;
                this.settings.shimmerWidth = 0.04F;
                this.settings.shimmerPeriodSec = 5.0F;
                this.settings.shimmerBrightness = 0.0F;
                this.shaderEspBlur.render(this.maskView, framebuffer.getColorAttachmentView(), this.textureWidth, this.textureHeight, this.settings);
            }
        }
    }

    public void invalidate() {
        this.sceneCaptured = false;
        this.closeTextures();
        this.maskPass.close();
        this.shaderEspBlur.close();
    }

    private void ensureTextures(int width, int height) {
        if (width != this.textureWidth || height != this.textureHeight || this.sceneTexture == null) {
            this.closeTextures();
            this.sceneTexture = createTexture("glow_scene_before", TextureFormat.RGBA8, width, height);
            this.sceneTextureView = RenderSystem.getDevice().createTextureView(this.sceneTexture);
            this.sceneAfterTexture = createTexture("glow_scene_after", TextureFormat.RGBA8, width, height);
            this.sceneAfterView = RenderSystem.getDevice().createTextureView(this.sceneAfterTexture);
            this.depthBeforeTexture = createTexture("glow_depth_before", TextureFormat.DEPTH32, width, height);
            this.depthBeforeView = RenderSystem.getDevice().createTextureView(this.depthBeforeTexture);
            this.depthAfterTexture = createTexture("glow_depth_after", TextureFormat.DEPTH32, width, height);
            this.depthAfterView = RenderSystem.getDevice().createTextureView(this.depthAfterTexture);
            this.maskTexture = createTexture("glow_mask", TextureFormat.RGBA8, width, height);
            this.maskView = RenderSystem.getDevice().createTextureView(this.maskTexture);
            this.textureWidth = width;
            this.textureHeight = height;
        }
    }

    private static GpuTexture createTexture(String text, TextureFormat format, int width, int height) {
        return RenderSystem.getDevice().createTexture(() -> "minecraft:" + text, 13, format, width, height, 1, 1);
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

        this.textureWidth = 0;
        this.textureHeight = 0;
    }
}
