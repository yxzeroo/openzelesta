package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

@Environment(EnvType.CLIENT)
public final class GlassRipplePipeline {
    public static final int MAX_RIPPLES = 16;
    public static final String[] RING_ANIMATIONS = new String[]{"Expand", "Pulse", "Double Ring", "Implode", "Bounce", "Grow"};
    private static final int ANIMATION_PULSE = 1;
    private static final int ANIMATION_DOUBLE_RING = 2;
    private static final int ANIMATION_IMPLODE = 3;
    private static final int ANIMATION_BOUNCE = 4;
    private static final int ANIMATION_GROW = 5;
    private static final float SECOND_RING_DELAY = 0.22F;
    private static final float WIDTH_RAMP_PROGRESS = 0.3F;
    private static final float MIN_GROW_SCALE = 0.035F;
    private static final float WORLD_SPACE = 0.0F;
    private static final float SCREEN_SPACE = 1.0F;
    private static final RenderPipeline GLASS_PIPELINE = registerPipeline("glass_ripple");
    private static final RenderPipeline WATER_PIPELINE = registerPipeline("water_ripple");
    private static final RenderPipeline BUBBLE_PIPELINE = registerPipeline("hit_bubble");
    private static final RenderPipeline SHOCKWAVE_PIPELINE = registerPipeline("jump_shockwave");
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
    private static final Vector3f MODEL_OFFSET = new Vector3f(0.0F, 0.0F, 0.0F);
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private static final Matrix4f INVERSE_VIEW = new Matrix4f();
    private static final Matrix4f INVERSE_PROJECTION = new Matrix4f();
    private static final int MATRIX_BYTES = 64;
    private static final int VEC4_BYTES = 16;
    private static final int UNIFORM_BYTES = 704;
    private static final int UNIFORM_BUFFER_COUNT = 16;
    private static GpuBuffer[] uniformBuffers;
    private static int nextUniformIndex;
    private static GpuBuffer vertexBuffer;
    private static ByteBuffer uniformData;
    private static GpuTexture sceneTexture;
    private static GpuTextureView sceneTextureView;
    private static GpuTexture depthCopy;
    private static GpuTextureView depthCopyView;
    private static int copyWidth;
    private static int copyHeight;

    private GlassRipplePipeline() {
    }

    public static JumpRing jumpWave(Vec3d vec, Vec3d vec2, float radius, float thickness, float strength, float glow) {
        return new JumpRing(
            (float)(vec.x - vec2.x), (float)(vec.y - vec2.y), (float)(vec.z - vec2.z), radius, thickness, strength, glow
        );
    }

    public static Ripple groundRipple(Vec3d vec, Vec3d vec2, float maxRadius, float f, float ageSeconds) {
        return new Ripple(
            (float)(vec.x - vec2.x),
            (float)(vec.y - vec2.y),
            (float)(vec.z - vec2.z),
            maxRadius,
            maxRadius * growScale(f),
            (float)Math.pow(1.0F - f, 1.2),
            ageSeconds,
            0.0F
        );
    }

    public static Ripple bubble(Vec3d vec, Vec3d vec2, float maxRadius, float front, float amplitude, float ageSeconds, float width) {
        return new Ripple(
            (float)(vec.x - vec2.x), (float)(vec.y - vec2.y), (float)(vec.z - vec2.z), maxRadius, front, amplitude, ageSeconds, width
        );
    }

    public static Bubble splash(Vec3d vec, Vec3d vec2, float radius, float ageSeconds, float amplitude, int animation, float fade) {
        return new Bubble(
            (float)(vec.x - vec2.x), (float)(vec.y - vec2.y), (float)(vec.z - vec2.z), radius, ageSeconds, amplitude, animation, fade
        );
    }

    public static List<Ripple> screenRings(float f, float f2, float maxRadius, float f4, float f5, int i) {
        Ripple spot = screenRing(f, f2, maxRadius, f4, f5, i);
        if (i == 2 && !(f5 <= 0.22F)) {
            float f6 = (f5 - 0.22F) / 0.78F;
            return List.of(spot, screenRing(f, f2, maxRadius, f4, f6, i));
        } else {
            return List.of(spot);
        }
    }

