package zelesta.topka.features.module.impl.render.cars;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Builder;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import com.mojang.blaze3d.vertex.VertexFormat.IndexType;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.NativeImage.Format;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

@Environment(EnvType.CLIENT)
public final class PipelineHelper {
    public static final int FRAME_BYTES = 1712;
    private static final int MATERIAL_BYTES = 64;
    private static final RenderPipeline DEPTH_FIRST = RenderPipeline.builder()
        .withLocation(GarageIds.id("pipeline/garage_depth_first"))
        .withVertexShader(GarageIds.id("core/garage"))
        .withFragmentShader(GarageIds.id("core/garage"))
        .withShaderDefine("DEPTH_ONLY")
        .withUniform("GarageFrame", UniformType.UNIFORM_BUFFER)
        .withUniform("GarageMaterial", UniformType.UNIFORM_BUFFER)
        .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
        .withUniform("Projection", UniformType.UNIFORM_BUFFER)
        .withSampler("BaseTex")
        .withSampler("SceneDepth")
        .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
        .withDepthWrite(true)
        .withColorWrite(false)
        .withCull(false)
        .withoutBlend()
        .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR_NORMAL, DrawMode.TRIANGLES)
        .build();
    static final RenderPipeline OPAQUE = createPipeline("opaque", false, false);
    static final RenderPipeline OPAQUE_SEEN = buildPipeline("opaque_seen", false, false, true);
    static final RenderPipeline GLASS = createPipeline("glass", true, false);
    static final RenderPipeline STUDIO_OPAQUE = createPipeline("studio_opaque", false, true);
    static final RenderPipeline STUDIO_GLASS = createPipeline("studio_glass", true, true);
    private static final Map<String, GpuModel> LOADED_MODELS = new LinkedHashMap<>();
    private static final Map<String, CompletableFuture<MountModel>> PENDING_MODELS = new LinkedHashMap<>();
    private static final Map<String, Boolean> FAILED_MODELS = new LinkedHashMap<>();
    private static final int MAX_LOADED_MODELS = 3;
    private static GpuBuffer frameUniformBuffer;
    private static ByteBuffer frameData;
    private static GpuTexture whiteTexture;
    private static GpuTexture flatNormalTexture;
    private static GpuTextureView whiteTextureView;
    private static GpuTextureView flatNormalView;
    private static GpuSampler vehicleSampler;

    private static RenderPipeline createPipeline(String text, boolean flag, boolean flag2) {
        return buildPipeline(text, flag, flag2, false);
    }

    private static RenderPipeline buildPipeline(String text, boolean flag, boolean flag2, boolean flag3) {
        Builder builder = RenderPipeline.builder()
            .withLocation(GarageIds.id("pipeline/garage_" + text))
            .withVertexShader(GarageIds.id("core/garage"))
            .withFragmentShader(GarageIds.id("core/garage"))
            .withUniform("GarageFrame", UniformType.UNIFORM_BUFFER)
            .withUniform("GarageMaterial", UniformType.UNIFORM_BUFFER)
            .withSampler("Env")
            .withSampler("BaseTex")
            .withSampler("MrTex")
            .withSampler("NormalTex")
            .withDepthTestFunction(flag3 ? DepthTestFunction.EQUAL_DEPTH_TEST : DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(!flag && !flag3)
            .withCull(false)
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR_NORMAL, DrawMode.TRIANGLES);
        if (flag2) {
            builder.withShaderDefine("STUDIO").withUniform("StudioCamera", UniformType.UNIFORM_BUFFER);
        } else {
            builder.withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                .withUniform("Fog", UniformType.UNIFORM_BUFFER)
                .withSampler("SceneDepth");
        }

        if (flag) {
            builder.withShaderDefine("GLASS_PASS").withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA);
        } else {
            builder.withoutBlend();
        }

        return builder.build();
    }

    static List<RenderPipeline> pipelines() {
        return List.of(OPAQUE, GLASS, DEPTH_FIRST, OPAQUE_SEEN);
    }

    private PipelineHelper() {
    }

    public static GpuModel acquire(String text) {
        GpuModel helper = LOADED_MODELS.get(text);
        if (helper != null) {
            LOADED_MODELS.remove(text);
            LOADED_MODELS.put(text, helper);
            return helper;
        } else if (FAILED_MODELS.containsKey(text)) {
            return null;
        } else {
            CompletableFuture<MountModel> ifAbsent = PENDING_MODELS.computeIfAbsent(text, MountModel::load);
            if (!ifAbsent.isDone()) {
                return null;
            } else {
                PENDING_MODELS.remove(text);

                try {
                    helper = new GpuModel(ifAbsent.join());
                } catch (RuntimeException exception) {
                    FAILED_MODELS.put(text, true);
                    GarageIds.LOGGER.error("Realistic Cars could not load {}", text, exception);
                    return null;
                }

                LOADED_MODELS.put(text, helper);

                while (LOADED_MODELS.size() > 3) {
                    String text2 = LOADED_MODELS.keySet().iterator().next();
                    LOADED_MODELS.remove(text2).close();
                }

                return helper;
            }
        }
    }

    private static void ensure() {
        GpuDevice device = RenderSystem.getDevice();
        if (frameUniformBuffer == null) {
            frameUniformBuffer = device.createBuffer(() -> "Realistic Cars vehicle frame", 136, 1712L);
            frameData = MemoryUtil.memAlloc(FRAME_BYTES);
        }

        if (whiteTexture == null) {
            CommandEncoder commandEncoder = device.createCommandEncoder();
            whiteTexture = device.createTexture(() -> "Realistic Cars vehicle white", 5, TextureFormat.RGBA8, 1, 1, 1, 1);
            flatNormalTexture = device.createTexture(() -> "Realistic Cars vehicle flat normal", 5, TextureFormat.RGBA8, 1, 1, 1, 1);
            ByteBuffer buf = MemoryUtil.memAlloc(4);
            buf.put((byte)-1).put((byte)-1).put((byte)-1).put((byte)-1).flip();
            commandEncoder.writeToTexture(whiteTexture, buf, Format.RGBA, 0, 0, 0, 0, 1, 1);
            buf.clear();
            buf.put((byte)-128).put((byte)-128).put((byte)-1).put((byte)-1).flip();
            commandEncoder.writeToTexture(flatNormalTexture, buf, Format.RGBA, 0, 0, 0, 0, 1, 1);
            MemoryUtil.memFree(buf);
            whiteTextureView = device.createTextureView(whiteTexture);
            flatNormalView = device.createTextureView(flatNormalTexture);
        }

        if (vehicleSampler == null) {
            int maxAnisotropy = Math.max(1, Math.min(8, device.getMaxSupportedAnisotropy()));
            vehicleSampler = device.createSampler(
                AddressMode.REPEAT, AddressMode.REPEAT, FilterMode.LINEAR, FilterMode.LINEAR, maxAnisotropy, OptionalDouble.empty()
            );
        }
    }

    private static void uploadFrame(CommandEncoder commandEncoder, Matrix4fc[] matrix4fcs, Frame helper) {
        Std140Builder std140Builder = Std140Builder.intoBuffer(frameData.clear());

        for (int i = 0; i < 24; i++) {
            std140Builder.putMat4f(matrix4fcs[i]);
        }

        std140Builder.putVec4(helper.sun.x, helper.sun.y, helper.sun.z, helper.sunStrength);
        std140Builder.putVec4(helper.sunColor.x, helper.sunColor.y, helper.sunColor.z, helper.exposure);
        std140Builder.putVec4(helper.skyTop.x, helper.skyTop.y, helper.skyTop.z, helper.build.x);
        std140Builder.putVec4(helper.skyEdge.x, helper.skyEdge.y, helper.skyEdge.z, helper.build.y);
        std140Builder.putVec4(helper.skyLevel, helper.blockLevel, helper.rain, helper.time);
        std140Builder.putVec4(helper.paint.x, helper.paint.y, helper.paint.z, helper.flake);
        std140Builder.putVec4(helper.cabin.x, helper.cabin.y, helper.cabin.z, helper.build.z);
        std140Builder.putVec4(helper.drl, helper.head, helper.tail, helper.brake);
        std140Builder.putVec4(helper.indicatorL, helper.indicatorR, helper.reverse, helper.interior);
        std140Builder.putVec4(helper.screenW, helper.screenH, helper.ssaa, helper.cockpit);
        std140Builder.putVec4(helper.openClear, helper.openSolid, helper.openOn, helper.openInside);
        commandEncoder.writeToBuffer(frameUniformBuffer.slice(), std140Builder.get());
    }

    public static void draw(
        GpuModel helper,
        Matrix4fc[] matrix4fcs,
        Frame helper2,
        MountsStudio carWorldReflections,
        GpuTextureView colorAttachment,
        GpuTextureView depthAttachment,
        GpuTextureView gpuTextureView,
        GpuBufferSlice gpuBufferSlice,
        GpuBuffer buffer
    ) {
        draw(helper, matrix4fcs, helper2, carWorldReflections, colorAttachment, depthAttachment, gpuTextureView, gpuBufferSlice, buffer, false);
    }

    public static void draw(
        GpuModel helper,
        Matrix4fc[] matrix4fcs,
        Frame helper2,
        MountsStudio carWorldReflections,
        GpuTextureView colorAttachment,
        GpuTextureView depthAttachment,
        GpuTextureView gpuTextureView,
        GpuBufferSlice slice,
        GpuBuffer buffer,
        boolean flag
    ) {
        ensure();
        GpuDevice device = RenderSystem.getDevice();
        boolean flag2 = flag
            && buffer == null
            && device.precompilePipeline(DEPTH_FIRST).isValid()
            && device.precompilePipeline(OPAQUE_SEEN).isValid();
        RenderPipeline pipeline = buffer != null ? STUDIO_OPAQUE : (flag2 ? OPAQUE_SEEN : OPAQUE);
        RenderPipeline pipeline2 = buffer != null ? STUDIO_GLASS : GLASS;
        if (device.precompilePipeline(pipeline).isValid() && device.precompilePipeline(pipeline2).isValid()) {
            CommandEncoder commandEncoder = device.createCommandEncoder();
            uploadFrame(commandEncoder, matrix4fcs, helper2);
            GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);

            try (RenderPass renderPass = commandEncoder.createRenderPass(
                    () -> "Realistic Cars vehicle", colorAttachment, OptionalInt.of(0), depthAttachment, OptionalDouble.of(1.0)
                )) {
                renderPass.setVertexBuffer(0, helper.vertexBuffer);
                renderPass.setIndexBuffer(helper.indexBuffer, IndexType.INT);
                if (flag2) {
                    renderPass.setPipeline(DEPTH_FIRST);
                    RenderSystem.bindDefaultUniforms(renderPass);
                    renderPass.setUniform("DynamicTransforms", slice);
                    renderPass.bindTexture("SceneDepth", gpuTextureView, sampler);
                    renderPass.setUniform("GarageFrame", frameUniformBuffer);

                    for (MountModel.DrawRange data : helper.opaqueDraws) {
                        MountModel.Entry material = helper.asset.materials.get(data.material());
                        renderPass.setUniform("GarageMaterial", helper.materialSlice(data.material()));
                        renderPass.bindTexture("BaseTex", helper.textureOr(material.texBase(), whiteTextureView), vehicleSampler);
                        renderPass.drawIndexed(data.baseVertex(), data.firstIndex(), data.indexCount(), 1);
                    }
                }

                for (int i = 0; i < 2; i++) {
                    List<MountModel.DrawRange> datas = i == 0 ? helper.opaqueDraws : helper.blendedDraws;
                    if (!datas.isEmpty()) {
                        renderPass.setPipeline(i == 0 ? pipeline : pipeline2);
                        if (buffer == null) {
                            RenderSystem.bindDefaultUniforms(renderPass);
                            renderPass.setUniform("DynamicTransforms", slice);
                            renderPass.bindTexture("SceneDepth", gpuTextureView, sampler);
                        } else {
                            renderPass.setUniform("StudioCamera", buffer);
                        }

                        renderPass.setUniform("GarageFrame", frameUniformBuffer);
                        renderPass.bindTexture("Env", carWorldReflections.view(), carWorldReflections.sampler());

                        for (MountModel.DrawRange data2 : datas) {
                            MountModel.Entry material2 = helper.asset.materials.get(data2.material());
                            renderPass.setUniform("GarageMaterial", helper.materialSlice(data2.material()));
                            renderPass.bindTexture("BaseTex", helper.textureOr(material2.texBase(), whiteTextureView), vehicleSampler);
                            renderPass.bindTexture("MrTex", helper.textureOr(material2.texMr(), whiteTextureView), vehicleSampler);
                            renderPass.bindTexture("NormalTex", helper.textureOr(material2.texNormal(), flatNormalView), vehicleSampler);
                            renderPass.drawIndexed(data2.baseVertex(), data2.firstIndex(), data2.indexCount(), 1);
                        }
                    }
                }
            }
        }
    }

    public static void close() {
        for (GpuModel helper : LOADED_MODELS.values()) {
            helper.close();
        }

        LOADED_MODELS.clear();
        PENDING_MODELS.clear();
        FAILED_MODELS.clear();
        if (frameUniformBuffer != null) {
            frameUniformBuffer.close();
        }

        if (frameData != null) {
            MemoryUtil.memFree(frameData);
        }

        frameUniformBuffer = null;
        frameData = null;
        if (whiteTextureView != null) {
            whiteTextureView.close();
        }

        if (flatNormalView != null) {
            flatNormalView.close();
        }

        if (whiteTexture != null) {
            whiteTexture.close();
        }

        if (flatNormalTexture != null) {
            flatNormalTexture.close();
        }

        flatNormalTexture = null;
        whiteTexture = null;
        flatNormalView = null;
        whiteTextureView = null;
        if (vehicleSampler != null) {
            vehicleSampler.close();
        }

        vehicleSampler = null;
    }

    public static Vector3f linear(int i, Vector3f vector3f) {
        return vector3f.set(
            (float)Math.pow((i >> 16 & 0xFF) / 255.0F, 2.2),
            (float)Math.pow((i >> 8 & 0xFF) / 255.0F, 2.2),
            (float)Math.pow((i & 0xFF) / 255.0F, 2.2)
        );
    }

    public static Matrix4f[] newParts() {
        Matrix4f[] matrix4fs = new Matrix4f[24];

        for (int i = 0; i < matrix4fs.length; i++) {
            matrix4fs[i] = new Matrix4f();
        }

        return matrix4fs;
    }

    public static Vector4f vec4(float f, float f2, float f3, float f4) {
        return new Vector4f(f, f2, f3, f4);
    }

    @Environment(EnvType.CLIENT)
    public static final class GpuModel {
        public final MountModel asset;
        private final GpuBuffer vertexBuffer;
        private final GpuBuffer indexBuffer;
        private final GpuBuffer materialBuffer;
        private final GpuTexture[] textures;
        private final GpuTextureView[] textureViews;
        private final int materialStride;
        private final List<MountModel.DrawRange> opaqueDraws = new ArrayList<>();
        private final List<MountModel.DrawRange> blendedDraws = new ArrayList<>();

        GpuModel(MountModel asset) {
            this.asset = asset;
            GpuDevice device = RenderSystem.getDevice();
            this.vertexBuffer = device.createBuffer(() -> "Realistic Cars vehicle vertices", 32, asset.vertices);
            this.indexBuffer = device.createBuffer(() -> "Realistic Cars vehicle indices", 64, asset.indices);
            CommandEncoder commandEncoder = device.createCommandEncoder();
            this.textures = new GpuTexture[asset.images.size()];
            this.textureViews = new GpuTextureView[asset.images.size()];

            for (int i = 0; i < this.textures.length; i++) {
                MountModel.Texture helper = asset.images.get(i);
                this.textures[i] = device.createTexture(
                    () -> "Realistic Cars vehicle texture", 5, TextureFormat.RGBA8, helper.width, helper.height, 1, helper.levels.length
                );
                int width = helper.width;
                int height = helper.height;

                for (int j = 0; j < helper.levels.length; j++) {
                    commandEncoder.writeToTexture(this.textures[i], helper.levels[j], Format.RGBA, j, 0, 0, 0, width, height);
                    width = Math.max(1, width >> 1);
                    height = Math.max(1, height >> 1);
                }

                this.textureViews[i] = device.createTextureView(this.textures[i]);
            }

            int i2 = Math.max(1, device.getUniformOffsetAlignment());
            this.materialStride = (64 + i2 - 1) / i2 * i2;
            ByteBuffer data = MemoryUtil.memAlloc(this.materialStride * asset.materials.size());
            int i3 = 0;

            try {
                while (i3 < asset.materials.size()) {
                    MountModel.Entry material = asset.materials.get(i3);
                    data.position(i3 * this.materialStride);
                    data.limit(data.position() + 64);
                    Std140Builder.intoBuffer(data.slice().order(ByteOrder.nativeOrder()))
                        .putVec4(material.base()[0], material.base()[1], material.base()[2], material.base().length > 3 ? material.base()[3] : 1.0F)
                        .putVec4(material.metal(), material.rough(), material.coat(), material.normalScale())
                        .putVec4(material.emissive()[0], material.emissive()[1], material.emissive()[2], material.gain())
                        .putVec4(material.cls(), material.tint(), material.alpha(), material.cutoff());
                    data.limit(data.capacity());
                    i3++;
                }

                data.position(0);
                this.materialBuffer = device.createBuffer(() -> "Realistic Cars vehicle materials", 128, data);
            } finally {
                MemoryUtil.memFree(data);
            }

            for (MountModel.DrawRange draw : asset.draws) {
                (asset.materials.get(draw.material()).alpha() == 2 ? this.blendedDraws : this.opaqueDraws).add(draw);
            }

            asset.releaseCpu();
        }

        void close() {
            this.vertexBuffer.close();
            this.indexBuffer.close();
            this.materialBuffer.close();

            for (GpuTextureView gpuTextureView : this.textureViews) {
                gpuTextureView.close();
            }

            for (GpuTexture gpuTexture : this.textures) {
                gpuTexture.close();
            }
        }

        private GpuBufferSlice materialSlice(int i) {
            return this.materialBuffer.slice(i * this.materialStride, 64L);
        }

        private GpuTextureView textureOr(int i, GpuTextureView gpuTextureView) {
            return i >= 0 ? this.textureViews[i] : gpuTextureView;
        }

        GpuTextureView groundView() {
            return this.textureViews[this.asset.groundTexture];
        }
    }

    @Environment(EnvType.CLIENT)
    public static final class Frame {
        public final Vector3f sun = new Vector3f(0.0F, 1.0F, 0.0F);
        public float sunStrength;
        public float skyLevel = 1.0F;
        public float blockLevel;
        public float rain;
        public float time;
        public final Vector3f sunColor = new Vector3f(1.0F);
        public final Vector3f skyTop = new Vector3f(0.3F, 0.45F, 0.8F);
        public final Vector3f skyEdge = new Vector3f(0.7F, 0.8F, 0.95F);
        public final Vector3f paint = new Vector3f(0.5F);
        public final Vector3f cabin = new Vector3f(0.42F, 0.3F, 0.78F);
        public final Vector3f build = new Vector3f(0.75F, 0.56F, 0.97F);
        public float flake = 0.5F;
        public float drl;
        public float head;
        public float tail;
        public float brake;
        public float indicatorL;
        public float indicatorR;
        public float reverse;
        public float interior;
        public float screenW = 1.0F;
        public float screenH = 1.0F;
        public float ssaa = 1.0F;
        public float openClear;
        public float openSolid;
        public float openOn;
        public float openInside;
        public float exposure = 1.0F;
        public float cockpit;
    }
}
