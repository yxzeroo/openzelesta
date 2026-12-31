package zelesta.topka.features.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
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
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.render.BillboardEffects;

@ModuleInfo(
    name = "Floating Pets",
    desc = "Floating 3D pet",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class FloatingPets extends Module {
    private static final Identifier SPARKLE_TEXTURE = Identifier.of("client", "textures/particles/sparkle.png");
    private static final RenderPipeline PET_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/floating_pets"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(true)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderLayer PET_LAYER = RenderLayer.of(
        "floating_pets", RenderSetup.builder(PET_PIPELINE).expectedBufferSize(262144).build()
    );
    public final ModeSetting pet = new ModeSetting(this, "Pet", "Dragon", "Jellyfish", "Rune Orb", "Ghost", "Bee");
    public final ModeSetting position = new ModeSetting(this, "Position", "Shoulder", "Orbit", "Behind");
    public final SliderSetting size = new SliderSetting(this, "Size", 1.15F, 0.5F, 2.4F, 0.05F);
    public final ModeSetting colorMode = new ModeSetting(this, "Color mode", "Theme", "Natural", "Custom");
    public final ColorSetting customColor = new ColorSetting(this, "Custom color", -8691201).setVisible(() -> this.colorMode.is("Custom"));
    public final BooleanSetting sparkleTrail = new BooleanSetting(this, "Sparkle trail", true);
    public final BooleanSetting inFirstPerson = new BooleanSetting(this, "In first person", true);
    private final BufferAllocator bufferAllocator = new BufferAllocator(524288);
    private final List<Particle> sparkles = new ArrayList<>();
    private final Random random = new Random();
    private final Quaternionf petRotation = new Quaternionf();
    private final Vector3f rotatedVertex = new Vector3f();
    private Vec3d smoothedPosition;
    private float petYaw;
    private long lastFrameNanos = System.nanoTime();
    private long lastSparkleTime;

    @Override
    protected void onDisable() {
        this.reset();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.reset();
    }

    private void reset() {
        this.smoothedPosition = null;
        this.sparkles.clear();
        this.lastFrameNanos = System.nanoTime();
    }

    @EventHandler
    public void onTick(EventTick event) {
        long currentTimeMillis = System.currentTimeMillis();
        this.sparkles.removeIf(particle -> currentTimeMillis - particle.born > 700L);

        for (Particle sparkle : this.sparkles) {
            sparkle.pos = sparkle.pos.add(sparkle.vel);
            sparkle.vel = sparkle.vel.multiply(0.92).add(0.0, 0.002, 0.0);
        }
    }

    private int primaryColor() {
        if (this.colorMode.is("Theme")) {
            return ColorUtil.getClientColor1(1);
        }

        if (this.colorMode.is("Custom")) {
            return this.customColor.getValue();
        }

        switch (this.pet.getValue()) {
            case "Jellyfish":
                return -11870498;
            case "Bee":
                return -13784;
            case "Ghost":
                return -1313537;
            case "Rune Orb":
                return -8691201;
        }

        return -13950147;
    }

    private int secondaryColor() {
        if (this.colorMode.is("Theme")) {
            return ColorUtil.overCol(ColorUtil.getClientColor1(1), -1, 0.4F);
        }

        if (this.colorMode.is("Custom")) {
            return ColorUtil.overCol(this.customColor.getValue(), -1, 0.4F);
        }

        switch (this.pet.getValue()) {
            case "Jellyfish":
                return -4653057;
            case "Bee":
                return -3418;
            case "Ghost":
                return -5313537;
            case "Rune Orb":
                return -3099649;
        }

        return -5745161;
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (mc.player != null && mc.world != null) {
            if (!mc.options.getPerspective().isFirstPerson() || this.inFirstPerson.getValue()) {
                long nanoTime = System.nanoTime();
                float f = MathHelper.clamp((float)(nanoTime - this.lastFrameNanos) / 1.0E9F, 0.0F, 0.1F);
                this.lastFrameNanos = nanoTime;
                double d = nanoTime / 1.0E9;
                float tickDelta = event.getTickDelta();
                double d2 = MathHelper.lerp((double)tickDelta, mc.player.lastRenderX, mc.player.getX());
                double d3 = MathHelper.lerp((double)tickDelta, mc.player.lastRenderY, mc.player.getY());
                double d4 = MathHelper.lerp((double)tickDelta, mc.player.lastRenderZ, mc.player.getZ());
                float petYaw = MathHelper.lerpAngleDegrees(tickDelta, mc.player.lastBodyYaw, mc.player.bodyYaw);
                double radians = Math.toRadians(petYaw);
                double d5 = Math.sin(d * 2.5) * 0.1;
                Vec3d vec3d = switch (this.position.getValue()) {
                    case "Orbit" -> new Vec3d(
                        d2 + Math.cos(d * 1.1) * 1.35, d3 + 1.45 + d5, d4 + Math.sin(d * 1.1) * 1.35
                    );
                    case "Behind" -> new Vec3d(d2 + Math.sin(radians) * 1.25, d3 + 1.65 + d5, d4 - Math.cos(radians) * 1.25);
                    default -> new Vec3d(
                        d2 - Math.cos(radians) * 0.68 + Math.sin(radians) * 0.15,
                        d3 + 1.82 + d5,
                        d4 - Math.sin(radians) * 0.68 - Math.cos(radians) * 0.15
                    );
                };
                if (this.smoothedPosition != null && !(this.smoothedPosition.squaredDistanceTo(vec3d) > 64.0)) {
                    double delta = 1.0 - Math.exp(-f * 8.0);
                    this.smoothedPosition = this.smoothedPosition.lerp(vec3d, delta);
                    this.petYaw = this.petYaw + MathHelper.wrapDegrees(petYaw - this.petYaw) * (float)delta;
                } else {
                    this.smoothedPosition = vec3d;
                    this.petYaw = petYaw;
                }

                Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
                Matrix4f positionMatrix = event.getMatrixStack().peek().getPositionMatrix();
                float scale = this.size.getValue();
                this.petRotation.identity().rotateY((float)Math.toRadians(-this.petYaw)).rotateX((float)(Math.sin(d * 1.8) * 0.06));
                if (this.position.is("Orbit")) {
                    this.petRotation.identity().rotateY((float)(-d * 1.1)).rotateX((float)(Math.sin(d * 1.8) * 0.08));
                }

                int primaryColor = this.primaryColor();
                int secondaryColor = this.secondaryColor();
                float originX = (float)(this.smoothedPosition.x - cameraPos.x);
                float originY = (float)(this.smoothedPosition.y - cameraPos.y);
                float originZ = (float)(this.smoothedPosition.z - cameraPos.z);
                Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
                VertexConsumer buffer = immediate.getBuffer(PET_LAYER);
                PetPainter helper = new PetPainter(buffer, positionMatrix, originX, originY, originZ, this.petRotation, scale);
                switch (this.pet.getValue()) {
                    case "Jellyfish" -> this.drawJellyfish(helper, d, primaryColor, secondaryColor);
                    case "Bee" -> this.drawBee(helper, d, primaryColor, secondaryColor);
                    case "Ghost" -> this.drawGhost(helper, d, primaryColor, secondaryColor);
                    case "Rune Orb" -> this.drawRuneOrb(helper, d, primaryColor, secondaryColor);
                    default -> this.drawDragon(helper, d, primaryColor, secondaryColor);
                }

                long currentTimeMillis = System.currentTimeMillis();
                if (this.sparkleTrail.getValue() && currentTimeMillis - this.lastSparkleTime > 70L && this.sparkles.size() < 48) {
                    this.lastSparkleTime = currentTimeMillis;
                    this.sparkles
                        .add(
                            new Particle(
                                this.smoothedPosition
                                    .add(
                                        (this.random.nextDouble() - 0.5) * 0.2,
                                        (this.random.nextDouble() - 0.5) * 0.2,
                                        (this.random.nextDouble() - 0.5) * 0.2
                                    ),
                                new Vec3d(
                                    (this.random.nextDouble() - 0.5) * 0.01,
                                    this.random.nextDouble() * 0.01,
                                    (this.random.nextDouble() - 0.5) * 0.01
                                ),
                                currentTimeMillis,
                                secondaryColor
                            )
                        );
                }

                for (Particle particle : this.sparkles) {
                    float f7 = (float)(currentTimeMillis - particle.born) / 700.0F;
                    if (!(f7 >= 1.0F)) {
                        float f8 = 1.0F - f7;
                        BillboardEffects.draw(
                            immediate,
                            positionMatrix,
                            SPARKLE_TEXTURE,
                            mc.gameRenderer.getCamera(),
                            cameraPos,
                            particle.pos,
                            0.14F * scale * f8,
                            f7 * 120.0F,
                            ColorUtil.replAlpha(particle.color, (int)(200.0F * f8)),
                            true
                        );
                    }
                }

                immediate.draw();
            }
        }
    }

    private void drawDragon(PetPainter helper, double d, int i, int i2) {
        int i3 = ColorUtil.overCol(i, -9882, 0.4F);
        int i4 = ColorUtil.overCol(i, -727878, 0.55F);
        double d2 = Math.sin(d * 6.5) * 0.55;
        helper.box(0.0, -d2 * 0.02, 0.0, 0.09, 0.085, 0.13, i);
        helper.box(0.0, -0.01, -0.1, 0.07, 0.065, 0.08, i);
        helper.tube(0.0, 0.04, 0.1, 0.0, 0.15, 0.17, 0.05, 0.043, i);
        helper.box(0.0, 0.16, 0.2, 0.075, 0.068, 0.08, i);
        helper.box(0.0, 0.135, 0.27, 0.052, 0.032, 0.08, ColorUtil.overCol(i, i3, 0.25F));
        helper.eyes(0.042, 0.175, 0.282, 0.016, i2);

        for (int b = -1; b <= 1; b += 2) {
            helper.tube(b * 0.035, 0.21, 0.18, b * 0.068, 0.25, 0.09, 0.016, 0.003, i4);
            double d3 = 0.35 + d2;
            double d4 = b * 0.26 * Math.cos(d3);
            double d5 = 0.06 + 0.18 * Math.sin(d3);
            helper.tri(
                b * 0.06,
                0.06,
                0.04,
                d4,
                d5,
                -0.02,
                b * 0.07,
                0.0,
                -0.09,
                ColorUtil.replAlpha(ColorUtil.overCol(i, i2, 0.38F), 205)
            );
            helper.tri(
                b * 0.06,
                0.06,
                0.04,
                d4 * 0.65,
                d5 + 0.04,
                0.06,
                d4,
                d5,
                -0.02,
                ColorUtil.replAlpha(ColorUtil.overCol(i, i2, 0.2F), 215)
            );
            helper.tube(b * 0.06, 0.06, 0.04, d4, d5, -0.02, 0.015, 0.007, i3);
        }

        double d6 = 0.0;
        double d7 = -0.01;
        double d8 = -0.14;

        for (int j = 1; j <= 8; j++) {
            double d9 = j / 8.0;
            double d10 = Math.sin(d * 2.8 - d9 * 3.0) * 0.08 * d9;
            double d11 = -0.01 - d9 * 0.06 + d9 * d9 * 0.09;
            double d12 = -0.15 - d9 * 0.28;
            helper.tube(d6, d7, d8, d10, d11, d12, 0.04 * (1.0 - d9 * 0.7), 0.036 * (1.0 - d9 * 0.7), i);
            d6 = d10;
            d7 = d11;
            d8 = d12;
        }

        helper.box(d6, d7, d8, 0.03, 0.02, 0.055, i2);
    }

    private void drawJellyfish(PetPainter helper, double d, int i, int i2) {
        double d2 = Math.pow(Math.max(0.0, Math.sin(d * 2.6)), 2.5);
        double d3 = 0.19 + d2 * 0.03;
        double d4 = 0.14 - d2 * 0.025;
        helper.sphere(0.0, 0.0, 0.0, d3 * 0.48, d4 * 0.55, d3 * 0.48, 6, 10, i2);
        helper.sphere(0.0, 0.01, 0.0, d3, d4, d3, 7, 14, ColorUtil.replAlpha(ColorUtil.overCol(i, -1, 0.25F), 140));
        helper.eyes(0.065, 0.015, d3 * 0.9, 0.018, i2);

        for (int j = 0; j < 8; j++) {
            double d5 = d * 0.35 + j * Math.PI / 4.0;
            double d6 = Math.cos(d5) * d3 * 0.7;
            double d7 = -d4 * 0.45;
            double d8 = Math.sin(d5) * d3 * 0.7;

            for (int k = 1; k <= 6; k++) {
                double d9 = k / 6.0;
                double d10 = Math.cos(d5) * d3 * (0.7 - d9 * 0.25) + Math.sin(d * 2.4 - d9 * 4.0 + j) * 0.06 * d9;
                double d11 = -d4 * 0.45 - d9 * 0.34;
                double d12 = Math.sin(d5) * d3 * (0.7 - d9 * 0.25) + Math.cos(d * 2.1 - d9 * 3.5 + j) * 0.05 * d9;
                helper.tube(
                    d6,
                    d7,
                    d8,
                    d10,
                    d11,
                    d12,
                    0.012 * (1.0 - d9 * 0.6),
                    0.01 * (1.0 - d9 * 0.6),
                    ColorUtil.replAlpha(i2, (int)(220.0 * (1.0 - d9 * 0.55)))
                );
                d6 = d10;
                d7 = d11;
                d8 = d12;
            }
        }
    }

    private void drawRuneOrb(PetPainter helper, double d, int i, int i2) {
        double d2 = 1.0 + Math.pow(Math.max(0.0, Math.sin(d * 2.8)), 4.0) * 0.14;
        helper.sphere(0.0, 0.0, 0.0, 0.11 * d2, 0.11 * d2, 0.11 * d2, 6, 12, ColorUtil.overCol(i2, -1, 0.35F));
        helper.sphere(0.0, 0.0, 0.0, 0.145, 0.145, 0.145, 6, 12, ColorUtil.replAlpha(i, 120));
        helper.eyes(0.048, 0.025, 0.135, 0.016, i2);

        for (int j = 0; j < 2; j++) {
            double d3 = d * (0.9 + j * 0.5) + j * 1.5;
            double d4 = 0.55 + j * 1.05 + Math.sin(d * 0.7 + j) * 0.25;
            helper.ring(0.22 + j * 0.04, 0.012, d3, d4, j == 0 ? i2 : ColorUtil.replAlpha(i, 220));
        }
    }

    private void drawGhost(PetPainter helper, double d, int i, int i2) {
        int i3 = ColorUtil.replAlpha(ColorUtil.overCol(i, -1, 0.3F), 220);
        helper.sphere(0.0, 0.04, 0.0, 0.14, 0.13, 0.14, 7, 12, i3);

        for (int j = 0; j < 8; j++) {
            double d2 = j * Math.PI / 4.0;
            double d3 = Math.sin(d * 4.5 + j * 1.4) * 0.03;
            helper.tube(
                Math.cos(d2) * 0.11,
                0.01,
                Math.sin(d2) * 0.11,
                Math.cos(d2) * 0.145,
                -0.15 + d3,
                Math.sin(d2) * 0.145,
                0.048,
                0.022,
                i3
            );
        }

        helper.eyes(0.048, 0.05, 0.135, 0.019, i2);

        for (int b = -1; b <= 1; b += 2) {
            double d4 = Math.sin(d * 3.0 + b) * 0.25;
            helper.tube(b * 0.13, -0.01, 0.01, b * 0.19, -0.06 + d4 * 0.07, 0.04, 0.028, 0.022, i3);
        }
    }

    private void drawBee(PetPainter helper, double d, int i, int i2) {
        int i3 = -13950440;
        helper.box(0.0, 0.0, 0.0, 0.105, 0.09, 0.145, i);
        helper.box(0.0, 0.0, -0.075, 0.107, 0.092, 0.024, i3);
        helper.box(0.0, 0.0, 0.0, 0.107, 0.092, 0.024, i3);
        helper.box(0.0, 0.0, 0.075, 0.107, 0.092, 0.024, i3);
        helper.eyes(0.045, 0.025, 0.148, 0.017, i2);
        double d2 = Math.sin(d * 34.0) * 0.06;
        int i4 = ColorUtil.replAlpha(-1378305, 165);

        for (int b = -1; b <= 1; b += 2) {
            helper.tri(b * 0.03, 0.092, 0.02, b * 0.21, 0.13 + d2, -0.04, b * 0.11, 0.12 + d2, 0.08, i4);
            helper.tube(b * 0.035, 0.08, 0.12, b * 0.06, 0.14, 0.16, 0.005, 0.003, i3);
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class PetPainter {
        private final VertexConsumer vertexConsumer;
        private final Matrix4f positionMatrix;
        private final float originX;
        private final float originY;
        private final float originZ;
        private final Quaternionf rotation;
        private final float scale;
        private final Vector3f transformedVertex = new Vector3f();

        PetPainter(VertexConsumer vertexConsumer, Matrix4f matrix4f, float originX, float originY, float originZ, Quaternionf quaternionf, float scale) {
            this.vertexConsumer = vertexConsumer;
            this.positionMatrix = matrix4f;
            this.originX = originX;
            this.originY = originY;
            this.originZ = originZ;
            this.rotation = quaternionf;
            this.scale = scale;
        }

        private void vertex(double d, double d2, double d3, int argb) {
            this.transformedVertex.set((float)(d * this.scale), (float)(d2 * this.scale), (float)(d3 * this.scale));
            this.rotation.transform(this.transformedVertex);
            this.vertexConsumer
                .vertex(this.positionMatrix, this.originX + this.transformedVertex.x, this.originY + this.transformedVertex.y, this.originZ + this.transformedVertex.z)
                .color(argb);
        }

        void quad(
            double d,
            double d2,
            double d3,
            double d4,
            double d5,
            double d6,
            double d7,
            double d8,
            double d9,
            double d10,
            double d11,
            double d12,
            int argb
        ) {
            this.vertex(d, d2, d3, argb);
            this.vertex(d4, d5, d6, argb);
            this.vertex(d7, d8, d9, argb);
            this.vertex(d10, d11, d12, argb);
        }

        void tri(
            double d,
            double d2,
            double d3,
            double d4,
            double d5,
            double d6,
            double d7,
            double d8,
            double d9,
            int argb
        ) {
            this.quad(d, d2, d3, d4, d5, d6, d7, d8, d9, d7, d8, d9, argb);
        }

        void box(double d, double d2, double d3, double d4, double d5, double d6, int argb) {
            double d7 = d - d4;
            double d8 = d + d4;
            double d9 = d2 - d5;
            double d10 = d2 + d5;
            double d11 = d3 - d6;
            double d12 = d3 + d6;
            int argb2 = ColorUtil.overCol(argb, -1, 0.14F);
            int argb3 = ColorUtil.multDark(argb, 0.78F);
            this.quad(d7, d9, d12, d8, d9, d12, d8, d10, d12, d7, d10, d12, argb);
            this.quad(d8, d9, d11, d7, d9, d11, d7, d10, d11, d8, d10, d11, argb3);
            this.quad(d7, d9, d11, d7, d9, d12, d7, d10, d12, d7, d10, d11, argb3);
            this.quad(d8, d9, d12, d8, d9, d11, d8, d10, d11, d8, d10, d12, argb);
            this.quad(d7, d10, d12, d8, d10, d12, d8, d10, d11, d7, d10, d11, argb2);
            this.quad(d7, d9, d11, d8, d9, d11, d8, d9, d12, d7, d9, d12, argb3);
        }

        void sphere(double d, double d2, double d3, double d4, double d5, double d6, int i, int i2, int argb) {
            for (int j = 0; j < i; j++) {
                double d7 = Math.PI * j / i;
                double d8 = Math.PI * (j + 1) / i;

                for (int k = 0; k < i2; k++) {
                    double d9 = (Math.PI * 2) * k / i2;
                    double d10 = (Math.PI * 2) * (k + 1) / i2;
                    this.quad(
                        d + d4 * Math.sin(d7) * Math.cos(d9),
                        d2 + d5 * Math.cos(d7),
                        d3 + d6 * Math.sin(d7) * Math.sin(d9),
                        d + d4 * Math.sin(d8) * Math.cos(d9),
                        d2 + d5 * Math.cos(d8),
                        d3 + d6 * Math.sin(d8) * Math.sin(d9),
                        d + d4 * Math.sin(d8) * Math.cos(d10),
                        d2 + d5 * Math.cos(d8),
                        d3 + d6 * Math.sin(d8) * Math.sin(d10),
                        d + d4 * Math.sin(d7) * Math.cos(d10),
                        d2 + d5 * Math.cos(d7),
                        d3 + d6 * Math.sin(d7) * Math.sin(d10),
                        argb
                    );
                }
            }
        }

        void tube(double d, double d2, double d3, double d4, double d5, double d6, double d7, double d8, int argb) {
            double d9 = d4 - d;
            double d10 = d5 - d2;
            double d11 = d6 - d3;
            double d12 = Math.sqrt(d9 * d9 + d10 * d10 + d11 * d11);
            if (!(d12 < 1.0E-5)) {
                d9 /= d12;
                d10 /= d12;
                d11 /= d12;
                double d13 = Math.abs(d10) < 0.9 ? 0.0 : 1.0;
                double d14 = Math.abs(d10) < 0.9 ? 1.0 : 0.0;
                double d15 = 0.0;
                double d16 = d10 * d15 - d11 * d14;
                double d17 = d11 * d13 - d9 * d15;
                double d18 = d9 * d14 - d10 * d13;
                double d19 = Math.sqrt(d16 * d16 + d17 * d17 + d18 * d18);
                d16 /= d19;
                d17 /= d19;
                d18 /= d19;
                double d20 = d10 * d18 - d11 * d17;
                double d21 = d11 * d16 - d9 * d18;
                double d22 = d9 * d17 - d10 * d16;
                int b = 6;

                for (int j = 0; j < b; j++) {
                    double d23 = (Math.PI * 2) * j / b;
                    double d24 = (Math.PI * 2) * (j + 1) / b;
                    double d25 = Math.cos(d23);
                    double d26 = Math.sin(d23);
                    double d27 = Math.cos(d24);
                    double d28 = Math.sin(d24);
                    this.quad(
                        d + (d16 * d25 + d20 * d26) * d7,
                        d2 + (d17 * d25 + d21 * d26) * d7,
                        d3 + (d18 * d25 + d22 * d26) * d7,
                        d4 + (d16 * d25 + d20 * d26) * d8,
                        d5 + (d17 * d25 + d21 * d26) * d8,
                        d6 + (d18 * d25 + d22 * d26) * d8,
                        d4 + (d16 * d27 + d20 * d28) * d8,
                        d5 + (d17 * d27 + d21 * d28) * d8,
                        d6 + (d18 * d27 + d22 * d28) * d8,
                        d + (d16 * d27 + d20 * d28) * d7,
                        d2 + (d17 * d27 + d21 * d28) * d7,
                        d3 + (d18 * d27 + d22 * d28) * d7,
                        argb
                    );
                }
            }
        }

        void ring(double d, double d2, double d3, double d4, int argb) {
            Quaternionf quaternionf = new Quaternionf().rotationY((float)d3).rotateX((float)d4);
            Vector3f vector3f = new Vector3f();
            Vector3f vector3f3 = new Vector3f();
            Vector3f vector3f4 = new Vector3f();
            Vector3f vector3f5 = new Vector3f();
            int b = 24;

            for (int j = 0; j < b; j++) {
                double d5 = (Math.PI * 2) * j / b;
                double d6 = (Math.PI * 2) * (j + 1) / b;
                double d7 = d - d2;
                double d8 = d + d2;
                vector3f.set((float)(Math.cos(d5) * d7), 0.0F, (float)(Math.sin(d5) * d7));
                vector3f3.set((float)(Math.cos(d5) * d8), 0.0F, (float)(Math.sin(d5) * d8));
                vector3f4.set((float)(Math.cos(d6) * d8), 0.0F, (float)(Math.sin(d6) * d8));
                vector3f5.set((float)(Math.cos(d6) * d7), 0.0F, (float)(Math.sin(d6) * d7));
                quaternionf.transform(vector3f);
                quaternionf.transform(vector3f3);
                quaternionf.transform(vector3f4);
                quaternionf.transform(vector3f5);
                this.quad(vector3f.x, vector3f.y, vector3f.z, vector3f3.x, vector3f3.y, vector3f3.z, vector3f4.x, vector3f4.y, vector3f4.z, vector3f5.x, vector3f5.y, vector3f5.z, argb);
            }
        }

        void eyes(double d, double d2, double d3, double d4, int i) {
            for (int b = -1; b <= 1; b += 2) {
                this.box(b * d, d2, d3, d4, d4 * 0.9, d4 * 0.35, -15461348);
                this.box(b * d - d4 * 0.2, d2 + d4 * 0.2, d3 + d4 * 0.3, d4 * 0.38, d4 * 0.38, d4 * 0.16, i);
            }
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class Particle {
        Vec3d pos;
        Vec3d vel;
        final long born;
        final int color;

        Particle(Vec3d pos, Vec3d vel, long born, int color) {
            this.pos = pos;
            this.vel = vel;
            this.born = born;
            this.color = color;
        }
    }
}
