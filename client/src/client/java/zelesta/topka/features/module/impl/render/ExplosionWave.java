package zelesta.topka.features.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.particle.SimpleParticleType;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.CameraPositionEvent;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.theme.ThemeProvider;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.render.ShockwavePipeline;

@ModuleInfo(
    name = "Explosion Wave",
    desc = "Explosion shockwaves",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class ExplosionWave extends Module {
    public static ExplosionWave INSTANCE;
    public final ModeSetting style = new ModeSetting(this, "Style", "Classic", "Fireball", "Implosion", "Nova");
    public final SliderSetting lifetime = new SliderSetting(this, "Lifetime", 1800.0F, 400.0F, 6000.0F, 100.0F);
    public final SliderSetting radiusScale = new SliderSetting(this, "Radius scale", 1.0F, 0.3F, 4.0F, 0.1F);
    public final BooleanSetting smoke = new BooleanSetting(this, "Smoke", true);
    public final SliderSetting smokeAmount = new SliderSetting(this, "Smoke amount", 60.0F, 10.0F, 200.0F, 5.0F)
        .setVisible(this.smoke::getValue);
    public final BooleanSetting flash = new BooleanSetting(this, "Flash", true).setVisible(() -> this.style.is("Classic"));
    public final BooleanSetting wave = new BooleanSetting(this, "World wave", true);
    public final BooleanSetting screenWave = new BooleanSetting(this, "Screen wave", true);
    public final SliderSetting wavePower = new SliderSetting(this, "Wave power", 26.0F, 0.0F, 60.0F, 1.0F)
        .setVisible(() -> this.wave.getValue() || this.screenWave.getValue());
    public final SliderSetting thickness = new SliderSetting(this, "Wave thickness", 1.0F, 0.3F, 2.5F, 0.05F)
        .setVisible(this.screenWave::getValue);
    public final BooleanSetting chromatic = new BooleanSetting(this, "Chromatic edge", true).setVisible(this.screenWave::getValue);
    public final SliderSetting chromaticPower = new SliderSetting(this, "Chromatic power", 1.5F, 0.2F, 3.0F, 0.1F)
        .setVisible(() -> this.screenWave.getValue() && this.chromatic.getValue());
    public final BooleanSetting screenFlash = new BooleanSetting(this, "Screen flash", true);
    public final SliderSetting screenFlashPower = new SliderSetting(this, "Flash power", 0.5F, 0.1F, 1.0F, 0.05F)
        .setVisible(this.screenFlash::getValue);
    public final SliderSetting maxDistance = new SliderSetting(this, "Max distance", 64.0F, 10.0F, 128.0F, 1.0F);
    public final BooleanSetting shake = new BooleanSetting(this, "Shake", true);
    public final SliderSetting shakePower = new SliderSetting(this, "Shake power", 0.55F, 0.0F, 2.0F, 0.05F)
        .setVisible(this.shake::getValue);
    public final ModeSetting colorMode = new ModeSetting(
        this, "Color", "Theme", "Rainbow", "Custom", "Orange", "Red", "Blue", "Green", "White", "Purple"
    );
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.colorMode.is("Rainbow"));
    public final ColorSetting customColor = new ColorSetting(this, "Custom color", -29670).setVisible(() -> this.colorMode.is("Custom"));
    public final ModeSetting explosionFilter = new ModeSetting(this, "Explosion type", "All", "Only TNT");
    private final List<Blast> blasts = new CopyOnWriteArrayList<>();
    private final List<Blast> pendingSmoke = new CopyOnWriteArrayList<>();
    private static float shakeX = 0.0F;
    private static float shakeY = 0.0F;
    private static float shakeZ = 0.0F;
    private static final RenderPipeline WAVE_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/tnt_wave"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderLayer WAVE_LAYER = RenderLayer.of(
        "tnt_wave", RenderSetup.builder(WAVE_PIPELINE).expectedBufferSize(8192).build()
    );
    private static final RenderPipeline FLASH_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/tnt_flash"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.LIGHTNING)
            .build()
    );
    private static final RenderLayer FLASH_LAYER = RenderLayer.of(
        "tnt_flash", RenderSetup.builder(FLASH_PIPELINE).expectedBufferSize(8192).build()
    );
    private final BufferAllocator bufferAllocator = new BufferAllocator(262144);
    private final ShockwavePipeline shockwavePipeline = new ShockwavePipeline();
    private float rightX;
    private float rightZ;
    private float downX;
    private float downY;
    private float downZ;
    private float forwardX;
    private float forwardY;
    private float forwardZ;
    private static final int PUFF_COUNT = 34;
    private static final int DEBRIS_COUNT = 22;

    public static ExplosionWave get() {
        return Instance.get(ExplosionWave.class);
    }

    public ExplosionWave() {
        INSTANCE = this;
    }

    public static float shakeX() {
        return shakeX;
    }

    public static float shakeY() {
        return shakeY;
    }

    public static float shakeZ() {
        return shakeZ;
    }

    public static void clearShake() {
        shakeX = 0.0F;
        shakeY = 0.0F;
        shakeZ = 0.0F;
    }

    public boolean acceptsExplosionType(String text) {
        String text2 = text == null ? "" : text.toLowerCase();
        return !this.explosionFilter.is("Only TNT") && !this.explosionFilter.is("Только TNT") ? true : text2.contains("tnt");
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.blasts.clear();
        this.pendingSmoke.clear();
        clearShake();
        this.shockwavePipeline.close();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.blasts.clear();
        this.pendingSmoke.clear();
        clearShake();
    }

    @EventHandler
    public void onCameraPosition(CameraPositionEvent event) {
        if (this.shake.getValue() && (shakeX != 0.0F || shakeY != 0.0F || shakeZ != 0.0F)) {
            event.setPos(event.getPos().add(shakeX, shakeY, shakeZ));
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (!event.isSend()) {
            if (event.getPacket() instanceof ExplosionS2CPacket explosionS2CPacket) {
                Vec3d center = explosionS2CPacket.center();
                if (center == null) {
                    return;
                }

                float estimatePower2 = estimatePower(explosionS2CPacket);
                String classifyExplosion2 = classifyExplosion(explosionS2CPacket);
                if ("wind_charge".equals(classifyExplosion2)) {
                    return;
                }

                this.onExplosion(center.getX(), center.getY(), center.getZ(), estimatePower2, classifyExplosion2);
            }
        }
    }

    private static float estimatePower(ExplosionS2CPacket explosionS2CPacket) {
        String text = String.valueOf(explosionS2CPacket.explosionParticle());
        return !text.contains("explosion_emitter") && !text.contains("ExplosionEmitter") ? 2.0F : 4.0F;
    }

    private static String classifyExplosion(ExplosionS2CPacket explosionS2CPacket) {
        String toLowerCase = String.valueOf(explosionS2CPacket.explosionSound()).toLowerCase();
        return toLowerCase.contains("wind") ? "wind_charge" : "tnt";
    }

    public void onExplosion(double d, double d2, double d3, float f) {
        this.onExplosion(d, d2, d3, f, "");
    }

    public void onExplosion(double x, double y, double z, float f, String text) {
        if (this.isEnabled()) {
            if (this.acceptsExplosionType(text)) {
                if (mc.player != null) {
                    double floatValue = this.maxDistance.getValue().floatValue();
                    if (mc.player.squaredDistanceTo(x, y, z) > floatValue * floatValue) {
                        return;
                    }
                }

                long currentTimeMillis = System.currentTimeMillis();

                for (Blast helper : this.blasts) {
                    if (currentTimeMillis - helper.startTime < 150L
                        && (helper.x - x) * (helper.x - x) + (helper.y - y) * (helper.y - y) + (helper.z - z) * (helper.z - z)
                            < 1.0) {
                        return;
                    }
                }

                float radius = Math.max(1.8F, f * 2.0F * this.radiusScale.getValue());
                Blast helper2 = new Blast(
                    x, y, z, radius, System.currentTimeMillis(), ThreadLocalRandom.current().nextLong()
                );
                this.blasts.add(helper2);
                if (this.blasts.size() > 12) {
                    this.blasts.remove(0);
                }

                if (this.smoke.getValue()) {
                    this.pendingSmoke.add(helper2);
                }
            }
        }
    }

    private void spawnSmokeParticles(Blast helper) {
        if (mc.world != null && mc.particleManager != null) {
            ThreadLocalRandom current = ThreadLocalRandom.current();
            int intValue = this.smokeAmount.getValue().intValue();
            float f = helper.radius * 0.7F;

            for (int i = 0; i < intValue; i++) {
                double d = current.nextDouble(-1.0, 1.0);
                double d2 = current.nextDouble(-1.0, 1.0);
                double d3 = current.nextDouble(-0.3, 1.0);
                double d4 = Math.sqrt(d * d + d3 * d3 + d2 * d2);
                if (d4 < 0.001) {
                    d4 = 1.0;
                }

                d /= d4;
                d3 /= d4;
                d2 /= d4;
                double d5 = helper.x + d * f * 0.35;
                double d6 = helper.y + d3 * f * 0.35;
                double d7 = helper.z + d2 * f * 0.35;
                double d8 = 0.35 + current.nextDouble() * 0.55;
                boolean flag = current.nextFloat() < 0.45F;
                SimpleParticleType simpleParticleType = flag ? ParticleTypes.LARGE_SMOKE : ParticleTypes.CAMPFIRE_COSY_SMOKE;
                this.spawnParticle(simpleParticleType, d5, d6, d7, d * d8, d3 * d8 + 0.12, d2 * d8);
            }

            int i2 = Math.max(6, intValue / 4);

            for (int j = 0; j < i2; j++) {
                double d9 = current.nextDouble(-1.0, 1.0);
                double d10 = current.nextDouble(-0.2, 1.0);
                double d11 = current.nextDouble(-1.0, 1.0);
                double d12 = 0.25 + current.nextDouble() * 0.4;
                this.spawnParticle(
                    current.nextBoolean() ? ParticleTypes.FLAME : ParticleTypes.LAVA,
                    helper.x + d9 * f * 0.3,
                    helper.y + d10 * f * 0.3,
                    helper.z + d11 * f * 0.3,
                    d9 * d12,
                    d10 * d12 + 0.1,
                    d11 * d12
                );
            }
        }
    }

    private void spawnParticle(ParticleEffect parameters, double x, double y, double z, double velocityX, double velocityY, double velocityZ) {
        try {
            ParticleManager particleManager = mc.particleManager;
            if (particleManager == null) {
                return;
            }

            particleManager.addParticle(parameters, x, y, z, velocityX, velocityY, velocityZ);
        } catch (Throwable ignored) {
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (!this.pendingSmoke.isEmpty()) {
            if (mc.world != null && mc.particleManager != null && this.isEnabled()) {
                for (Blast helper : this.pendingSmoke) {
                    this.spawnSmokeParticles(helper);
                }
            }

            this.pendingSmoke.clear();
        }

        if (mc.world == null) {
            this.blasts.clear();
            clearShake();
        } else {
            long currentTimeMillis = System.currentTimeMillis();
            long longValue = this.lifetime.getValue().longValue();
            this.blasts.removeIf(helper2 -> currentTimeMillis - helper2.startTime > longValue);
            if (!this.blasts.isEmpty() && this.shake.getValue()) {
                float shakePower = this.shakePower.getValue();
                float f2 = 0.0F;

                for (Blast blast : this.blasts) {
                    float f3 = MathHelper.clamp((float)(currentTimeMillis - blast.startTime) / (float)longValue, 0.0F, 1.0F);
                    float f4 = 1.0F;
                    if (mc.player != null) {
                        double d = Math.sqrt(mc.player.squaredDistanceTo(blast.x, blast.y, blast.z));
                        f4 = MathHelper.clamp(
                            1.0F - (float)(d / Math.max(4.0, this.maxDistance.getValue().floatValue() * 0.6)), 0.1F, 1.0F
                        );
                    }

                    f2 += (1.0F - f3) * (1.0F - f3) * f4;
                }

                float f5 = Math.min(1.0F, f2) * shakePower * 0.3F;
                float value = (float)currentTimeMillis / 24.0F;
                shakeX = MathHelper.sin(value) * f5;
                shakeY = MathHelper.cos(value * 1.37F) * f5;
                shakeZ = MathHelper.sin(value * 0.83F) * f5;
            } else {
                clearShake();
            }
        }
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (mc.world != null && mc.player != null) {
            boolean flag = this.style.is("Classic");
            if (!this.blasts.isEmpty() && (this.wave.getValue() || this.flash.getValue() || !flag)) {
                long currentTimeMillis = System.currentTimeMillis();
                long longValue = this.lifetime.getValue().longValue();
                Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
                MatrixStack matrixStack = event.getMatrixStack();
                Matrix4f positionMatrix = matrixStack.peek().getPositionMatrix();
                int color = this.resolveColor();
                this.updateCameraBasis();
                Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
                boolean flag2 = this.style.is("Fireball") && this.smoke.getValue();
                if (this.wave.getValue() || flag2) {
                    VertexConsumer buffer = immediate.getBuffer(WAVE_LAYER);

                    for (Blast helper : this.blasts) {
                        float f = MathHelper.clamp((float)(currentTimeMillis - helper.startTime) / (float)longValue, 0.0F, 1.0F);
                        if (this.wave.getValue()) {
                            this.drawGroundWave(buffer, positionMatrix, cameraPos, helper, f, color);
                        }

                        if (flag2) {
                            this.drawSmokePuffs(buffer, positionMatrix, cameraPos, helper, f);
                        }
                    }

                    immediate.draw();
                }

                if (!flag || this.flash.getValue()) {
                    VertexConsumer vertexConsumer = immediate.getBuffer(FLASH_LAYER);

                    for (Blast blast : this.blasts) {
                        float f2 = MathHelper.clamp((float)(currentTimeMillis - blast.startTime) / (float)longValue, 0.0F, 1.0F);
                        switch (this.style.getValue()) {
                            case "Fireball" -> {
                                this.drawFireball(vertexConsumer, positionMatrix, cameraPos, blast, f2);
                                continue;
                            }
                            case "Nova" -> {
                                this.drawNova(vertexConsumer, positionMatrix, cameraPos, blast, f2, color);
                                continue;
                            }
                            case "Implosion" -> {
                                this.drawImplosion(vertexConsumer, positionMatrix, cameraPos, blast, f2, color);
                                continue;
                            }
                        }

                        this.drawClassicFlash(vertexConsumer, positionMatrix, cameraPos, blast, f2);
                    }
                }

                immediate.draw();
            }

            if ((this.screenWave.getValue() || this.screenFlash.getValue()) && !this.blasts.isEmpty()) {
                this.drawScreenEffects();
            }
        }
    }

    private void drawGroundWave(VertexConsumer vertexConsumer, Matrix4f matrix4f, Vec3d vec, Blast helper, float f, int i) {
        float f2 = f * helper.radius;
        float f3 = (float)Math.pow(1.0F - f, 1.6) * 0.85F;
        if (!(f3 <= 0.01F) && !(f2 <= 0.05F)) {
            int red = i >> 16 & 0xFF;
            int green = i >> 8 & 0xFF;
            int blue = i & 0xFF;
            int b = 96;

            for (int j = 0; j < 2; j++) {
                float f4 = j == 0 ? 0.3F : 0.75F;
                float f5 = j == 0 ? f3 : f3 * 0.35F;
                int alpha = (int)(f5 * 255.0F);
                if (alpha > 0) {
                    float f6 = Math.max(0.01F, f2 - f4);
                    float f7 = f2 + f4;

                    for (int k = 0; k < b; k++) {
                        float f8 = (float)(k * Math.PI * 2.0 / b);
                        float f9 = (float)((k + 1) * Math.PI * 2.0 / b);
                        float f10 = (float)Math.cos(f8);
                        float f11 = (float)Math.sin(f8);
                        float f12 = (float)Math.cos(f9);
                        float f13 = (float)Math.sin(f9);
                        this.addVertex(vertexConsumer, matrix4f, vec, helper, f10 * f6, 0.04F, f11 * f6, red, green, blue, alpha);
                        this.addVertex(vertexConsumer, matrix4f, vec, helper, f10 * f7, 0.04F, f11 * f7, red, green, blue, alpha);
                        this.addVertex(vertexConsumer, matrix4f, vec, helper, f12 * f7, 0.04F, f13 * f7, red, green, blue, alpha);
                        this.addVertex(vertexConsumer, matrix4f, vec, helper, f12 * f6, 0.04F, f13 * f6, red, green, blue, alpha);
                    }
                }
            }
        }
    }

    private void drawClassicFlash(VertexConsumer vertexConsumer, Matrix4f matrix4f, Vec3d vec, Blast helper, float f) {
        float f2 = MathHelper.clamp(f * 2.5F, 0.0F, 1.0F);
        if (!(f2 >= 1.0F)) {
            float f3 = (0.4F + f2 * 1.3F) * (helper.radius * 0.32F);
            float f4 = (1.0F - f2) * (1.0F - f2) * 0.7F;
            int alpha = (int)(f4 * 255.0F);
            if (alpha > 0) {
                float[] floats = new float[]{1.0F, 0.95F, 0.8F};
                float[] floats2 = new float[]{1.0F, 0.55F, 0.12F};
                int b = 12;
                int b2 = 36;

                for (int j = 0; j < b; j++) {
                    float value = ((float)j / b - 0.5F) * (float) Math.PI;
                    float value2 = ((float)(j + 1) / b - 0.5F) * (float) Math.PI;
                    float f5 = MathHelper.sin(value) * f3;
                    float f6 = MathHelper.sin(value2) * f3;
                    float f7 = MathHelper.cos(value) * f3;
                    float f8 = MathHelper.cos(value2) * f3;
                    float delta = Math.abs((float)j / (b - 1) - 0.5F) * 2.0F;
                    float f9 = MathHelper.lerp(delta, floats[0], floats2[0]);
                    float f10 = MathHelper.lerp(delta, floats[1], floats2[1]);
                    float f11 = MathHelper.lerp(delta, floats[2], floats2[2]);
                    int red = (int)(f9 * 255.0F);
                    int green = (int)(f10 * 255.0F);
                    int blue = (int)(f11 * 255.0F);

                    for (int k = 0; k < b2; k++) {
                        float f12 = (float)(k * Math.PI * 2.0 / b2);
                        float f13 = (float)((k + 1) * Math.PI * 2.0 / b2);
                        float f14 = (float)Math.cos(f12);
                        float f15 = (float)Math.sin(f12);
                        float f16 = (float)Math.cos(f13);
                        float f17 = (float)Math.sin(f13);
                        this.addVertex(vertexConsumer, matrix4f, vec, helper, f14 * f7, f5, f15 * f7, red, green, blue, alpha);
                        this.addVertex(vertexConsumer, matrix4f, vec, helper, f14 * f8, f6, f15 * f8, red, green, blue, alpha);
                        this.addVertex(vertexConsumer, matrix4f, vec, helper, f16 * f8, f6, f17 * f8, red, green, blue, alpha);
                        this.addVertex(vertexConsumer, matrix4f, vec, helper, f16 * f7, f5, f17 * f7, red, green, blue, alpha);
                    }
                }
            }
        }
    }

    private void updateCameraBasis() {
        Camera camera = mc.gameRenderer.getCamera();
        float radians = (float)Math.toRadians(camera.getYaw());
        float radians2 = (float)Math.toRadians(camera.getPitch());
        float f = MathHelper.cos(radians2);
        float f2 = MathHelper.sin(radians2);
        float f3 = MathHelper.cos(radians);
        float f4 = MathHelper.sin(radians);
        this.rightX = -f3;
        this.rightZ = -f4;
        this.downX = f4 * f2;
        this.downY = -f;
        this.downZ = -f3 * f2;
        this.forwardX = -f4 * f;
        this.forwardY = -f2;
        this.forwardZ = f3 * f;
    }

    private void drawSmokePuffs(VertexConsumer vertexConsumer, Matrix4f matrix4f, Vec3d vec, Blast helper, float f) {
        if (!(f < 0.12F)) {
            Random random = new Random(helper.seed);
            float radius = helper.radius;
            float f2 = MathHelper.clamp((f - 0.12F) / 0.25F, 0.0F, 1.0F) * (1.0F - f);

            for (int i = 0; i < 34; i++) {
                float[] puff = computePuff(random, radius, f);
                float f3 = puff[3] * 1.35F;
                int red = 38 + random.nextInt(30);
                int alpha = (int)(f2 * 0.55F * 255.0F);
                this.drawSoftDisc(
                    vertexConsumer,
                    matrix4f,
                    vec,
                    helper,
                    puff[0],
                    puff[1] + f * radius * 0.45F,
                    puff[2],
                    f3,
                    red,
                    red,
                    red,
                    alpha,
                    alpha / 3
                );
            }
        }
    }

    private void drawFireball(VertexConsumer vertexConsumer, Matrix4f matrix4f, Vec3d vec, Blast helper, float f) {
        Random random = new Random(helper.seed);
        float radius = helper.radius;
        float f2 = 1.0F - f;

        for (int i = 0; i < 34; i++) {
            float[] puff = computePuff(random, radius, f);
            float f3 = MathHelper.clamp(1.0F - f * 2.4F - random.nextFloat() * 0.25F, 0.0F, 1.0F);
            if (!(f3 <= 0.02F)) {
                float f4 = 1.0F;
                float f5 = MathHelper.clamp(0.18F + f3 * 0.85F, 0.0F, 1.0F);
                float f6 = MathHelper.clamp((f3 - 0.6F) * 1.6F, 0.0F, 1.0F);
                int alpha = (int)(f3 * f2 * 0.85F * 255.0F);
                this.drawSoftDisc(
                    vertexConsumer,
                    matrix4f,
                    vec,
                    helper,
                    puff[0],
                    puff[1],
                    puff[2],
                    puff[3],
                    (int)(f4 * 255.0F),
                    (int)(f5 * 255.0F),
                    (int)(f6 * 255.0F),
                    alpha,
                    0
                );
            }
        }

        float f7 = MathHelper.clamp(1.0F - f * 5.0F, 0.0F, 1.0F);
        if (f7 > 0.0F) {
            this.drawSoftDisc(
                vertexConsumer,
                matrix4f,
                vec,
                helper,
                0.0F,
                0.0F,
                0.0F,
                radius * (0.35F + (1.0F - f7) * 0.5F),
                255,
                240,
                200,
                (int)(f7 * f7 * 230.0F),
                0
            );
        }

        for (int j = 0; j < 22; j++) {
            float f8 = random.nextFloat() * 2.0F - 1.0F;
            float f9 = random.nextFloat() * 1.2F - 0.2F;
            float f10 = random.nextFloat() * 2.0F - 1.0F;
            float f11 = Math.max(0.05F, (float)Math.sqrt(f8 * f8 + f9 * f9 + f10 * f10));
            float f12 = radius * (1.1F + random.nextFloat() * 1.3F);
            float f13 = f * 1.6F;
            float f14 = f8 / f11 * f12 * f13;
            float f15 = f9 / f11 * f12 * f13 - 4.9F * f13 * f13;
            float f16 = f10 / f11 * f12 * f13;
            float f17 = f8 / f11 * f12;
            float f18 = f9 / f11 * f12 - 9.8F * f13;
            float f19 = f10 / f11 * f12;
            float f20 = Math.max(0.01F, (float)Math.sqrt(f17 * f17 + f18 * f18 + f19 * f19));
            int alpha2 = (int)(MathHelper.clamp(1.0F - f * 1.8F, 0.0F, 1.0F) * 255.0F);
            if (alpha2 > 2) {
                this.drawStreak(
                    vertexConsumer,
                    matrix4f,
                    vec,
                    helper,
                    f14,
                    f15,
                    f16,
                    -f17 / f20,
                    -f18 / f20,
                    -f19 / f20,
                    0.35F,
                    0.035F,
                    255,
                    170,
                    60,
                    alpha2
                );
            }
        }
    }

    private static float[] computePuff(Random random, float f, float f2) {
        float f3 = random.nextFloat() * 2.0F - 1.0F;
        float f4 = Math.abs(random.nextFloat() * 2.0F - 1.0F) * 0.8F;
        float f5 = random.nextFloat() * 2.0F - 1.0F;
        float f6 = Math.max(0.05F, (float)Math.sqrt(f3 * f3 + f4 * f4 + f5 * f5));
        float f7 = 0.5F + random.nextFloat() * 0.5F;
        float f8 = f * 0.45F * f7 * (1.0F - (float)Math.exp(-f2 * 6.0F));
        float f9 = f2 * f * 0.35F;
        float f10 = f * (0.16F + random.nextFloat() * 0.2F) * (0.6F + f2 * 1.3F);
        return new float[]{f3 / f6 * f8, f4 / f6 * f8 + f9, f5 / f6 * f8, f10};
    }

    private void drawImplosion(VertexConsumer vertexConsumer, Matrix4f matrix4f, Vec3d vec, Blast helper, float f, int i) {
        Random random = new Random(helper.seed);
        int red = i >> 16 & 0xFF;
        int green = i >> 8 & 0xFF;
        int blue = i & 0xFF;
        float radius = helper.radius;
        float f2 = 0.35F;
        if (f < f2) {
            float f3 = f / f2;
            float f4 = radius * 1.1F * (1.0F - f3 * f3);
            int alpha = (int)((0.3F + 0.7F * f3) * 255.0F);

            for (int j = 0; j < 3; j++) {
                float f5 = random.nextFloat() * 1.2F - 0.6F;
                float f6 = random.nextFloat() * (float) (Math.PI * 2);
                this.drawTiltedRing(vertexConsumer, matrix4f, vec, helper, f4, 0.1F, f5, f6, red, green, blue, alpha);
            }

            for (int k = 0; k < 22; k++) {
                float f7 = random.nextFloat() * 2.0F - 1.0F;
                float f8 = random.nextFloat() * 2.0F - 1.0F;
                float f9 = random.nextFloat() * 2.0F - 1.0F;
                float f10 = Math.max(0.05F, (float)Math.sqrt(f7 * f7 + f8 * f8 + f9 * f9));
                float f11 = radius * (1.0F - f3) * (0.8F + random.nextFloat() * 0.5F);
                this.drawStreak(
                    vertexConsumer,
                    matrix4f,
                    vec,
                    helper,
                    f7 / f10 * f11,
                    f8 / f10 * f11,
                    f9 / f10 * f11,
                    f7 / f10,
                    f8 / f10,
                    f9 / f10,
                    0.5F * (1.0F - f3) + 0.1F,
                    0.04F,
                    red,
                    green,
                    blue,
                    alpha
                );
            }

            this.drawSoftDisc(vertexConsumer, matrix4f, vec, helper, 0.0F, 0.0F, 0.0F, radius * 0.18F * f3 + 0.05F, 255, 255, 255, (int)(f3 * 200.0F), 0);
        } else {
            float f12 = (f - f2) / (1.0F - f2);
            float f13 = 1.0F - (1.0F - f12) * (1.0F - f12) * (1.0F - f12);
            float f14 = 1.0F - f12;
            this.drawSoftDisc(
                vertexConsumer,
                matrix4f,
                vec,
                helper,
                0.0F,
                0.0F,
                0.0F,
                radius * (0.3F + 0.6F * f13),
                mixChannel(red, 255, 0.5F),
                mixChannel(green, 255, 0.5F),
                mixChannel(blue, 255, 0.5F),
                (int)(f14 * f14 * 230.0F),
                0
            );
            this.drawTiltedRing(
                vertexConsumer, matrix4f, vec, helper, radius * 1.3F * f13, 0.25F * f14 + 0.05F, 0.0F, 0.0F, red, green, blue, (int)(f14 * 230.0F)
            );

            for (int l = 0; l < 16; l++) {
                float f15 = random.nextFloat() * 2.0F - 1.0F;
                float f16 = random.nextFloat() * 1.4F - 0.4F;
                float f17 = random.nextFloat() * 2.0F - 1.0F;
                float f18 = Math.max(0.05F, (float)Math.sqrt(f15 * f15 + f16 * f16 + f17 * f17));
                this.drawStreak(
                    vertexConsumer,
                    matrix4f,
                    vec,
                    helper,
                    0.0F,
                    0.0F,
                    0.0F,
                    f15 / f18,
                    f16 / f18,
                    f17 / f18,
                    radius * 0.9F * f13,
                    0.09F * f14,
                    red,
                    green,
                    blue,
                    (int)(f14 * 255.0F)
                );
            }
        }
    }

    private void drawNova(VertexConsumer vertexConsumer, Matrix4f matrix4f, Vec3d vec, Blast helper, float f, int i) {
        Random random = new Random(helper.seed);
        int red = i >> 16 & 0xFF;
        int green = i >> 8 & 0xFF;
        int blue = i & 0xFF;
        float radius = helper.radius;
        float f2 = 1.0F - (1.0F - f) * (1.0F - f);
        float f3 = (float)Math.pow(1.0F - f, 1.5);

        for (int j = 0; j < 3; j++) {
            float f4 = (j - 1) * 0.45F + (random.nextFloat() - 0.5F) * 0.2F;
            float f5 = random.nextFloat() * (float) (Math.PI * 2);
            this.drawTiltedRing(
                vertexConsumer,
                matrix4f,
                vec,
                helper,
                radius * 1.2F * f2 * (0.8F + j * 0.15F),
                0.18F * (1.0F - f) + 0.05F,
                f4,
                f5,
                red,
                green,
                blue,
                (int)(f3 * 255.0F)
            );
        }

        this.drawDome(vertexConsumer, matrix4f, vec, helper, radius * 0.9F * Math.min(1.0F, f2 * 1.3F), red, green, blue, (int)((1.0F - f) * 70.0F));
        float f6 = 1.0F - (float)Math.pow(1.0F - Math.min(1.0F, f * 3.0F), 3.0);

        for (int k = 0; k < 12; k++) {
            float f7 = random.nextFloat() * 2.0F - 1.0F;
            float f8 = random.nextFloat() * 0.9F + 0.1F;
            float f9 = random.nextFloat() * 2.0F - 1.0F;
            float f10 = Math.max(0.05F, (float)Math.sqrt(f7 * f7 + f8 * f8 + f9 * f9));
            this.drawStreak(
                vertexConsumer,
                matrix4f,
                vec,
                helper,
                0.0F,
                0.0F,
                0.0F,
                f7 / f10,
                f8 / f10,
                f9 / f10,
                radius * 1.4F * f6 * (1.0F - f),
                0.12F,
                mixChannel(red, 255, 0.4F),
                mixChannel(green, 255, 0.4F),
                mixChannel(blue, 255, 0.4F),
                (int)(f3 * 255.0F)
            );
        }

        float f11 = MathHelper.clamp(1.0F - f * 4.0F, 0.0F, 1.0F);
        if (f11 > 0.0F) {
            this.drawSoftDisc(vertexConsumer, matrix4f, vec, helper, 0.0F, 0.0F, 0.0F, radius * 0.5F, 255, 255, 255, (int)(f11 * f11 * 220.0F), 0);
        }
    }

    private static int mixChannel(int i, int i2, float f) {
        return Math.round(i + (i2 - i) * f);
    }

    private void drawSoftDisc(
        VertexConsumer vertexConsumer,
        Matrix4f matrix4f,
        Vec3d vec,
        Blast helper,
        float f,
        float f2,
        float f3,
        float f4,
        int red,
        int green,
        int blue,
        int alpha,
        int alpha2
    ) {
        if (alpha > 1 || alpha2 > 1) {
            int b = 14;

            for (int j = 0; j < b; j++) {
                float value = (float) (Math.PI * 2) * j / b;
                float value2 = (float) (Math.PI * 2) * (j + 1) / b;
                float f5 = MathHelper.cos(value) * f4;
                float f6 = MathHelper.sin(value) * f4;
                float f7 = MathHelper.cos(value2) * f4;
                float f8 = MathHelper.sin(value2) * f4;
                this.addVertex(vertexConsumer, matrix4f, vec, helper, f, f2, f3, red, green, blue, alpha);
                this.addVertex(
                    vertexConsumer,
                    matrix4f,
                    vec,
                    helper,
                    f + this.rightX * f5 + this.downX * f6,
                    f2 + this.downY * f6,
                    f3 + this.rightZ * f5 + this.downZ * f6,
                    red,
                    green,
                    blue,
                    alpha2
                );
                this.addVertex(
                    vertexConsumer,
                    matrix4f,
                    vec,
                    helper,
                    f + this.rightX * f7 + this.downX * f8,
                    f2 + this.downY * f8,
                    f3 + this.rightZ * f7 + this.downZ * f8,
                    red,
                    green,
                    blue,
                    alpha2
                );
                this.addVertex(vertexConsumer, matrix4f, vec, helper, f, f2, f3, red, green, blue, alpha);
            }
        }
    }

    private void drawTiltedRing(
        VertexConsumer vertexConsumer,
        Matrix4f matrix4f,
        Vec3d vec,
        Blast helper,
        float f,
        float f2,
        float value,
        float value2,
        int red,
        int green,
        int blue,
        int alpha
    ) {
        if (alpha > 1 && !(f <= 0.02F)) {
            float f3 = MathHelper.cos(value);
            float f4 = MathHelper.sin(value);
            float f5 = MathHelper.cos(value2);
            float f6 = MathHelper.sin(value2);
            int b = 64;
            float f7 = Math.max(0.01F, f - f2);
            float f8 = f + f2;

            for (int j = 0; j < b; j++) {
                float f9 = (float) (Math.PI * 2) * j / b;
                float f10 = (float) (Math.PI * 2) * (j + 1) / b;
                float[] floats = tiltedCirclePoint(f9, f7, f3, f4, f5, f6);
                float[] floats2 = tiltedCirclePoint(f9, f8, f3, f4, f5, f6);
                float[] floats3 = tiltedCirclePoint(f10, f8, f3, f4, f5, f6);
                float[] floats4 = tiltedCirclePoint(f10, f7, f3, f4, f5, f6);
                this.addVertex(vertexConsumer, matrix4f, vec, helper, floats[0], floats[1], floats[2], red, green, blue, alpha / 3);
                this.addVertex(vertexConsumer, matrix4f, vec, helper, floats2[0], floats2[1], floats2[2], red, green, blue, alpha);
                this.addVertex(vertexConsumer, matrix4f, vec, helper, floats3[0], floats3[1], floats3[2], red, green, blue, alpha);
                this.addVertex(vertexConsumer, matrix4f, vec, helper, floats4[0], floats4[1], floats4[2], red, green, blue, alpha / 3);
            }
        }
    }

    private static float[] tiltedCirclePoint(float value, float f, float f2, float f3, float f4, float f5) {
        float f6 = MathHelper.cos(value) * f;
        float f7 = MathHelper.sin(value) * f;
        float f8 = f7 * f3;
        f7 *= f2;
        return new float[]{f6 * f4 - f7 * f5, f8, f6 * f5 + f7 * f4};
    }

    private void drawDome(
        VertexConsumer vertexConsumer, Matrix4f matrix4f, Vec3d vec, Blast helper, float f, int red, int green, int blue, int i4
    ) {
        if (i4 > 1 && !(f <= 0.05F)) {
            int b = 8;
            int b2 = 32;

            for (int j = 0; j < b; j++) {
                float value = (float)j / b * (float) (Math.PI / 2);
                float value2 = (float)(j + 1) / b * (float) (Math.PI / 2);
                int alpha = (int)(i4 * (1.0F - (float)j / b * 0.8F));
                int alpha2 = (int)(i4 * (1.0F - (float)(j + 1) / b * 0.8F));
                float f2 = MathHelper.sin(value) * f;
                float f3 = MathHelper.sin(value2) * f;
                float f4 = MathHelper.cos(value) * f;
                float f5 = MathHelper.cos(value2) * f;

                for (int k = 0; k < b2; k++) {
                    float value3 = (float) (Math.PI * 2) * k / b2;
                    float value4 = (float) (Math.PI * 2) * (k + 1) / b2;
                    float f6 = MathHelper.cos(value3);
                    float f7 = MathHelper.sin(value3);
                    float f8 = MathHelper.cos(value4);
                    float f9 = MathHelper.sin(value4);
                    this.addVertex(vertexConsumer, matrix4f, vec, helper, f6 * f4, f2, f7 * f4, red, green, blue, alpha);
                    this.addVertex(vertexConsumer, matrix4f, vec, helper, f6 * f5, f3, f7 * f5, red, green, blue, alpha2);
                    this.addVertex(vertexConsumer, matrix4f, vec, helper, f8 * f5, f3, f9 * f5, red, green, blue, alpha2);
                    this.addVertex(vertexConsumer, matrix4f, vec, helper, f8 * f4, f2, f9 * f4, red, green, blue, alpha);
                }
            }
        }
    }

    private void drawStreak(
        VertexConsumer vertexConsumer,
        Matrix4f matrix4f,
        Vec3d vec,
        Blast helper,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float f8,
        int red,
        int green,
        int blue,
        int alpha
    ) {
        if (alpha > 1 && !(f7 <= 0.01F)) {
            float f9 = f5 * this.forwardZ - f6 * this.forwardY;
            float f10 = f6 * this.forwardX - f4 * this.forwardZ;
            float f11 = f4 * this.forwardY - f5 * this.forwardX;
            float f12 = (float)Math.sqrt(f9 * f9 + f10 * f10 + f11 * f11);
            if (!(f12 < 1.0E-4F)) {
                f9 = f9 / f12 * f8;
                f10 = f10 / f12 * f8;
                f11 = f11 / f12 * f8;
                float f13 = f + f4 * f7;
                float f14 = f2 + f5 * f7;
                float f15 = f3 + f6 * f7;
                this.addVertex(vertexConsumer, matrix4f, vec, helper, f - f9, f2 - f10, f3 - f11, red, green, blue, alpha);
                this.addVertex(vertexConsumer, matrix4f, vec, helper, f + f9, f2 + f10, f3 + f11, red, green, blue, alpha);
                this.addVertex(vertexConsumer, matrix4f, vec, helper, f13, f14, f15, red, green, blue, 0);
                this.addVertex(vertexConsumer, matrix4f, vec, helper, f13, f14, f15, red, green, blue, 0);
            }
        }
    }

    private void addVertex(
        VertexConsumer vertexConsumer,
        Matrix4f matrix,
        Vec3d vec,
        Blast helper,
        float f,
        float f2,
        float f3,
        int red,
        int green,
        int blue,
        int alpha
    ) {
        vertexConsumer.vertex(matrix, (float)(helper.x + f - vec.x), (float)(helper.y + f2 - vec.y), (float)(helper.z + f3 - vec.z))
            .color(red, green, blue, alpha);
    }

    private void drawScreenEffects() {
        if (mc.getWindow() != null) {
            int scaledWidth = mc.getWindow().getScaledWidth();
            int scaledHeight = mc.getWindow().getScaledHeight();
            float scaleFactor = mc.getWindow().getScaleFactor();
            long currentTimeMillis = System.currentTimeMillis();
            long longValue = this.lifetime.getValue().longValue();
            List<ShockwavePipeline.Shockwave> datas = new ArrayList<>();
            float f = 0.0F;

            for (Blast helper : this.blasts) {
                float f2 = MathHelper.clamp((float)(currentTimeMillis - helper.startTime) / (float)longValue, 0.0F, 1.0F);
                if (!(f2 >= 1.0F)) {
                    if (this.screenFlash.getValue()) {
                        float f3 = (float)(currentTimeMillis - helper.startTime) / 180.0F;
                        if (f3 < 1.0F) {
                            float f4 = 1.0F;
                            if (mc.player != null) {
                                double d = Math.sqrt(mc.player.squaredDistanceTo(helper.x, helper.y, helper.z));
                                f4 = MathHelper.clamp(1.0F - (float)(d / this.maxDistance.getValue().floatValue()), 0.0F, 1.0F);
                            }

                            f += (1.0F - f3) * (1.0F - f3) * f4;
                        }
                    }

                    if (this.screenWave.getValue()) {
                        float[] floats = this.projectToScreen(helper, scaledWidth, scaledHeight);
                        if (floats != null) {
                            float f5 = MathHelper.clamp(f2 * 1.8F, 0.0F, 1.0F);
                            if (!(f5 >= 1.0F)) {
                                float f6 = Math.max(scaledWidth, scaledHeight) * 0.85F;
                                float f7 = f5 * f6;
                                float strength = this.wavePower.getValue() * (1.0F - f5) * (1.0F - f5);
                                if (!(strength <= 0.2F)) {
                                    float originX = floats[0] * scaleFactor;
                                    float originY = (scaledHeight - floats[1]) * scaleFactor;
                                    float thickness = (90.0F + 140.0F * (1.0F - f5)) * scaleFactor * this.thickness.getValue();
                                    float chroma = this.chromatic.getValue() ? this.chromaticPower.getValue() * (1.0F - f5) : 0.0F;
                                    datas.add(new ShockwavePipeline.Shockwave(originX, originY, f7 * scaleFactor, thickness, strength, chroma));
                                    if (datas.size() >= 8) {
                                        break;
                                    }
                                }
                            }
                        }
                    }
                }
            }

            float f8 = Math.min(1.0F, f) * this.screenFlashPower.getValue();
            if (!datas.isEmpty() || f8 > 0.01F) {
                this.shockwavePipeline.draw(datas, f8);
            }
        }
    }

    private float[] projectToScreen(Blast helper, int i, int i2) {
        Camera camera = mc.gameRenderer.getCamera();
        Vec3d cameraPos = camera.getCameraPos();
        double d = helper.x - cameraPos.x;
        double d2 = helper.y - cameraPos.y;
        double d3 = helper.z - cameraPos.z;
        Quaternionf rotation = camera.getRotation();
        Quaternionf conjugate = new Quaternionf(rotation).conjugate();
        Vector3f vector3f = new Vector3f((float)d, (float)d2, (float)d3);
        conjugate.transform(vector3f);
        float f = -vector3f.z;
        if (f <= 0.05F) {
            return null;
        } else {
            float intValue = mc.options.getFov().getValue().intValue();
            float f2 = 1.0F / (float)Math.tan(Math.toRadians(intValue) / 2.0);
            float f3 = (float)i / i2;
            float f4 = vector3f.x * f2 / f3 / f;
            float f5 = vector3f.y * f2 / f;
            if (!(f4 < -1.6F) && !(f4 > 1.6F) && !(f5 < -1.6F) && !(f5 > 1.6F)) {
                float f6 = (f4 * 0.5F + 0.5F) * i;
                float f7 = (1.0F - (f5 * 0.5F + 0.5F)) * i2;
                return new float[]{f6, f7};
            } else {
                return null;
            }
        }
    }

    private int resolveColor() {
        return switch (this.colorMode.getValue()) {
            case "Orange", "Оранжевый" -> -29670;
            case "Purple", "Фиолетовый" -> -6258433;
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Зелёный", "Green" -> -12255420;
            case "Red", "Красный" -> -48060;
            case "Blue", "Синий" -> -12303105;
            case "White", "Белый" -> -1;
            case "Custom" -> this.customColor.getValue();
            default -> ThemeProvider.getVisualColor();
        };
    }

    @Environment(EnvType.CLIENT)
    private static final class Blast {
        final double x;
        final double y;
        final double z;
        final float radius;
        final long startTime;
        final long seed;

        Blast(double x2, double y2, double z2, float radius, long startTime, long seed) {
            this.x = x2;
            this.y = y2;
            this.z = z2;
            this.radius = radius;
            this.startTime = startTime;
            this.seed = seed;
        }
    }
}