    private static Ripple screenRing(float x, float y, float maxRadius, float f, float f2, int i) {
        float f3 = 1.0F - f2;
        float front = maxRadius * (1.0F - f3 * f3);
        float amplitude = (float)Math.pow(f3, 1.3) * Math.min(1.0F, f2 * 8.0F);
        float f4 = Math.min(1.0F, f2 / WIDTH_RAMP_PROGRESS);
        float f5 = f * f4 * f4 * (3.0F - 2.0F * f4);
        if (i == 1) {
            front = maxRadius * (1.0F - (float)Math.pow(f3, 5.0));
            amplitude = (float)Math.pow(f3, 1.6) * Math.min(1.0F, f2 * 20.0F);
            f5 *= 0.5F;
        } else if (i == ANIMATION_IMPLODE) {
            front = maxRadius * (1.0F - f2 * f2);
            amplitude = (float)Math.pow(f3, 0.8) * Math.min(1.0F, f2 * 8.0F);
            f5 = f;
        } else if (i == 4) {
            float f6 = f2 - 1.0F;
            front = maxRadius * (1.0F + 2.70158F * f6 * f6 * f6 + 1.70158F * f6 * f6);
        } else if (i == 5) {
            front = maxRadius * growScale(f2);
            return new Ripple(x, y, 0.0F, maxRadius, front, (float)Math.pow(f3, 1.3), 0.0F, front);
        }

        return new Ripple(x, y, 0.0F, maxRadius, front, amplitude, 0.0F, Math.min(f5, front * 0.5F));
    }

    private static float growScale(float f) {
        return MIN_GROW_SCALE + 0.965F * f * f * (3.0F - 2.0F * f);
    }

    public static void renderWorld(List<Ripple> spots, Look data, Matrix4f matrix4f, Matrix4f matrix4f2) {
        drawInWorld(GLASS_PIPELINE, spots, data, matrix4f, matrix4f2);
    }

    public static void renderWater(List<Bubble> spot2s, BubbleLook writeFunction, Matrix4f matrix4f, Matrix4f matrix4f2) {
        drawInWorld(WATER_PIPELINE, spot2s, writeFunction, matrix4f, matrix4f2);
    }

    public static void renderBubbles(List<Ripple> spots, JumpLook writeFunction, Matrix4f matrix4f, Matrix4f matrix4f2) {
        drawInWorld(BUBBLE_PIPELINE, spots, writeFunction, matrix4f, matrix4f2);
    }

    public static void renderJumpWaves(List<JumpRing> spot3s, int tint, Matrix4f matrix4f, Matrix4f matrix4f2) {
        drawInWorld(SHOCKWAVE_PIPELINE, spot3s, new Look(0, 0.0F, 0.0F, tint, 1.0F), matrix4f, matrix4f2);
    }

    public static void renderScreen(List<Ripple> spots, Look data) {
        INVERSE_VIEW.identity();
        INVERSE_PROJECTION.identity();
        draw(GLASS_PIPELINE, spots, data, 1.0F);
    }

    private static void drawInWorld(
        RenderPipeline renderPipeline,
        List<? extends WriteFunction> bounds,
        WriteFunction writeFunction,
        Matrix4f matrix4f,
        Matrix4f matrix4f2
    ) {
        INVERSE_VIEW.set(matrix4f).invert();
        INVERSE_PROJECTION.set(matrix4f2).invert();
        draw(renderPipeline, bounds, writeFunction, 0.0F);
    }

