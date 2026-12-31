package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.util.Atlases;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

@Environment(EnvType.CLIENT)
public class MainMenuShaderRenderer {
    public static final int SLOT_VIEW = 1;
    public static final int SLOT_PARALLAX = 2;
    public static final int SLOT_SUN = 3;
    public static final int SLOT_MATERIAL = 4;
    public static final int SLOT_COLOR_TOP = 5;
    public static final int SLOT_COLOR_BOTTOM = 6;
    public static final int SLOT_LETTER_POS = 7;
    public static final int SLOT_LETTER_ROT = 15;
    public static final int SLOT_EXTRA = 80;
    public static final int SLOT_STAGE = 81;
    public static final int SLOT_PLAYER = 89;
    public static final int SLOT_PLAYER_INFO = 137;
    public static final int SLOT_PLAYER_BOUND = 138;
    public static final int SLOT_WEATHER = 139;
    private static final int FIRST_SPRITE_SLOT = 39;
    private static final int PASS_SLOT = 88;
    private static final int UNIFORM_SLOT_COUNT = 140;
    private static final String[] BLOCK_TEXTURES = new String[]{
        "grass_block_top",
        "grass_block_side",
        "dirt",
        "stone",
        "sand",
        "sandstone",
        "snow",
        "grass_block_snow",
        "oak_log",
        "oak_log_top",
        "oak_leaves",
        "spruce_log",
        "spruce_leaves",
        "birch_log",
        "birch_leaves",
        "cherry_log",
        "cherry_leaves",
        "cactus_side",
        "water_still",
        "short_grass",
        "poppy",
        "dandelion",
        "cornflower",
        "dead_bush",
        "red_sand",
        "terracotta",
        "orange_terracotta",
        "yellow_terracotta",
        "white_terracotta",
        "red_terracotta",
        "fern",
        "cactus_top",
        "netherrack",
        "crimson_stem",
        "nether_wart_block",
        "lava_still",
        "crimson_roots",
        "end_stone",
        "chorus_plant",
        "chorus_flower",
        "glowstone"
    };
    private static final Vector3f MODEL_OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/main_menu_world"))
            .withVertexShader(Identifier.of("client", "core/shader_sky_quad"))
            .withFragmentShader(Identifier.of("client", "core/main_menu_world"))
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("MainMenuWorldData", UniformType.UNIFORM_BUFFER)
            .withSampler("Sampler0")
            .withSampler("Sampler1")
            .withSampler("Sampler2")
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private final float[] partData = new float[560];
    private final Identifier[] blockTextureIds = new Identifier[BLOCK_TEXTURES.length];
    private ByteBuffer uniformData;
    private GpuBuffer terrainUniformBuffer;
    private GpuBuffer compositeUniformBuffer;
    private GpuBuffer vertexBuffer;
    private SimpleFramebuffer worldFramebuffer;
    private GpuTextureView lastBackgroundView;

    private static float smoothstep(float f) {
        float f2 = Math.clamp(f, 0.0F, 1.0F);
        return f2 * f2 * (3.0F - 2.0F * f2);
    }

    public MainMenuShaderRenderer() {
        for (int i = 0; i < BLOCK_TEXTURES.length; i++) {
            this.blockTextureIds[i] = Identifier.ofVanilla("block/" + BLOCK_TEXTURES[i]);
        }
    }

    public void set(int i, float f, float f2, float f3, float f4) {
        int i2 = i * 4;
        this.partData[i2] = f;
        this.partData[i2 + 1] = f2;
        this.partData[i2 + 2] = f3;
        this.partData[i2 + SLOT_SUN] = f4;
    }

