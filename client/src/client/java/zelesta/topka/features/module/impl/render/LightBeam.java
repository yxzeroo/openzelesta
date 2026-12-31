package zelesta.topka.features.module.impl.render;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.render.BillboardEffects;

@Environment(EnvType.CLIENT)
final class LightBeam {
    private static final Identifier BLOOM_TEXTURE = Identifier.of("client", "textures/effects/bk_bloom.png");
    private static final int MAX_STRIKES = 8;
    private static final long[] LONGS = new long[]{0L, 130L, 300L};
    private static final float[] FLASH_DURATIONS = new float[]{130.0F, 150.0F, 520.0F};
    private static final float LIGHTNING_LIFETIME_MS = 820.0F;
    private static final float BOLT_HEIGHT = 26.0F;
    private static final float BOLT_SPREAD = 3.5F;
    private static final float BOLT_JAGGEDNESS = 0.085F;
    private static final float TRUNK_WIDTH = 0.055F;
    private static final int TRUNK_SUBDIVISIONS = 6;
    private static final int GROUND_ARC_COUNT = 7;
    private static final float BEAM_DROP_HEIGHT = 70.0F;
    private static final int BEAM_SEGMENTS = 24;
    private static final float BEAM_DESCENT_FRACTION = 0.09F;
    private static final float BEAM_FADE_START = 0.55F;
    private static final float BEAM_WIDTH = 0.34F;
    private static final int RING_COUNT = 3;
    private static final int RING_POINTS = 49;
    private static final int SPARK_COUNT = 34;
    private final KillEffect killEffect;
    private final Random random = new Random();
    private final List<Particle> strikes = new ArrayList<>();
    private final LightMesh lightMesh = new LightMesh();
    private final BufferAllocator bufferAllocator = new BufferAllocator(262144);

    LightBeam(KillEffect killEffect) {
        this.killEffect = killEffect;
    }

    void clear() {
        this.strikes.clear();
    }

    void add(boolean beam, Vec3d pos, float height) {
        List<List<BoltPath>> flashes = new ArrayList<>();
        float[] seeds = new float[beam ? 102 : 0];

        for (int i = 0; i < seeds.length; i++) {
            seeds[i] = this.random.nextFloat();
        }

        for (int j = 0; !beam && j < LONGS.length; j++) {
            flashes.add(this.generateBolts());
        }

        this.strikes.add(new Particle(beam, pos, height, System.currentTimeMillis(), flashes, seeds));
        if (this.strikes.size() > 8) {
            this.strikes.removeFirst();
        }
    }

    private List<BoltPath> generateBolts() {
        List<BoltPath> datas = new ArrayList<>();
        Vector3f vector3f = new Vector3f(this.jitter(3.5F), BOLT_HEIGHT, this.jitter(3.5F));
        Vector3f[] points = this.subdivideBolt(vector3f, new Vector3f(0.0F, 0.03F, 0.0F), 6);
        datas.add(new BoltPath(points, 0.055F));

        for (int i = 0; i < 6; i++) {
            Vector3f vector3f2 = points[8 + this.random.nextInt(points.length - 16)];
            float value = this.random.nextFloat() * (float) (Math.PI * 2);
            float f = 1.5F + this.random.nextFloat() * 2.8F;
            Vector3f vector3f3 = new Vector3f(vector3f2)
                .add(
                    MathHelper.cos(value) * f,
                    -Math.min(vector3f2.y * 0.8F, 1.5F + this.random.nextFloat() * 4.0F),
                    MathHelper.sin(value) * f
                );
            datas.add(new BoltPath(this.subdivideBolt(vector3f2, vector3f3, 4), 0.02475F));
        }

        for (int j = 0; j < GROUND_ARC_COUNT; j++) {
            float value2 = (float) (Math.PI * 2) * (j + this.random.nextFloat() * 0.8F) / 7.0F;
            float f2 = 0.9F + this.random.nextFloat() * 1.6F;
            Vector3f[] points2 = this.subdivideBolt(
                new Vector3f(0.0F, 0.04F, 0.0F), new Vector3f(MathHelper.cos(value2) * f2, 0.04F, MathHelper.sin(value2) * f2), 4
            );

            for (Vector3f vector3f4 : points2) {
                vector3f4.y = 0.04F;
            }

            datas.add(new BoltPath(points2, 0.01925F));
        }

        return datas;
    }

