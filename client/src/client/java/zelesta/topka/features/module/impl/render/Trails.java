package zelesta.topka.features.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Function;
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
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.movement.Speed;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Trails",
    desc = "Custom movement trails",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class Trails extends Module {
    public final ModeSetting trailType = new ModeSetting(
            this, "Style", "Ribbon", "Light Lines", "Helix", "Lightning", "Smoke", "Sparks", "Footsteps"
        )
        .alias("Embers", "Sparks")
        .alias("Breadcrumbs", "Footsteps");
    public final ModeSetting footstepStyle = new ModeSetting(this, "Footstep style", "Glow", "Ripples", "Frost", "Sparks")
        .setVisible(() -> this.trailType.is("Footsteps"));
    public final SliderSetting length = new SliderSetting(this, "Length", 1500.0F, 300.0F, 3000.0F, 10.0F);
    public final SliderSetting ribbonHeight = new SliderSetting(this, "Body height", 84.0F, 10.0F, 100.0F, 1.0F)
        .setVisible(() -> this.trailType.is("Ribbon"));
    public final SliderSetting ribbonOpacity = new SliderSetting(this, "Opacity", 55.0F, 10.0F, 100.0F, 1.0F)
        .setVisible(() -> this.trailType.is("Ribbon"));
    public final BooleanSetting ribbonEdges = new BooleanSetting(this, "Edge lines", true).setVisible(() -> this.trailType.is("Ribbon"));
    public final SliderSetting size = new SliderSetting(this, "Size", 1.0F, 0.5F, 3.0F, 0.1F)
        .setVisible(() -> !this.trailType.is("Ribbon"));
    public final BooleanSetting firstPerson = new BooleanSetting(this, "In first person", true);
    public final ModeSetting colorMode = new ModeSetting(this, "Color", "Theme", "Rainbow", "Custom");
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.colorMode.is("Rainbow"));
    public final ColorSetting trailColor = new ColorSetting(this, "Trail color", -49088).setVisible(() -> this.colorMode.is("Custom"));
    private static final Identifier SMOKE_TEXTURE = Identifier.of("client", "textures/effects/bk_bloom.png");
    private static final Identifier GLOW_TEXTURE = Identifier.of("client", "textures/effects/ghost_bloom.png");
    private static final Function<Identifier, RenderLayer> SMOKE_LAYER = spriteLayer("trail_smoke", BlendFunction.TRANSLUCENT);
    private static final Function<Identifier, RenderLayer> GLOW_SPRITE_LAYER = spriteLayer("trail_glow_sprites", LightMesh.ADDITIVE);
    private static final float BACK_OFFSET = 0.16F;
    private static final float STANDING_HEIGHT = 1.8F;
    private static final float HEIGHT_SMOOTHING_RATE = 14.0F;
    private static final float RIBBON_EDGE_WIDTH = 0.011F;
    private static final float LIGHT_LINE_HEIGHT = 0.74F;
    private static final float LIGHT_LINE_SIDE_OFFSET = 0.24F;
    private static final float LIGHT_LINE_WIDTH = 0.022F;
    private static final float MID_HEIGHT = 0.55F;
    private static final float HELIX_RADIUS = 0.34F;
    private static final double HELIX_TWIST = 2.6;
    private static final double HELIX_SPIN_SPEED = 2.4;
    private static final double HELIX_RUNG_SPACING = 0.3;
    private static final float HELIX_WHITE_BLEND = 0.55F;
    private static final double LIGHTNING_SEGMENT_LENGTH = 0.34;
    private static final float LIGHTNING_JITTER = 0.2F;
    private static final double LIGHTNING_FRAME_SECONDS = 0.09;
    private static final int LIGHTNING_STRANDS = 2;
    private static final int MAX_SPARKS = 260;
    private static final int MAX_SMOKE_PUFFS = 260;
    private static final double SMOKE_SPACING = 0.09;
    private static final double SPARK_SPACING = 0.12;
    private static final double MIN_MOVE_DISTANCE = 0.04;
    private static final double SPARK_GRAVITY = 0.028;
    private static final double SPARK_DRAG = 0.985;
    private static final double SPARK_BOUNCE = 0.45;
    private final TrailPath trailPath = new TrailPath();
    private final List<Particle> particles = new ArrayList<>();
    private final FrostTrail frostTrail = new FrostTrail();
    private final BufferAllocator bufferAllocator = new BufferAllocator(1048576);
    private final Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
    private final Random random = new Random();
    private final Vector3f cameraRight = new Vector3f();
    private final Vector3f cameraUp = new Vector3f();
    private final LightMesh lightMesh = new LightMesh();
    private final LightMesh secondaryMesh = new LightMesh();
    private Vec3d smoothedPos;
    private double spacingRemainder;
    private String lastTrailType;
    private float heightScale = 1.0F;
    private double lastFrameSeconds = nowSeconds();

    public static Trails get() {
        return Instance.get(Trails.class);
    }

    @Override
    protected void onDisable() {
        super.onDisable();
        this.resetTrail();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.resetTrail();
    }

    private void resetTrail() {
        this.frostTrail.clear();
        this.trailPath.clear();
        this.particles.clear();
        this.smoothedPos = null;
        this.spacingRemainder = 0.0;
        this.heightScale = 1.0F;
    }

    private static double nowSeconds() {
        return System.nanoTime() / 1.0E9;
    }

    private double lifetimeSeconds() {
        return this.length.getValue().floatValue() / 1000.0;
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player != null && mc.world != null) {
            String trailType = this.trailType.getValue();
            if (!trailType.equals(this.lastTrailType)) {
                this.resetTrail();
                this.lastTrailType = trailType;
            }

            Vec3d entityPos = mc.player.getEntityPos();
            Vec3d vec3d = new Vec3d(entityPos.x, Speed.tpAuraRenderY(mc.player, entityPos.y), entityPos.z);
            Vec3d vec = this.smoothedPos != null && !(this.smoothedPos.squaredDistanceTo(vec3d) > 36.0) ? this.smoothedPos : vec3d;
            this.smoothedPos = vec3d;
            boolean flag = trailType.equals("Sparks");
            this.advanceSprites(flag);
            if (trailType.equals("Footsteps")) {
                this.frostTrail.tick(this.length.getValue().longValue());
            } else if (flag || trailType.equals("Smoke")) {
                this.emitParticles(vec, vec3d, flag);
            }
        } else {
            this.resetTrail();
        }
    }

    private void emitParticles(Vec3d vec, Vec3d to, boolean flag) {
        Vec3d vec2 = to.subtract(vec);
        double d = vec2.length();
        if (!(d < 0.04)) {
            double d2 = flag ? SPARK_SPACING : 0.09;
            double height = mc.player.getHeight();
            double nowSeconds2 = nowSeconds();

            for (double d4 = d2 - this.spacingRemainder; d4 <= d; d4 += d2) {
                Vec3d vec3 = vec.lerp(to, d4 / d);
                double born = nowSeconds2 - 0.05 * (1.0 - d4 / d);
                double d6 = flag ? 0.36 : 0.2;
                Vec3d vec4 = vec3.add(
                    (this.random.nextDouble() - 0.5) * d6,
                    height * (0.15 + this.random.nextDouble() * 0.6),
                    (this.random.nextDouble() - 0.5) * d6
                );
                this.particles
                    .add(
                        flag
                            ? new Particle(
                                vec4,
                                vec2.x * 0.3 + this.randomSpread(0.07),
                                0.04 + this.random.nextDouble() * 0.09,
                                vec2.z * 0.3 + this.randomSpread(0.07),
                                born,
                                this.random.nextFloat(),
                                0.6F + this.random.nextFloat() * 0.8F
                            )
                            : new Particle(
                                vec4,
                                this.randomSpread(0.014),
                                0.008 + this.random.nextDouble() * 0.012,
                                this.randomSpread(0.014),
                                born,
                                this.random.nextFloat(),
                                0.75F + this.random.nextFloat() * 0.6F
                            )
                    );
            }

            this.spacingRemainder = (this.spacingRemainder + d) % d2;
            int i = flag ? 260 : 260;
            if (this.particles.size() > i) {
                this.particles.subList(0, this.particles.size() - i).clear();
            }
        }
    }

    private double randomSpread(double d) {
        return (this.random.nextDouble() - 0.5) * d;
    }

    private void advanceSprites(boolean flag) {
        double nowSeconds2 = nowSeconds();
        double lifetimeSeconds = this.lifetimeSeconds();
        this.particles.removeIf(particle -> nowSeconds2 - particle.born > lifetimeSeconds);

        for (Particle particle2 : this.particles) {
            particle2.prevX = particle2.x;
            particle2.prevY = particle2.y;
            particle2.prevZ = particle2.z;
            if (flag) {
                particle2.vy -= SPARK_GRAVITY;
                particle2.vx *= SPARK_DRAG;
                particle2.vz *= SPARK_DRAG;
            } else {
                particle2.vx *= 0.94;
                particle2.vz *= 0.94;
                particle2.vy = particle2.vy * 0.96 + 0.0012;
            }

            if (isSolidBlock(particle2.x, particle2.y + particle2.vy, particle2.z)) {
                particle2.vy = flag ? Math.abs(particle2.vy) * SPARK_BOUNCE : 0.0;
            } else {
                particle2.y = particle2.y + particle2.vy;
            }

            particle2.x = particle2.x + particle2.vx;
            particle2.z = particle2.z + particle2.vz;
        }
    }

    private static boolean isSolidBlock(double x, double y, double z) {
        BlockPos pos = BlockPos.ofFloored(x, y, z);
        return mc.world.getBlockState(pos).isFullCube(mc.world, pos);
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (mc.player != null && mc.world != null) {
            if (mc.options.getPerspective().isFirstPerson() && !this.firstPerson.getValue()) {
                this.trailPath.clear();
                this.particles.clear();
                return;
            }

            Camera camera = mc.gameRenderer.getCamera();
            camera.getRotation().transform(1.0F, 0.0F, 0.0F, this.cameraRight);
            camera.getRotation().transform(0.0F, 1.0F, 0.0F, this.cameraUp);
            Matrix4f matrix4f = event.getMatrixStack().peek().getPositionMatrix();
            String type = this.trailType.getValue();
            switch (type) {
                case "Sparks", "Smoke" -> {
                    boolean sparks = type.equals("Sparks");
                    this.renderParticleSprites(matrix4f, camera.getCameraPos(), event.getTickDelta(), sparks, false);
                    if (sparks) {
                        this.renderParticleSprites(matrix4f, camera.getCameraPos(), event.getTickDelta(), true, true);
                    }
                }
                case "Footsteps" -> this.frostTrail
                    .render(
                        event,
                        this.immediate,
                        this.footstepStyle.getValue(),
                        this.size.getValue(),
                        this.length.getValue().longValue(),
                        this.currentColor()
                    );
                default -> {
                    if (this.trailPath.update(this.playerNode(event.getTickDelta()), camera.getCameraPos(), this.lifetimeSeconds())) {
                        switch (type) {
                            case "Lightning" -> this.renderLightning(matrix4f);
                            case "Helix" -> this.renderHelix(matrix4f);
                            case "Light Lines" -> this.renderLightLines(matrix4f);
                            default -> this.renderRibbon(matrix4f);
                        }
                    }
                }
            }

            this.immediate.draw();
        }
    }

    private TrailPath.Node playerNode(float delta) {
        double born = nowSeconds();
        float f = (float)MathHelper.clamp(born - this.lastFrameSeconds, 0.0, 0.5);
        this.lastFrameSeconds = born;
        this.heightScale = this.heightScale + (mc.player.getHeight() / 1.8F - this.heightScale) * (1.0F - (float)Math.exp(-14.0F * f));
        double d = MathHelper.lerp((double)delta, mc.player.lastRenderX, mc.player.getX());
        double y = MathHelper.lerp((double)delta, mc.player.lastRenderY, mc.player.getY());
        double d2 = MathHelper.lerp((double)delta, mc.player.lastRenderZ, mc.player.getZ());
        double radians = Math.toRadians(MathHelper.lerpAngleDegrees(delta, mc.player.lastBodyYaw, mc.player.bodyYaw));
        double d3 = 0.16F * this.heightScale;
        return new TrailPath.Node(
            d + Math.sin(radians) * d3,
            y,
            d2 - Math.cos(radians) * d3,
            -Math.cos(radians),
            -Math.sin(radians),
            1.8F * this.heightScale,
            born
        );
    }

    private void renderRibbon(Matrix4f matrix) {
        int color = this.currentColor();
        float f = this.ribbonHeight.getValue() / 100.0F;
        float f2 = (1.0F - f) * 0.5F;
        float f3 = f2 + f;
        float f4 = this.ribbonOpacity.getValue() / 100.0F * this.trailPath.presence;
        VertexConsumer buffer = this.immediate.getBuffer(LightMesh.FILL);

        for (int j = 0; j < this.trailPath.count - 1; j++) {
            int argb = ColorUtil.replAlpha(color, LightMesh.toByte(f4 * this.nodeFade(j + 1)));
            int argb2 = ColorUtil.replAlpha(color, LightMesh.toByte(f4 * this.nodeFade(j)));
            float y = this.trailPath.y[j] + this.trailPath.height[j] * f2;
            float y2 = this.trailPath.y[j] + this.trailPath.height[j] * f3;
            float y3 = this.trailPath.y[j + 1] + this.trailPath.height[j + 1] * f2;
            float y4 = this.trailPath.y[j + 1] + this.trailPath.height[j + 1] * f3;
            buffer.vertex(matrix, this.trailPath.x[j], y, this.trailPath.z[j]).color(argb2);
            buffer.vertex(matrix, this.trailPath.x[j], y2, this.trailPath.z[j]).color(argb2);
            buffer.vertex(matrix, this.trailPath.x[j + 1], y4, this.trailPath.z[j + 1]).color(argb);
            buffer.vertex(matrix, this.trailPath.x[j + 1], y3, this.trailPath.z[j + 1]).color(argb);
        }

        if (this.ribbonEdges.getValue()) {
            int i2 = ColorUtil.overCol(color, -1, 0.35F);

            for (float f5 : new float[]{f2, f3}) {
                this.lightMesh.begin(this.trailPath.count);

                for (int k = 0; k < this.trailPath.count; k++) {
                    this.lightMesh
                        .add(
                            this.trailPath.x[k],
                            this.trailPath.y[k] + this.trailPath.height[k] * f5,
                            this.trailPath.z[k],
                            RIBBON_EDGE_WIDTH,
                            this.nodeFade(k) * this.trailPath.presence
                        );
                }

                this.lightMesh
                    .draw(this.immediate.getBuffer(LightMesh.FILL), matrix, LightMesh.CORE_OFFSETS, LightMesh.CORE_ALPHA, 1.0F, i2, 1.0F);
            }
        }
    }

    private void renderLightLines(Matrix4f matrix4f) {
        for (int b = -1; b <= 1; b += 2) {
            this.lightMesh.begin(this.trailPath.count);

            for (int j = 0; j < this.trailPath.count; j++) {
                float f = this.trailPath.life[j];
                float f2 = 0.24F * b * this.trailPath.height[j] / 1.8F;
                this.lightMesh
                    .add(
                        this.trailPath.x[j] + this.trailPath.sideX[j] * f2,
                        this.trailPath.y[j] + this.trailPath.height[j] * LIGHT_LINE_HEIGHT,
                        this.trailPath.z[j] + this.trailPath.sideZ[j] * f2,
                        0.022F * this.size.getValue() * (0.15F + 0.85F * MathHelper.sin(f * (float) (Math.PI / 2))),
                        this.nodeFade(j) * this.trailPath.presence
                    );
            }

            this.lightMesh.drawLight(this.immediate, matrix4f, this.currentColor(), 1.0F, false);
        }
    }

    private void renderHelix(Matrix4f matrix4f) {
        int color = this.currentColor();
        int i2 = ColorUtil.overCol(color, -1, 0.55F);
        double d = nowSeconds() * HELIX_SPIN_SPEED % (Math.PI * 2);
        float f = 0.0176F * this.size.getValue();
        this.lightMesh.begin(this.trailPath.count);
        this.secondaryMesh.begin(this.trailPath.count);
        VertexConsumer buffer = this.immediate.getBuffer(LightMesh.FILL);
        long minValue = Long.MIN_VALUE;

        for (int j = 0; j < this.trailPath.count; j++) {
            double d2 = this.trailPath.travelled[j] * HELIX_TWIST + d;
            float f2 = HELIX_RADIUS
                * this.size.getValue()
                * this.trailPath.height[j]
                / 1.8F
                * (0.3F + 0.7F * LightMesh.smoothstep(this.trailPath.life[j] * 1.6F));
            float f3 = (float)Math.cos(d2) * f2;
            float f4 = (float)Math.sin(d2) * f2;
            float f5 = this.trailPath.y[j] + this.trailPath.height[j] * 0.55F;
            float f6 = this.nodeFade(j) * this.trailPath.presence;
            this.lightMesh
                .add(
                    this.trailPath.x[j] + this.trailPath.sideX[j] * f3,
                    f5 + f4,
                    this.trailPath.z[j] + this.trailPath.sideZ[j] * f3,
                    f,
                    f6
                );
            this.secondaryMesh
                .add(
                    this.trailPath.x[j] - this.trailPath.sideX[j] * f3,
                    f5 - f4,
                    this.trailPath.z[j] - this.trailPath.sideZ[j] * f3,
                    f,
                    f6
                );
            long l = (long)Math.floor(this.trailPath.travelled[j] / 0.3);
            if (l != minValue && j > 0) {
                this.addHelixRung(
                    buffer,
                    matrix4f,
                    this.lightMesh,
                    this.secondaryMesh,
                    j,
                    f * 0.45F,
                    ColorUtil.replAlpha(i2, LightMesh.toByte(f6 * 0.45F))
                );
            }

            minValue = l;
        }

        this.lightMesh.drawLight(this.immediate, matrix4f, color, 0.9F, false);
        this.secondaryMesh.drawLight(this.immediate, matrix4f, i2, 0.9F, false);
    }

    private void addHelixRung(VertexConsumer vertexConsumer, Matrix4f matrix, LightMesh lightMesh, LightMesh lightMesh4, int i, float f, int argb) {
        float f2 = this.cameraRight.x * f;
        float f3 = this.cameraRight.y * f;
        float f4 = this.cameraRight.z * f;
        float f5 = this.cameraUp.x * f;
        float f6 = this.cameraUp.y * f;
        float f7 = this.cameraUp.z * f;
        float f8 = lightMesh4.x[i] - lightMesh.x[i];
        float f9 = lightMesh4.y[i] - lightMesh.y[i];
        float f10 = lightMesh4.z[i] - lightMesh.z[i];
        boolean flag = Math.abs(f8 * this.cameraUp.x + f9 * this.cameraUp.y + f10 * this.cameraUp.z)
            > Math.abs(f8 * this.cameraRight.x + f9 * this.cameraRight.y + f10 * this.cameraRight.z);
        float f11 = flag ? f2 : f5;
        float f12 = flag ? f3 : f6;
        float f13 = flag ? f4 : f7;
        vertexConsumer.vertex(matrix, lightMesh.x[i] - f11, lightMesh.y[i] - f12, lightMesh.z[i] - f13).color(argb);
        vertexConsumer.vertex(matrix, lightMesh.x[i] + f11, lightMesh.y[i] + f12, lightMesh.z[i] + f13).color(argb);
        vertexConsumer.vertex(matrix, lightMesh4.x[i] + f11, lightMesh4.y[i] + f12, lightMesh4.z[i] + f13).color(argb);
        vertexConsumer.vertex(matrix, lightMesh4.x[i] - f11, lightMesh4.y[i] - f12, lightMesh4.z[i] - f13).color(argb);
    }

    private void renderLightning(Matrix4f matrix4f) {
        int color = this.currentColor();
        double d = nowSeconds() / 0.09;
        int i2 = (int)((long)d & 65535L);
        float delta = LightMesh.smoothstep((float)(d - Math.floor(d)));

        for (int j = 0; j < 2; j++) {
            this.lightMesh.begin(this.trailPath.count);
            long minValue = Long.MIN_VALUE;

            for (int k = 0; k < this.trailPath.count; k++) {
                long l = (long)Math.floor(this.trailPath.travelled[k] / LIGHTNING_SEGMENT_LENGTH);
                boolean flag = k == this.trailPath.count - 1;
                if (l != minValue || flag) {
                    minValue = l;
                    float f2 = !flag && k != 0 ? 0.2F * this.size.getValue() * (j == 0 ? 1.0F : 1.7F) : 0.0F;
                    int i3 = (int)l * 31 + j * 7919;
                    this.lightMesh
                        .add(
                            this.trailPath.x[k] + smoothLightningNoise(i3, 1, i2, delta) * f2,
                            this.trailPath.y[k]
                                + this.trailPath.height[k] * 0.55F
                                + smoothLightningNoise(i3, 2, i2, delta) * f2 * 1.3F,
                            this.trailPath.z[k] + smoothLightningNoise(i3, 3, i2, delta) * f2,
                            0.022F * this.size.getValue() * (j == 0 ? 0.75F : 0.35F),
                            this.nodeFade(k)
                                * this.trailPath.presence
                                * (0.75F + 0.25F * smoothLightningNoise(i3, 4, i2, delta))
                        );
                    if (j == 0 && !flag && smoothLightningNoise(i3, 5, i2, delta) > 0.55F) {
                        this.drawLightningBranch(matrix4f, i3, i2, delta, color);
                    }
                }
            }

            this.lightMesh.drawLight(this.immediate, matrix4f, color, j == 0 ? 1.0F : 0.6F, false);
        }
    }

    private void drawLightningBranch(Matrix4f matrix4f, int i, int i2, float delta, int i3) {
        int i4 = this.lightMesh.count - 1;
        float f2 = this.lightMesh.x[i4];
        float f3 = this.lightMesh.y[i4];
        float f4 = this.lightMesh.z[i4];
        this.secondaryMesh.begin(4);

        for (int j = 0; j < 4; j++) {
            float f5 = 0.16F * j * this.size.getValue();
            this.secondaryMesh
                .add(
                    f2
                        + smoothLightningNoise(i, 10, i2, delta) * f5
                        + smoothLightningNoise(i, 20 + j, i2, delta) * 0.05F * j,
                    f3 + smoothLightningNoise(i, 11, i2, delta) * f5 * 1.4F,
                    f4
                        + smoothLightningNoise(i, 12, i2, delta) * f5
                        + smoothLightningNoise(i, 30 + j, i2, delta) * 0.05F * j,
                    this.lightMesh.width[i4] * (0.7F - 0.2F * j),
                    this.lightMesh.alpha[i4] * (0.8F - 0.24F * j)
                );
        }

        this.secondaryMesh.drawLight(this.immediate, matrix4f, i3, 0.8F, false);
    }

    private static float smoothLightningNoise(int i, int i2, int i3, float delta) {
        return MathHelper.lerp(delta, TargetEsp.lightningNoise(i, i2, i3), TargetEsp.lightningNoise(i, i2, i3 + 1));
    }

    private float nodeFade(int i) {
        return LightMesh.smoothstep(this.trailPath.life[i]);
    }

    private void renderParticleSprites(Matrix4f matrix4f, Vec3d vec, float f, boolean flag, boolean flag2) {
        double nowSeconds2 = nowSeconds();
        double lifetimeSeconds = this.lifetimeSeconds();
        int color = this.currentColor();

        for (Particle particle : this.particles) {
            float value3 = MathHelper.clamp((float)((nowSeconds2 - particle.born) / lifetimeSeconds), 0.0F, 1.0F);
            float f2 = (float)(MathHelper.lerp((double)f, particle.prevX, particle.x) - vec.x);
            float f3 = (float)(MathHelper.lerp((double)f, particle.prevY, particle.y) - vec.y);
            float f4 = (float)(MathHelper.lerp((double)f, particle.prevZ, particle.z) - vec.z);
            if (flag) {
                float f5 = (1.0F - value3)
                    * (1.0F - value3)
                    * (0.8F + 0.2F * MathHelper.sin((float)(nowSeconds2 % 1000.0) * 22.0F + particle.seed * 40.0F));
                float f6 = 0.05F * this.size.getValue() * particle.scale * (1.0F - 0.5F * value3);
                if (!flag2) {
                    this.addSpriteQuad(
                        matrix4f,
                        f2,
                        f3,
                        f4,
                        f6 * 6.0F,
                        0.0F,
                        ColorUtil.replAlpha(color, LightMesh.toByte(f5 * 0.4F)),
                        GLOW_SPRITE_LAYER.apply(GLOW_TEXTURE)
                    );
                } else {
                    int i2 = ColorUtil.overCol(color, -1, Math.max(0.0F, 0.9F - value3 * 1.8F));
                    this.lightMesh.begin(2);
                    this.lightMesh
                        .add(
                            f2 - (float)particle.vx * 1.6F,
                            f3 - (float)particle.vy * 1.6F,
                            f4 - (float)particle.vz * 1.6F,
                            f6 * 0.1F,
                            0.0F
                        );
                    this.lightMesh.add(f2, f3, f4, f6 * 0.45F, f5);
                    this.lightMesh
                        .draw(
                            this.immediate.getBuffer(LightMesh.FILL), matrix4f, LightMesh.CORE_OFFSETS, LightMesh.CORE_ALPHA, 1.0F, i2, 1.0F
                        );
                }
            } else {
                float f7 = LightMesh.smoothstep(value3 / 0.12F);
                float f8 = 1.0F - LightMesh.smoothstep((value3 - 0.2F) / 0.8F);
                float f9 = this.size.getValue() * particle.scale * (0.28F + 0.75F * MathHelper.sqrt(value3));
                this.addSpriteQuad(
                    matrix4f,
                    f2,
                    f3,
                    f4,
                    f9,
                    particle.seed * 6.28F + value3 * (particle.seed > 0.5F ? 1.4F : -1.4F),
                    ColorUtil.replAlpha(ColorUtil.overCol(color, -1, 0.25F * (1.0F - value3)), LightMesh.toByte(f7 * f8 * 0.42F)),
                    SMOKE_LAYER.apply(SMOKE_TEXTURE)
                );
            }
        }
    }

    private void addSpriteQuad(Matrix4f matrix, float f, float f2, float f3, float f4, float value3, int argb, RenderLayer renderLayer) {
        float f5 = MathHelper.cos(value3) * f4 * 0.5F;
        float f6 = MathHelper.sin(value3) * f4 * 0.5F;
        float f7 = this.cameraRight.x * f5 + this.cameraUp.x * f6;
        float f8 = this.cameraRight.y * f5 + this.cameraUp.y * f6;
        float f9 = this.cameraRight.z * f5 + this.cameraUp.z * f6;
        float f10 = this.cameraUp.x * f5 - this.cameraRight.x * f6;
        float f11 = this.cameraUp.y * f5 - this.cameraRight.y * f6;
        float f12 = this.cameraUp.z * f5 - this.cameraRight.z * f6;
        VertexConsumer buffer = this.immediate.getBuffer(renderLayer);
        buffer.vertex(matrix, f - f7 - f10, f2 - f8 - f11, f3 - f9 - f12).texture(0.0F, 1.0F).color(argb);
        buffer.vertex(matrix, f + f7 - f10, f2 + f8 - f11, f3 + f9 - f12).texture(1.0F, 1.0F).color(argb);
        buffer.vertex(matrix, f + f7 + f10, f2 + f8 + f11, f3 + f9 + f12).texture(1.0F, 0.0F).color(argb);
        buffer.vertex(matrix, f - f7 + f10, f2 - f8 + f11, f3 - f9 + f12).texture(0.0F, 0.0F).color(argb);
    }

    private int currentColor() {
        return switch (this.colorMode.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Custom" -> this.trailColor.getValue();
            default -> ColorUtil.getClientColor1(1);
        };
    }

    private static Function<Identifier, RenderLayer> spriteLayer(String name, BlendFunction blendFunction) {
        RenderPipeline renderPipeline = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
                .withLocation(Identifier.of("client", "pipeline/" + name))
                .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
                .withCull(false)
                .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                .withDepthWrite(false)
                .withBlend(blendFunction)
                .build()
        );
        return Util.memoize(
            id -> RenderLayer.of(
                name, RenderSetup.builder(renderPipeline).texture("Sampler0", id).translucent().expectedBufferSize(65536).build()
            )
        );
    }

    @Environment(EnvType.CLIENT)
    private static final class Particle {
        double x;
        double y;
        double z;
        double prevX;
        double prevY;
        double prevZ;
        double vx;
        double vy;
        double vz;
        final double born;
        final float seed;
        final float scale;

        Particle(Vec3d vec, double vx, double vy, double vz, double born, float seed, float scale) {
            this.x = this.prevX = vec.x;
            this.y = this.prevY = vec.y;
            this.z = this.prevZ = vec.z;
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
            this.born = born;
            this.seed = seed;
            this.scale = scale;
        }
    }
}
