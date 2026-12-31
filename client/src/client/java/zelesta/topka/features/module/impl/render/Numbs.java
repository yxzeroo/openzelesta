package zelesta.topka.features.module.impl.render;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.awt.Color;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.movement.Speed;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.theme.ThemeProvider;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.render.GlowStripRenderer;
import zelesta.topka.other.utils.render.GlowTrail;

@ModuleInfo(
    name = "Numbs",
    desc = "Head halos & crowns",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class Numbs extends Module {
    public final ModeSetting mode = new ModeSetting(this, "Mode", "Halo", "Ring", "Atom", "Crown");
    public final ModeSetting targets = new ModeSetting(this, "Targets", "Self", "Friends", "All");
    public final BooleanSetting firstPerson = new BooleanSetting(this, "First person", false);
    public final SliderSetting radius = new SliderSetting(this, "Radius", 0.4F, 0.2F, 1.5F, 0.02F);
    public final SliderSetting heightOffset = new SliderSetting(this, "Height offset", 0.0F, -0.4F, 0.6F, 0.02F);
    public final SliderSetting speed = new SliderSetting(this, "Rotation Speed", 1.0F, 0.2F, 4.0F, 0.1F);
    public final SliderSetting thickness = new SliderSetting(this, "Thickness", 1.0F, 0.3F, 4.0F, 0.05F);
    public final SliderSetting bloom = new SliderSetting(this, "Bloom", 1.0F, 0.0F, 2.0F, 0.05F).setVisible(() -> !this.mode.is("Crown"));
    public final SliderSetting trail = new SliderSetting(this, "Trail", 1.0F, 0.3F, 2.5F, 0.05F).setVisible(this::usesTrail);
    public final BooleanSetting haloTrail = new BooleanSetting(this, "Ghost trail", true).setVisible(() -> this.mode.is("Halo"));
    public final ModeSetting colorMode = new ModeSetting(this, "Color Mode", "Theme", "Rainbow", "Custom", "Gradient");
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow Speed", 1.0F, 0.2F, 4.0F, 0.1F)
        .setVisible(() -> this.colorMode.is("Rainbow"));
    public final ColorSetting primaryColor = new ColorSetting(this, "Color", -10177034)
        .setVisible(() -> this.colorMode.is("Custom") || this.colorMode.is("Gradient"));
    public final ColorSetting secondaryColor = new ColorSetting(this, "Secondary Color", -2080517)
        .setVisible(() -> this.colorMode.is("Gradient"));
    public final BooleanSetting sparks = new BooleanSetting(this, "Sparks", false);
    private static final float TWO_PI = (float) (Math.PI * 2);
    private static final float PI = (float) Math.PI;
    private static final double MAX_RENDER_DISTANCE_SQ = 9216.0;
    private static final long START_NANOS = System.nanoTime();
    private static final int PALETTE_SIZE = 32;
    private static final int PALETTE_MASK = 31;
    private static final int MAX_ORBIT_TRAILS = 8;
    private static final int ORBIT_TRAIL_CAPACITY = 128;
    private static final int ORBIT_TRAIL_LENGTH = 24;
    private static final long TRAIL_SAMPLE_MS = 16L;
    private static final int SPARK_COUNT = 12;
    private static final long STATE_TIMEOUT_MS = 3000L;
    private static final float HALO_WIDTH = 0.3F;
    private static final float HALO_SPIN_SPEED = 6.0F;
    private static final float HALO_TRAIL_MS = 220.0F;
    private static final int HALO_TRAIL_SAMPLES = 45;
    private static final int HALO_MAX_SAMPLES = 128;
    private static final float HALO_STRETCH_FACTOR = 0.13F;
    private static final float GLOW_SIZE = 1.25F;
    private static final float GLOW_ALPHA = 0.11F;
    private static final int GLOW_STRIDE = 3;
    private static final float BODY_SIZE = 0.6F;
    private static final float BODY_ALPHA = 1.6F;
    private static final float CORE_WHITENESS = 0.6F;
    private static final float CORE_SIZE = 0.36F;
    private static final float CORE_ALPHA = 1.1F;
    private static final int HALO_ARC_SAMPLES = 27;
    private static final float HALO_ARC_SPACING_MS = 19.0F;
    private static final int CROWN_POINTS = 48;
    private static final int CROWN_DRIP_LENGTH = 6;
    private static final float CROWN_RADIUS_SCALE = 0.8F;
    private static final float CROWN_WIDTH = 0.13F;
    private static final int CENTER_TRAIL_CAPACITY = 384;
    private static final long CENTER_TRAIL_MS = 2000L;
    private final BufferAllocator bufferAllocator = new BufferAllocator(131072);
    private final Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
    private final GlowStripRenderer glowStripRenderer = new GlowStripRenderer();
    private final Int2ObjectOpenHashMap<EffectState> int2ObjectOpenHashMap = new Int2ObjectOpenHashMap<>();
    private final int[] gradientColors = new int[32];
    private final float[] rotatedOffset = new float[3];
    private final float[] pointXs = new float[128];
    private final float[] pointYs = new float[128];
    private final float[] pointZs = new float[128];
    private final float[] pointWidths = new float[128];
    private final int[] pointColors = new int[128];
    private long enabledAtMs;
    private long lastFrameNanos;
    private float animationSeconds;
    private String lastMode;
    private VertexConsumer vertexConsumer;
    private Matrix4f positionMatrix;
    private EffectState effectState;
    private long nowMs;
    private long nowMicros;
    private double cameraX;
    private double cameraY;
    private double cameraZ;
    private double centerX;
    private double centerY;
    private double centerZ;
    private float orbitRadius;
    private float lineWidth;
    private float bloomStrength;
    private float appearAlpha;
    private float speedFactor;
    private float frameSeconds;
    private int trailLength;

    public static Numbs get() {
        return Instance.get(Numbs.class);
    }

    public boolean appliesTo(PlayerEntity player) {
        if (!player.isAlive() || player.isInvisible()) {
            return false;
        } else if (player == mc.player) {
            return this.firstPerson.getValue() || !mc.options.getPerspective().isFirstPerson();
        } else {
            return switch (this.targets.getValue()) {
                case "Self" -> false;
                case "Friends" -> Client.get().friendManager().isFriend(player.getName().getString());
                default -> true;
            };
        }
    }

    private boolean usesTrail() {
        return this.mode.is("Halo") ? this.haloTrail.getValue() : this.mode.is("Atom");
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.enabledAtMs = System.currentTimeMillis();
        this.lastFrameNanos = 0L;
        this.int2ObjectOpenHashMap.clear();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.int2ObjectOpenHashMap.clear();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.int2ObjectOpenHashMap.clear();
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (mc.player != null && mc.world != null) {
            Camera camera = mc.gameRenderer.getCamera();
            if (camera != null) {
                long nanoTime = System.nanoTime();
                float frameSeconds = this.lastFrameNanos == 0L ? 0.016F : Math.min(0.5F, (float)(nanoTime - this.lastFrameNanos) / 1.0E9F);
                this.lastFrameNanos = nanoTime;
                this.animationSeconds = (float)((nanoTime - START_NANOS) / 1.0E9 % 3600.0);
                this.nowMs = System.currentTimeMillis();
                this.nowMicros = nanoTime / 1000L;
                float f2 = MathHelper.clamp((float)(this.nowMs - this.enabledAtMs) / 350.0F, 0.0F, 1.0F);
                float appearAlpha = 1.0F - (1.0F - f2) * (1.0F - f2) * (1.0F - f2);
                if (!(appearAlpha <= 0.01F)) {
                    String mode = this.mode.getValue();
                    if (!mode.equals(this.lastMode)) {
                        this.int2ObjectOpenHashMap.clear();
                        this.lastMode = mode;
                    }

                    Vec3d cameraPos = camera.getCameraPos();
                    this.cameraX = cameraPos.x;
                    this.cameraY = cameraPos.y;
                    this.cameraZ = cameraPos.z;
                    this.glowStripRenderer.camera(camera);
                    this.buildPalette();
                    float tickDelta = event.getTickDelta();
                    this.frameSeconds = frameSeconds;
                    this.orbitRadius = this.radius.getValue() * (0.55F + 0.45F * appearAlpha);
                    this.lineWidth = 0.018F * this.thickness.getValue();
                    this.bloomStrength = this.bloom.getValue();
                    this.appearAlpha = appearAlpha;
                    this.speedFactor = this.speed.getValue();
                    this.trailLength = Math.round(24.0F * this.trail.getValue());
                    this.positionMatrix = event.getMatrixStack().peek().getPositionMatrix();
                    this.vertexConsumer = this.immediate.getBuffer(GlowStripRenderer.DEPTH_LAYER);

                    for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
                        if (this.appliesTo(player)) {
                            Vec3d lerpedPos = player.getLerpedPos(tickDelta);
                            double d = lerpedPos.x - this.cameraX;
                            double d2 = lerpedPos.y - this.cameraY;
                            double d3 = lerpedPos.z - this.cameraZ;
                            if (!(d * d + d2 * d2 + d3 * d3 > MAX_RENDER_DISTANCE_SQ)) {
                                int getId = player.getId();
                                this.effectState = this.int2ObjectOpenHashMap.get(getId);
                                if (this.effectState == null) {
                                    this.effectState = new EffectState();
                                    this.int2ObjectOpenHashMap.put(getId, this.effectState);
                                }

                                this.effectState.seenMs = this.nowMs;
                                this.centerX = lerpedPos.x;
                                this.centerZ = lerpedPos.z;
                                double d4 = Speed.tpAuraRenderY(player, lerpedPos.y)
                                    + player.getEyeHeight(player.getPose())
                                    + this.heightOffset.getValue().floatValue();
                                switch (mode) {
                                    case "Atom" -> {
                                        this.centerY = d4 + 0.02;
                                        this.drawAtom();
                                    }
                                    case "Ring" -> {
                                        this.centerY = d4 + 0.3;
                                        this.drawRing();
                                    }
                                    case "Crown" -> {
                                        this.centerY = d4 + 0.45;
                                        this.drawCrown();
                                    }
                                    default -> {
                                        this.centerY = d4 + 0.22;
                                        this.drawHalo();
                                    }
                                }

                                if (this.sparks.getValue()) {
                                    this.drawSparks(getId);
                                }
                            }
                        }
                    }

                    this.int2ObjectOpenHashMap.values().removeIf(helper -> this.nowMs - helper.seenMs > STATE_TIMEOUT_MS);
                    this.immediate.draw();
                    this.effectState = null;
                    this.vertexConsumer = null;
                    this.positionMatrix = null;
                }
            }
        }
    }

    private void drawHalo() {
        float f = 0.3F * this.thickness.getValue();
        float f2 = HALO_SPIN_SPEED * this.speedFactor;
        this.effectState.spin = (this.effectState.spin + this.frameSeconds * f2) % (float) (Math.PI * 2);
        GlowTrail centers = this.effectState.centers;
        centers.push(this.centerX, this.centerY, this.centerZ, this.nowMicros, CENTER_TRAIL_MS, CENTER_TRAIL_CAPACITY);
        boolean haloTrail = this.haloTrail.getValue();
        int i = haloTrail ? MathHelper.clamp(Math.round(45.0F * this.trail.getValue()), 2, 128) : HALO_ARC_SAMPLES;
        double d = (haloTrail ? 4.888889F : HALO_ARC_SPACING_MS) * 1000.0;
        float f3 = f * 0.13F;

        for (int j = 0; j < 2; j++) {
            int i2 = centers.size() - 1;

            for (int k = 0; k < i; k++) {
                double d2 = k * d;
                double centerX = this.centerX;
                double centerY = this.centerY;
                double centerZ = this.centerZ;
                if (haloTrail && centers.size() > 1) {
                    double d6 = this.nowMicros - d2;

                    while (i2 > 0 && centers.time(i2) > d6) {
                        i2--;
                    }

                    int i3 = Math.min(centers.size() - 1, i2 + 1);
                    long l = centers.time(i3) - centers.time(i2);
                    double delta = l > 0L ? MathHelper.clamp((d6 - centers.time(i2)) / l, 0.0, 1.0) : 0.0;
                    centerX = MathHelper.lerp(delta, centers.x(i2), centers.x(i3));
                    centerY = MathHelper.lerp(delta, centers.y(i2), centers.y(i3));
                    centerZ = MathHelper.lerp(delta, centers.z(i2), centers.z(i3));
                }

                float value7 = this.effectState.spin - (float)(d2 * 1.0E-6) * f2 + j * (float) Math.PI;
                this.pointXs[k] = (float)(centerX - this.cameraX) + MathHelper.sin(value7) * this.orbitRadius;
                this.pointYs[k] = (float)(centerY - this.cameraY);
                this.pointZs[k] = (float)(centerZ - this.cameraZ) + MathHelper.cos(value7) * this.orbitRadius;
            }

            for (int m = 0; m < i; m++) {
                float f4 = (float)m / i;
                float f5 = haloTrail ? (float)Math.pow(1.0F - f4, 1.5) : 1.0F - f4;
                int i4 = m == 0 ? 1 : m - 1;
                float f6 = this.pointXs[m] - this.pointXs[i4];
                float f7 = this.pointYs[m] - this.pointYs[i4];
                float f8 = this.pointZs[m] - this.pointZs[i4];
                float f9 = MathHelper.clamp(MathHelper.sqrt(f6 * f6 + f7 * f7 + f8 * f8) / f3, 0.05F, 1.0F);
                float f10 = f5 * this.appearAlpha * f9;
                this.pointWidths[m] = haloTrail ? f * (1.0F - f4 * 0.5F) : f;
                this.pointColors[m] = GlowStripRenderer.withAlpha(
                    GlowStripRenderer.vivid(this.trailColor(m * (haloTrail ? 15 : 20) + j * 120)), f10
                );
            }

            this.drawSpritePass(i, GLOW_SIZE, 0.32999998F * this.bloomStrength, 0.0F, 3);
            this.drawSpritePass(i, 0.6F, 1.6F, 0.0F, 1);
            this.drawSpritePass(i, CORE_SIZE, CORE_ALPHA, 0.6F, 1);
        }
    }

    private void drawSpritePass(int i, float f, float f2, float f3, int i2) {
        for (int j = (i - 1) / i2 * i2; j >= 0; j -= i2) {
            float f4 = (this.pointColors[j] >>> ORBIT_TRAIL_LENGTH) / 255.0F * f2;
            int i3 = GlowStripRenderer.mix(this.pointColors[j], -1, f3);
            this.glowStripRenderer
                .sprite(
                    this.vertexConsumer,
                    this.positionMatrix,
                    this.pointXs[j],
                    this.pointYs[j],
                    this.pointZs[j],
                    this.pointWidths[j] * f,
                    GlowStripRenderer.withAlpha(i3, f4)
                );
        }
    }

    private int trailColor(int i) {
        return this.colorMode.is("Theme") ? ColorUtil.fade(i) | 0xFF000000 : this.paletteColor(i / 360.0F);
    }

    private void drawRing() {
        int b = 96;
        float value7 = this.animationSeconds * this.speedFactor * 1.6F;
        float f = 0.85F + 0.15F * MathHelper.sin(this.animationSeconds * 2.4F);
        float f2 = value7 * 0.08F;
        this.glowStripRenderer.clear();

        for (int i = 0; i < b; i++) {
            float value8 = i * (float) (Math.PI * 2) / b;
            float f3 = 0.5F + 0.5F * MathHelper.cos(value8 - value7);
            f3 = f3 * f3 * f3;
            f3 *= f3;
            int paletteColor = this.paletteColor((float)i / b + f2);
            this.glowStripRenderer
                .add(
                    this.relativeX(MathHelper.cos(value8) * this.orbitRadius),
                    this.relativeY(0.0F),
                    this.relativeZ(MathHelper.sin(value8) * this.orbitRadius),
                    this.lineWidth * (0.8F + 0.7F * f3),
                    GlowStripRenderer.withAlpha(paletteColor, this.appearAlpha * (0.55F + 0.45F * f3) * f)
                );
        }

        this.glowStripRenderer.glow(this.vertexConsumer, this.positionMatrix, true, this.bloomStrength, 1.0F);
        this.glowStripRenderer
            .orb(
                this.vertexConsumer,
                this.positionMatrix,
                this.relativeX(MathHelper.cos(value7) * this.orbitRadius),
                this.relativeY(0.0F),
                this.relativeZ(MathHelper.sin(value7) * this.orbitRadius),
                this.lineWidth * 1.2F,
                GlowStripRenderer.withAlpha(this.paletteColor(value7 / (float) (Math.PI * 2) + f2), this.appearAlpha),
                this.bloomStrength
            );
    }

    private void drawAtom() {
        float f = this.orbitRadius * 1.2F;
        float f2 = this.animationSeconds * this.speedFactor * 2.8F;
        float f3 = this.animationSeconds * this.speedFactor * 0.25F;
        float f4 = MathHelper.cos(1.05F);
        float f5 = MathHelper.sin(1.05F);

        for (int i = 0; i < 3; i++) {
            float value7 = f3 + i * (float) (Math.PI * 2) / 3.0F;
            float f6 = MathHelper.cos(value7);
            float f7 = MathHelper.sin(value7);
            int paletteColor = this.paletteColor(i / 3.0F);
            this.glowStripRenderer.clear();

            for (int j = 0; j < 64; j++) {
                this.orbitPoint(j * (float) (Math.PI * 2) / 64.0F, f, f4, f5, f6, f7);
                this.glowStripRenderer
                    .add(
                        this.relativeX(this.rotatedOffset[0]),
                        this.relativeY(this.rotatedOffset[1]),
                        this.relativeZ(this.rotatedOffset[2]),
                        this.lineWidth * 0.35F,
                        GlowStripRenderer.withAlpha(paletteColor, this.appearAlpha * 0.22F)
                    );
            }

            this.glowStripRenderer.draw(this.vertexConsumer, this.positionMatrix, true, 1.6F, 1.0F, 0.2F);
            this.orbitPoint(f2 + i * (float) (Math.PI * 2) / 3.0F, f, f4, f5, f6, f7);
            this.drawElectron(
                i,
                this.centerX + this.rotatedOffset[0],
                this.centerY + this.rotatedOffset[1],
                this.centerZ + this.rotatedOffset[2],
                paletteColor,
                this.lineWidth * 2.8F,
                this.appearAlpha
            );
        }
    }

    private void drawCrown() {
        double d = (double)this.nowMs * this.speedFactor;
        float f = (float)(d % 4000.0 / 4000.0);
        float f2 = this.orbitRadius * 0.8F;
        float f3 = 0.13F * this.thickness.getValue();

        for (int i = 0; i < CROWN_POINTS; i++) {
            float f4 = i / 48.0F;
            float value7 = f4 * (float) (Math.PI * 2);
            float relativeX = this.relativeX(MathHelper.sin(value7) * f2);
            float relativeZ = this.relativeZ(MathHelper.cos(value7) * f2);
            int loopColor = this.loopColor((f4 + f) % 1.0F);
            float f7 = (float)Math.sin(d / 320.0 + i * 0.5);

            for (int j = 0; j < CROWN_DRIP_LENGTH; j++) {
                float f8 = 0.02F + f7 * (0.05F - j * 0.006F) - j * 0.045F;
                float f9 = f3 * (1.0F - j * 0.07F) * 0.5F;
                this.glowStripRenderer
                    .sprite(
                        this.vertexConsumer,
                        this.positionMatrix,
                        relativeX,
                        this.relativeY(f8),
                        relativeZ,
                        f9,
                        GlowStripRenderer.withAlpha(loopColor, this.appearAlpha * (0.5F - j * 0.07F))
                    );
            }
        }
    }

    private int loopColor(float f) {
        if (this.colorMode.is("Rainbow")) {
            return this.paletteColor(f);
        } else {
            float f2 = f <= 0.5F ? f * 2.0F : (1.0F - f) * 2.0F;
            return ColorUtil.interpolateColor(this.gradientColors[0], this.gradientColors[16], f2) | 0xFF000000;
        }
    }

    private void drawSparks(int i) {
        for (int j = 0; j < SPARK_COUNT; j++) {
            float f = 0.9F + 0.6F * hashNoise(i * 17 + j);
            float value7 = this.animationSeconds / f + hashNoise(i * 53 + j);
            int i2 = MathHelper.floor(value7);
            float f2 = value7 - i2;
            int i3 = i2 * 4099 + j * 97 + i;
            float value8 = hashNoise(i3) * (float) (Math.PI * 2);
            float f3 = this.orbitRadius * (0.6F + 0.8F * hashNoise(i3 + 1));
            float f4 = (hashNoise(i3 + 2) - 0.3F) * 0.25F + f2 * 0.22F;
            float f5 = MathHelper.sin(f2 * (float) Math.PI);
            this.glowStripRenderer
                .orb(
                    this.vertexConsumer,
                    this.positionMatrix,
                    this.relativeX(MathHelper.cos(value8) * f3),
                    this.relativeY(f4),
                    this.relativeZ(MathHelper.sin(value8) * f3),
                    this.lineWidth * (0.25F + 0.3F * hashNoise(i3 + 3)),
                    GlowStripRenderer.withAlpha(this.paletteColor(hashNoise(i3 + 4)), this.appearAlpha * f5),
                    this.bloomStrength * 0.5F
                );
        }
    }

    private void drawElectron(int i, double d, double d2, double d3, int i2, float f, float f2) {
        GlowTrail glowTrail = this.effectState.trails[i];
        glowTrail.push(d, d2, d3, this.nowMs, TRAIL_SAMPLE_MS, this.trailLength);
        if (!(f2 <= 0.01F)) {
            this.glowStripRenderer
                .comet(
                    this.vertexConsumer,
                    this.positionMatrix,
                    glowTrail,
                    this.cameraX,
                    this.cameraY,
                    this.cameraZ,
                    f,
                    GlowStripRenderer.withAlpha(i2, f2),
                    this.bloomStrength
                );
        }
    }

    private void orbitPoint(float value7, float f, float f2, float f3, float f4, float f5) {
        float f6 = MathHelper.cos(value7) * f;
        float f7 = MathHelper.sin(value7) * f;
        float f8 = f7 * f2;
        this.rotatedOffset[0] = f6 * f4 - f8 * f5;
        this.rotatedOffset[1] = f7 * f3;
        this.rotatedOffset[2] = f6 * f5 + f8 * f4;
    }

    private float relativeX(float f) {
        return (float)(this.centerX - this.cameraX) + f;
    }

    private float relativeY(float f) {
        return (float)(this.centerY - this.cameraY) + f;
    }

    private float relativeZ(float f) {
        return (float)(this.centerZ - this.cameraZ) + f;
    }

    private void buildPalette() {
        int primaryColor;
        int secondaryColor;
        switch (this.colorMode.getValue()) {
            case "Rainbow" -> {
                float f = (float)(System.currentTimeMillis() % 20000L) / 20000.0F * 4.0F * this.rainbowSpeed.getValue();

                for (int j = 0; j < 32; j++) {
                    this.gradientColors[j] = Color.HSBtoRGB((f + j / 32.0F) % 1.0F, 0.75F, 1.0F);
                }

                return;
            }
            case "Gradient" -> {
                primaryColor = this.primaryColor.getValue();
                secondaryColor = this.secondaryColor.getValue();
            }
            case "Custom" -> {
                primaryColor = this.primaryColor.getValue();
                secondaryColor = ColorUtil.interpolateColor(primaryColor, -1, 0.3F);
            }
            default -> {
                primaryColor = ThemeProvider.getVisualColor();
                secondaryColor = ColorUtil.interpolateColor(primaryColor, -1, 0.3F);
            }
        }

        for (int k = 0; k < 32; k++) {
            float f2 = 0.5F - 0.5F * MathHelper.cos(k / 32.0F * (float) (Math.PI * 2));
            this.gradientColors[k] = ColorUtil.interpolateColor(primaryColor, secondaryColor, f2);
        }
    }

    private int paletteColor(float f) {
        return this.gradientColors[(int)(f * 32.0F) & PALETTE_MASK] | 0xFF000000;
    }

    private static float hashNoise(int i) {
        i = i << 13 ^ i;
        i = i * (i * i * 15731 + 789221) + 1376312589;
        return (i & 2147483647) / 2.1474836E9F;
    }

    @Environment(EnvType.CLIENT)
    private static final class EffectState {
        final GlowTrail[] trails = new GlowTrail[8];
        final GlowTrail centers = new GlowTrail(CENTER_TRAIL_CAPACITY);
        long seenMs;
        float spin;

        EffectState() {
            for (int i = 0; i < 8; i++) {
                this.trails[i] = new GlowTrail(128);
            }
        }
    }
}
