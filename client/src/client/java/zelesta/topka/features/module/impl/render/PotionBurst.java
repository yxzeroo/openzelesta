package zelesta.topka.features.module.impl.render;

import java.util.ArrayDeque;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.projectile.thrown.PotionEntity;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.render.BillboardEffects;

@Environment(EnvType.CLIENT)
final class PotionBurst {
    private static final double TWO_PI = Math.PI * 2;
    private static final long BURST_LIFETIME_MS = 2200L;
    private static final int FIREFLY_COUNT = 26;
    private static final int SPLASH_MOTE_COUNT = 28;
    private static final int ACCENT_COLOR = 9437153;
    private final ArrayDeque<Particle> particles = new ArrayDeque<>();

    void clear() {
        this.particles.clear();
    }

    void add(Vec3d center, int i) {
        ThreadLocalRandom current = ThreadLocalRandom.current();
        Spot[] fireflies = new Spot[26];

        for (int j = 0; j < 26; j++) {
            double d = current.nextDouble(Math.PI * 2);
            double d2 = Math.sqrt(current.nextDouble()) * 3.0;
            fireflies[j] = new Spot(
                Math.cos(d) * d2,
                Math.sin(d) * d2,
                current.nextDouble(0.05, 0.4),
                current.nextDouble(0.35, 0.85),
                current.nextDouble(Math.PI * 2),
                current.nextDouble(0.13, 0.22)
            );
        }

        if (this.particles.size() >= 12) {
            this.particles.removeFirst();
        }

        this.particles.addLast(new Particle(center, i & 16777215, System.currentTimeMillis(), fireflies));
    }

    boolean active(long l) {
        while (!this.particles.isEmpty() && l - this.particles.getFirst().born() >= BURST_LIFETIME_MS) {
            this.particles.removeFirst();
        }

        return !this.particles.isEmpty();
    }

    void render(Immediate immediate, Matrix4f matrix4f, Vec3d vec, long l) {
        for (Particle particle : this.particles) {
            double d = (l - particle.born()) / 1000.0;
            double d2 = d * 1000.0 / 2200.0;
            drawBurst(immediate, matrix4f, vec, particle, d, d2);
        }
    }

    private static void drawBurst(Immediate immediate, Matrix4f matrix4f, Vec3d vec, Particle particle, double d, double d2) {
        Vec3d center = particle.center();
        int color = particle.color();
        int i = blendRgb(color, ACCENT_COLOR, 0.45);
        double d3 = 1.0 - Math.pow(1.0 - Math.min(1.0, d2 * 2.5), 3.0);
        double d4 = Math.min(1.0, d2 * 16.0) * (1.0 - d2);
        BillboardEffects.ground(
            immediate,
            matrix4f,
            PredictionEffects.GLOW,
            vec,
            center.add(0.0, 0.03, 0.0),
            (float)(8.0 * d3),
            (float)(8.0 * d3),
            0.0F,
            PredictionEffects.rgba(color, d4 * 0.5)
        );
        PredictionEffects.ring(
            immediate, matrix4f, vec, center.add(0.0, 0.05, 0.0), (float)(4.0 * d3), 0.4F, PredictionEffects.rgba(i, d4 * 0.45)
        );

        for (int j = 0; j < SPLASH_MOTE_COUNT; j++) {
            double d5 = j * (Math.PI * 2) / 28.0;
            double d6 = 2.6 * d3;
            double d7 = Math.sin(d5 * 3.0 + d * 2.2) * 0.5 + 0.5;
            double y = (0.9 + 1.1 * d7) * d3;
            Vec3d vec2 = center.add(Math.cos(d5) * d6, 0.1, Math.sin(d5) * d6);
            Vec3d vec3 = vec2.add(0.0, y, 0.0);
            int i2 = (j & 1) == 0 ? color : i;
            BillboardEffects.streak(
                immediate, matrix4f, PredictionEffects.GLOW, vec, vec2, vec3, 0.7F, PredictionEffects.rgba(i2, d4 * (0.12 + 0.14 * d7))
            );
        }

        for (int k = 0; k < 5; k++) {
            double y2 = 0.3 + k * 0.5 + d * 0.9;
            double d8 = d4 * (1.0 - k * 0.15) * Math.min(1.0, d * 4.0);
            BillboardEffects.draw(
                immediate,
                matrix4f,
                PredictionEffects.GLOW,
                IMinecraft.mc.gameRenderer.getCamera(),
                vec,
                center.add(0.0, y2, 0.0),
                (float)(1.3 - k * 0.12),
                0.0F,
                PredictionEffects.rgba(blendRgb(color, 16777215, 0.25), d8 * 0.3),
                true
            );
        }

        for (Spot firefly : particle.fireflies()) {
            double d9 = d - firefly.delay();
            if (!(d9 <= 0.0)) {
                double d10 = 2.2 - firefly.delay();
                double d11 = d9 / d10;
                if (!(d11 >= 1.0)) {
                    double d12 = 0.12 * Math.sin(d9 * 3.1 + firefly.phase());
                    Vec3d vec4 = center.add(firefly.x() + d12, 0.1 + d9 * firefly.rise(), firefly.z() - d12);
                    double d13 = 0.7 + 0.3 * Math.sin(d9 * 9.0 + firefly.phase() * 3.0);
                    double d14 = Math.min(1.0, d11 * 6.0) * (1.0 - d11) * d13;
                    PredictionEffects.glowMote(immediate, matrix4f, vec, vec4, (float)firefly.size(), firefly.phase() > Math.PI ? color : i, d14);
                }
            }
        }
    }

