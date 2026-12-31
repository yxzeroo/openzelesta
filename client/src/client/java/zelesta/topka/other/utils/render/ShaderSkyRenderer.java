package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBuffer.MappedView;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Builder;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.awt.Color;
import java.nio.ByteBuffer;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;
import zelesta.topka.features.module.impl.render.CustomFog;
import zelesta.topka.features.module.impl.render.ShaderSky;

@Environment(EnvType.CLIENT)
public class ShaderSkyRenderer {
    private static final Identifier QUAD_VERTEX_SHADER_ID = Identifier.of("client", "core/shader_sky_quad");
    private static final Identifier FAR_QUAD_VERTEX_SHADER_ID = Identifier.of("client", "core/shader_sky_far_quad");
    private static final Map<RenderPipeline, RenderPipeline> FAR_PIPELINES = new IdentityHashMap<>();
    private static final Map<String, RenderPipeline> SKY_PIPELINES = Map.ofEntries(
        Map.entry("Aurora", registerSkyPipeline("aurora")),
        Map.entry("Northern Lights", registerSkyPipeline("northernlights")),
        Map.entry("Starry Sky", registerSkyPipeline("starry")),
        Map.entry("Misty Night", registerSkyPipeline("misty")),
        Map.entry("Milky Way", registerSkyPipeline("milkyway")),
        Map.entry("Starfall", registerSkyPipeline("starfall")),
        Map.entry("Deep Space", registerSkyPipeline("deepspace")),
        Map.entry("Nebula", registerSkyPipeline("nebula")),
        Map.entry("Galaxy", registerSkyPipeline("galaxy")),
        Map.entry("Star Vortex", registerSkyPipeline("vortex")),
        Map.entry("Black Hole", registerSkyPipeline("blackhole")),
        Map.entry("Saturn Rings", registerSkyPipeline("saturn")),
        Map.entry("Clouds", registerSkyPipeline("clouds")),
        Map.entry("Twilight Clouds", registerSkyPipeline("twilight")),
        Map.entry("Thunderstorm", registerSkyPipeline("thunderstorm")),
        Map.entry("Sun Corona", registerSkyPipeline("corona")),
        Map.entry("Light Pillars", registerSkyPipeline("pillars")),
        Map.entry("Neon Waves", registerSkyPipeline("neon")),
        Map.entry("Contour Lines", registerSkyPipeline("contour")),
        Map.entry("Caustics", registerSkyPipeline("caustics")),
        Map.entry("Neon Cells", registerSkyPipeline("cells")),
        Map.entry("Matrix", registerSkyPipeline("matrix")),
        Map.entry("Embers", registerSkyPipeline("embers")),
        Map.entry("Halloween", registerSkyPipeline("halloween")),
        Map.entry("Sunset", registerSkyPipeline("sunset")),
        Map.entry("Plasma", registerSkyPipeline("plasma")),
        Map.entry("Voronoi", registerSkyPipeline("voronoi")),
        Map.entry("Ocean Water", registerSkyPipeline("ocean"))
    );
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
    private static final Vector3f MODEL_OFFSET = new Vector3f(0.0F, 0.0F, 0.0F);
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private static final int UNIFORM_BYTES = 128;
    private static final int PROBE_WIDTH = 32;
    private static final int PROBE_HEIGHT = 8;
    private static final float PROBE_FOV = 12.0F;
    private static final int PROBE_DIRECTIONS = 8;
    private static final long PROBE_INTERVAL_NANOS = 15000000L;
    private static ShaderSkyRenderer shaderSkyRenderer;
    private static volatile long lastSkyRenderNanos;
    private GpuTexture probeTexture;
    private GpuTextureView probeTextureView;
    private GpuBuffer readbackBuffer;
    private GpuBuffer probeUniformBuffer;
    private boolean probePending;
    private long lastProbeNanos;
    private boolean skyDeferred;
    private boolean defersFogDome;
    private float probeYaw;
    private final Vector3f horizonColor = new Vector3f();
    private final Vector3f targetHorizonColor = new Vector3f();
    private final Vector3f horizonColorSum = new Vector3f();
    private int probeCount;
    private long lastColorBlendNanos;
    private boolean horizonColorReady;
    private final MinecraftClient minecraftClient;
    private GpuBuffer skyUniformBuffer;
    private GpuBuffer vertexBuffer;
    private ByteBuffer uniformData;
    private boolean initialized = false;
    private boolean enabled = false;
    private long startTimeMillis = System.currentTimeMillis();