    public void render(float f, boolean flag, float f2, GpuTextureView gpuTextureView) {
        MinecraftClient client = MinecraftClient.getInstance();
        Framebuffer framebuffer = client.getFramebuffer();
        SpriteAtlasTexture atlasTexture = client.getAtlasManager().getAtlasTexture(Atlases.BLOCKS);
        if (framebuffer != null && atlasTexture != null) {
            DrawBatcher.flushPending();
            this.ensureInitialized();
            int textureWidth = framebuffer.textureWidth;
            int textureHeight = framebuffer.textureHeight;
            int width = Math.max(1, Math.round(textureWidth * f));
            int height = Math.max(1, Math.round(textureHeight * f));
            GpuTextureView glTextureView = atlasTexture.getGlTextureView();
            boolean flag2 = flag || glTextureView != this.lastBackgroundView;
            if (this.worldFramebuffer == null) {
                this.worldFramebuffer = new SimpleFramebuffer("client_main_menu_world", width, height, false);
                flag2 = true;
            } else if (this.worldFramebuffer.textureWidth != width || this.worldFramebuffer.textureHeight != height) {
                this.worldFramebuffer.resize(width, height);
                flag2 = true;
            }

            GpuSampler gpuSampler = RenderSystem.getSamplerCache().get(FilterMode.NEAREST, true);
            if (flag2) {
                for (int j = 0; j < this.blockTextureIds.length; j++) {
                    Sprite sprite = atlasTexture.getSprite(this.blockTextureIds[j]);
                    this.set(FIRST_SPRITE_SLOT + j, sprite.getMinU(), sprite.getMinV(), sprite.getMaxU(), sprite.getMaxV());
                }

                this.lastBackgroundView = glTextureView;
                this.set(0, width, height, 0.0F, f2);
                this.set(88, 0.0F, 0.0F, 0.0F, 0.0F);
                this.draw(this.terrainUniformBuffer, this.worldFramebuffer.getColorAttachmentView(), glTextureView, gpuSampler, glTextureView, gpuSampler, glTextureView, gpuSampler);
            }

            this.set(0, textureWidth, textureHeight, (float)(Util.getMeasuringTimeMs() % 3600000L) / 1000.0F, f2);
            this.set(88, 1.0F, 0.0F, 0.0F, 0.0F);
            this.draw(
                this.compositeUniformBuffer,
                framebuffer.getColorAttachmentView(),
                glTextureView,
                gpuSampler,
                this.worldFramebuffer.getColorAttachmentView(),
                RenderSystem.getSamplerCache().get(FilterMode.LINEAR),
                gpuTextureView != null && !gpuTextureView.isClosed() ? gpuTextureView : glTextureView,
                RenderSystem.getSamplerCache().get(FilterMode.NEAREST)
            );
        }
    }

    private void draw(
        GpuBuffer buffer,
        GpuTextureView colorAttachment,
        GpuTextureView gpuTextureView,
        GpuSampler sampler,
        GpuTextureView gpuTextureView3,
        GpuSampler sampler2,
        GpuTextureView gpuTextureView4,
        GpuSampler sampler3
    ) {
        this.uniformData.clear();
        this.uniformData.asFloatBuffer().put(this.partData);
        CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
        commandEncoder.writeToBuffer(buffer.slice(), this.uniformData);
        GpuBufferSlice slice = RenderSystem.getDynamicUniforms().write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

        try (RenderPass renderPass = commandEncoder.createRenderPass(() -> "client:main_menu_world", colorAttachment, OptionalInt.empty())) {
            renderPass.setPipeline(PIPELINE);
            renderPass.setVertexBuffer(0, this.vertexBuffer);
            renderPass.bindTexture("Sampler0", gpuTextureView, sampler);
            renderPass.bindTexture("Sampler1", gpuTextureView3, sampler2);
            renderPass.bindTexture("Sampler2", gpuTextureView4, sampler3);
            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", slice);
            renderPass.setUniform("MainMenuWorldData", buffer);
            renderPass.draw(0, SLOT_COLOR_BOTTOM);
        }
    }

    private void ensureInitialized() {
        if (this.uniformData == null) {
            this.uniformData = MemoryUtil.memAlloc(this.partData.length * 4);
            this.terrainUniformBuffer = this.createUniform("client:main_menu_world_terrain");
            this.compositeUniformBuffer = this.createUniform("client:main_menu_world_composite");
            ByteBuffer data = MemoryUtil.memAlloc(4);
            data.putInt(0).flip();
            this.vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:main_menu_world_vertex", 32, data);
            MemoryUtil.memFree(data);
        }
    }

    private GpuBuffer createUniform(String text) {
        return RenderSystem.getDevice().createBuffer(() -> text, 136, this.partData.length * 4);
    }

    public void close() {
        if (this.uniformData != null) {
            this.terrainUniformBuffer.close();
            this.compositeUniformBuffer.close();
            this.vertexBuffer.close();
            MemoryUtil.memFree(this.uniformData);
            this.uniformData = null;
            if (this.worldFramebuffer != null) {
                this.worldFramebuffer.delete();
                this.worldFramebuffer = null;
            }
        }
    }

    private static float fract(float f) {
        return f - (float)Math.floor(f);
    }

