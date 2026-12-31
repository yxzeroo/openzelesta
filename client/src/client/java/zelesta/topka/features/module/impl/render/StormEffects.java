package zelesta.topka.features.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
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
import net.minecraft.entity.Entity;
import net.minecraft.entity.LightningEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap.Type;
import org.joml.Matrix4f;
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
import zelesta.topka.other.theme.ThemeProvider;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Storm Effects",
    desc = "Replaces lightning and adds cosmetic strikes in any weather",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class StormEffects extends Module {
    public final ModeSetting style = new ModeSetting(this, "Style", "Realistic", "Column", "Spear");
    public final ModeSetting colorMode = new ModeSetting(this, "Color", "Theme", "Violet", "Blue", "Custom");
    public final ColorSetting customColor = new ColorSetting(this, "Custom color", -5010177).setVisible(() -> this.colorMode.is("Custom"));
    public final SliderSetting duration = new SliderSetting(this, "Duration", 1.0F, 0.5F, 3.0F, 0.1F);
    public final SliderSetting thickness = new SliderSetting(this, "Thickness", 1.0F, 0.4F, 3.0F, 0.05F);
    public final BooleanSetting hideVanilla = new BooleanSetting(this, "Hide vanilla bolt", true);
    public final BooleanSetting ambience = new BooleanSetting(this, "Ambience strikes", true);
    private static final float BOLT_HEIGHT = 96.0F;
    private static final float STRIKE_DELAY_SECONDS = 0.18F;
    private static final float SPEAR_LINGER_SECONDS = 1.6F;
    private static final RenderLayer STORM_LAYER = RenderLayer.of(
        "storm_bolt",
        RenderSetup.builder(
                RenderPipelines.register(
                    RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                        .withLocation(Identifier.of("client", "pipeline/storm_bolt"))
                        .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
                        .withCull(false)
                        .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                        .withDepthWrite(false)
                        .withBlend(BlendFunction.LIGHTNING)
                        .build()
                )
            )
            .translucent()
            .expectedBufferSize(131072)
            .build()
    );
    private final List<Particle> bolts = new ArrayList<>();
    private final Set<Integer> seenLightningIds = new HashSet<>();
    private final BufferAllocator bufferAllocator = new BufferAllocator(131072);
    private final Random random = new Random();
    private long nextStrikeTime;

    public static StormEffects get() {
        return Instance.get(StormEffects.class);
    }

    public static boolean hidesVanilla() {
        StormEffects stormEffects = get();
        return stormEffects != null && stormEffects.isEnabled() && stormEffects.hideVanilla.getValue();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.reset();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.reset();
    }

    private void reset() {
        this.bolts.clear();
        this.seenLightningIds.clear();
        this.nextStrikeTime = 0L;
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.world != null && mc.player != null) {
            Set<Integer> set2 = new HashSet<>();

            for (Entity entity : mc.world.getEntities()) {
                if (entity instanceof LightningEntity lightningEntity) {
                    set2.add(lightningEntity.getId());
                    if (this.seenLightningIds.add(lightningEntity.getId())) {
                        this.spawnBolt(lightningEntity.getEntityPos(), lightningEntity.seed);
                    }
                }
            }

            this.seenLightningIds.retainAll(set2);
            this.tickAmbientStrikes();
        }
    }

    private void tickAmbientStrikes() {
        if (this.ambience.getValue() && mc.world.getDimension().hasSkyLight() && !mc.world.getDimension().hasCeiling()) {
            Camera camera = mc.gameRenderer.getCamera();
            if (camera.isReady()) {
                long currentTimeMillis = System.currentTimeMillis();
                if (this.nextStrikeTime == 0L) {
                    this.nextStrikeTime = currentTimeMillis + 1500L;
                }

                if (currentTimeMillis >= this.nextStrikeTime) {
                    double radians = Math.toRadians(camera.getYaw() + this.random.nextDouble(-18.0, 18.0));
                    double d = this.random.nextDouble(20.0, 36.0);
                    Vec3d cameraPos = camera.getCameraPos();
                    int i = MathHelper.floor(cameraPos.x - Math.sin(radians) * d);
                    int i2 = MathHelper.floor(cameraPos.z + Math.cos(radians) * d);
                    if (!mc.world.isChunkLoaded(i >> 4, i2 >> 4)) {
                        this.nextStrikeTime = currentTimeMillis + 500L;
                    } else {
                        this.nextStrikeTime = currentTimeMillis + 4000L + this.random.nextInt(9000);
                        int topY = mc.world.getTopY(Type.MOTION_BLOCKING, i, i2);
                        Vec3d pos = new Vec3d(i + 0.5, topY, i2 + 0.5);
                        this.spawnBolt(pos, this.random.nextLong());
                        mc.world
                            .playSoundClient(
                                pos.x,
                                pos.y,
                                pos.z,
                                SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER,
                                SoundCategory.WEATHER,
                                3.0F,
                                0.8F + this.random.nextFloat() * 0.2F,
                                true
                            );
                    }
                }
            }
        } else {
            this.nextStrikeTime = 0L;
        }
    }

    private void spawnBolt(Vec3d pos, long l) {
        Random random = new Random(l);
        List<float[]> main = new ArrayList<>();
        List<List<float[]>> branches = new ArrayList<>();
        String style = this.style.getValue();
        if (style.equals("Realistic")) {
            float[] floats = new float[]{(random.nextFloat() - 0.5F) * 14.0F, 96.0F, (random.nextFloat() - 0.5F) * 14.0F};
            main = fractalPath(random, floats, new float[]{0.0F, 0.0F, 0.0F}, 7, 9.0F);
            int i = 4 + random.nextInt(4);

            for (int j = 0; j < i; j++) {
                boolean flag = j < 2;
                int i2 = flag ? main.size() * 8 / 10 : main.size() / 10;
                int i3 = flag ? main.size() * 95 / 100 : main.size() * 8 / 10;
                float[] floats2 = main.get(i2 + random.nextInt(i3 - i2));
                float value = random.nextFloat() * (float) (Math.PI * 2);
                float f = flag ? 4.0F + random.nextFloat() * 6.0F : 8.0F + random.nextFloat() * 18.0F;
                float[] floats3 = new float[]{
                    floats2[0] + MathHelper.cos(value) * f * 0.6F,
                    Math.max(0.0F, floats2[1] - f),
                    floats2[2] + MathHelper.sin(value) * f * 0.6F
                };
                branches.add(fractalPath(random, floats2, floats3, 4, f * 0.18F));
            }
        } else {
            main.add(new float[]{0.0F, 96.0F, 0.0F});
            main.add(new float[]{0.0F, 0.0F, 0.0F});
        }

        this.bolts.add(new Particle(pos, System.currentTimeMillis(), style, main, branches));

        while (this.bolts.size() > 16) {
            this.bolts.remove(0);
        }
    }

    private static List<float[]> fractalPath(Random random, float[] floats, float[] floats2, int i, float f) {
        List<float[]> floats3 = new ArrayList<>();
        floats3.add(floats);
        floats3.add(floats2);
        float f2 = f;

        for (int j = 0; j < i; j++) {
            List<float[]> floats4 = new ArrayList<>();

            for (int k = 0; k < floats3.size() - 1; k++) {
                float[] floats5 = floats3.get(k);
                float[] floats6 = floats3.get(k + 1);
                floats4.add(floats5);
                floats4.add(
                    new float[]{
                        (floats5[0] + floats6[0]) * 0.5F + (random.nextFloat() - 0.5F) * f2,
                        (floats5[1] + floats6[1]) * 0.5F + (random.nextFloat() - 0.5F) * f2 * 0.25F,
                        (floats5[2] + floats6[2]) * 0.5F + (random.nextFloat() - 0.5F) * f2
                    }
                );
            }

            floats4.add(floats3.get(floats3.size() - 1));
            floats3 = floats4;
            f2 *= 0.55F;
        }

        return floats3;
    }

    private int resolveColor() {
        return switch (this.colorMode.getValue()) {
            case "Blue" -> -8406785;
            case "Theme" -> ThemeProvider.getVisualColor();
            case "Custom" -> this.customColor.getValue();
            default -> -5010177;
        };
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (mc.world != null && !this.bolts.isEmpty()) {
            long currentTimeMillis = System.currentTimeMillis();
            float duration = this.duration.getValue();
            this.bolts.removeIf(particle -> (float)(currentTimeMillis - particle.born()) / 1000.0F > duration + (particle.style().equals("Spear") ? 1.6F : 0.0F));
            if (!this.bolts.isEmpty()) {
                Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
                Matrix4f positionMatrix = event.getMatrixStack().peek().getPositionMatrix();
                Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
                VertexConsumer buffer = immediate.getBuffer(STORM_LAYER);
                int color = this.resolveColor();
                float thickness = this.thickness.getValue();

                for (Particle bolt : this.bolts) {
                    boolean flag = bolt.style().equals("Column");
                    boolean flag2 = bolt.style().equals("Spear");
                    float f3 = (float)(currentTimeMillis - bolt.born()) / 1000.0F;
                    float f4 = (float)(bolt.pos().x - cameraPos.x);
                    float f5 = (float)(bolt.pos().y - cameraPos.y);
                    float f6 = (float)(bolt.pos().z - cameraPos.z);
                    float f7 = flashIntensity(f3, duration);
                    float f8 = Math.min(1.0F, f3 / 0.18F);
                    float f9 = 96.0F * (1.0F - f8);
                    if (f7 > 0.01F) {
                        float f10 = (flag ? 0.45F : (flag2 ? 0.1F : 0.09F)) * thickness;
                        float f11 = (flag ? 2.2F : (flag2 ? 0.7F : 0.6F)) * thickness;
                        int argb = ColorUtil.reAlphaInt(color, Math.round(f7 * 110.0F));
                        int argb2 = ColorUtil.reAlphaInt(ColorUtil.interpolateColor(color, -1, 0.8F), Math.round(f7 * 255.0F));
                        this.drawBoltPath(buffer, positionMatrix, bolt.main(), f4, f5, f6, f9, f11, argb);
                        this.drawBoltPath(buffer, positionMatrix, bolt.main(), f4, f5, f6, f9, f10, argb2);

                        for (List<float[]> branch : bolt.branches()) {
                            this.drawBoltPath(
                                buffer,
                                positionMatrix,
                                branch,
                                f4,
                                f5,
                                f6,
                                f9,
                                f11 * 0.5F,
                                ColorUtil.reAlphaInt(color, Math.round(f7 * 70.0F))
                            );
                            this.drawBoltPath(
                                buffer,
                                positionMatrix,
                                branch,
                                f4,
                                f5,
                                f6,
                                f9,
                                f10 * 0.6F,
                                ColorUtil.reAlphaInt(argb2, Math.round(f7 * 170.0F))
                            );
                        }

                        if (f8 >= 1.0F) {
                            float f12 = f7 * (flag ? 1.4F : 1.0F);
                            drawGlowDisc(
                                buffer,
                                positionMatrix,
                                f4,
                                f5 + 0.05F,
                                f6,
                                3.5F * thickness * (1.0F + (1.0F - f7) * 0.6F),
                                ColorUtil.reAlphaInt(color, Math.round(Math.min(1.0F, f12) * 150.0F))
                            );
                        }
                    }

                    if (flag2 && f3 > 0.18F) {
                        float f13 = duration + 1.6F;
                        float f14 = f3 < f13 * 0.7F ? 1.0F : 1.0F - (f3 - f13 * 0.7F) / (f13 * 0.3F);
                        float f15 = Math.min(1.0F, (f3 - 0.18F) / 0.12F);
                        drawSpearCrystal(buffer, positionMatrix, f4, f5, f6, f15, Math.max(0.0F, f14), color, currentTimeMillis);
                    }
                }

                if (ShaderSky.replacesVanilla()) {
                    this.drawSkyFlash(buffer, positionMatrix, currentTimeMillis, color);
                }

                immediate.draw();
            }
        }
    }

    private void drawSkyFlash(VertexConsumer vertexConsumer, Matrix4f matrix, long l, int i) {
        float f = 0.0F;

        for (Particle particle : this.bolts) {
            float f2 = (float)(l - particle.born()) / 1000.0F;
            if (!(f2 < 0.18F) && !(f2 > 0.78000003F)) {
                float f3 = (f2 - 0.18F) / 0.6F;
                f = Math.max(f, (1.0F - f3) * (1.0F - f3) * (0.65F + 0.35F * MathHelper.cos(f3 * 40.0F)));
            }
        }

        if (!(f <= 0.01F)) {
            Camera camera = mc.gameRenderer.getCamera();
            float radians = (float)Math.toRadians(camera.getYaw());
            float radians2 = (float)Math.toRadians(camera.getPitch());
            float f4 = -MathHelper.sin(radians) * MathHelper.cos(radians2);
            float f5 = -MathHelper.sin(radians2);
            float f6 = MathHelper.cos(radians) * MathHelper.cos(radians2);
            Vector3f vector3f = camera.getRotation().transform(new Vector3f(1.0F, 0.0F, 0.0F));
            Vector3f vector3f2 = camera.getRotation().transform(new Vector3f(0.0F, 1.0F, 0.0F));
            float f7 = mc.options.getClampedViewDistance() * 16.0F * 0.9F;
            float f8 = f7 * 3.0F;
            float f9 = f4 * f7;
            float f10 = f5 * f7;
            float f11 = f6 * f7;
            int argb = ColorUtil.reAlphaInt(ColorUtil.interpolateColor(i, -1, 0.6F), Math.round(f * 110.0F));
            vertexConsumer.vertex(
                    matrix,
                    f9 - vector3f.x * f8 - vector3f2.x * f8,
                    f10 - vector3f.y * f8 - vector3f2.y * f8,
                    f11 - vector3f.z * f8 - vector3f2.z * f8
                )
                .color(argb);
            vertexConsumer.vertex(
                    matrix,
                    f9 + vector3f.x * f8 - vector3f2.x * f8,
                    f10 + vector3f.y * f8 - vector3f2.y * f8,
                    f11 + vector3f.z * f8 - vector3f2.z * f8
                )
                .color(argb);
            vertexConsumer.vertex(
                    matrix,
                    f9 + vector3f.x * f8 + vector3f2.x * f8,
                    f10 + vector3f.y * f8 + vector3f2.y * f8,
                    f11 + vector3f.z * f8 + vector3f2.z * f8
                )
                .color(argb);
            vertexConsumer.vertex(
                    matrix,
                    f9 - vector3f.x * f8 + vector3f2.x * f8,
                    f10 - vector3f.y * f8 + vector3f2.y * f8,
                    f11 - vector3f.z * f8 + vector3f2.z * f8
                )
                .color(argb);
        }
    }

    private static float flashIntensity(float f, float f2) {
        if (f < 0.18F) {
            return 0.55F;
        } else {
            float f3 = (f - 0.18F) / Math.max(0.1F, f2 - 0.18F);
            if (f3 >= 1.0F) {
                return 0.0F;
            } else {
                float f4 = 0.75F + 0.25F * MathHelper.cos(f3 * 38.0F);
                float f5 = f3 < 0.25F ? 1.0F : (f3 > 0.4F && f3 < 0.5F ? 0.9F : 0.55F);
                return (1.0F - f3 * f3) * f4 * f5;
            }
        }
    }

    private void drawBoltPath(
        VertexConsumer vertexConsumer, Matrix4f matrix4f, List<float[]> floats, float f, float f2, float f3, float f4, float f5, int argb
    ) {
        for (int j = 0; j < floats.size() - 1; j++) {
            float[] floats2 = floats.get(j);
            float[] floats3 = floats.get(j + 1);
            if (!(floats2[1] < f4) || !(floats3[1] < f4)) {
                float delta = floats2[1] < f4 ? (f4 - floats2[1]) / (floats3[1] - floats2[1]) : 0.0F;
                float delta2 = floats3[1] < f4 ? (f4 - floats2[1]) / (floats3[1] - floats2[1]) : 1.0F;
                drawSegment(
                    vertexConsumer,
                    matrix4f,
                    f + MathHelper.lerp(delta, floats2[0], floats3[0]),
                    f2 + MathHelper.lerp(delta, floats2[1], floats3[1]),
                    f3 + MathHelper.lerp(delta, floats2[2], floats3[2]),
                    f + MathHelper.lerp(delta2, floats2[0], floats3[0]),
                    f2 + MathHelper.lerp(delta2, floats2[1], floats3[1]),
                    f3 + MathHelper.lerp(delta2, floats2[2], floats3[2]),
                    f5,
                    argb
                );
            }
        }
    }

    private static void drawSegment(
        VertexConsumer vertexConsumer, Matrix4f matrix, float x, float y, float z, float x2, float y2, float z2, float f, int argb
    ) {
        float f2 = x2 - x;
        float f3 = y2 - y;
        float f4 = z2 - z;
        float f5 = f3 * z - f4 * y;
        float f6 = f4 * x - f2 * z;
        float f7 = f2 * y - f3 * x;
        float f8 = (float)Math.sqrt(f5 * f5 + f6 * f6 + f7 * f7);
        if (!(f8 < 1.0E-5F)) {
            f5 = f5 / f8 * f;
            f6 = f6 / f8 * f;
            f7 = f7 / f8 * f;
            int argb2 = argb & 16777215;
            vertexConsumer.vertex(matrix, x - f5, y - f6, z - f7).color(argb2);
            vertexConsumer.vertex(matrix, x, y, z).color(argb);
            vertexConsumer.vertex(matrix, x2, y2, z2).color(argb);
            vertexConsumer.vertex(matrix, x2 - f5, y2 - f6, z2 - f7).color(argb2);
            vertexConsumer.vertex(matrix, x, y, z).color(argb);
            vertexConsumer.vertex(matrix, x + f5, y + f6, z + f7).color(argb2);
            vertexConsumer.vertex(matrix, x2 + f5, y2 + f6, z2 + f7).color(argb2);
            vertexConsumer.vertex(matrix, x2, y2, z2).color(argb);
        }
    }

    private static void drawGlowDisc(VertexConsumer vertexConsumer, Matrix4f matrix, float x, float y, float z, float f, int argb) {
        int argb2 = argb & 16777215;
        int b = 24;

        for (int i = 0; i < b; i++) {
            float value = (float) (Math.PI * 2) * i / b;
            float value2 = (float) (Math.PI * 2) * (i + 1) / b;
            vertexConsumer.vertex(matrix, x, y, z).color(argb);
            vertexConsumer.vertex(matrix, x + MathHelper.cos(value) * f, y, z + MathHelper.sin(value) * f).color(argb2);
            vertexConsumer.vertex(matrix, x + MathHelper.cos(value2) * f, y, z + MathHelper.sin(value2) * f).color(argb2);
            vertexConsumer.vertex(matrix, x, y, z).color(argb);
        }
    }

    private static void drawSpearCrystal(
        VertexConsumer vertexConsumer, Matrix4f matrix, float x, float f, float z, float f2, float f3, int i, long l
    ) {
        if (!(f3 <= 0.01F)) {
            float f4 = 0.8F + 0.2F * MathHelper.sin((float)l * 0.008F);
            float f5 = 0.45F;
            float f6 = 3.2F * f2 - 0.4F;
            float f7 = 1.0F * f2 - 0.4F;
            float f8 = -0.4F;
            float[][] floats = new float[4][];

            for (int j = 0; j < 4; j++) {
                float value = j * (float) (Math.PI / 2) + (float)l * 6.0E-4F;
                floats[j] = new float[]{x + MathHelper.cos(value) * f5, f + f7, z + MathHelper.sin(value) * f5};
            }

            int i2 = ColorUtil.reAlphaInt(ColorUtil.interpolateColor(i, -1, 0.45F), Math.round(f3 * f4 * 140.0F));
            int argb = ColorUtil.reAlphaInt(i, Math.round(f3 * f4 * 90.0F));

            for (int k = 0; k < 4; k++) {
                float[] floats2 = floats[k];
                float[] floats3 = floats[(k + 1) % 4];
                int argb2 = (k & 1) == 0 ? i2 : argb;
                vertexConsumer.vertex(matrix, x, f + f6, z).color(argb2);
                vertexConsumer.vertex(matrix, floats2[0], floats2[1], floats2[2]).color(argb2);
                vertexConsumer.vertex(matrix, floats3[0], floats3[1], floats3[2]).color(argb2);
                vertexConsumer.vertex(matrix, x, f + f6, z).color(argb2);
                vertexConsumer.vertex(matrix, x, f + f8, z).color(argb);
                vertexConsumer.vertex(matrix, floats3[0], floats3[1], floats3[2]).color(argb);
                vertexConsumer.vertex(matrix, floats2[0], floats2[1], floats2[2]).color(argb);
                vertexConsumer.vertex(matrix, x, f + f8, z).color(argb);
            }

            drawGlowDisc(vertexConsumer, matrix, x, f + 0.04F, z, 1.6F, ColorUtil.reAlphaInt(i, Math.round(f3 * f4 * 120.0F)));
        }
    }

    @Environment(EnvType.CLIENT)
    private record Particle(Vec3d pos, long born, String style, List<float[]> main, List<List<float[]>> branches) {
    }
}