    private Vector3f[] subdivideBolt(Vector3f vector3f, Vector3f vector3f2, int i) {
        int i2 = 1 << i;
        Vector3f[] vector3fs = new Vector3f[i2 + 1];
        vector3fs[0] = vector3f;
        vector3fs[i2] = vector3f2;
        float f = vector3f.distance(vector3f2) * BOLT_JAGGEDNESS * 2.0F;

        for (int j = i2; j > 1; f *= 0.55F) {
            for (int k = j / 2; k < i2; k += j) {
                vector3fs[k] = new Vector3f(vector3fs[k - j / 2])
                    .lerp(vector3fs[k + j / 2], 0.5F)
                    .add(this.jitter(f), this.jitter(f * 0.5F), this.jitter(f));
            }

            j /= 2;
        }

        return vector3fs;
    }

    private float jitter(float f) {
        return (this.random.nextFloat() * 2.0F - 1.0F) * f;
    }

    void render(EventRender3D event) {
        long currentTimeMillis = System.currentTimeMillis();
        float f = this.killEffect.duration.getValue() * 1000.0F;
        this.strikes.removeIf(particle -> (float)(currentTimeMillis - particle.born()) > (particle.beam() ? f : LIGHTNING_LIFETIME_MS));
        if (!this.strikes.isEmpty()) {
            Camera camera = IMinecraft.mc.gameRenderer.getCamera();
            Matrix4f positionMatrix = event.getMatrixStack().peek().getPositionMatrix();
            Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
            boolean throughWalls = this.killEffect.throughWalls.getValue();

            for (Particle strike : this.strikes) {
                if (strike.beam()) {
                    this.drawSkyBeam(immediate, positionMatrix, camera, strike, (float)(currentTimeMillis - strike.born()) / f, throughWalls);
                } else {
                    this.drawLightning(immediate, positionMatrix, camera, strike, currentTimeMillis - strike.born(), throughWalls);
                }
            }

            immediate.draw();
        }
    }

    private void drawLightning(Immediate immediate, Matrix4f matrix4f, Camera camera, Particle particle, long l, boolean flag) {
        Vec3d cameraPos = camera.getCameraPos();
        float f = (float)(particle.pos().x - cameraPos.x);
        float f2 = (float)(particle.pos().y - cameraPos.y);
        float f3 = (float)(particle.pos().z - cameraPos.z);
        float boltSize = this.killEffect.boltSize.getValue();
        int color = this.killEffect.getColor();

        for (int i = 0; i < LONGS.length; i++) {
            float f5 = (float)(l - LONGS[i]) / FLASH_DURATIONS[i];
            if (!(f5 < 0.0F) && !(f5 >= 1.0F)) {
                float f6 = (1.0F - f5) * (1.0F - f5);

                for (BoltPath data : particle.flashes().get(i)) {
                    this.lightMesh.begin(data.points().length);
                    boolean flag2 = data.width() == 0.055F;

                    for (int j = 0; j < data.points().length; j++) {
                        Vector3f vector3f = data.points()[j];
                        float f7 = flag2 ? 1.0F : 1.0F - (float)j / (data.points().length - 1);
                        this.lightMesh
                            .add(
                                f + vector3f.x,
                                f2 + vector3f.y,
                                f3 + vector3f.z,
                                data.width() * boltSize * (0.35F + 0.65F * f7) * (0.5F + 0.5F * f6),
                                f6 * (0.3F + 0.7F * f7)
                            );
                    }

                    this.lightMesh.drawLight(immediate, matrix4f, color, 1.0F, flag);
                }

                int argb = ColorUtil.replAlpha(color, LightMesh.toByte(f6 * 0.75F));
                BillboardEffects.ground(
                    immediate, matrix4f, BLOOM_TEXTURE, cameraPos, particle.pos().add(0.0, 0.03, 0.0), 6.0F * boltSize, 6.0F * boltSize, 0.0F, argb
                );
                BillboardEffects.draw(
                    immediate, matrix4f, BLOOM_TEXTURE, camera, cameraPos, particle.pos().add(0.0, particle.height() * 0.4, 0.0), 3.4F * boltSize, 0.0F, argb, !flag
                );
            }
        }
    }

