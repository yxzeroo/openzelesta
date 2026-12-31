package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;
import zelesta.topka.features.module.impl.render.CustomFog;

@Environment(EnvType.CLIENT)
public final class FogDomeRenderer {
    private static final int UNIFORM_BYTES = 64;
    private static final RenderPipeline NEAR_PIPELINE = RenderPipelines.register(
        createPipeline("pipeline/fog_dome", "core/shader_sky_quad", DepthTestFunction.NO_DEPTH_TEST)
    );
    private static final RenderPipeline FAR_PIPELINE = createPipeline(
        "pipeline/fog_dome_far", "core/shader_sky_far_quad", DepthTestFunction.LEQUAL_DEPTH_TEST
    );
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
    private static final Vector3f MODEL_OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private static ByteBuffer uniformData;
    private static GpuBuffer uniformBuffer;
    private static GpuBuffer vertexBuffer;

    private FogDomeRenderer() {
    }

    private static RenderPipeline createPipeline(String path, String path2, DepthTestFunction depthTestFunction) {
        return RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(Identifier.of("client", path))
            .withVertexShader(Identifier.of("client", path2))
            .withFragmentShader(Identifier.of("client", "core/fog_dome"))
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("FogDomeData", UniformType.UNIFORM_BUFFER)
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(depthTestFunction)
            .withDepthWrite(false)
            .withCull(false)
            .build();
    }

    public static void render(boolean flag) {
        CustomFog customFog = CustomFog.get();
        if (customFog != null && customFog.overridesColor() && customFog.affectSky.getValue()) {
            MinecraftClient client = MinecraftClient.getInstance();
            Framebuffer framebuffer = client.getFramebuffer();
            if (framebuffer != null && framebuffer.getColorAttachmentView() != null) {
                ensureBuffers();
                Camera camera = client.gameRenderer.getCamera();
                Vector4f vector4f = customFog.lastFogColor();
                uniformData.clear();
                uniformData.putFloat(framebuffer.textureWidth)
                    .putFloat(framebuffer.textureHeight)
                    .putFloat((float)Math.toRadians(-camera.getYaw()))
                    .putFloat((float)Math.toRadians(camera.getPitch()));
                uniformData.putFloat(client.options.getFov().getValue().floatValue())
                    .putFloat(customFog.domeZenith())
                    .putFloat(0.0F)
                    .putFloat(0.0F);
                uniformData.putFloat(vector4f.x).putFloat(vector4f.y).putFloat(vector4f.z).putFloat(0.0F);
                uniformData.putFloat(1.0F).putFloat(0.0F).putFloat(0.0F).putFloat(0.0F);
                uniformData.flip();
                CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
                commandEncoder.writeToBuffer(uniformBuffer.slice(), uniformData);
                GpuBufferSlice slice = RenderSystem.getDynamicUniforms()
                    .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

                try (RenderPass renderPass = commandEncoder.createRenderPass(
                        () -> "client:fog_dome",
                        framebuffer.getColorAttachmentView(),
                        OptionalInt.empty(),
                        framebuffer.getDepthAttachmentView(),
                        OptionalDouble.empty()
                    )) {
                    renderPass.setPipeline(flag ? FAR_PIPELINE : NEAR_PIPELINE);
                    renderPass.setVertexBuffer(0, vertexBuffer);
                    RenderSystem.bindDefaultUniforms(renderPass);
                    renderPass.setUniform("DynamicTransforms", slice);
                    renderPass.setUniform("FogDomeData", uniformBuffer);
                    renderPass.draw(0, 6);
                }
            }
        }
    }

    private static void ensureBuffers() {
        if (uniformBuffer == null) {
            uniformData = MemoryUtil.memAlloc(UNIFORM_BYTES);
            ByteBuffer data = MemoryUtil.memAlloc(4);
            data.putInt(0).flip();
            vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:fog_dome_dummy_vertex", 32, data);
            MemoryUtil.memFree(data);
            uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:fog_dome_uniform", 136, 64L);
        }
    }
}
