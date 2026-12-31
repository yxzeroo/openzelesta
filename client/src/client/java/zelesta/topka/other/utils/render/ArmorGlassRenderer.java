package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.LayeringTransform;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.util.Identifier;

@Environment(EnvType.CLIENT)
public final class ArmorGlassRenderer {
    private static final Identifier SCENE_TEXTURE_ID = Identifier.of("client", "liquid_armor/scene");
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET, RenderPipelines.GLOBALS_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/armor_glass"))
            .withVertexShader(Identifier.of("client", "core/armor_glass"))
            .withFragmentShader(Identifier.of("client", "core/armor_glass"))
            .withSampler("Sampler0")
            .withSampler("Sampler1")
            .withBlend(BlendFunction.TRANSLUCENT)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(true)
            .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, DrawMode.QUADS)
            .build()
    );
    private static final Map<Identifier, RenderLayer> LAYERS = new HashMap<>();
    private static CustomAbstractTexture customAbstractTexture;
    private static boolean worldPass;
    private static boolean sceneNeeded;

    private ArmorGlassRenderer() {
    }

    public static RenderLayer layer(Identifier identifier) {
        sceneNeeded = true;
        return LAYERS.computeIfAbsent(
            identifier,
            id -> RenderLayer.of(
                "liquid_armor_glass",
                RenderSetup.builder(PIPELINE)
                    .texture("Sampler0", id)
                    .texture("Sampler1", SCENE_TEXTURE_ID)
                    .layeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
                    .translucent()
                    .expectedBufferSize(1536)
                    .build()
            )
        );
    }

    public static void beginWorldPass() {
        worldPass = true;
        sceneNeeded = false;
    }

    public static void endWorldPass() {
        worldPass = false;
    }

    public static boolean isWorldPass() {
        return worldPass;
    }

    public static void captureScene() {
        if (sceneNeeded) {
            MinecraftClient client = MinecraftClient.getInstance();
            Framebuffer framebuffer = client.getFramebuffer();
            if (framebuffer != null && framebuffer.getColorAttachment() != null && framebuffer.textureWidth > 0 && framebuffer.textureHeight > 0) {
                boolean flag2 = customAbstractTexture == null;
                if (flag2) {
                    customAbstractTexture = new CustomAbstractTexture();
                }

                customAbstractTexture.ensure(framebuffer.textureWidth, framebuffer.textureHeight);
                if (flag2) {
                    client.getTextureManager().registerTexture(SCENE_TEXTURE_ID, customAbstractTexture);
                }

                RenderSystem.getDevice()
                    .createCommandEncoder()
                    .copyTextureToTexture(
                        framebuffer.getColorAttachment(),
                        customAbstractTexture.getGlTexture(),
                        0,
                        0,
                        0,
                        0,
                        0,
                        framebuffer.textureWidth,
                        framebuffer.textureHeight
                    );
            }
        }
    }

    public static int packMaterial(float f, float f2, float f3, float f4) {
        int i = clampChannel(f * 10.0F) | clampChannel(f3 * 50.0F) << 8;
        int i2 = clampChannel(f2 * 50.0F) | clampChannel(f4 * 50.0F) << 8;
        return i | i2 << 16;
    }

    private static int clampChannel(float f) {
        return Math.max(0, Math.min(255, Math.round(f)));
    }

    @Environment(EnvType.CLIENT)
    private static final class CustomAbstractTexture extends AbstractTexture {
        private int textureWidth;
        private int textureHeight;

        void ensure(int width, int height) {
            if (this.glTexture == null || width != this.textureWidth || height != this.textureHeight) {
                if (this.glTextureView != null) {
                    this.glTextureView.close();
                }

                if (this.glTexture != null) {
                    this.glTexture.close();
                }

                this.glTexture = RenderSystem.getDevice()
                    .createTexture(() -> "client:liquid_armor_scene", 5, TextureFormat.RGBA8, width, height, 1, 1);
                this.glTextureView = RenderSystem.getDevice().createTextureView(this.glTexture);
                this.sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
                this.textureWidth = width;
                this.textureHeight = height;
            }
        }
    }
}