    static void flight(Immediate immediate, Matrix4f matrix4f, Vec3d vec, PotionEntity potionEntity, float deltaTicks, long l) {
        Vec3d vec2 = potionEntity.getLerpedPos(deltaTicks).add(0.0, 0.12, 0.0);
        Vec3d velocity = potionEntity.getVelocity();
        int i = potionEntity.getStack().getOrDefault(DataComponentTypes.POTION_CONTENTS, PotionContentsComponent.DEFAULT).getColor() & 16777215;
        Vec3d vec3 = velocity.lengthSquared() > 1.0E-5 ? velocity.normalize() : new Vec3d(0.0, 1.0, 0.0);
        Vec3d crossProduct = (Math.abs(vec3.y) > 0.96 ? new Vec3d(1.0, 0.0, 0.0) : new Vec3d(0.0, 1.0, 0.0)).crossProduct(vec3).normalize();
        Vec3d vec5 = vec3.crossProduct(crossProduct);
        double d = l % 1600L * (Math.PI * 2) / 1600.0;
        BillboardEffects.draw(
            immediate,
            matrix4f,
            PredictionEffects.GLOW,
            IMinecraft.mc.gameRenderer.getCamera(),
            vec,
            vec2,
            0.7F,
            0.0F,
            PredictionEffects.rgba(i, 0.45),
            true
        );

        for (int j = 0; j < 2; j++) {
            for (int k = 0; k < 9; k++) {
                double d2 = k / 8.0;
                double d3 = d + j * Math.PI + d2 * (Math.PI * 2) * 1.2;
                double d4 = 0.12 + 0.14 * Math.sin(Math.PI * d2);
                Vec3d vec6 = vec2.subtract(vec3.multiply(0.75 * d2))
                    .add(crossProduct.multiply(d4 * Math.cos(d3)))
                    .add(vec5.multiply(d4 * Math.sin(d3)));
                PredictionEffects.glowMote(
                    immediate,
                    matrix4f,
                    vec,
                    vec6,
                    (float)(0.12 * (1.0 - d2 * 0.6)),
                    j == 0 ? i : blendRgb(i, ACCENT_COLOR, 0.48),
                    0.9 * (1.0 - d2)
                );
            }
        }
    }

    private static int blendRgb(int i, int i2, double d) {
        return ColorUtil.interpolateColor(0xFF000000 | i, 0xFF000000 | i2, (float)d) & 16777215;
    }

    @Environment(EnvType.CLIENT)
    private record Particle(Vec3d center, int color, long born, Spot[] fireflies) {
    }

    @Environment(EnvType.CLIENT)
    private record Spot(double x, double z, double delay, double rise, double phase, double size) {
    }
}
