package zelesta.topka.features.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.colors.ColorChoice;
import zelesta.topka.other.utils.colors.ColorUtil;

@ModuleInfo(
    name = "Fire Flies",
    desc = "Ambient fireflies",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class FireFlies extends Module {
    private static final RenderPipeline GLOW_PIPELINE = createGlowPipeline("fireflies_glow", DepthTestFunction.LEQUAL_DEPTH_TEST);
    static final RenderLayer BLOOM_LAYER = layer("client_fireflies_bloom", GLOW_PIPELINE, "textures/particles/firefly_bloom.png");
    private static final RenderLayer SOFT_GLOW_LAYER = createTexturedLayer("client_fireflies_soft", GLOW_PIPELINE, "textures/particles/glow.png");
    private static final int MAX_FIREFLIES = 200;
    private static final int MIN_SPAWNS_PER_TICK = 4;
    private static final int MAX_SPAWNS_PER_TICK = 24;
    private static final int TRAIL_CAPACITY = 40;
    private static final int MAX_TRAIL_SAMPLES = 128;
    private static final int SPARKS_PER_FIREFLY = 16;
    private static final float SPARK_LIFETIME = 12.0F;
    private static final float MIN_SPAWN_DISTANCE = 3.0F;
    private static final float FADE_IN_TICKS = 8.0F;
    private static final float DESPAWN_MARGIN = 8.0F;
    private static final float FADE_OUT_TICKS = 20.0F;
    private static final float BEHIND_CAMERA_MARGIN = 3.0F;
    private static final float TWO_PI = (float) (Math.PI * 2);
    private static final float MAX_RADIUS_BOOST = 14.0F;
    private static final float SPAWN_LEAD_TICKS = 10.0F;
    private static final double TELEPORT_DISTANCE_SQ = 4096.0;
    private final ColorChoice colorChoice = new ColorChoice(this, "Color", "Custom color", -11686);
    public final SliderSetting count = new SliderSetting(this, "Count", 40.0F, 5.0F, 200.0F, 1.0F);
    public final SliderSetting radius = new SliderSetting(this, "Radius", 18.0F, 6.0F, 48.0F, 1.0F);
    public final SliderSetting size = new SliderSetting(this, "Size", 0.22F, 0.05F, 1.0F, 0.01F);
    public final SliderSetting speed = new SliderSetting(this, "Speed", 1.0F, 0.2F, 3.0F, 0.1F);
    public final SliderSetting trailLength = new SliderSetting(this, "Trail length", 16.0F, 0.0F, 40.0F, 1.0F);
    public final BooleanSetting sparks = new BooleanSetting(this, "Sparks", true);
    public final BooleanSetting blink = new BooleanSetting(this, "Blink", false);
    public final BooleanSetting glow = new BooleanSetting(this, "Glow", true);
    private final List<Firefly> fireflies = new ArrayList<>();
    private final BufferAllocator bufferAllocator = new BufferAllocator(1048576);
    private final Mutable mutable = new Mutable();
    private final TrailRenderer trailRenderer = new TrailRenderer();
    private final Vector3f cameraForward = new Vector3f();
    private double animationTime;
    private double prevAnimationTime;
    private long spawnCounter;
    private boolean hasLastPlayerPos;
    private double lastPlayerX;
    private double lastPlayerY;
    private double lastPlayerZ;
    private double playerVelocityX;
    private double playerVelocityY;
    private double playerVelocityZ;
    private float currentRadius = 18.0F;

    private static RenderPipeline createGlowPipeline(String text, DepthTestFunction depthTestFunction) {
        return RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
                .withLocation(Identifier.of("client", "pipeline/" + text))
                .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
                .withBlend(BlendFunction.LIGHTNING)
                .withDepthTestFunction(depthTestFunction)
                .withDepthWrite(false)
                .withCull(false)
                .build()
        );
    }

    public FireFlies() {
        this.colorChoice.mode.alias("Firefly", "Theme").alias("Palette", "Rainbow");
    }

    static RenderLayer layer(String name, RenderPipeline renderPipeline, String path) {
        return RenderLayer.of(
            name, RenderSetup.builder(renderPipeline).texture("Sampler0", Identifier.of("client", path)).expectedBufferSize(32768).build()
        );
    }

    private static RenderLayer createTexturedLayer(String name, RenderPipeline renderPipeline, String path) {
        return RenderLayer.of(
            name,
            RenderSetup.builder(renderPipeline).texture("Sampler0", Identifier.of("client", path)).translucent().expectedBufferSize(131072).build()
        );
    }

    @Override
    protected void onDisable() {
        super.onDisable();
        this.reset();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.reset();
    }

    private void reset() {
        this.fireflies.clear();
        this.animationTime = this.prevAnimationTime = 0.0;
        this.hasLastPlayerPos = false;
        this.playerVelocityX = this.playerVelocityY = this.playerVelocityZ = 0.0;
        this.currentRadius = this.radius.getValue();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player != null && mc.world != null) {
            float speed = this.speed.getValue();
            this.prevAnimationTime = this.animationTime;
            this.animationTime += 0.05 * speed;
            double getX = mc.player.getX();
            double getY = mc.player.getY();
            double getZ = mc.player.getZ();
            if (this.hasLastPlayerPos) {
                double d4 = getX - this.lastPlayerX;
                double d5 = getY - this.lastPlayerY;
                double d6 = getZ - this.lastPlayerZ;
                if (d4 * d4 + d5 * d5 + d6 * d6 > TELEPORT_DISTANCE_SQ) {
                    this.fireflies.clear();
                    this.playerVelocityX = this.playerVelocityY = this.playerVelocityZ = 0.0;
                } else {
                    this.playerVelocityX = this.playerVelocityX * 0.5 + d4 * 0.5;
                    this.playerVelocityY = this.playerVelocityY * 0.5 + d5 * 0.5;
                    this.playerVelocityZ = this.playerVelocityZ * 0.5 + d6 * 0.5;
                }
            } else {
                this.hasLastPlayerPos = true;
                this.playerVelocityX = this.playerVelocityY = this.playerVelocityZ = 0.0;
            }

            this.lastPlayerX = getX;
            this.lastPlayerY = getY;
            this.lastPlayerZ = getZ;
            float f2 = (float)Math.sqrt(this.playerVelocityX * this.playerVelocityX + this.playerVelocityY * this.playerVelocityY + this.playerVelocityZ * this.playerVelocityZ);
            float radius = this.radius.getValue();
            float f4 = radius + Math.min(f2 * 12.0F, MAX_RADIUS_BOOST);
            this.currentRadius = this.currentRadius + (f4 - this.currentRadius) * 0.15F;
            int i = Math.round(this.count.getValue());
            float currentRadius = this.currentRadius;
            float f6 = currentRadius + 8.0F;
            float f7 = f6 * f6;
            int i2 = Math.round(this.trailLength.getValue());
            double d7 = getY + 1.5;
            ThreadLocalRandom current = ThreadLocalRandom.current();
            Iterator<Firefly> iterator = this.fireflies.iterator();

            while (iterator.hasNext()) {
                Firefly helper = iterator.next();
                helper.age += speed;
                double d8 = helper.x - getX;
                double d9 = helper.y - d7;
                double d10 = helper.z - getZ;
                if (!(helper.age >= helper.lifetime)
                    && !(d8 * d8 + d9 * d9 + d10 * d10 > f7)
                    && this.fireflies.size() <= i) {
                    helper.update(this, current, speed, i2, currentRadius, getX, getY, getZ);
                } else {
                    iterator.remove();
                }
            }

            int i3 = i - this.fireflies.size();
            if (i3 > 0) {
                int i4 = Math.min(i3, MathHelper.clamp((int)Math.ceil(i3 * 0.3F), 4, 24));

                for (int j = 0; j < i4; j++) {
                    this.spawnFirefly(current, currentRadius, f2);
                }
            }
        }
    }

    private void spawnFirefly(ThreadLocalRandom threadLocalRandom, float f, float f2) {
        double getX = mc.player.getX();
        double getY = mc.player.getY();
        double getZ = mc.player.getZ();
        double d4 = 0.0;
        if (f2 > 0.12F) {
            double d5 = f * 0.7;
            double d6 = f2 * SPAWN_LEAD_TICKS;
            d4 = d6 > d5 ? d5 / d6 : 1.0;
        }

        double d7 = this.playerVelocityX * 10.0 * d4;
        double d8 = this.playerVelocityY * 10.0 * d4;
        double d9 = this.playerVelocityZ * 10.0 * d4;
        double d10 = f2 > 0.25F ? -Math.max(1.5, f * 0.28) : -0.6;
        double d11 = f2 > 0.25F ? Math.max(4.5, f * 0.36) : 4.2;

        for (int i = 0; i < 8; i++) {
            boolean flag2 = f2 > 0.12F && threadLocalRandom.nextFloat() < 0.7F;
            double d12 = flag2 ? getX + d7 : getX;
            double d13 = flag2 ? getY + d8 : getY;
            double d14 = flag2 ? getZ + d9 : getZ;
            double d15 = threadLocalRandom.nextDouble() * Math.PI * 2.0;
            double d16 = f2 > 0.25F ? 1.5 : 3.0;
            double d17 = d16 + Math.sqrt(threadLocalRandom.nextDouble()) * Math.max(1.0, f - d16);
            double prevX = d12 + Math.cos(d15) * d17;
            double prevZ = d14 + Math.sin(d15) * d17;
            double prevY = d13 + threadLocalRandom.nextDouble(d10, d11);
            if (mc.world.isChunkLoaded(MathHelper.floor(prevX) >> 4, MathHelper.floor(prevZ) >> 4)
                && !this.isSolidBlock(prevX, prevY, prevZ)) {
                this.fireflies.add(new Firefly(prevX, prevY, prevZ, this.spawnCounter++ * 170L, threadLocalRandom));
                return;
            }
        }
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (mc.player != null && mc.world != null && !this.fireflies.isEmpty()) {
            float tickDelta = event.getTickDelta();
            float f = this.size.getValue();
            float currentRadius = this.currentRadius;
            float f3 = currentRadius * 0.72F;
            float f4 = Math.max(1.0F, currentRadius + 8.0F - f3);
            float f5 = (float)MathHelper.lerp((double)tickDelta, this.prevAnimationTime, this.animationTime);
            int i = Math.round(this.trailLength.getValue());
            boolean blink = this.blink.getValue();
            boolean glow = this.glow.getValue();
            boolean sparks = this.sparks.getValue();
            Camera camera = mc.gameRenderer.getCamera();
            Vec3d cameraPos = camera.getCameraPos();
            Vec3d negate = cameraPos.negate();
            Quaternionf rotation = camera.getRotation();
            this.trailRenderer.updateBillboardAxes(rotation);
            rotation.transform(0.0F, 0.0F, -1.0F, this.cameraForward);
            Matrix4f positionMatrix = event.getMatrixStack().peek().getPositionMatrix();
            Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
            VertexConsumer buffer = immediate.getBuffer(SOFT_GLOW_LAYER);

            for (Firefly helper : this.fireflies) {
                double d = MathHelper.lerp((double)tickDelta, helper.prevX, helper.x) - cameraPos.x;
                double d2 = MathHelper.lerp((double)tickDelta, helper.prevY, helper.y) - cameraPos.y;
                double d3 = MathHelper.lerp((double)tickDelta, helper.prevZ, helper.z) - cameraPos.z;
                if (!(d * this.cameraForward.x + d2 * this.cameraForward.y + d3 * this.cameraForward.z < -3.0)) {
                    float f6 = helper.age + tickDelta * this.speed.getValue();
                    float f7 = Math.min(1.0F, Math.min(f6 / 8.0F, (helper.lifetime - f6) / FADE_OUT_TICKS));
                    if (!(f7 <= 0.0F)) {
                        float f8 = (float)Math.sqrt(d * d + d2 * d2 + d3 * d3);
                        float f9 = f7 * (1.0F - MathHelper.clamp((f8 - f3) / f4, 0.0F, 1.0F));
                        if (!(f9 <= 0.01F)) {
                            float f10 = blink ? blinkBrightness(f5 * helper.blinkRate + helper.wobblePhase, helper.blinkDuty) : 1.0F;
                            float f11 = f9 * f10;
                            if (!(f11 <= 0.004F)) {
                                int i2 = this.colorChoice.get(helper.colorOffset);
                                if (sparks) {
                                    this.drawSparks(buffer, positionMatrix, helper, cameraPos, tickDelta, f, f9, i2);
                                }

                                float scaledSize = helper.scaledSize(f);
                                if (i >= 2 && helper.trailSize >= 2) {
                                    this.trailRenderer
                                        .drawTrail(
                                            buffer,
                                            positionMatrix,
                                            helper,
                                            negate,
                                            1.0F,
                                            1.0F,
                                            tickDelta,
                                            d,
                                            d2,
                                            d3,
                                            f8,
                                            scaledSize,
                                            f9,
                                            f10,
                                            i,
                                            glow,
                                            i2
                                        );
                                }

                                this.trailRenderer
                                    .drawHalo(buffer, positionMatrix, d, d2, d3, scaledSize * (0.88F + 0.12F * f11), i2, f11, glow);
                            }
                        }
                    }
                }
            }

            immediate.draw();
        }
    }

    private void drawSparks(
        VertexConsumer vertexConsumer, Matrix4f matrix4f, Firefly helper, Vec3d vec, float f, float f2, float f3, int i
    ) {
        float f4 = 0.014F + f2 * 0.055F;

        for (int j = 0; j < 16; j++) {
            if (!(helper.sparkAges[j] < 0.0F)) {
                float f5 = helper.sparkAges[j] + f;
                if (!(f5 >= 12.0F)) {
                    float f6 = f5 / 12.0F;
                    float f7 = f3 * (1.0F - f6 * f6 * f6) * 0.75F;
                    if (!(f7 <= 0.004F)) {
                        int i2 = j * 3;
                        double d = helper.sparkPositions[i2] + helper.sparkVelocities[i2] * f - vec.x;
                        double d2 = helper.sparkPositions[i2 + 1] + helper.sparkVelocities[i2 + 1] * f - vec.y;
                        double d3 = helper.sparkPositions[i2 + 2] + helper.sparkVelocities[i2 + 2] * f - vec.z;
                        int i3 = ColorUtil.overCol(-1, i, f6);
                        this.trailRenderer
                            .drawBillboard(vertexConsumer, matrix4f, d, d2, d3, f4 * (1.0F - 0.5F * f6), ColorUtil.replAlpha(i3, f7));
                    }
                }
            }
        }
    }

    private static float blinkBrightness(float value9, float f) {
        float f2 = value9 - MathHelper.floor(value9);
        if (f2 >= f) {
            float f3 = 1.0F - (f2 - f) / (1.0F - f);
            return 0.08F + 0.12F * f3 * f3;
        } else {
            float f4 = MathHelper.sin(f2 / f * (float) Math.PI);
            return 0.2F + 0.8F * f4 * f4;
        }
    }

    private boolean isSolidBlock(double x, double y, double z) {
        this.mutable.set(x, y, z);
        return mc.world.getBlockState(this.mutable).isFullCube(mc.world, this.mutable);
    }

    static void beam(
        VertexConsumer vertexConsumer,
        Matrix4f matrix,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float f8,
        int argb,
        int argb2
    ) {
        float f9 = (f + f4) * 0.5F;
        float f10 = (f2 + f5) * 0.5F;
        float f11 = (f3 + f6) * 0.5F;
        float f12 = f4 - f;
        float f13 = f5 - f2;
        float f14 = f6 - f3;
        float f15 = f13 * f11 - f14 * f10;
        float f16 = f14 * f9 - f12 * f11;
        float f17 = f12 * f10 - f13 * f9;
        float f18 = (float)Math.sqrt(f15 * f15 + f16 * f16 + f17 * f17);
        if (!(f18 < 1.0E-5F)) {
            f15 /= f18;
            f16 /= f18;
            f17 /= f18;
            vertexConsumer.vertex(matrix, f - f15 * f7, f2 - f16 * f7, f3 - f17 * f7).texture(0.5F, 0.0F).color(argb);
            vertexConsumer.vertex(matrix, f + f15 * f7, f2 + f16 * f7, f3 + f17 * f7).texture(0.5F, 1.0F).color(argb);
            vertexConsumer.vertex(matrix, f4 + f15 * f8, f5 + f16 * f8, f6 + f17 * f8).texture(0.5F, 1.0F).color(argb2);
            vertexConsumer.vertex(matrix, f4 - f15 * f8, f5 - f16 * f8, f6 - f17 * f8).texture(0.5F, 0.0F).color(argb2);
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class Firefly {
        private final double[] trailPositions = new double[120];
        private final double[] sparkPositions = new double[48];
        private final double[] sparkVelocities = new double[48];
        private final float[] sparkAges = new float[16];
        private final long colorOffset;
        private final float lifetime;
        private final float cruiseSpeed;
        private final float turnRate;
        private final float wobblePhase;
        private final float blinkRate;
        private final float blinkDuty;
        private final float sizeScale;
        private double x;
        private double y;
        private double z;
        private double prevX;
        private double prevY;
        private double prevZ;
        private float heading;
        private float targetHeading;
        private float speed;
        private float targetSpeed;
        private float verticalSpeed;
        private float retargetTimer;
        private float age;
        private int trailStart;
        private int trailSize;
        private int nextSpark;

        private Firefly(double prevX, double prevY, double prevZ, long colorOffset, ThreadLocalRandom threadLocalRandom) {
            this.x = this.prevX = prevX;
            this.y = this.prevY = prevY;
            this.z = this.prevZ = prevZ;
            this.colorOffset = colorOffset;
            this.lifetime = 140.0F + threadLocalRandom.nextFloat() * 200.0F;
            this.cruiseSpeed = 0.06F + threadLocalRandom.nextFloat() * 0.06F;
            this.turnRate = 0.06F + threadLocalRandom.nextFloat() * 0.05F;
            this.wobblePhase = threadLocalRandom.nextFloat() * (float) (Math.PI * 2);
            this.blinkRate = 0.35F + threadLocalRandom.nextFloat() * 0.75F;
            this.blinkDuty = 0.35F + threadLocalRandom.nextFloat() * 0.35F;
            this.sizeScale = 0.8F + threadLocalRandom.nextFloat() * 0.4F;
            this.heading = this.targetHeading = threadLocalRandom.nextFloat() * (float) (Math.PI * 2);
            this.speed = this.targetSpeed = this.cruiseSpeed;
            this.verticalSpeed = (threadLocalRandom.nextFloat() - 0.4F) * 0.06F;
            this.retargetTimer = 6.0F + threadLocalRandom.nextFloat() * 12.0F;
            Arrays.fill(this.sparkAges, -1.0F);
        }

        private float scaledSize(float f) {
            return (0.045F + f * 0.42F) * this.sizeScale;
        }

        private void update(
            FireFlies fireFlies, ThreadLocalRandom threadLocalRandom, float f, int i, float f2, double d, double d2, double d3
        ) {
            this.retargetTimer -= f;
            if (this.retargetTimer <= 0.0F) {
                this.retarget(threadLocalRandom, f2, this.x - d, this.y - d2, this.z - d3);
            }

            float f3 = MathHelper.wrapDegrees((this.targetHeading - this.heading) * (180.0F / (float)Math.PI)) * (float) (Math.PI / 180.0);
            this.heading = this.heading + f3 * Math.min(1.0F, this.turnRate * f);
            this.speed = this.speed + (this.targetSpeed - this.speed) * Math.min(1.0F, 0.08F * f);
            this.verticalSpeed *= 0.97F;
            double d4 = this.speed * f;
            double d5 = MathHelper.cos(this.heading) * d4;
            double d6 = MathHelper.sin(this.heading) * d4;
            double d7 = (this.verticalSpeed + MathHelper.sin(this.age * 0.21F + this.wobblePhase) * 0.011F) * f;
            this.prevX = this.x;
            this.prevY = this.y;
            this.prevZ = this.z;
            if (fireFlies.isSolidBlock(this.x + d5, this.y, this.z)) {
                this.heading = (float) Math.PI - this.heading;
                this.targetHeading = this.heading;
            } else {
                this.x += d5;
            }

            if (fireFlies.isSolidBlock(this.x, this.y, this.z + d6)) {
                this.heading = -this.heading;
                this.targetHeading = this.heading;
            } else {
                this.z += d6;
            }

            if (fireFlies.isSolidBlock(this.x, this.y + d7, this.z)) {
                this.verticalSpeed = d7 < 0.0 ? 0.03F : -0.03F;
            } else {
                this.y += d7;
            }

            this.updateSparks(threadLocalRandom, f, d5, d6, fireFlies.sparks.getValue());
            this.recordTrail(i);
        }

        private void retarget(ThreadLocalRandom threadLocalRandom, float f, double d, double d2, double d3) {
            this.retargetTimer = 6.0F + threadLocalRandom.nextFloat() * 12.0F;
            if (d * d + d3 * d3 > f * f * 0.8) {
                this.targetHeading = (float)Math.atan2(-d3, -d) + (threadLocalRandom.nextFloat() - 0.5F) * 1.6F;
            } else {
                this.targetHeading = this.heading + (threadLocalRandom.nextFloat() - 0.5F) * 3.2F;
            }

            this.targetSpeed = this.cruiseSpeed * (0.6F + threadLocalRandom.nextFloat() * 0.9F);
            float f2 = d2 < 0.0 ? 0.03F : (d2 > 3.5 ? -0.03F : 0.0F);
            this.verticalSpeed = f2 + (threadLocalRandom.nextFloat() - 0.5F) * 0.05F;
        }

        private void updateSparks(ThreadLocalRandom threadLocalRandom, float f, double d, double d2, boolean flag2) {
            for (int i = 0; i < 16; i++) {
                if (!(this.sparkAges[i] < 0.0F)) {
                    int i2 = i * 3;
                    this.sparkPositions[i2] += this.sparkVelocities[i2];
                    this.sparkPositions[i2 + 1] += this.sparkVelocities[i2 + 1];
                    this.sparkPositions[i2 + 2] += this.sparkVelocities[i2 + 2];
                    this.sparkVelocities[i2] *= 0.82;
                    this.sparkVelocities[i2 + 1] = this.sparkVelocities[i2 + 1] * 0.82 - 6.0E-4;
                    this.sparkVelocities[i2 + 2] *= 0.82;
                    this.sparkAges[i]++;
                    if (this.sparkAges[i] >= 12.0F) {
                        this.sparkAges[i] = -1.0F;
                    }
                }
            }

            if (flag2 && !(threadLocalRandom.nextFloat() >= 0.7F * f)) {
                int nextSpark = this.nextSpark;
                this.nextSpark = (this.nextSpark + 1) % 16;
                int i4 = nextSpark * 3;
                this.sparkPositions[i4] = this.prevX;
                this.sparkPositions[i4 + 1] = this.prevY;
                this.sparkPositions[i4 + 2] = this.prevZ;
                double d3 = 0.006 + threadLocalRandom.nextDouble() * 0.018;
                double d4 = threadLocalRandom.nextDouble() * Math.PI * 2.0;
                double d5 = (threadLocalRandom.nextDouble() - 0.5) * Math.PI * 0.6;
                this.sparkVelocities[i4] = Math.cos(d4) * Math.cos(d5) * d3 - d * 0.15;
                this.sparkVelocities[i4 + 1] = Math.sin(d5) * d3;
                this.sparkVelocities[i4 + 2] = Math.sin(d4) * Math.cos(d5) * d3 - d2 * 0.15;
                this.sparkAges[nextSpark] = 0.0F;
            }
        }

        private void recordTrail(int i) {
            if (i < 2) {
                this.trailSize = 0;
            } else {
                if (this.trailSize == 40) {
                    this.trailStart = (this.trailStart + 1) % 40;
                    this.trailSize--;
                }

                int trailIndex = this.trailIndex(this.trailSize);
                this.trailPositions[trailIndex] = this.x;
                this.trailPositions[trailIndex + 1] = this.y;
                this.trailPositions[trailIndex + 2] = this.z;
                this.trailSize++;

                while (this.trailSize > i) {
                    this.trailStart = (this.trailStart + 1) % 40;
                    this.trailSize--;
                }
            }
        }

        private int trailIndex(int i) {
            return (this.trailStart + i) % 40 * 3;
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class TrailRenderer {
        private final Vector3f cameraForward = new Vector3f();
        private final Vector3f cameraUp = new Vector3f();
        private final float[] pointXs = new float[41];
        private final float[] pointYs = new float[41];
        private final float[] pointZs = new float[41];
        private final float[] pointDistances = new float[41];

        private void updateBillboardAxes(Quaternionf quaternionf) {
            quaternionf.transform(1.0F, 0.0F, 0.0F, this.cameraForward);
            quaternionf.transform(0.0F, 1.0F, 0.0F, this.cameraUp);
        }

        private void drawTrail(
            VertexConsumer vertexConsumer,
            Matrix4f matrix4f,
            Firefly helper,
            Vec3d vec,
            float f,
            float f2,
            float f3,
            double d,
            double d2,
            double d3,
            float f4,
            float f5,
            float f6,
            float f7,
            int i,
            boolean flag2,
            int i2
        ) {
            int trailSize = helper.trailSize;
            double[] valueArray = helper.trailPositions;
            boolean flag3 = trailSize >= 3 && trailSize >= i;
            if (flag3) {
                int trailIndex = helper.trailIndex(0);
                int trailIndex2 = helper.trailIndex(1);
                this.pointXs[0] = (float)(vec.x + MathHelper.lerp((double)f3, valueArray[trailIndex], valueArray[trailIndex2]) * f);
                this.pointYs[0] = (float)(vec.y + MathHelper.lerp((double)f3, valueArray[trailIndex + 1], valueArray[trailIndex2 + 1]) * f2);
                this.pointZs[0] = (float)(vec.z + MathHelper.lerp((double)f3, valueArray[trailIndex + 2], valueArray[trailIndex2 + 2]) * f);
            } else {
                int trailIndex3 = helper.trailIndex(0);
                this.pointXs[0] = (float)(vec.x + valueArray[trailIndex3] * f);
                this.pointYs[0] = (float)(vec.y + valueArray[trailIndex3 + 1] * f2);
                this.pointZs[0] = (float)(vec.z + valueArray[trailIndex3 + 2] * f);
            }

            for (int j = 1; j < trailSize - 1; j++) {
                int trailIndex4 = helper.trailIndex(j);
                this.pointXs[j] = (float)(vec.x + valueArray[trailIndex4] * f);
                this.pointYs[j] = (float)(vec.y + valueArray[trailIndex4 + 1] * f2);
                this.pointZs[j] = (float)(vec.z + valueArray[trailIndex4 + 2] * f);
            }

            int i8 = trailSize;
            float f8 = (float)d - this.pointXs[trailSize - 2];
            float f9 = (float)d2 - this.pointYs[trailSize - 2];
            float f10 = (float)d3 - this.pointZs[trailSize - 2];
            if (f8 * f8 + f9 * f9 + f10 * f10 > 1.0E-8F) {
                this.pointXs[trailSize - 1] = (float)d;
                this.pointYs[trailSize - 1] = (float)d2;
                this.pointZs[trailSize - 1] = (float)d3;
            } else {
                i8 = trailSize - 1;
            }

            if (i8 >= 2) {
                this.drawTrailSpline(vertexConsumer, matrix4f, i8, f4, f5, f6, f7, flag2, i2);
            }
        }

        private void drawTrailSpline(
            VertexConsumer vertexConsumer, Matrix4f matrix4f, int i, float f, float f2, float f3, float f4, boolean flag2, int i2
        ) {
            this.pointDistances[0] = 0.0F;

            for (int j = 1; j < i; j++) {
                float f5 = this.pointXs[j] - this.pointXs[j - 1];
                float f6 = this.pointYs[j] - this.pointYs[j - 1];
                float f7 = this.pointZs[j] - this.pointZs[j - 1];
                this.pointDistances[j] = this.pointDistances[j - 1] + MathHelper.sqrt(f5 * f5 + f6 * f6 + f7 * f7);
            }

            float f8 = this.pointDistances[i - 1];
            if (!(f8 <= 1.0E-4F)) {
                float f9 = Math.max(Math.max(f2 * 0.14F, 0.004F), f * 0.0022F);
                int i3 = MathHelper.clamp((int)Math.ceil(f8 / f9), 2, MAX_TRAIL_SAMPLES);
                float f10 = f8 / i3;
                float f11 = MathHelper.clamp(f10 / (f2 * 0.2F), 0.35F, 1.6F);
                float f12 = f3 * (0.45F + 0.55F * f4) * f11;
                int i4 = 0;

                for (int k = 0; k < i3; k++) {
                    float f13 = k * f10;

                    while (i4 < i - 2 && this.pointDistances[i4 + 1] < f13) {
                        i4++;
                    }

                    float f14 = this.pointDistances[i4 + 1] - this.pointDistances[i4];
                    float f15 = f14 > 1.0E-6F ? MathHelper.clamp((f13 - this.pointDistances[i4]) / f14, 0.0F, 1.0F) : 0.0F;
                    int i5 = Math.max(0, i4 - 1);
                    int i6 = Math.min(i - 1, i4 + 2);
                    float f16 = catmullRom(
                        this.pointXs[i5], this.pointXs[i4], this.pointXs[i4 + 1], this.pointXs[i6], f15
                    );
                    float f17 = catmullRom(
                        this.pointYs[i5], this.pointYs[i4], this.pointYs[i4 + 1], this.pointYs[i6], f15
                    );
                    float f18 = catmullRom(
                        this.pointZs[i5], this.pointZs[i4], this.pointZs[i4 + 1], this.pointZs[i6], f15
                    );
                    float f19 = f13 / f8;
                    float f20 = (float)Math.pow(f19, 1.55);
                    float f21 = f12 * f20;
                    if (!(f21 <= 0.004F)) {
                        float f22 = f2 * (0.16F + 0.84F * (float)Math.pow(f19, 0.9));
                        int i7 = ColorUtil.overCol(i2, -1, 0.25F * f19 * f19);
                        int i8 = ColorUtil.overCol(i2, -1, 0.55F + 0.4F * f19);
                        if (flag2) {
                            this.drawBillboard(
                                vertexConsumer,
                                matrix4f,
                                f16,
                                f17,
                                f18,
                                f22 * 1.85F,
                                ColorUtil.replAlpha(i2, MathHelper.clamp(f21 * 0.055F, 0.0F, 1.0F))
                            );
                        }

                        this.drawBillboard(
                            vertexConsumer, matrix4f, f16, f17, f18, f22, ColorUtil.replAlpha(i7, MathHelper.clamp(f21 * 0.14F, 0.0F, 1.0F))
                        );
                        this.drawBillboard(
                            vertexConsumer,
                            matrix4f,
                            f16,
                            f17,
                            f18,
                            f22 * 0.48F,
                            ColorUtil.replAlpha(i8, MathHelper.clamp(f21 * f19 * 0.24F, 0.0F, 1.0F))
                        );
                    }
                }
            }
        }

        private void drawHalo(
            VertexConsumer vertexConsumer, Matrix4f matrix4f, double d, double d2, double d3, float f, int i, float value9, boolean flag2
        ) {
            if (flag2) {
                this.drawBillboard(
                    vertexConsumer, matrix4f, d, d2, d3, f * 2.5F, ColorUtil.replAlpha(i, MathHelper.clamp(value9 * 0.28F, 0.0F, 1.0F))
                );
            }

            this.drawBillboard(
                vertexConsumer,
                matrix4f,
                d,
                d2,
                d3,
                f * 1.25F,
                ColorUtil.replAlpha(ColorUtil.overCol(i, -1, 0.25F), MathHelper.clamp(value9 * 0.78F, 0.0F, 1.0F))
            );
            this.drawBillboard(
                vertexConsumer,
                matrix4f,
                d,
                d2,
                d3,
                f * 0.62F,
                ColorUtil.replAlpha(ColorUtil.overCol(i, -1, 0.9F), MathHelper.clamp(value9, 0.0F, 1.0F))
            );
        }

        private static float catmullRom(float f, float f2, float f3, float f4, float f5) {
            float f6 = f5 * f5;
            float f7 = f6 * f5;
            return 0.5F
                * (
                    2.0F * f2
                        + (f3 - f) * f5
                        + (2.0F * f - 5.0F * f2 + 4.0F * f3 - f4) * f6
                        + (3.0F * f2 - f - 3.0F * f3 + f4) * f7
                );
        }

        private void drawBillboard(VertexConsumer vertexConsumer, Matrix4f matrix, double d, double d2, double d3, float f, int argb) {
            if (argb >>> 24 != 0) {
                float f2 = (float)d;
                float f3 = (float)d2;
                float f4 = (float)d3;
                float f5 = this.cameraForward.x * f;
                float f6 = this.cameraForward.y * f;
                float f7 = this.cameraForward.z * f;
                float f8 = this.cameraUp.x * f;
                float f9 = this.cameraUp.y * f;
                float f10 = this.cameraUp.z * f;
                vertexConsumer.vertex(matrix, f2 - f5 + f8, f3 - f6 + f9, f4 - f7 + f10).texture(0.0F, 1.0F).color(argb);
                vertexConsumer.vertex(matrix, f2 + f5 + f8, f3 + f6 + f9, f4 + f7 + f10).texture(1.0F, 1.0F).color(argb);
                vertexConsumer.vertex(matrix, f2 + f5 - f8, f3 + f6 - f9, f4 + f7 - f10).texture(1.0F, 0.0F).color(argb);
                vertexConsumer.vertex(matrix, f2 - f5 - f8, f3 - f6 - f9, f4 - f7 - f10).texture(0.0F, 0.0F).color(argb);
            }
        }
    }
}
