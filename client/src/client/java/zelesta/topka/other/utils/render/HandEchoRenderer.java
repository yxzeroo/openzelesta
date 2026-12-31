package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import java.util.OptionalDouble;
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
import net.minecraft.util.Identifier;
import org.lwjgl.system.MemoryUtil;

@Environment(EnvType.CLIENT)
public final class HandEchoRenderer {
    private static final int EFFECT_UNIFORM_BYTES = 48;
    private static final RenderPipeline POST_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder()
            .withLocation(Identifier.of("client", "hand_effects_post"))
            .withVertexShader(Identifier.of("client", "core/hand_effects_vertex"))
            .withFragmentShader(Identifier.of("client", "core/hand_effects_fragment"))
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("Uniforms", UniformType.UNIFORM_BUFFER)
            .withSampler("Sampler0")
            .withSampler("Sampler1")
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static final RenderPipeline GATE_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder()
            .withLocation(Identifier.of("client", "hand_effects_gate"))
            .withVertexShader(Identifier.of("client", "core/hand_effects_vertex"))
            .withFragmentShader(Identifier.of("client", "core/hand_effects_gate"))
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("Uniforms", UniformType.UNIFORM_BUFFER)
            .withSampler("Sampler0")
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static final int COVERAGE_DOWNSCALE = 8;
    private static final int COVERAGE_TAPS = 5;
    private static final float COVERAGE_TAP_STEP = 1.6F;
    private static final float REACH_PER_RADIUS = 6.5F;
    private static final float MIN_REACH = 8.0F;
    private static final float REACH_MARGIN = 1.5F;
    private static final int ECHO_UNIFORM_BYTES = 80;
    private static final long ECHO_RESET_NANOS = 250000000L;
    private static final RenderPipeline HISTORY_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder()
            .withLocation(Identifier.of("client", "echo_hand_history"))
            .withVertexShader(Identifier.of("client", "core/hand_effects_vertex"))
            .withFragmentShader(Identifier.of("client", "core/echo_hand_history"))
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("EchoHand", UniformType.UNIFORM_BUFFER)
            .withSampler("Sampler0")
            .withSampler("Sampler1")
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static final RenderPipeline COMPOSITE_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder()
            .withLocation(Identifier.of("client", "echo_hand_composite"))
            .withVertexShader(Identifier.of("client", "core/hand_effects_vertex"))
            .withFragmentShader(Identifier.of("client", "core/echo_hand_composite"))
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("EchoHand", UniformType.UNIFORM_BUFFER)
            .withSampler("Sampler0")
            .withSampler("Sampler1")
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static SimpleFramebuffer historyBuffer;
    private static SimpleFramebuffer nextHistoryTarget;
    private static GpuBuffer uniformBuffer;
    private static ByteBuffer uniformData;
    private static long lastEchoNanos;
    private static float echoTimeSeconds;
    private static SimpleFramebuffer maskTarget;
    private static SimpleFramebuffer coverageTarget;
    private static SimpleFramebuffer reachTarget;
    private static GpuBuffer effectUniformBuffer;
    private static GpuBuffer vertexBuffer;
    private static ByteBuffer effectUniformData;
    private static boolean renderingMask;
    private static boolean maskRendered;

    private HandEchoRenderer() {
    }

    public static boolean isRenderingMask() {
        return renderingMask;
    }

    public static void renderMask(Runnable action) {
        Framebuffer framebuffer = ensureMaskTarget();
        if (framebuffer != null && framebuffer.getColorAttachmentView() != null) {
            CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
            commandEncoder.clearColorTexture(framebuffer.getColorAttachment(), 0);
            if (framebuffer.getDepthAttachment() != null) {
                commandEncoder.clearDepthTexture(framebuffer.getDepthAttachment(), 1.0);
            }

            GpuTextureView outputColorTextureOverride = RenderSystem.outputColorTextureOverride;
            GpuTextureView outputDepthTextureOverride = RenderSystem.outputDepthTextureOverride;

            try {
                renderingMask = true;
                RenderSystem.outputColorTextureOverride = framebuffer.getColorAttachmentView();
                RenderSystem.outputDepthTextureOverride = framebuffer.getDepthAttachmentView();
                action.run();
                maskRendered = true;
            } finally {
                RenderSystem.outputColorTextureOverride = outputColorTextureOverride;
                RenderSystem.outputDepthTextureOverride = outputDepthTextureOverride;
                renderingMask = false;
            }
        }
    }

    public static boolean consumeMask() {
        boolean maskRendered2 = maskRendered;
        maskRendered = false;
        return maskRendered2;
    }

