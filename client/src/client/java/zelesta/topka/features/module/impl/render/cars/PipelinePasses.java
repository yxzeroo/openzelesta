package zelesta.topka.features.module.impl.render.cars;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Builder;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryUtil;

@Environment(EnvType.CLIENT)
final class PipelinePasses {
    private static final int DECAL_UNIFORM_BYTES = 272;
    private static final RenderPipeline SHADOW_PIPELINE = createDecalPipeline("shadow", BlendFunction.TRANSLUCENT, "SHADOW");
    private static final RenderPipeline LIGHT_PIPELINE = createDecalPipeline(
        "light", new BlendFunction(SourceFactor.ONE, DestFactor.ONE), "LIGHT"
    );
    private static GpuBuffer decalUniformBuffer;
    private static ByteBuffer decalData;
    private static final Matrix4f INVERSE_VIEW_PROJECTION = new Matrix4f();
    private static final Matrix4f WORLD_TO_CAR = new Matrix4f();
    private static final Matrix4f view = new Matrix4f();
    private static final Matrix4f projection = new Matrix4f();
    private static boolean frameCaptured;

    private static RenderPipeline createDecalPipeline(String text, BlendFunction blendFunction, String flag2) {
        Builder builder = RenderPipeline.builder()
            .withLocation(GarageIds.id("pipeline/garage_decal_" + text))
            .withVertexShader(GarageIds.id("core/garage_composite"))
            .withFragmentShader(GarageIds.id("core/garage_decal"))
            .withShaderDefine(flag2)
            .withUniform("GarageDecal", UniformType.UNIFORM_BUFFER)
            .withSampler("SceneDepth")
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .withBlend(blendFunction)
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES);
        if (flag2.equals("SHADOW")) {
            builder.withSampler("GroundMap");
        }

