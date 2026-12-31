package zelesta.topka.features.module.impl.render;

import java.util.ArrayDeque;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.render.BillboardEffects;

@Environment(EnvType.CLIENT)
final class PredictionEffects {
    static final Identifier GLOW = Identifier.of("client", "textures/effects/ghost_bloom.png");
    static final Identifier CORE = Identifier.of("client", "textures/particles/firefly_core.png");
    private static final double TWO_PI = Math.PI * 2;
    private static final long TELEPORT_EFFECT_MS = 1100L;
    private final ArrayDeque<Teleport> teleports = new ArrayDeque<>();

    void clear() {
        this.teleports.clear();
    }

    void teleport(Vec3d departure, Vec3d arrival) {
        if (this.teleports.size() >= 16) {
            this.teleports.removeFirst();
        }

        this.teleports.addLast(new Teleport(departure, arrival, System.currentTimeMillis()));
    }

    boolean active(long l) {
        while (!this.teleports.isEmpty() && l - this.teleports.getFirst().born() >= TELEPORT_EFFECT_MS) {
            this.teleports.removeFirst();
        }

        return !this.teleports.isEmpty();
    }

    void render(Immediate immediate, Matrix4f matrix4f, Vec3d vec, long l, String text, int i) {
        for (Teleport particle : this.teleports) {
            double d = (l - particle.born()) / 1100.0;
            Vec3d vec2 = particle.arrival().subtract(particle.departure());
            drawTeleportEndpoint(immediate, matrix4f, vec, particle.departure(), vec2, d, false, text, i, l);
            drawTeleportEndpoint(immediate, matrix4f, vec, particle.arrival(), vec2.negate(), d, true, text, i, l);
            drawTeleportArc(immediate, matrix4f, vec, particle, d, i);
        }
    }

    static void preview(Immediate immediate, Matrix4f matrix4f, Vec3d vec, Vec3d vec2, double d, int i) {
        float f = (float)(0.38 + 0.045 * Math.sin(d * 5.0));
        ring(immediate, matrix4f, vec, vec2.add(0.0, 0.06, 0.0), f, 0.07F, rgba(i, 0.55));

        for (int j = 0; j < 3; j++) {
            double d2 = d * 2.1 + j * (Math.PI * 2) / 3.0;
            Vec3d vec3 = vec2.add(Math.cos(d2) * f, 0.14, Math.sin(d2) * f);
            glowMote(immediate, matrix4f, vec, vec3, 0.18F, i, 0.85);
        }
    }

    private static void drawTeleportArc(Immediate immediate, Matrix4f matrix4f, Vec3d vec, Teleport particle, double d, int i) {
        Vec3d vec2 = particle.departure().add(0.0, 1.0, 0.0);
        Vec3d vec3 = particle.arrival().add(0.0, 1.0, 0.0);
        double distanceTo = vec2.distanceTo(vec3);
        if (!(distanceTo < 0.5)) {
            double d3 = Math.min(1.0, d * 10.0) * (1.0 - d) * (1.0 - d);
            int i2 = (int)Math.min(48.0, distanceTo * 2.5);
            double d4 = d * 1.6;

            for (int j = 0; j <= i2; j++) {
                double delta = (double)j / i2;
                double y = Math.sin(Math.PI * delta) * Math.min(3.0, distanceTo * 0.15);
                Vec3d vec4 = vec2.lerp(vec3, delta).add(0.0, y, 0.0);
                double d5 = Math.exp(-Math.pow((delta - d4) / 0.08, 2.0));
                glowMote(immediate, matrix4f, vec, vec4, (float)(0.12 + 0.18 * d5), i, d3 * (0.35 + 0.65 * d5));
            }
        }
    }

