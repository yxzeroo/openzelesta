package zelesta.topka.features.module.impl.render.cars;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Builder;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.ArrayList;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import zelesta.topka.features.module.impl.render.RealisticCars;

@Environment(EnvType.CLIENT)
public final class CompositeHelper {
    private static final float OPEN_CLEAR_OUTSIDE = 0.08F;
    private static final float OPEN_SOLID_OUTSIDE = 0.32F;
    private static final float OPEN_CLEAR_INSIDE = 0.3F;
    private static final float OPEN_SOLID_INSIDE = 0.6F;
    private static final RenderPipeline COMPOSITE_PIPELINE = createCompositePipeline("garage_composite", false);
    private static final RenderPipeline SMOOTH_COMPOSITE_PIPELINE = createCompositePipeline("garage_composite_smooth", true);
    private static long lastFrameNanos;
    private static int slowFrameCount;
    private static boolean performanceFallback;
    private static final MountsPose RENDER_POSE = new MountsPose();
    private static final MountsPose RIDER_POSE = new MountsPose();
    private static final PipelineHelper.Frame FRAME = new PipelineHelper.Frame();
    private static final MountsStudio STUDIO = new MountsStudio();
    private static final Vector3f SCRATCH_POINT = new Vector3f();
    private static SimpleFramebuffer supersampleBuffer;
    private static boolean renderingWorld;
    private static String lastError;
    private static int precompileIndex;
    private static int precompileDelay = 100;
    private static final Matrix4f FRAME_VIEW = new Matrix4f();
    private static final Matrix4f FRAME_PROJECTION = new Matrix4f();

    private static RenderPipeline createCompositePipeline(String text2, boolean flag3) {
        Builder builder = RenderPipeline.builder()
            .withLocation(GarageIds.id("pipeline/" + text2))
            .withVertexShader(GarageIds.id("core/garage_composite"))
            .withFragmentShader(GarageIds.id("core/garage_composite"))
            .withSampler("CarColor")
            .withSampler("CarDepth")
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(true)
            .withCull(false)
            .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES);
        if (flag3) {
            builder.withShaderDefine("SMOOTH");
        }