        return builder.build();
    }

    private PipelinePasses() {
    }

    static void frame(Matrix4f matrix4f, Matrix4f matrix4f2) {
        view.set(matrix4f);
        projection.set(matrix4f2);
        frameCaptured = true;
    }

    static Matrix4f view() {
        return view;
    }

    static Matrix4f projection() {
        return projection;
    }

    static void render(
        WorldRenderContext worldRenderContext,
        MinecraftClient client,
        float f,
        NamesHelper.Spec spec,
        PipelineHelper.GpuModel helper,
        Vec3d vec,
        Vec3d vec2,
        PipelineHelper.Frame helper2
    ) {
        if (frameCaptured) {
            GpuDevice device = RenderSystem.getDevice();
            if (device.precompilePipeline(SHADOW_PIPELINE).isValid() && device.precompilePipeline(LIGHT_PIPELINE).isValid()) {
                Framebuffer framebuffer = client.getFramebuffer();
                if (framebuffer.getColorAttachmentView() != null && framebuffer.getDepthAttachmentView() != null) {
                    if (decalUniformBuffer == null) {
                        decalUniformBuffer = device.createBuffer(() -> "Realistic Cars decals", 136, 272L);
                        decalData = MemoryUtil.memAlloc(DECAL_UNIFORM_BYTES);
                    }

                    INVERSE_VIEW_PROJECTION.set(projection).mul(view).invert();
                    float radians = (float)Math.toRadians(-SpecHelper.yaw(f));
                    WORLD_TO_CAR.identity()
                        .scale(1.0F / SpecHelper.scale(spec))
                        .rotateY(-radians)
                        .translate((float)(vec2.x - vec.x), (float)(vec2.y - vec.y), (float)(vec2.z - vec.z));
                    Vector3f vector3f = new Vector3f(helper2.sun);
                    new Matrix4f().rotateY(-radians).transformDirection(vector3f);
                    Std140Builder std140Builder = Std140Builder.intoBuffer(decalData.clear()).putMat4f(INVERSE_VIEW_PROJECTION).putMat4f(WORLD_TO_CAR);
                    float x = spec.bike()
                        ? spec.wheels()[0].halfWidth() + 0.12F
                        : Math.min(spec.halfWidth(), spec.track() / 2.0F + spec.wheels()[0].halfWidth() + 0.03F);
                    float y = (spec.hi().z - spec.lo().z) / 2.0F * (spec.bike() ? 0.9F : 0.97F);
                    float z = (spec.hi().z + spec.lo().z) / 2.0F;
                    float f2 = Math.clamp(helper2.time / 0.62F, 0.0F, 1.0F);
                    f2 *= f2;
                    float w = Math.min(1.0F, 0.35F + 0.65F * helper2.skyLevel) * (0.5F + 0.5F * helper2.sunStrength) * f2;
                    std140Builder.putVec4(x, y, z, w);
                    std140Builder.putVec4(
                        vector3f.x, vector3f.y, vector3f.z, helper2.sunStrength * (1.0F - 0.7F * helper2.rain) * helper2.skyLevel * helper2.skyLevel * f2
                    );
                    float[] groundLo = helper.asset.groundLo;
                    float[] groundHi = helper.asset.groundHi;
                    std140Builder.putVec4(groundLo[0], groundLo[1], 1.0F / (groundHi[0] - groundLo[0]), 1.0F / (groundHi[1] - groundLo[1]));
                    int i = Math.min(2, spec.headlights().size());

                    for (int j = 0; j < 2; j++) {
                        if (j < i) {
                            NamesHelper.Headlight headlight = spec.headlights().get(j);
                            std140Builder.putVec4(headlight.position().x, headlight.position().y, headlight.position().z, helper2.head);
                            std140Builder.putVec4(headlight.direction().x, headlight.direction().y, headlight.direction().z, helper2.drl * 0.0F);
                        } else {
                            std140Builder.putVec4(0.0F, 0.0F, 0.0F, 0.0F);
                            std140Builder.putVec4(0.0F, 0.0F, 1.0F, 0.0F);
                        }
                    }

                    std140Builder.putVec4(spec.hi().z, spec.lo().z, helper2.tail, helper2.brake);
                    std140Builder.putVec4(helper2.reverse, spec.height(), 0.0F, 0.0F);
                    CommandEncoder commandEncoder = device.createCommandEncoder();
                    commandEncoder.writeToBuffer(decalUniformBuffer.slice(), std140Builder.get());

                    try (RenderPass renderPass = commandEncoder.createRenderPass(
                            () -> "Realistic Cars ground", framebuffer.getColorAttachmentView(), OptionalInt.empty()
                        )) {
                        renderPass.setPipeline(SHADOW_PIPELINE);
                        renderPass.setUniform("GarageDecal", decalUniformBuffer);
                        renderPass.bindTexture("GroundMap", helper.groundView(), RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
                        renderPass.bindTexture(
                            "SceneDepth", framebuffer.getDepthAttachmentView(), RenderSystem.getSamplerCache().get(FilterMode.NEAREST)
                        );
                        renderPass.draw(0, 3);
                        if (helper2.head > 0.01F || helper2.brake > 0.01F || helper2.reverse > 0.01F || helper2.tail > 0.01F) {
                            renderPass.setPipeline(LIGHT_PIPELINE);
                            renderPass.setUniform("GarageDecal", decalUniformBuffer);
                            renderPass.bindTexture(
                                "SceneDepth", framebuffer.getDepthAttachmentView(), RenderSystem.getSamplerCache().get(FilterMode.NEAREST)
                            );
                            renderPass.draw(0, 3);
                        }
                    }
                }
            }
        }
    }

    static void close() {
        if (decalUniformBuffer != null) {
            decalUniformBuffer.close();
        }

        if (decalData != null) {
            MemoryUtil.memFree(decalData);
        }

        decalUniformBuffer = null;
        decalData = null;
        frameCaptured = false;
    }
}