    private static void drawTeleportEndpoint(
        Immediate immediate, Matrix4f matrix4f, Vec3d vec, Vec3d vec2, Vec3d vec3, double d, boolean flag, String text, int i, long l
    ) {
        double d2 = Math.min(1.0, d * 12.0) * (1.0 - d);
        double d3 = flag ? d : 1.0 - d;
        int i2 = ColorUtil.interpolateColor(i, -1, 0.55F);
        BillboardEffects.ground(immediate, matrix4f, GLOW, vec, vec2.add(0.0, 0.02, 0.0), 2.4F, 2.4F, 0.0F, rgba(i, d2 * 0.5));
        switch (text) {
            case "Portal" -> {
                Vec3d vec4 = new Vec3d(vec3.x, 0.0, vec3.z);
                Vec3d vec5 = vec4.lengthSquared() < 1.0E-5
                    ? new Vec3d(1.0, 0.0, 0.0)
                    : new Vec3d(0.0, 1.0, 0.0).crossProduct(vec4).normalize();
                Vec3d vec6 = vec2.add(0.0, 1.0, 0.0);
                double d4 = Math.sin(Math.PI * Math.min(1.0, d * 1.15));
                double d5 = 0.62 * d4;
                double d6 = 1.0 * d4;
                if (d5 < 0.02) {
                    return;
                }

                int b = 32;

                for (int j = 0; j < b; j++) {
                    double d7 = j * (Math.PI * 2) / b;
                    double d8 = (j + 1) * (Math.PI * 2) / b;
                    Vec3d vec7 = vec6.add(vec5.multiply(Math.cos(d7) * d5)).add(0.0, Math.sin(d7) * d6, 0.0);
                    Vec3d vec8 = vec6.add(vec5.multiply(Math.cos(d8) * d5)).add(0.0, Math.sin(d8) * d6, 0.0);
                    BillboardEffects.streak(immediate, matrix4f, GLOW, vec, vec7, vec8, 0.32F, rgba(i, d2 * 0.7));
                    BillboardEffects.streak(immediate, matrix4f, GLOW, vec, vec7, vec8, 0.1F, rgba(i2, d2));
                }

                BillboardEffects.draw(
                    immediate,
                    matrix4f,
                    GLOW,
                    IMinecraft.mc.gameRenderer.getCamera(),
                    vec,
                    vec6,
                    (float)(1.6 * d4),
                    0.0F,
                    rgba(i, d2 * 0.35),
                    true
                );

                for (int k = 0; k < 10; k++) {
                    double d9 = (k / 10.0 + d3 * 0.6) * (Math.PI * 2);
                    double d10 = flag ? 1.0 - d * 0.6 : 0.4 + d * 0.6;
                    Vec3d vec9 = vec6.add(vec5.multiply(Math.cos(d9) * d5 * d10))
                        .add(0.0, Math.sin(d9) * d6 * d10, 0.0);
                    glowMote(immediate, matrix4f, vec, vec9, 0.16F, i, d2);
                }

                return;
            }
            case "Rings" -> {
                for (int m = 0; m < 4; m++) {
                    double y = (0.15 + m * 0.45) * (0.3 + d3 * 0.9);
                    float f = (float)((0.45 + m * 0.08) * (0.5 + d3 * 0.7));
                    double d11 = d2 * (1.0 - m * 0.15);
                    Vec3d vec10 = vec2.add(0.0, y, 0.0);
                    ring(immediate, matrix4f, vec, vec10, f, 0.22F, rgba(i, d11 * 0.6));
                    ring(immediate, matrix4f, vec, vec10, f, 0.07F, rgba(i2, d11));
                }

                return;
            }
        }

        for (int n = 0; n < 3; n++) {
            Vec3d vec11 = null;

            for (int j2 = 0; j2 <= 24; j2++) {
                double d12 = j2 / 24.0;
                double d13 = n * (Math.PI * 2) / 3.0 + d12 * (Math.PI * 2) * 1.6 + d3 * (Math.PI * 2) + l * 0.004;
                double d14 = (0.2 + 0.6 * d12) * (0.5 + d3 * 0.5);
                Vec3d vec12 = vec2.add(d14 * Math.cos(d13), 0.05 + d12 * 2.1, d14 * Math.sin(d13));
                if (vec11 != null) {
                    double d15 = d2 * (1.0 - 0.6 * d12);
                    BillboardEffects.streak(immediate, matrix4f, GLOW, vec, vec11, vec12, 0.26F, rgba(i, d15 * 0.6));
                    BillboardEffects.streak(immediate, matrix4f, GLOW, vec, vec11, vec12, 0.08F, rgba(i2, d15));
                }

                vec11 = vec12;
            }
        }
    }

    static void ring(Immediate immediate, Matrix4f matrix4f, Vec3d vec, Vec3d vec2, float f, float f2, int argb) {
        int b = 28;

        for (int j = 0; j < b; j++) {
            double d = j * (Math.PI * 2) / b;
            double d2 = (j + 1) * (Math.PI * 2) / b;
            BillboardEffects.streak(
                immediate,
                matrix4f,
                GLOW,
                vec,
                vec2.add(Math.cos(d) * f, 0.0, Math.sin(d) * f),
                vec2.add(Math.cos(d2) * f, 0.0, Math.sin(d2) * f),
                f2,
                argb
            );
        }
    }

    static void glowMote(Immediate immediate, Matrix4f matrix4f, Vec3d vec, Vec3d vec2, float f, int i, double d) {
        if (!(d <= 0.01)) {
            Camera camera = IMinecraft.mc.gameRenderer.getCamera();
            BillboardEffects.draw(immediate, matrix4f, GLOW, camera, vec, vec2, f * 2.2F, 0.0F, rgba(i, d * 0.55), true);
            BillboardEffects.draw(
                immediate, matrix4f, CORE, camera, vec, vec2, f, 0.0F, rgba(ColorUtil.interpolateColor(i, -1, 0.6F), d), true
            );
        }
    }

    static int rgba(int i, double d) {
        return (int)(255.0 * Math.max(0.0, Math.min(1.0, d))) << 24 | i & 16777215;
    }

    @Environment(EnvType.CLIENT)
    private record Teleport(Vec3d departure, Vec3d arrival, long born) {
    }
}