    public ShaderSkyRenderer() {
        this.minecraftClient = MinecraftClient.getInstance();
        shaderSkyRenderer = this;
    }

    public static ShaderSkyRenderer getInstance() {
        if (shaderSkyRenderer == null) {
            shaderSkyRenderer = new ShaderSkyRenderer();
        }

        return shaderSkyRenderer;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (enabled) {
            this.ensureInitialized();
            this.startTimeMillis = System.currentTimeMillis();
        }
    }

    private void ensureInitialized() {
        if (!this.initialized) {
            this.uniformData = MemoryUtil.memAlloc(UNIFORM_BYTES);
            ByteBuffer data = MemoryUtil.memAlloc(4);
            data.putInt(0);
            data.flip();
            this.vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:shader_sky_dummy_vertex", 32, data);
            MemoryUtil.memFree(data);
            this.skyUniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:shader_sky_uniform", 136, 128L);
            this.probeUniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:shader_sky_probe_uniform", 136, 128L);
            this.probeTexture = RenderSystem.getDevice()
                .createTexture(() -> "client:shader_sky_horizon_probe", 10, TextureFormat.RGBA8, 32, 8, 1, 1);
            this.probeTextureView = RenderSystem.getDevice().createTextureView(this.probeTexture);
            this.readbackBuffer = RenderSystem.getDevice().createBuffer(() -> "client:shader_sky_horizon_readback", 9, 1024L);
            this.probePending = false;
            this.horizonColorSum.zero();
            this.probeCount = 0;
            this.horizonColorReady = false;
            this.initialized = true;
        }
    }

    public void renderSky(boolean flag5, boolean flag6) {
        this.skyDeferred = flag5 && ShaderSky.replacesVanilla();
        this.defersFogDome = this.skyDeferred && flag6;
        if (!this.skyDeferred) {
            this.drawSky(false);
        }
    }

    public boolean defersFogDome() {
        return this.defersFogDome;
    }

    public void renderBehindTerrain() {
        if (this.skyDeferred) {
            boolean defersFogDome = this.defersFogDome;
            this.skyDeferred = false;
            this.defersFogDome = false;
            this.drawSky(true);
            if (defersFogDome) {
                FogDomeRenderer.render(true);
            }
        }
    }

    private void drawSky(boolean flag5) {
        ShaderSky shaderSky = ShaderSky.getInstance();
        if (this.enabled && shaderSky != null && shaderSky.isEnabled()) {
            RenderPipeline renderPipeline = SKY_PIPELINES.get(shaderSky.mode.getValue());
            if (renderPipeline != null) {
                Framebuffer framebuffer = this.minecraftClient.getFramebuffer();
                if (framebuffer != null && framebuffer.getColorAttachmentView() != null) {
                    this.ensureInitialized();
                    lastSkyRenderNanos = System.nanoTime();
                    this.probeHorizon(renderPipeline, shaderSky);
                    Camera camera = this.minecraftClient.gameRenderer.getCamera();
                    this.writeUniforms(
                        this.skyUniformBuffer,
                        framebuffer.textureWidth,
                        framebuffer.textureHeight,
                        -camera.getYaw(),
                        camera.getPitch(),
                        this.minecraftClient.options.getFov().getValue().floatValue(),
                        shaderSky
                    );
                    this.drawFullscreen(
                        framebuffer.getColorAttachmentView(), framebuffer.getDepthAttachmentView(), flag5 ? behindTerrain(renderPipeline) : renderPipeline, this.skyUniformBuffer
                    );
                }
            }
        }
    }

    private void probeHorizon(RenderPipeline renderPipeline, ShaderSky shaderSky) {
        long nanoTime = System.nanoTime();
        if (!this.probePending && (!this.horizonColorReady || nanoTime - this.lastProbeNanos >= PROBE_INTERVAL_NANOS)) {
            this.lastProbeNanos = nanoTime;
            this.probePending = true;
            this.writeUniforms(this.probeUniformBuffer, 32, 8, this.probeYaw, -6.0F, PROBE_FOV, shaderSky);
            this.probeYaw = (this.probeYaw + 45.0F) % 360.0F;
            this.drawFullscreen(this.probeTextureView, null, renderPipeline, this.probeUniformBuffer);
            GpuBuffer gpuBuffer = this.readbackBuffer;
            RenderSystem.getDevice().createCommandEncoder().copyTextureToBuffer(this.probeTexture, gpuBuffer, 0L, () -> this.readHorizonColor(gpuBuffer), 0);
        }
    }

