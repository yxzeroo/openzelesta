package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Builder;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.SequencedMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.Identifier;
import zelesta.topka.features.module.impl.render.ItemChams;
import zelesta.topka.features.module.impl.render.ItemReplacer;

@Environment(EnvType.CLIENT)
public final class HandPatternRenderer {
    public static final int BATCH_ORDER = 1048576;
    private static final Identifier SHADER_ID = Identifier.of("client", "core/shader_esp_model");
    private static final String SAMPLER0 = "Sampler0";
    private static final String GLINT = "glint";
    private static final RenderPipeline TEXTURED_PIPELINE = registerPipeline("hand_pattern", DrawMode.QUADS, true);
    private static final RenderPipeline UNTEXTURED_PIPELINE = registerPipeline("hand_pattern_untextured", DrawMode.TRIANGLES, false);
    public static final RenderLayer UNTEXTURED_LAYER = RenderLayer.of(
        "client:hand_pattern_untextured", RenderSetup.builder(UNTEXTURED_PIPELINE).build()
    );
    private static final Map<Identifier, RenderLayer> TEXTURED_LAYERS = new HashMap<>();
    private static final Map<RenderLayer, Optional<RenderLayer>> PATTERN_LAYERS = new HashMap<>();
    private static final SequencedMap<RenderLayer, BufferAllocator> WORLD_BUFFERS = new LinkedHashMap<>();
    private static final Immediate IMMEDIATE = VertexConsumerProvider.immediate(WORLD_BUFFERS, new BufferAllocator(4096));
    private static boolean patternBatchActive;
    private static boolean worldPassActive;

    private HandPatternRenderer() {
    }

    public static void setPatternBatchActive(boolean patternBatchActive2) {
        patternBatchActive = patternBatchActive2;
    }

    public static void beginWorldPass() {
        worldPassActive = true;
    }

    public static void endWorldPass() {
        worldPassActive = false;
        IMMEDIATE.draw();
    }

    public static OrderedRenderCommandQueue patternQueue(OrderedRenderCommandQueue orderedRenderCommandQueue) {
        return (OrderedRenderCommandQueue)orderedRenderCommandQueue.getBatchingQueue(BATCH_ORDER);
    }

    public static VertexConsumer substitute(VertexConsumerProvider vertexConsumerProvider, RenderLayer renderLayer) {
        boolean renderingMask = HandEchoRenderer.isRenderingMask();
        if (!renderingMask && !patternBatchActive) {
            return null;
        }

        RenderPipeline renderPipeline = renderLayer.getRenderPipeline();
        if (renderPipeline != TEXTURED_PIPELINE && renderPipeline != UNTEXTURED_PIPELINE) {
            Optional<RenderLayer> ifAbsent = PATTERN_LAYERS.computeIfAbsent(renderLayer, HandPatternRenderer::resolvePatternLayer);
            if (ifAbsent.isEmpty()) {
                return DiscardingVertexConsumer.INSTANCE;
            }

            ItemChams itemChams = ItemChams.get();
            VertexConsumerProvider vertexConsumerProvider2 = vertexConsumerProvider;
            if (patternBatchActive && worldPassActive) {
                WORLD_BUFFERS.computeIfAbsent(ifAbsent.get(), renderLayer2 -> new BufferAllocator(16384));
                vertexConsumerProvider2 = IMMEDIATE;
            }

            return new PatternVertexConsumer(vertexConsumerProvider2.getBuffer(ifAbsent.get()), itemChams.patternColor(renderingMask), itemChams.patternCode());
        } else {
            return null;
        }
    }

    private static Optional<RenderLayer> resolvePatternLayer(RenderLayer renderLayer) {
        if (renderLayer == ItemReplacer.WEAPON_TRIANGLES_LAYER) {
            return Optional.of(UNTEXTURED_LAYER);
        } else {
            Identifier identifier = ModelCapture.textureOf(renderLayer);
            return identifier != null && !identifier.getPath().contains(GLINT) && renderLayer.getDrawMode() == DrawMode.QUADS
                ? Optional.of(TEXTURED_LAYERS.computeIfAbsent(identifier, HandPatternRenderer::createTexturedLayer))
                : Optional.empty();
        }
    }

    private static RenderLayer createTexturedLayer(Identifier id) {
        return RenderLayer.of("client:hand_pattern/" + id, RenderSetup.builder(TEXTURED_PIPELINE).texture(SAMPLER0, id).build());
    }

    private static RenderPipeline registerPipeline(String text, DrawMode vertexFormatMode, boolean flag2) {
        Builder builder = RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/" + text))
            .withVertexShader(SHADER_ID)
            .withFragmentShader(SHADER_ID)
            .withUniform("Globals", UniformType.UNIFORM_BUFFER)
            .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, vertexFormatMode)
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(true)
            .withCull(false);
        if (flag2) {
            builder.withSampler(SAMPLER0);
        } else {
            builder.withShaderDefine("UNTEXTURED");
        }

        return RenderPipelines.register(builder.build());
    }
}