    private static RenderPipeline registerPipeline(String text) {
        return RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                .withLocation(Identifier.of("client", "pipeline/" + text))
                .withVertexShader(Identifier.of("client", "core/shockwave"))
                .withFragmentShader(Identifier.of("client", "core/" + text))
                .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
                .withUniform("RippleData", UniformType.UNIFORM_BUFFER)
                .withSampler("Sampler0")
                .withSampler("Sampler1")
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withDepthWrite(false)
                .withCull(false)
                .build()
        );
    }

    private static void draw(
        RenderPipeline pipeline, List<? extends WriteFunction> bounds, WriteFunction writeFunction, float f
    ) {
        if (!bounds.isEmpty()) {
            Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
            if (framebuffer != null
                && framebuffer.getColorAttachment() != null
                && framebuffer.getDepthAttachment() != null
                && framebuffer.getColorAttachmentView() != null) {
                int width = framebuffer.textureWidth;
                int height = framebuffer.textureHeight;
                if (width > 0 && height > 0) {
                    ensureInitialized();
                    ensureCopies(width, height);
                    writeUniforms(bounds, writeFunction, f, width, height);
                    GpuBuffer buffer = nextUniformBuffer();
                    CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
                    commandEncoder.copyTextureToTexture(framebuffer.getColorAttachment(), sceneTexture, 0, 0, 0, 0, 0, width, height);
                    if (f != 1.0F) {
                        commandEncoder.copyTextureToTexture(framebuffer.getDepthAttachment(), depthCopy, 0, 0, 0, 0, 0, width, height);
                    }

                    commandEncoder.writeToBuffer(buffer.slice(0L, uniformData.remaining()), uniformData);
                    GpuBufferSlice slice = RenderSystem.getDynamicUniforms()
                        .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

                    try (RenderPass renderPass = commandEncoder.createRenderPass(
                            () -> "client:glass_ripple_pass", framebuffer.getColorAttachmentView(), OptionalInt.empty()
                        )) {
                        renderPass.setPipeline(pipeline);
                        renderPass.setVertexBuffer(0, vertexBuffer);
                        renderPass.bindTexture("Sampler0", sceneTextureView, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
                        renderPass.bindTexture("Sampler1", depthCopyView, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
                        RenderSystem.bindDefaultUniforms(renderPass);
                        renderPass.setUniform("DynamicTransforms", slice);
                        renderPass.setUniform("RippleData", buffer);
                        renderPass.draw(0, 6);
                    }
                }
            }
        }
    }

    private static void writeUniforms(
        List<? extends WriteFunction> bounds, WriteFunction writeFunction, float f, int i, int i2
    ) {
        int i3 = Math.max(0, bounds.size() - 16);
        uniformData.clear();
        putMatrix(INVERSE_VIEW);
        putMatrix(INVERSE_PROJECTION);
        uniformData.putFloat(i).putFloat(i2).putFloat(bounds.size() - i3).putFloat(f);
        writeFunction.write(uniformData);

        for (int j = i3; j < bounds.size(); j++) {
            ((WriteFunction)bounds.get(j)).write(uniformData);
        }

        while (uniformData.position() < UNIFORM_BYTES) {
            uniformData.putFloat(0.0F);
        }

        uniformData.flip();
    }

    private static void putColor(ByteBuffer byteBuffer, int i, float f) {
        byteBuffer.putFloat((i >> 16 & 0xFF) / 255.0F).putFloat((i >> 8 & 0xFF) / 255.0F).putFloat((i & 0xFF) / 255.0F).putFloat(f);
    }

    private static float timeSeconds() {
        return (float)(System.currentTimeMillis() % 1000000L) / 1000.0F;
    }

    private static void putMatrix(Matrix4f matrix4f) {
        matrix4f.get(uniformData.position(), uniformData);
        uniformData.position(uniformData.position() + MATRIX_BYTES);
    }

    private static void ensureInitialized() {
        if (uniformData == null) {
            uniformData = MemoryUtil.memAlloc(UNIFORM_BYTES);
            ByteBuffer data = MemoryUtil.memAlloc(4);
            data.putInt(0).flip();
            vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:glass_ripple_dummy_vertex", 32, data);
            MemoryUtil.memFree(data);
            uniformBuffers = new GpuBuffer[16];
        }
    }

    private static GpuBuffer nextUniformBuffer() {
        GpuBuffer buffer = uniformBuffers[nextUniformIndex];
        if (buffer == null) {
            int nextUniformIndex2 = nextUniformIndex;
            buffer = RenderSystem.getDevice().createBuffer(() -> "client:glass_ripple_uniform_" + nextUniformIndex2, 136, 704L);
            uniformBuffers[nextUniformIndex] = buffer;
        }

        nextUniformIndex = (nextUniformIndex + 1) % 16;
        return buffer;
    }

    private static void ensureCopies(int width, int height) {
        if (sceneTexture == null || width != copyWidth || height != copyHeight) {
            closeCopies();
            sceneTexture = RenderSystem.getDevice()
                .createTexture(() -> "client:glass_ripple_color_copy", 5, TextureFormat.RGBA8, width, height, 1, 1);
            sceneTextureView = RenderSystem.getDevice().createTextureView(sceneTexture);
            depthCopy = RenderSystem.getDevice()
                .createTexture(() -> "client:glass_ripple_depth_copy", 5, TextureFormat.DEPTH32, width, height, 1, 1);
            depthCopyView = RenderSystem.getDevice().createTextureView(depthCopy);
            copyWidth = width;
            copyHeight = height;
        }
    }

    private static void closeCopies() {
        if (sceneTextureView != null) {
            sceneTextureView.close();
            sceneTextureView = null;
        }

        if (sceneTexture != null) {
            sceneTexture.close();
            sceneTexture = null;
        }

        if (depthCopyView != null) {
            depthCopyView.close();
            depthCopyView = null;
        }

        if (depthCopy != null) {
            depthCopy.close();
            depthCopy = null;
        }
    }

    @Environment(EnvType.CLIENT)
    public record Look(int style, float refraction, float blurPx, int tint, float tintAmount) implements WriteFunction {
        @Override
        public void write(ByteBuffer byteBuffer) {
            byteBuffer.putFloat(this.style).putFloat(this.refraction).putFloat(this.blurPx).putFloat(this.tintAmount);
            GlassRipplePipeline.putColor(byteBuffer, this.tint, 0.0F);
            byteBuffer.putFloat(GlassRipplePipeline.timeSeconds()).putFloat(0.0F).putFloat(0.0F).putFloat(0.0F);
        }
    }

    @Environment(EnvType.CLIENT)
    public record BubbleLook(float refraction, float blurPx, int tint, float tintAmount, float chromatic, int droplets)
        implements WriteFunction {
        @Override
        public void write(ByteBuffer byteBuffer) {
            byteBuffer.putFloat(this.refraction).putFloat(this.blurPx).putFloat(this.tintAmount).putFloat(0.0F);
            GlassRipplePipeline.putColor(byteBuffer, this.tint, this.chromatic);
            byteBuffer.putFloat(GlassRipplePipeline.timeSeconds()).putFloat(this.droplets).putFloat(0.0F).putFloat(0.0F);
        }
    }

    @Environment(EnvType.CLIENT)
    public record JumpLook(
        int surface, float refraction, float frostPx, int tint, float tintAmount, float wallShift, float chromatic, float rim
    ) implements WriteFunction {
        @Override
        public void write(ByteBuffer byteBuffer) {
            byteBuffer.putFloat(this.surface).putFloat(this.refraction).putFloat(this.frostPx).putFloat(this.tintAmount);
            GlassRipplePipeline.putColor(byteBuffer, this.tint, this.chromatic);
            byteBuffer.putFloat(GlassRipplePipeline.timeSeconds()).putFloat(this.wallShift).putFloat(this.rim).putFloat(0.0F);
        }
    }

    @Environment(EnvType.CLIENT)
    public record Ripple(float x, float y, float z, float maxRadius, float front, float amplitude, float ageSeconds, float width)
        implements WriteFunction {
        @Override
        public void write(ByteBuffer byteBuffer) {
            byteBuffer.putFloat(this.x).putFloat(this.y).putFloat(this.z).putFloat(this.maxRadius);
            byteBuffer.putFloat(this.front).putFloat(this.amplitude).putFloat(this.ageSeconds).putFloat(this.width);
        }
    }

    @Environment(EnvType.CLIENT)
    public record Bubble(float x, float y, float z, float radius, float ageSeconds, float amplitude, int animation, float fade)
        implements WriteFunction {
        @Override
        public void write(ByteBuffer byteBuffer) {
            byteBuffer.putFloat(this.x).putFloat(this.y).putFloat(this.z).putFloat(this.radius);
            byteBuffer.putFloat(this.ageSeconds).putFloat(this.amplitude).putFloat(this.animation).putFloat(this.fade);
        }
    }

    @Environment(EnvType.CLIENT)
    public record JumpRing(float x, float y, float z, float radius, float thickness, float strength, float glow)
        implements WriteFunction {
        @Override
        public void write(ByteBuffer byteBuffer) {
            byteBuffer.putFloat(this.x).putFloat(this.y).putFloat(this.z).putFloat(this.radius);
            byteBuffer.putFloat(this.thickness).putFloat(this.strength).putFloat(this.glow).putFloat(0.0F);
        }
    }

    @Environment(EnvType.CLIENT)
    public interface WriteFunction {
        void write(ByteBuffer byteBuffer);
    }
}