    private void readHorizonColor(GpuBuffer buffer) {
        this.probePending = false;
        if (buffer == this.readbackBuffer && !buffer.isClosed()) {
            float f = 0.0F;
            float f2 = 0.0F;
            float f3 = 0.0F;

            try (MappedView mappedView = RenderSystem.getDevice().createCommandEncoder().mapBuffer(buffer, true, false)) {
                ByteBuffer data = mappedView.data();

                for (int b = 0; b < 1024; b += 4) {
                    f += data.get(b) & 255;
                    f2 += data.get(b + 1) & 255;
                    f3 += data.get(b + 2) & 255;
                }
            }

            float f4 = 1.9148285E-6F;
            this.horizonColorSum.add(f * f4, f2 * f4, f3 * f4);
            if (++this.probeCount >= 8) {
                this.targetHorizonColor.set(this.horizonColorSum);
                this.horizonColorSum.zero();
                this.probeCount = 0;
                if (!this.horizonColorReady) {
                    this.horizonColor.set(this.targetHorizonColor);
                    this.horizonColorReady = true;
                }
            }
        }
    }

    public static Vector4f shaderFogColor(Vector4f vector4f) {
        ShaderSkyRenderer shaderSkyRenderer2 = shaderSkyRenderer;
        if (shaderSkyRenderer2 != null && shaderSkyRenderer2.horizonColorReady && ShaderSky.replacesVanilla() && System.nanoTime() - lastSkyRenderNanos <= 250000000L) {
            long nanoTime = System.nanoTime();
            float f = Math.min((float)(nanoTime - shaderSkyRenderer2.lastColorBlendNanos) / 1.0E9F, 0.5F);
            shaderSkyRenderer2.lastColorBlendNanos = nanoTime;
            shaderSkyRenderer2.horizonColor.lerp(shaderSkyRenderer2.targetHorizonColor, 1.0F - (float)Math.exp(-f / 1.5F));
            Camera camera = shaderSkyRenderer2.minecraftClient.gameRenderer.getCamera();
            if (camera.getSubmersionType() != CameraSubmersionType.NONE) {
                return vector4f;
            } else {
                return !(
                        camera.getFocusedEntity() instanceof LivingEntity entity
                            && (entity.hasStatusEffect(StatusEffects.BLINDNESS) || entity.hasStatusEffect(StatusEffects.DARKNESS))
                    )
                    ? new Vector4f(shaderSkyRenderer2.horizonColor, vector4f.w)
                    : vector4f;
            }
        } else {
            return vector4f;
        }
    }

    private void writeUniforms(GpuBuffer gpuBuffer, int i, int i2, float f, float f2, float f3, ShaderSky shaderSky) {
        float f4 = shaderSky.vanillaSky.getValue() ? 0.78F : 1.0F;
        Color color = new Color(ShaderSky.geteColor1(), true);
        Color color2 = new Color(ShaderSky.geteColor2(), true);
        boolean flag5 = shaderSky.mode.is("Starry Sky");
        this.uniformData.clear();
        this.uniformData.putFloat(i);
        this.uniformData.putFloat(i2);
        this.uniformData.putFloat((float)(System.currentTimeMillis() - this.startTimeMillis) / 1000.0F);
        this.uniformData.putFloat(f4);
        putColor(this.uniformData, color, f4);
        putColor(this.uniformData, color2, f4);
        CustomFog customFog = CustomFog.get();
        boolean flag6 = customFog != null && customFog.paintsVanilla();
        int i3 = flag6 ? customFog.getResolvedFogColor() : 0;
        this.uniformData.putFloat((i3 >> 16 & 0xFF) / 255.0F);
        this.uniformData.putFloat((i3 >> 8 & 0xFF) / 255.0F);
        this.uniformData.putFloat((i3 & 0xFF) / 255.0F);
        this.uniformData.putFloat(flag6 ? 1.0F : 0.0F);
        this.uniformData.putFloat(0.0F);
        this.uniformData.putFloat(shaderSky.speed.getValue());
        this.uniformData.putFloat(flag5 ? starryScale(shaderSky.scale.getValue()) : shaderSky.scale.getValue());
        this.uniformData.putFloat(flag5 ? 0.05F * shaderSky.intensity.getValue() : shaderSky.intensity.getValue());
        this.uniformData.putFloat(shaderSky.stars.getValue());
        this.uniformData.putFloat(shaderSky.vanillaSky.getValue() ? 1.0F : 0.0F);
        this.uniformData.putFloat(flag6 ? customFog.skyFog.getValue() : 0.0F);
        this.uniformData.putFloat(0.0F);
        this.uniformData.putFloat((float)Math.toRadians(f));
        this.uniformData.putFloat((float)Math.toRadians(f2));
        this.uniformData.putFloat(f3);
        this.uniformData.putFloat(shaderSky.starDensity.getValue());
        this.uniformData.putFloat(shaderSky.starBrightness.getValue());
        this.uniformData.putFloat(shaderSky.milkyWay.getValue());
        this.uniformData.putFloat(shaderSky.starryMoon.is("On") ? 1.0F : 0.0F);
        this.uniformData.putFloat(shaderSky.starColor.getValue() & 16777215);
        this.uniformData.flip();
        RenderSystem.getDevice().createCommandEncoder().writeToBuffer(gpuBuffer.slice(), this.uniformData);
    }