    private static float hash(float f, float f2) {
        float f3 = fract(f * 0.1031F);
        float f4 = fract(f2 * 0.1031F);
        float f5 = f3 * (f4 + 33.33F) + f4 * (f3 + 33.33F) + f3 * (f3 + 33.33F);
        return fract((f3 + f5 + f4 + f5) * (f3 + f5));
    }

    private static float valueNoise(float f, float f2) {
        float f3 = (float)Math.floor(f);
        float f4 = (float)Math.floor(f2);
        float f5 = f - f3;
        float f6 = f2 - f4;
        float f7 = f5 * f5 * (3.0F - 2.0F * f5);
        float f8 = f6 * f6 * (3.0F - 2.0F * f6);
        float f9 = hash(f3, f4) + (hash(f3 + 1.0F, f4) - hash(f3, f4)) * f7;
        float f10 = hash(f3, f4 + 1.0F) + (hash(f3 + 1.0F, f4 + 1.0F) - hash(f3, f4 + 1.0F)) * f7;
        return f9 + (f10 - f9) * f8;
    }

    @Environment(EnvType.CLIENT)
    public record Stage(float x, float halfSpan, float z, float height) {
    }

    @Environment(EnvType.CLIENT)
    public static enum Biome {
        PLAINS("Plains", 8.0F, 4.0F, 5.0F, false),
        BIRCH_FOREST("Birch Forest", 8.0F, 5.0F, 3.0F, false),
        CHERRY_GROVE("Cherry Grove", 10.0F, 8.0F, 3.0F, false),
        SNOWY_TAIGA("Snowy Taiga", 8.0F, 7.0F, 3.0F, false),
        DESERT("Desert", 8.0F, 3.5F, -100.0F, false),
        BADLANDS("Badlands", 6.0F, 16.0F, -100.0F, true),
        SWAMP("Swamp", 7.0F, 3.0F, 6.0F, false),
        NETHER("Nether", 7.0F, 5.0F, 6.0F, false),
        END("The End", 8.0F, 3.0F, -100.0F, false),
        DARK("Dark", 8.0F, 4.0F, 5.0F, false);

        public final String label;
        final float base;
        final float amp;
        final float water;
        final boolean mesa;

        private Biome(String label, float base, float amp, float water, boolean mesa) {
            this.label = label;
            this.base = base;
            this.amp = amp;
            this.water = water;
            this.mesa = mesa;
        }

        public float blockHeight(float f, float f2) {
            float f3 = (float)Math.floor(f);
            float f4 = (float)Math.floor(f2);
            float f5 = MainMenuShaderRenderer.smoothstep((-f4 - 18.0F) / 16.0F);
            float f6 = MainMenuShaderRenderer.valueNoise(f3 * 0.035F, f4 * 0.035F) * 0.7F
                + MainMenuShaderRenderer.valueNoise(f3 * 0.09F + 17.0F, f4 * 0.09F + 17.0F) * 0.3F;
            return this.mesa
                ? (float)Math.floor(
                    this.base + (MainMenuShaderRenderer.smoothstep((f6 - 0.42F) / 0.08F) * this.amp + (f6 - 0.5F) * 4.0F) * 0.55F * f5
                )
                : (float)Math.floor(this.base + (f6 - 0.5F) * 2.0F * this.amp * 0.55F * f5);
        }

        public float stageHeight(float f, float f2) {
            return Math.max(this.blockHeight(f, f2), this.water + 1.0F);
        }

        public float ground(float f, float f2, Stage stage) {
            float f3 = (float)Math.floor(f) + 0.5F;
            float f4 = (float)Math.floor(f2) + 0.5F;
            float f5 = Math.max(Math.abs(f3 - stage.x()) - stage.halfSpan() - 1.0F, 0.0F);
            float f6 = Math.max(Math.abs(f4 - stage.z()) - 3.0F, 0.0F);
            float f7 = 1.0F - MainMenuShaderRenderer.smoothstep((float)Math.sqrt(f5 * f5 + f6 * f6) / 10.0F);
            float f8 = this.blockHeight(f, f2);
            return (float)Math.floor(f8 + (stage.height() - f8) * f7 + 0.5F) + 1.0F;
        }

        public float surface(float f, float f2, Stage stage) {
            return Math.max(this.ground(f, f2, stage), this.waterTop());
        }

        public float waterTop() {
            return this.water + 1.0F;
        }
    }
}
