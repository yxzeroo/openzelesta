package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.LayeringTransform;
import net.minecraft.client.render.OutputTarget;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.RenderSetup.TextureSpec;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.Identifier;
import zelesta.topka.features.module.impl.render.Chams;

@Environment(EnvType.CLIENT)
public final class ModelCapture {
    private static final Identifier SHADER_ID = Identifier.of("client", "core/shader_esp_model");
    private static final String SAMPLER0 = "Sampler0";
    private static final String TEXTURES_ATLAS_ = "textures/atlas/";
    private static final String EQUIPMENT_PATH = "/equipment/";
    private static final int SUPERSAMPLE = 2;
    private static final int MAX_TEXTURE_CACHE_SIZE = 4096;
    public static final int ARMOR_PATTERN = Chams.styleId("Liquid") | Chams.speedCode(false, 1.0F) << 16;
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/shader_esp_model"))
            .withVertexShader(SHADER_ID)
            .withFragmentShader(SHADER_ID)
            .withSampler(SAMPLER0)
            .withUniform("Globals", UniformType.UNIFORM_BUFFER)
            .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, DrawMode.QUADS)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(true)
            .withCull(false)
            .build()
    );
    private static Framebuffer captureFramebuffer;
    private static Framebuffer armorTarget;
    private static final OutputTarget MODEL_OUTPUT = new OutputTarget("client:esp_model", () -> captureFramebuffer);
    private static final OutputTarget ARMOR_OUTPUT = new OutputTarget("client:liquid_armor", () -> armorTarget);
    private static final Map<Identifier, RenderLayer> MODEL_LAYERS = new HashMap<>();
    private static final Map<Identifier, RenderLayer> ARMOR_LAYERS = new HashMap<>();
    private static final Map<RenderLayer, Optional<Identifier>> LAYER_TEXTURES = new IdentityHashMap<>();
    private static final Immediate IMMEDIATE = VertexConsumerProvider.immediate(new BufferAllocator(65536));
    private static boolean capturing;
    private static boolean armorUsed;
    private static int targetColor;
    private static int friendColor;
    private static int targetPatternCode;
    private static int friendPatternCode;

    private ModelCapture() {
    }

    public static void beginFrame() {
        armorUsed = false;
        Chams chams = Chams.getInstance();
        capturing = chams != null && chams.isEnabled() && chams.isPatternStyle() && !Chams.getAllTargets().isEmpty();
        if (capturing) {
            Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
            if (captureFramebuffer == null) {
                captureFramebuffer = new SimpleFramebuffer("zelesta esp model", framebuffer.textureWidth * 2, framebuffer.textureHeight * 2, true);
            } else if (captureFramebuffer.textureWidth != framebuffer.textureWidth * 2 || captureFramebuffer.textureHeight != framebuffer.textureHeight * 2) {
                captureFramebuffer.resize(framebuffer.textureWidth * 2, framebuffer.textureHeight * 2);
            }

            RenderSystem.getDevice()
                .createCommandEncoder()
                .clearColorAndDepthTextures(captureFramebuffer.getColorAttachment(), 0, captureFramebuffer.getDepthAttachment(), 1.0);
            targetColor = 0xFF000000 | chams.getColor();
            friendColor = 0xFF000000 | chams.friendTint.getValue();
            targetPatternCode = chams.patternCode(chams.usesRainbowPattern());
            friendPatternCode = chams.patternCode(false);
        }
    }

    public static RenderLayer armorLayer(Identifier identifier) {
        armorUsed = true;
        return ARMOR_LAYERS.computeIfAbsent(
            identifier,
            id -> RenderLayer.of(
                "client:liquid_armor/" + id,
                RenderSetup.builder(PIPELINE)
                    .texture(SAMPLER0, id)
                    .layeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
                    .outputTarget(ARMOR_OUTPUT)
                    .build()
            )
        );
    }

    public static void prepareArmorFramebuffer() {
        if (armorUsed) {
            Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
            if (armorTarget == null) {
                armorTarget = new SimpleFramebuffer("zelesta liquid armor", framebuffer.textureWidth, framebuffer.textureHeight, true);
            } else if (armorTarget.textureWidth != framebuffer.textureWidth || armorTarget.textureHeight != framebuffer.textureHeight) {
                armorTarget.resize(framebuffer.textureWidth, framebuffer.textureHeight);
            }

            RenderSystem.getDevice().createCommandEncoder().clearColorTexture(armorTarget.getColorAttachment(), 0);
            armorTarget.copyDepthFrom(framebuffer);
        }
    }

    public static Framebuffer armorFramebuffer() {
        return armorUsed ? armorTarget : null;
    }

    public static GpuTextureView view() {
        return capturing && captureFramebuffer != null ? captureFramebuffer.getColorAttachmentView() : null;
    }

    public static VertexConsumer consumerFor(RenderLayer renderLayer, int i) {
        if (!capturing) {
            return null;
        } else {
            Identifier identifier = textureOf(renderLayer);
            if (identifier != null && !identifier.getPath().startsWith(TEXTURES_ATLAS_)) {
                RenderLayer ifAbsent = MODEL_LAYERS.computeIfAbsent(identifier, ModelCapture::createModelLayer);
                Chams chams = Chams.getInstance();
                boolean flag3 = chams.friendColor.getValue() && isGreenDominant(i);
                boolean flag4 = !chams.onArmor.getValue() && identifier.getPath().contains(EQUIPMENT_PATH);
                return new PatternVertexConsumer(
                    IMMEDIATE.getBuffer(ifAbsent), flag4 ? 16777216 : (flag3 ? friendColor : targetColor), flag3 ? friendPatternCode : targetPatternCode
                );
            } else {
                return null;
            }
        }
    }

    public static void flush() {
        if (capturing) {
            IMMEDIATE.draw();
        }
    }

    static Identifier textureOf(RenderLayer renderLayer) {
        if (LAYER_TEXTURES.size() > MAX_TEXTURE_CACHE_SIZE) {
            LAYER_TEXTURES.clear();
        }

        return LAYER_TEXTURES.computeIfAbsent(renderLayer, renderLayer2 -> renderLayer2.renderSetup.textures.values().stream().findFirst().map(TextureSpec::location))
            .orElse(null);
    }

    private static RenderLayer createModelLayer(Identifier id) {
        RenderSetup renderSetup = RenderSetup.builder(PIPELINE).texture(SAMPLER0, id).outputTarget(MODEL_OUTPUT).build();
        return RenderLayer.of("client:esp_model/" + id, renderSetup);
    }

    private static boolean isGreenDominant(int i) {
        return (i >> 8 & 0xFF) > (i >> 16 & 0xFF) * 1.5F;
    }
}