    private void drawSkyBeam(Immediate immediate, Matrix4f matrix4f, Camera camera, Particle particle, float f, boolean flag) {
        Vec3d cameraPos = camera.getCameraPos();
        float f2 = (float)(particle.pos().x - cameraPos.x);
        float f3 = (float)(particle.pos().y - cameraPos.y);
        float f4 = (float)(particle.pos().z - cameraPos.z);
        float power = this.killEffect.power.getValue();
        int color = this.killEffect.getColor();
        float f6 = MathHelper.clamp(f / 0.09F, 0.0F, 1.0F);
        float f7 = 1.0F - LightMesh.smoothstep((f - 0.55F) / 0.45F);
        float f8 = Math.max(0.0F, 1.0F - Math.max(0.0F, f - 0.09F) / 0.22F);
        float start = 70.0F * (1.0F - f6) * (1.0F - f6);
        float f9 = BEAM_WIDTH * power * f7 * (1.0F + 0.7F * f8 * f6);
        this.lightMesh.begin(24);

        for (int i = 0; i < 24; i++) {
            float f10 = i / 23.0F;
            this.lightMesh
                .add(
                    f2,
                    f3 + MathHelper.lerp(f10 * f10, start, 70.0F),
                    f4,
                    f9,
                    (1.0F - f10 * f10) * Math.min(1.0F, f7 * 2.0F)
                );
        }

        this.lightMesh
            .draw(
                immediate.getBuffer(flag ? LightMesh.GLOW_XRAY : LightMesh.GLOW),
                matrix4f,
                LightMesh.GLOW_OFFSETS,
                LightMesh.GLOW_ALPHA,
                3.4F,
                color,
                0.5F
            );
        this.lightMesh
            .draw(
                immediate.getBuffer(flag ? LightMesh.FILL_XRAY : LightMesh.FILL),
                matrix4f,
                LightMesh.GLOW_OFFSETS,
                LightMesh.GLOW_ALPHA,
                1.0F,
                ColorUtil.overCol(color, -1, 0.75F),
                0.95F
            );
        if (!(f6 < 1.0F)) {
            float f11 = (f - 0.09F) / 0.90999997F;

            for (int j = 0; j < 3; j++) {
                float f12 = MathHelper.clamp((f11 - j * 0.13F) / 0.55F, 0.0F, 1.0F);
                if (!(f12 <= 0.0F) && !(f12 >= 1.0F)) {
                    float f13 = 1.0F - (1.0F - f12) * (1.0F - f12);
                    this.buildRing(
                        f2,
                        f3 + 0.05F + (j == 0 ? 0.0F : f13 * particle.height() * 1.6F),
                        f4,
                        (j == 0 ? 0.3F + f13 * 3.4F : 0.55F + f13 * 0.5F) * power,
                        0.03F,
                        (1.0F - f12) * (1.0F - f12)
                    );
                    this.lightMesh.drawLight(immediate, matrix4f, color, 1.0F, flag);
                }
            }

            VertexConsumer buffer = immediate.getBuffer(flag ? LightMesh.FILL_XRAY : LightMesh.FILL);
            int i2 = ColorUtil.overCol(color, -1, 0.5F);

            for (int k = 0; k < SPARK_COUNT; k++) {
                float f14 = particle.seeds()[k * 3];
                float f15 = (f11 * (1.2F + f14) + particle.seeds()[k * 3 + 1]) % 1.0F;
                float value = particle.seeds()[k * 3 + 2] * (float) (Math.PI * 2) + f11 * 1.6F;
                float f16 = (0.35F + f14 * 0.75F) * power;
                float f17 = f2 + MathHelper.cos(value) * f16;
                float f18 = f4 + MathHelper.sin(value) * f16;
                float f19 = f3 + f15 * particle.height() * 2.6F;
                float f20 = MathHelper.sin(f15 * (float) Math.PI) * f7;
                this.lightMesh.begin(2);
                this.lightMesh.add(f17, f19, f18, 0.006F, 0.0F);
                this.lightMesh.add(f17, f19 + 0.28F + f14 * 0.3F, f18, 0.016F, f20);
                this.lightMesh.draw(buffer, matrix4f, LightMesh.CORE_OFFSETS, LightMesh.CORE_ALPHA, 1.0F, i2, 1.0F);
            }

            BillboardEffects.ground(
                immediate,
                matrix4f,
                BLOOM_TEXTURE,
                cameraPos,
                particle.pos().add(0.0, 0.03, 0.0),
                (3.0F + 3.0F * f8) * power,
                (3.0F + 3.0F * f8) * power,
                0.0F,
                ColorUtil.replAlpha(color, LightMesh.toByte(f7 * (0.45F + 0.5F * f8)))
            );
        }
    }

    private void buildRing(float f, float f2, float f3, float f4, float f5, float f6) {
        this.lightMesh.begin(49);

        for (int i = 0; i < 49; i++) {
            float value = (float) (Math.PI * 2) * i / 48.0F;
            this.lightMesh.add(f + MathHelper.cos(value) * f4, f2, f3 + MathHelper.sin(value) * f4, f5, f6);
        }
    }

    @Environment(EnvType.CLIENT)
    private record BoltPath(Vector3f[] points, float width) {
    }

    @Environment(EnvType.CLIENT)
    private record Particle(boolean beam, Vec3d pos, float height, long born, List<List<BoltPath>> flashes, float[] seeds) {
    }
}
