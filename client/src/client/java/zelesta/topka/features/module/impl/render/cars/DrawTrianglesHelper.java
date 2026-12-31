package zelesta.topka.features.module.impl.render.cars;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

@Environment(EnvType.CLIENT)
public final class DrawTrianglesHelper {
    private static final int vertexSize = VertexFormats.POSITION_TEXTURE_COLOR_NORMAL.getVertexSize();
    private static final RenderPipeline SURFACE_PIPELINE = RenderPipeline.builder()
        .withLocation(GarageIds.id("pipeline/porsche_surface"))
        .withVertexShader(GarageIds.id("core/porsche_surface"))
        .withFragmentShader(GarageIds.id("core/porsche_surface"))
        .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
        .withUniform("Projection", UniformType.UNIFORM_BUFFER)
        .withUniform("PorscheSurface", UniformType.UNIFORM_BUFFER)
        .withSampler("SurfaceSampler")
        .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
        .withDepthWrite(true)
        .withCull(false)
        .withoutBlend()
        .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR_NORMAL, DrawMode.TRIANGLES)
        .build();
    private static GpuBuffer vertexBuffer;
    private static GpuBuffer materialBuffer;
    private static ByteBuffer vertexData;
    private static ByteBuffer materialData;

    private DrawTrianglesHelper() {
    }

    public static void draw(
        WorldRenderContext worldRenderContext,
        GpuTextureView gpuTextureView,
        GpuSampler gpuSampler,
        Matrix4f matrix4f,
        float[] floats,
        float[] floats2,
        float f,
        float f2,
        float f3
    ) {
        if (floats.length == 12 && floats2.length == 8) {
            float[] floats3 = new float[18];
            float[] floats4 = new float[12];
            int[] ints = new int[]{0, 1, 2, 0, 2, 3};

            for (int i = 0; i < 6; i++) {
                System.arraycopy(floats, ints[i] * 3, floats3, i * 3, 3);
                System.arraycopy(floats2, ints[i] * 2, floats4, i * 2, 2);
            }

            float f4 = new Vector3f(floats[3] - floats[0], floats[4] - floats[1], floats[5] - floats[2]).length();
            float f5 = new Vector3f(floats[9] - floats[0], floats[10] - floats[1], floats[11] - floats[2]).length();
            render(gpuTextureView, gpuSampler, matrix4f, floats3, floats4, f, f2, f3, f4 / Math.max(0.001F, f5));
        } else {
            throw new IllegalArgumentException("Surface needs four corners");
        }
    }

    public static void drawTriangles(
        WorldRenderContext worldRenderContext, GpuTextureView gpuTextureView, GpuSampler gpuSampler, Matrix4f matrix4f, float[] floats, float[] floats2, float f
    ) {
        render(gpuTextureView, gpuSampler, matrix4f, floats, floats2, 0.0F, f, 0.0F, 1.0F);
    }

    private static void render(
        GpuTextureView gpuTextureView, GpuSampler sampler, Matrix4f matrix, float[] floats, float[] floats2, float x, float y, float z, float w
    ) {
        if (gpuTextureView != null && floats.length != 0) {
            int count = floats.length / 3;
            if (floats.length % 9 != 0 || floats2.length != count * 2) {
                throw new IllegalArgumentException("Invalid surface triangles");
            }

            GpuDevice device = RenderSystem.getDevice();
            if (!device.precompilePipeline(SURFACE_PIPELINE).isValid()) {
                throw new IllegalStateException("Porsche surface shader failed");
            }

            Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
            if (framebuffer.getColorAttachmentView() != null && framebuffer.getDepthAttachmentView() != null) {
                ensure(count * vertexSize);
                vertexData.clear();

                for (byte b = 0; b < count; b = (byte)(b + 3)) {
                    int i = b * 3;
                    Vector3f vector3f = new Vector3f(
                            floats[i + 3] - floats[i], floats[i + 4] - floats[i + 1], floats[i + 5] - floats[i + 2]
                        )
                        .cross(floats[i + 6] - floats[i], floats[i + 7] - floats[i + 1], floats[i + 8] - floats[i + 2]);
                    if (vector3f.lengthSquared() < 1.0E-14F) {
                        vector3f.set(0.0F, 0.0F, -1.0F);
                    } else {
                        vector3f.normalize();
                    }

                    for (int j = b; j < b + 3; j++) {
                        vertexData.putFloat(floats[j * 3]).putFloat(floats[j * 3 + 1]).putFloat(floats[j * 3 + 2]);
                        vertexData.putFloat(floats2[j * 2]).putFloat(floats2[j * 2 + 1]).putInt(-1);
                        vertexData.put((byte)Math.round(vector3f.x * 127.0F))
                            .put((byte)Math.round(vector3f.y * 127.0F))
                            .put((byte)Math.round(vector3f.z * 127.0F))
                            .put((byte)0);
                    }
                }

                vertexData.flip();
                CommandEncoder commandEncoder = device.createCommandEncoder();
                commandEncoder.writeToBuffer(vertexBuffer.slice(0L, vertexData.remaining()), vertexData);
                commandEncoder.writeToBuffer(
                    materialBuffer.slice(), Std140Builder.intoBuffer(materialData.clear()).putMat4f(matrix).putVec4(x, y, z, w).get()
                );
                GpuBufferSlice slice = RenderSystem.getDynamicUniforms()
                    .write(CompositeHelper.modelView(), new Vector4f(1.0F), new Vector3f(), new Matrix4f());

                try (RenderPass renderPass = commandEncoder.createRenderPass(
                        () -> "Porsche cabin surface",
                        framebuffer.getColorAttachmentView(),
                        OptionalInt.empty(),
                        framebuffer.getDepthAttachmentView(),
                        OptionalDouble.empty()
                    )) {
                    renderPass.setPipeline(SURFACE_PIPELINE);
                    RenderSystem.bindDefaultUniforms(renderPass);
                    renderPass.setUniform("DynamicTransforms", slice);
                    renderPass.setUniform("PorscheSurface", materialBuffer);
                    renderPass.bindTexture("SurfaceSampler", gpuTextureView, sampler);
                    renderPass.setVertexBuffer(0, vertexBuffer);
                    renderPass.draw(0, count);
                }
            }
        }
    }

    private static void ensure(int i) {
        GpuDevice device = RenderSystem.getDevice();
        if (materialBuffer == null) {
            materialBuffer = device.createBuffer(() -> "Porsche surface material", 136, 80L);
            materialData = MemoryUtil.memAlloc(80);
        }

        if (vertexData == null || vertexData.capacity() < i) {
            int size = Math.max(4096, Integer.highestOneBit(Math.max(1, i - 1)) << 1);
            vertexData = vertexData == null ? MemoryUtil.memAlloc(size) : MemoryUtil.memRealloc(vertexData, size);
            if (vertexBuffer != null) {
                vertexBuffer.close();
            }

            vertexBuffer = device.createBuffer(() -> "Porsche surface triangles", 40, size);
        }
    }

    public static void close() {
        if (vertexBuffer != null) {
            vertexBuffer.close();
        }

        if (materialBuffer != null) {
            materialBuffer.close();
        }

        if (vertexData != null) {
            MemoryUtil.memFree(vertexData);
        }

        if (materialData != null) {
            MemoryUtil.memFree(materialData);
        }

        vertexBuffer = null;
        materialBuffer = null;
        vertexData = null;
        materialData = null;
    }
}