    public static void drawEcho(
        int i,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float f8,
        float f9,
        float f10,
        float f11
    ) {
        Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
        Framebuffer framebuffer2 = ensureMaskTarget();
        if (framebuffer2 != null && framebuffer2.getColorAttachmentView() != null) {
            ensureBuffers();
            ensureEchoBuffers(framebuffer.textureWidth, framebuffer.textureHeight);
            CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
            long nanoTime = System.nanoTime();
            float f12 = Math.clamp((float)(nanoTime - lastEchoNanos) / 1.0E9F, 0.0F, 0.1F);
            if (nanoTime - lastEchoNanos > ECHO_RESET_NANOS) {
                commandEncoder.clearColorTexture(historyBuffer.getColorAttachment(), 0);
                f12 = 0.016666668F;
            }

            lastEchoNanos = nanoTime;
            echoTimeSeconds = (echoTimeSeconds + f12) % 1000.0F;
            uniformData.clear();
            uniformData.putFloat(framebuffer.textureWidth).putFloat(framebuffer.textureHeight).putFloat(f12).putFloat(echoTimeSeconds);
            uniformData.putFloat((i >> 16 & 0xFF) / 255.0F)
                .putFloat((i >> 8 & 0xFF) / 255.0F)
                .putFloat((i & 0xFF) / 255.0F)
                .putFloat((i >>> 24 & 0xFF) / 255.0F);
            uniformData.putFloat((float)Math.pow(0.02, f12 / Math.max(0.01F, f2))).putFloat(f).putFloat(f3 * 0.5F).putFloat(0.0F);
            uniformData.putFloat(f4).putFloat(f5).putFloat(f6).putFloat(f7);
            uniformData.putFloat(f8).putFloat(f9).putFloat(f10).putFloat(f11);
            uniformData.flip();
            commandEncoder.writeToBuffer(uniformBuffer.slice(), uniformData);
            GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);

            try (RenderPass renderPass = commandEncoder.createRenderPass(
                    () -> "client:echo_hand_history", nextHistoryTarget.getColorAttachmentView(), OptionalInt.empty()
                )) {
                renderPass.setPipeline(HISTORY_PIPELINE);
                renderPass.setVertexBuffer(0, vertexBuffer);
                renderPass.setUniform("EchoHand", uniformBuffer);
                renderPass.bindTexture("Sampler0", historyBuffer.getColorAttachmentView(), sampler);
                renderPass.bindTexture("Sampler1", framebuffer2.getColorAttachmentView(), sampler);
                renderPass.draw(0, 3);
            }

            try (RenderPass renderPass2 = commandEncoder.createRenderPass(
                    () -> "client:echo_hand_composite",
                    framebuffer.getColorAttachmentView(),
                    OptionalInt.empty(),
                    framebuffer.getDepthAttachmentView(),
                    OptionalDouble.empty()
                )) {
                renderPass2.setPipeline(COMPOSITE_PIPELINE);
                renderPass2.setVertexBuffer(0, vertexBuffer);
                renderPass2.setUniform("EchoHand", uniformBuffer);
                renderPass2.bindTexture("Sampler0", nextHistoryTarget.getColorAttachmentView(), sampler);
                renderPass2.bindTexture("Sampler1", framebuffer2.getColorAttachmentView(), sampler);
                renderPass2.draw(0, 3);
            }

            SimpleFramebuffer simpleFramebuffer = historyBuffer;
            historyBuffer = nextHistoryTarget;
            nextHistoryTarget = simpleFramebuffer;
        }
    }

    public static void draw(int i, float f, boolean flag2, float f2, float f3) {
        Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
        Framebuffer framebuffer2 = ensureMaskTarget();
        if (framebuffer2 != null && framebuffer2.getColorAttachmentView() != null) {
            ensureBuffers();
            float f4 = Math.clamp(f2, 0.0F, 16.0F);
            CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
            GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
            GpuTextureView gpuTextureView = flag2 ? buildReachMask(commandEncoder, framebuffer2, sampler, f4) : framebuffer2.getColorAttachmentView();
            writeEffectUniforms(
                commandEncoder,
                framebuffer.textureWidth,
                framebuffer.textureHeight,
                0.0F,
                0.0F,
                (i >> 16 & 0xFF) / 255.0F,
                (i >> 8 & 0xFF) / 255.0F,
                (i & 0xFF) / 255.0F,
                1.0F,
                Math.clamp(f, 0.0F, 1.0F),
                flag2 ? 1.0F : 0.0F,
                f4,
                Math.clamp(f3, 0.0F, 4.0F)
            );

            try (RenderPass renderPass = commandEncoder.createRenderPass(
                    () -> "client:hand_effects_post",
                    framebuffer.getColorAttachmentView(),
                    OptionalInt.empty(),
                    framebuffer.getDepthAttachmentView(),
                    OptionalDouble.empty()
                )) {
                ScissorUtil.apply(renderPass);
                renderPass.setPipeline(POST_PIPELINE);
                renderPass.setVertexBuffer(0, vertexBuffer);
                renderPass.setUniform("Uniforms", effectUniformBuffer);
                renderPass.bindTexture("Sampler0", framebuffer2.getColorAttachmentView(), sampler);
                renderPass.bindTexture("Sampler1", gpuTextureView, sampler);
                renderPass.draw(0, 3);
            }
        }
    }

    private static GpuTextureView buildReachMask(CommandEncoder commandEncoder, Framebuffer framebuffer, GpuSampler gpuSampler, float f) {
        int width = Math.max(1, (framebuffer.textureWidth + 8 - 1) / 8);
        int height = Math.max(1, (framebuffer.textureHeight + 8 - 1) / 8);
        coverageTarget = ensureTarget(coverageTarget, "client_hand_effects_coverage", width, height);
        reachTarget = ensureTarget(reachTarget, "client_hand_effects_reach", width, height);
        float f2 = Math.max(f * REACH_PER_RADIUS, MIN_REACH) + REACH_MARGIN;
        float f3 = Math.min((float)framebuffer.textureWidth / width, (float)framebuffer.textureHeight / height);
        int i3 = (int)Math.ceil(f2 / f3) + 1;
        gatePass(
            commandEncoder,
            framebuffer.getColorAttachmentView(),
            coverageTarget,
            gpuSampler,
            1.0F / framebuffer.textureWidth,
            1.0F / framebuffer.textureHeight,
            COVERAGE_TAP_STEP,
            COVERAGE_TAPS,
            -3.2F
        );
        gatePass(
            commandEncoder,
            coverageTarget.getColorAttachmentView(),
            reachTarget,
            gpuSampler,
            1.0F / width,
            1.0F / height,
            2.0F,
            i3 + 1,
            0.5F - i3
        );
        return reachTarget.getColorAttachmentView();
    }

    private static void gatePass(
        CommandEncoder commandEncoder,
        GpuTextureView gpuTextureView,
        Framebuffer framebuffer,
        GpuSampler sampler,
        float f,
        float f2,
        float f3,
        int i,
        float f4
    ) {
        writeEffectUniforms(commandEncoder, f, f2, f3, i, f4, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);

        try (RenderPass renderPass = commandEncoder.createRenderPass(() -> "client:hand_effects_gate", framebuffer.getColorAttachmentView(), OptionalInt.of(0))) {
            renderPass.setPipeline(GATE_PIPELINE);
            renderPass.setVertexBuffer(0, vertexBuffer);
            renderPass.setUniform("Uniforms", effectUniformBuffer);
            renderPass.bindTexture("Sampler0", gpuTextureView, sampler);
            renderPass.draw(0, 3);
        }
    }

    private static void writeEffectUniforms(CommandEncoder commandEncoder, float... floats) {
        effectUniformData.clear();

        for (float f : floats) {
            effectUniformData.putFloat(f);
        }

        effectUniformData.flip();
        commandEncoder.writeToBuffer(effectUniformBuffer.slice(), effectUniformData);
    }

    private static SimpleFramebuffer ensureTarget(SimpleFramebuffer simpleFramebuffer, String name, int width, int height) {
        if (simpleFramebuffer == null) {
            return new SimpleFramebuffer(name, width, height, false);
        } else {
            if (simpleFramebuffer.textureWidth != width || simpleFramebuffer.textureHeight != height) {
                simpleFramebuffer.resize(width, height);
            }

            return simpleFramebuffer;
        }
    }

    private static Framebuffer ensureMaskTarget() {
        Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
        if (framebuffer != null && framebuffer.getColorAttachmentView() != null) {
            int width = framebuffer.textureWidth;
            int height = framebuffer.textureHeight;
            if (maskTarget == null) {
                maskTarget = new SimpleFramebuffer("client_hand_effects_mask", width, height, true);
            }

            if (maskTarget.textureWidth != width || maskTarget.textureHeight != height) {
                maskTarget.resize(width, height);
            }

            return maskTarget;
        } else {
            return null;
        }
    }

    private static void ensureEchoBuffers(int width, int height) {
        if (historyBuffer == null) {
            historyBuffer = new SimpleFramebuffer("client_echo_hand_history_a", width, height, false);
            nextHistoryTarget = new SimpleFramebuffer("client_echo_hand_history_b", width, height, false);
            lastEchoNanos = 0L;
        }

        if (historyBuffer.textureWidth != width || historyBuffer.textureHeight != height) {
            historyBuffer.resize(width, height);
            nextHistoryTarget.resize(width, height);
            lastEchoNanos = 0L;
        }

        if (uniformBuffer == null) {
            uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:echo_hand_uniforms", 136, 80L);
            uniformData = MemoryUtil.memAlloc(ECHO_UNIFORM_BYTES);
        }
    }

    private static void ensureBuffers() {
        if (effectUniformBuffer == null) {
            effectUniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:hand_effects_uniforms", 136, 48L);
            effectUniformData = MemoryUtil.memAlloc(EFFECT_UNIFORM_BYTES);
        }

        if (vertexBuffer == null) {
            ByteBuffer data = MemoryUtil.memAlloc(4);
            data.putInt(0);
            data.flip();
            vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:hand_effects_dummy_vertex", 32, data);
            MemoryUtil.memFree(data);
        }
    }
}