        return builder.build();
    }

    private CompositeHelper() {
    }

    public static void beginWorld() {
        renderingWorld = true;
    }

    public static void endWorld() {
        renderingWorld = false;
    }

    public static boolean isRider(PlayerEntityRenderState playerEntityRenderState) {
        MinecraftClient client = MinecraftClient.getInstance();
        return renderingWorld
            && SpecHelper.visible()
            && (SpecHelper.mounted() || SpecHelper.boarding(partialTick()) > 0.0F)
            && client.player != null
            && playerEntityRenderState.id == client.player.getId();
    }

    public static float partialTick() {
        return MinecraftClient.getInstance().getRenderTickCounter().getTickProgress(false);
    }

    private static MountsPose riderPose(float f) {
        SpecHelper.pose(RIDER_POSE, f);
        RIDER_POSE.updateParts(new Matrix4f(), SpecHelper.spec());
        return RIDER_POSE;
    }

    public static Vec3d worldPoint(float f, float f2, float f3, float deltaTicks) {
        riderPose(deltaTicks).bodyPoint(f, f2, f3, SCRATCH_POINT);
        return SpecHelper.renderPosition(deltaTicks).add(SCRATCH_POINT.x, SCRATCH_POINT.y, SCRATCH_POINT.z);
    }

    public static Vec3d riderOffset(float deltaTicks) {
        MinecraftClient client = MinecraftClient.getInstance();
        float f = client.player == null ? 1.0F : client.player.getScale();
        Vector3f seat = SpecHelper.spec().seat();
        Vec3d vec = worldPoint(seat.x, seat.y, seat.z, deltaTicks).add(0.0, -0.70406246F * f, 0.0);
        if (client.player != null) {
            vec = vec.subtract(client.player.getLerpedPos(deltaTicks));
        }

        return vec.multiply(SpecHelper.boarding(deltaTicks));
    }

    public static Vec3d cameraOffset(float deltaTicks) {
        return riderOffset(deltaTicks);
    }

    public static boolean cockpitActive() {
        MinecraftClient client = MinecraftClient.getInstance();
        return SpecHelper.mounted() && client.options.getPerspective().isFirstPerson() && client.getCameraEntity() == client.player;
    }

    public static Vec3d cockpitPosition(float deltaTicks) {
        if (SpecHelper.entering()) {
            Vector3f vector3f = SpecHelper.entryEye(deltaTicks, new Vector3f());
            return worldPoint(vector3f.x, vector3f.y, vector3f.z, deltaTicks);
        } else {
            return seatEye(deltaTicks);
        }
    }

    public static Vec3d seatEye(float deltaTicks) {
        Vector3f eye = SpecHelper.spec().eye();
        return worldPoint(eye.x, eye.y, eye.z, deltaTicks);
    }

    public static boolean inClosedCabin(PlayerEntityRenderState playerEntityRenderState) {
        return isRider(playerEntityRenderState) && SpecHelper.spec().kind() == NamesHelper.CarKind.CAR && SpecHelper.boarding(partialTick()) > 0.5F;
    }

    static void warmUp() {
        if (--precompileDelay <= 0) {
            precompileDelay = 12;
            ArrayList<RenderPipeline> renderPipelines = new ArrayList<>(PipelineHelper.pipelines());
            renderPipelines.add(COMPOSITE_PIPELINE);
            renderPipelines.add(SMOOTH_COMPOSITE_PIPELINE);
            if (precompileIndex < renderPipelines.size()) {
                RenderSystem.getDevice().precompilePipeline(renderPipelines.get(precompileIndex++));
            }
        }
    }

    public static float riderPitch(float f) {
        MountsPose carTransform = riderPose(f);
        return carTransform.groundPitch - carTransform.bodyPitch + carTransform.wheelie;
    }

    public static float riderBank(float f) {
        MountsPose carTransform = riderPose(f);
        return carTransform.groundRoll + carTransform.bodyRoll - carTransform.lean;
    }

    public static float riderForward() {
        return SpecHelper.spec().kind() == NamesHelper.CarKind.MOTORBIKE ? 0.42F : 0.0F;
    }

    static Matrix4fc modelView() {
        return RenderSystem.getModelViewMatrix();
    }

    public static void frameMatrices(Matrix4f matrix4f, Matrix4f matrix4f2) {
        FRAME_VIEW.set(matrix4f);
        FRAME_PROJECTION.set(matrix4f2);
        PipelinePasses.frame(matrix4f, matrix4f2);
    }

    public static void render(WorldRenderContext worldRenderContext) {
        renderSafely(worldRenderContext.worldState().cameraRenderState.pos, worldRenderContext);
    }

    private static void renderSafely(Vec3d vec, WorldRenderContext worldRenderContext) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (SpecHelper.visible() && client.world != null && client.player != null) {
            try {
                renderRide(worldRenderContext, client, vec);
                lastError = null;
            } catch (RuntimeException exception) {
                if (!exception.toString().equals(lastError)) {
                    lastError = exception.toString();
                    GarageIds.LOGGER.error("Realistic Cars could not render", exception);
                }
            }
        }
    }

    private static void renderRide(WorldRenderContext worldRenderContext, MinecraftClient client, Vec3d vec) {
        float deltaTicks = partialTick();
        NamesHelper.Spec spec = SpecHelper.spec();
        if (!client.options.getPerspective().isFirstPerson() || !SpecHelper.mounted() || cockpitActive()) {
            PipelineHelper.GpuModel helper = PipelineHelper.acquire(spec.id());
            if (helper != null) {
                Vec3d vec2 = SpecHelper.renderPosition(deltaTicks);
                if (!(vec2.squaredDistanceTo(vec) > 16384.0)) {
                    GpuDevice device = RenderSystem.getDevice();
                    if (device.precompilePipeline(COMPOSITE_PIPELINE).isValid() && device.precompilePipeline(SMOOTH_COMPOSITE_PIPELINE).isValid()) {
                        Framebuffer framebuffer = client.getFramebuffer();
                        if (framebuffer.getColorAttachmentView() != null && framebuffer.getDepthAttachmentView() != null) {
                            SpecHelper.pose(RENDER_POSE, deltaTicks);
                            Matrix4f matrix4f = new Matrix4f()
                                .translation((float)(vec2.x - vec.x), (float)(vec2.y - vec.y), (float)(vec2.z - vec.z));
                            RENDER_POSE.updateParts(matrix4f, spec);
                            boolean cockpitActive2 = cockpitActive();
                            float delta = cockpitActive2 ? 0.0F : cameraInsideFactor(vec2, vec, spec);
                            updateFrame(client, deltaTicks, vec2, spec, delta, cockpitActive2);
                            int ssaa = supersamplingFactor(framebuffer, cockpitActive2, device.getMaxTextureSize());
                            int width = framebuffer.textureWidth * ssaa;
                            int height = framebuffer.textureHeight * ssaa;
                            if (supersampleBuffer == null) {
                                supersampleBuffer = new SimpleFramebuffer("Realistic Cars supersampled ride", width, height, true);
                            } else if (supersampleBuffer.textureWidth != width || supersampleBuffer.textureHeight != height) {
                                supersampleBuffer.resize(width, height);
                            }

                            FRAME.screenW = 1.0F / width;
                            FRAME.screenH = 1.0F / height;
                            FRAME.ssaa = ssaa;
                            GpuBufferSlice gpuBufferSlice = RenderSystem.getDynamicUniforms()
                                .write(modelView(), new Vector4f(1.0F), new Vector3f(), new Matrix4f());
                            PipelineHelper.draw(
                                helper,
                                RENDER_POSE.parts,
                                FRAME,
                                STUDIO,
                                supersampleBuffer.getColorAttachmentView(),
                                supersampleBuffer.getDepthAttachmentView(),
                                framebuffer.getDepthAttachmentView(),
                                gpuBufferSlice,
                                null,
                                cockpitActive2 && !SpecHelper.entering()
                            );
                            CommandEncoder commandEncoder = device.createCommandEncoder();
                            GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
                            GpuSampler sampler2 = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
                            PipelinePasses.render(worldRenderContext, client, deltaTicks, spec, helper, vec2, vec, FRAME);

                            try (RenderPass renderPass = commandEncoder.createRenderPass(
                                    () -> "Realistic Cars composite",
                                    framebuffer.getColorAttachmentView(),
                                    OptionalInt.empty(),
                                    framebuffer.getDepthAttachmentView(),
                                    OptionalDouble.empty()
                                )) {
                                renderPass.setPipeline(ssaa == 1 ? SMOOTH_COMPOSITE_PIPELINE : COMPOSITE_PIPELINE);
                                renderPass.bindTexture("CarColor", supersampleBuffer.getColorAttachmentView(), sampler);
                                renderPass.bindTexture("CarDepth", supersampleBuffer.getDepthAttachmentView(), sampler2);
                                renderPass.draw(0, 3);
                            }

                            if (cockpitActive2) {
                                Accents.render(worldRenderContext, spec, RENDER_POSE, deltaTicks, RENDER_POSE.body);
                            }

                            Framebuffer framebuffer2 = worldRenderContext == null ? null : worldRenderContext.worldRenderer().getTranslucentFramebuffer();
                            if (framebuffer2 != null) {
                                framebuffer2.copyDepthFrom(framebuffer);
                            }
                        }
                    }
                }
            }
        }
    }

    private static int supersamplingFactor(Framebuffer framebuffer, boolean flag3, int i) {
        boolean flag4 = !RealisticCars.get().performance();
        if (!flag4) {
            performanceFallback = false;
        }

        boolean flag5 = framebuffer.textureWidth <= i / 2 && framebuffer.textureHeight <= i / 2;
        if (flag3 || !flag4 || framebuffer.textureWidth > 2600 || !flag5) {
            lastFrameNanos = 0L;
            slowFrameCount = 0;
            return 1;
        } else if (performanceFallback) {
            return 1;
        } else if (overBudget(System.nanoTime())) {
            performanceFallback = true;
            GarageIds.LOGGER.warn("Realistic Cars: sustained slow Quality frames, using native resolution with edge smoothing");
            return 1;
        } else {
            return 2;
        }
    }

    static boolean overBudget(long lastFrameNanos2) {
        long l2 = lastFrameNanos2 - lastFrameNanos;
        slowFrameCount = lastFrameNanos != 0L && l2 > 100000000L ? slowFrameCount + 1 : 0;
        lastFrameNanos = lastFrameNanos2;
        return slowFrameCount >= 4;
    }

    private static void updateFrame(MinecraftClient client, float tickProgress, Vec3d vec, NamesHelper.Spec spec, float delta, boolean flag3) {
        Camera camera = client.gameRenderer.getCamera();
        BlockPos ofFloored = BlockPos.ofFloored(vec.add(0.0, 1.0, 0.0));
        FRAME.skyLevel = client.world.getLightLevel(LightType.SKY, ofFloored) / 15.0F;
        FRAME.blockLevel = client.world.getLightLevel(LightType.BLOCK, ofFloored) / 15.0F;
        FRAME.rain = client.world.getRainGradient(tickProgress);
        FRAME.time = SpecHelper.time(tickProgress);
        boolean hasSkyLight = client.world.getDimension().hasSkyLight();
        float value = camera.getEnvironmentAttributeInterpolator().get(EnvironmentAttributes.SUN_ANGLE_VISUAL, tickProgress)
            * (float) (Math.PI / 180.0);
        float f = hasSkyLight
            ? MathHelper.clamp(
                camera.getEnvironmentAttributeInterpolator().get(EnvironmentAttributes.SKY_LIGHT_FACTOR_VISUAL, tickProgress), 0.0F, 1.0F
            )
            : 0.0F;
        Vector3f vector3f = new Vector3f(-MathHelper.sin(value), MathHelper.cos(value), 0.22F).normalize();
        float f2 = MathHelper.clamp(-vector3f.y * 4.0F - 0.1F, 0.0F, 1.0F);
        float sunStrength = hasSkyLight ? MathHelper.clamp(vector3f.y * 5.0F + 0.1F, 0.0F, 1.0F) : 0.0F;
        if (f2 > 0.0F && hasSkyLight) {
            FRAME.sun.set(vector3f).negate();
            FRAME.sunStrength = f2 * 0.12F;
            FRAME.sunColor.set(0.6F, 0.7F, 1.0F);
        } else {
            FRAME.sun.set(vector3f);
            FRAME.sunStrength = sunStrength;
            float delta2 = 1.0F - MathHelper.clamp(vector3f.y * 2.2F, 0.0F, 1.0F);
            FRAME.sunColor.set(1.0F, MathHelper.lerp(delta2, 0.96F, 0.62F), MathHelper.lerp(delta2, 0.9F, 0.3F));
        }

        PipelineHelper.linear(
            camera.getEnvironmentAttributeInterpolator().get(EnvironmentAttributes.SKY_COLOR_VISUAL, tickProgress), FRAME.skyTop
        );
        PipelineHelper.linear(
            camera.getEnvironmentAttributeInterpolator().get(EnvironmentAttributes.FOG_COLOR_VISUAL, tickProgress), FRAME.skyEdge
        );
        if (!hasSkyLight) {
            FRAME.skyTop.set(FRAME.skyEdge);
        }

        RealisticCars realisticCars = RealisticCars.get();
        PipelineHelper.linear(realisticCars.paintArgb(spec), FRAME.paint);
        PipelineHelper.linear(realisticCars.cabinLightArgb(), FRAME.cabin);
        int i = -4222985;
        FRAME.build.set((i >> 16 & 0xFF) / 255.0F, (i >> 8 & 0xFF) / 255.0F, (i & 0xFF) / 255.0F);
        FRAME.flake = 0.55F;
        float cockpit = flag3 ? MathHelper.clamp(SpecHelper.boarding(tickProgress), 0.0F, 1.0F) : 0.0F;
        cockpit = cockpit * cockpit * (3.0F - 2.0F * cockpit);
        FRAME.cockpit = cockpit;
        FRAME.exposure = MathHelper.lerp(cockpit, 0.62F, 1.25F);
        Headlights.apply(FRAME, realisticCars, spec, f, FRAME.skyLevel, FRAME.blockLevel, tickProgress);
        FRAME.openClear = MathHelper.lerp(delta, OPEN_CLEAR_OUTSIDE, 0.3F);
        FRAME.openSolid = MathHelper.lerp(delta, OPEN_SOLID_OUTSIDE, 0.6F);
        FRAME.openOn = flag3 && !SpecHelper.entering() ? 0.0F : 1.0F;
        FRAME.openInside = delta;
        STUDIO.update(client.world, vec, f, flag3);
    }

    private static float cameraInsideFactor(Vec3d vec, Vec3d vec2, NamesHelper.Spec spec) {
        Vec3d vec3 = vec2.subtract(vec).multiply(1.0 / SpecHelper.scale(spec));
        float value = RENDER_POSE.yaw * (float) (Math.PI / 180.0);
        float f = MathHelper.sin(value);
        float f2 = MathHelper.cos(value);
        double d = Math.abs(f2 * vec3.x + f * vec3.z);
        double d2 = -f * vec3.x + f2 * vec3.z;
        double y = vec3.y;
        double d3 = spec.bike() ? 0.32 : spec.halfWidth() * 0.88;
        double d4 = Math.max(
            d - d3,
            Math.max(Math.max(0.1 - y, y - spec.height() * 0.94), Math.max(spec.lo().z * 0.92 - d2, d2 - spec.hi().z * 0.92))
        );
        return (float)Math.clamp(-d4 / 0.25, 0.0, 1.0);
    }

    public static void close() {
        PipelineHelper.close();
        STUDIO.close();
        PipelinePasses.close();
        if (supersampleBuffer != null) {
            supersampleBuffer.delete();
        }

        supersampleBuffer = null;
        renderingWorld = false;
        lastFrameNanos = 0L;
        slowFrameCount = 0;
        performanceFallback = false;
        lastError = null;
    }
}