    private static void putColor(ByteBuffer byteBuffer, Color color, float f) {
        byteBuffer.putFloat(color.getRed() / 255.0F);
        byteBuffer.putFloat(color.getGreen() / 255.0F);
        byteBuffer.putFloat(color.getBlue() / 255.0F);
        byteBuffer.putFloat(color.getAlpha() / 255.0F * f);
    }

    private static Builder pipelineBuilder(String path, Identifier fragmentShader, Identifier vertexShader, DepthTestFunction depthTestFunction) {
        return RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(Identifier.of("client", path))
            .withVertexShader(vertexShader)
            .withFragmentShader(fragmentShader)
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("ShaderSkyData", UniformType.UNIFORM_BUFFER)
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(depthTestFunction)
            .withDepthWrite(false)
            .withCull(false);
    }

    private static RenderPipeline registerSkyPipeline(String text) {
        return RenderPipelines.register(
            pipelineBuilder(
                    "pipeline/shader_sky_" + text,
                    Identifier.of("client", "core/shader_sky_" + text),
                    QUAD_VERTEX_SHADER_ID,
                    DepthTestFunction.NO_DEPTH_TEST
                )
                .build()
        );
    }

    private static RenderPipeline behindTerrain(RenderPipeline renderPipeline) {
        return FAR_PIPELINES.computeIfAbsent(
            renderPipeline,
            renderPipeline2 -> pipelineBuilder(
                    renderPipeline2.getLocation().getPath() + "_far", renderPipeline2.getFragmentShader(), FAR_QUAD_VERTEX_SHADER_ID, DepthTestFunction.LEQUAL_DEPTH_TEST
                )
                .build()
        );
    }

    private static float starryScale(float f) {
        return 1.0F + (f - 0.45F) / 2.55F * 19.0F;
    }

    private void drawFullscreen(GpuTextureView colorAttachment, GpuTextureView depthAttachment, RenderPipeline pipeline, GpuBuffer buffer) {
        CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
        GpuBufferSlice slice = RenderSystem.getDynamicUniforms().write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

        try (RenderPass renderPass = commandEncoder.createRenderPass(
                () -> "client:shader_sky_pass", colorAttachment, OptionalInt.empty(), depthAttachment, OptionalDouble.empty()
            )) {
            renderPass.setPipeline(pipeline);
            renderPass.setVertexBuffer(0, this.vertexBuffer);
            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", slice);
            renderPass.setUniform("ShaderSkyData", buffer);
            renderPass.draw(0, 6);
        }
    }

    public void invalidate() {
        this.enabled = false;
        this.close();
    }

    public void close() {
        if (this.skyUniformBuffer != null) {
            this.skyUniformBuffer.close();
            this.skyUniformBuffer = null;
        }

        if (this.vertexBuffer != null) {
            this.vertexBuffer.close();
            this.vertexBuffer = null;
        }

        if (this.uniformData != null) {
            MemoryUtil.memFree(this.uniformData);
            this.uniformData = null;
        }

        if (this.probeTextureView != null) {
            this.probeTextureView.close();
            this.probeTextureView = null;
        }

        if (this.probeTexture != null) {
            this.probeTexture.close();
            this.probeTexture = null;
        }

        if (this.readbackBuffer != null) {
            this.readbackBuffer.close();
            this.readbackBuffer = null;
        }

        if (this.probeUniformBuffer != null) {
            this.probeUniformBuffer.close();
            this.probeUniformBuffer = null;
        }

        this.horizonColorReady = false;
        this.initialized = false;
    }
}
