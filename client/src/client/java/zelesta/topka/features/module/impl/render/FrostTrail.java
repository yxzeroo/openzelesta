package zelesta.topka.features.module.impl.render;

import java.util.ArrayDeque;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.joml.Matrix4f;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.render.BillboardEffects;

@Environment(EnvType.CLIENT)
final class FrostTrail {
    private static final double STEP_LENGTH = 0.52;
    private static final int MAX_FOOTPRINTS = 96;
    private static final int MIN_AIRBORNE_TICKS = 3;
    private static final Identifier BLOOM_TEXTURE = Identifier.of("client", "textures/effects/ghost_bloom.png");
    private static final Identifier CORE_TEXTURE = Identifier.of("client", "textures/particles/firefly_core.png");
    private static final Identifier SPARKLE_TEXTURE = Identifier.of("client", "textures/particles/sparkle.png");
    private final ArrayDeque<Particle> footprints = new ArrayDeque<>();
    private Vec3d lastPos;
    private double distanceSinceStep;
    private boolean leftFoot;
    private int airborneTicks;

    void clear() {
        this.footprints.clear();
        this.resetStride();
        this.leftFoot = true;
    }

    void tick(long l) {
        long currentTimeMillis = System.currentTimeMillis();

        while (!this.footprints.isEmpty() && currentTimeMillis - this.footprints.getFirst().born() >= l * 2L) {
            this.footprints.removeFirst();
        }

        if (IMinecraft.mc.player.isTouchingWater()
            || IMinecraft.mc.player.hasVehicle()
            || IMinecraft.mc.player.isSpectator()
            || IMinecraft.mc.player.isGliding()) {
            this.resetStride();
        } else if (!IMinecraft.mc.player.isOnGround()) {
            this.airborneTicks++;
        } else {
            boolean flag2 = this.airborneTicks >= MIN_AIRBORNE_TICKS;
            this.airborneTicks = 0;
            Vec3d entityPos = IMinecraft.mc.player.getEntityPos();
            if (flag2) {
                this.addLandingPrints(entityPos, currentTimeMillis);
            } else {
                Vec3d vec3d = this.lastPos;
                this.lastPos = entityPos;
                if (vec3d != null) {
                    double d = entityPos.x - vec3d.x;
                    double d2 = entityPos.z - vec3d.z;
                    double d3 = Math.hypot(d, d2);
                    if (d3 > 2.0 || Math.abs(entityPos.y - vec3d.y) > 1.0) {
                        this.distanceSinceStep = 0.0;
                    } else if (!(d3 < 1.0E-4)) {
                        double forwardX = d / d3;
                        double forwardZ = d2 / d3;

                        for (double d6 = 0.52 - this.distanceSinceStep; d6 <= d3; d6 += 0.52) {
                            this.placeFootprint(vec3d.lerp(entityPos, d6 / d3), forwardX, forwardZ, currentTimeMillis);
                        }

                        this.distanceSinceStep = (this.distanceSinceStep + d3) % 0.52;
                    }
                }
            }
        }
    }

    private void resetStride() {
        this.lastPos = null;
        this.distanceSinceStep = 0.0;
        this.airborneTicks = 0;
    }

    private void addLandingPrints(Vec3d vec3d, long born) {
        double radians = Math.toRadians(IMinecraft.mc.player.getYaw());
        double forwardX = -Math.sin(radians);
        double forwardZ = Math.cos(radians);
        double d3 = IMinecraft.mc.player.getX() - IMinecraft.mc.player.lastX;
        double d4 = IMinecraft.mc.player.getZ() - IMinecraft.mc.player.lastZ;
        double d5 = Math.hypot(d3, d4);
        if (d5 > 0.05) {
            forwardX = d3 / d5;
            forwardZ = d4 / d5;
        }

        this.placeFootprint(vec3d, forwardX, forwardZ, born);
        this.placeFootprint(vec3d, forwardX, forwardZ, born);
        this.lastPos = vec3d;
        this.distanceSinceStep = 0.0;
    }

    private void placeFootprint(Vec3d vec, double forwardX, double forwardZ, long born) {
        double d = this.leftFoot ? -0.14 : 0.14;
        this.leftFoot = !this.leftFoot;
        Vec3d vec2 = vec.add(forwardZ * d, 0.0, -forwardX * d);
        BlockHitResult blockHitResult = IMinecraft.mc
            .world
            .raycast(
                new RaycastContext(
                    vec2.add(0.0, 0.55, 0.0),
                    vec2.add(0.0, -0.75, 0.0),
                    ShapeType.COLLIDER,
                    FluidHandling.NONE,
                    IMinecraft.mc.player
                )
            );
        if (blockHitResult.getType() == Type.BLOCK) {
            if (this.footprints.size() >= MAX_FOOTPRINTS) {
                this.footprints.removeFirst();
            }

            this.footprints
                .addLast(
                    new Particle(
                        blockHitResult.getPos().add(0.0, 0.012, 0.0), forwardX, forwardZ, ThreadLocalRandom.current().nextDouble(Math.PI * 2), born
                    )
                );
        }
    }

    void render(EventRender3D event, Immediate immediate, String text, float f, long l, int i) {
        if (!this.footprints.isEmpty()) {
            long currentTimeMillis = System.currentTimeMillis();
            long l2 = l * 2L;
            Vec3d cameraPos = IMinecraft.mc.gameRenderer.getCamera().getCameraPos();
            Matrix4f positionMatrix = event.getMatrixStack().peek().getPositionMatrix();
            int i2 = ColorUtil.interpolateColor(i, -1, 0.45F);

                for (Particle particle : this.footprints) {
                double d = (double)(currentTimeMillis - particle.born()) / l2;
                if (!(d >= 1.0) && !(particle.position().squaredDistanceTo(cameraPos) > 1024.0)) {
                    float f2 = (float)Math.min(1.0, d * 12.0);
                    float f3 = (float)((1.0 - d) * (1.0 - d)) * f2;
                    float f4 = (float)Math.atan2(-particle.forwardX(), particle.forwardZ());
                    Vec3d position = particle.position();
                    switch (text) {
                        case "Sparks" -> {
                            BillboardEffects.ground(
                                immediate, positionMatrix, BLOOM_TEXTURE, cameraPos, position, 0.26F * f, 0.36F * f, f4, withAlpha(i, f3 * 0.4)
                            );
                            double d2 = Math.min(1.0, d * 2.2);
                            if (!(d2 < 1.0)) {
                                continue;
                            }

                            for (int i3 = 0; i3 < 6; i3++) {
                                double d3 = particle.phase() + i3 * 2.399963;
                                double d4 = f * (0.35 + 0.06 * i3);
                                double d5 = d2 * 0.7;
                                Vec3d vec = position.add(
                                    Math.cos(d3) * d4 * d5,
                                    f * (0.9 * d5 - 1.2 * d5 * d5) + 0.02,
                                    Math.sin(d3) * d4 * d5
                                );
                                Vec3d vec2 = vec.add(
                                    -Math.cos(d3) * 0.06 * f, -(0.9 - 2.4 * d5) * 0.06 * f, -Math.sin(d3) * 0.06 * f
                                );
                                float f5 = (float)(1.0 - d2);
                                BillboardEffects.streak(
                                    immediate, positionMatrix, BLOOM_TEXTURE, cameraPos, vec2, vec, 0.05F * f, withAlpha(i, f5 * 0.8)
                                );
                                BillboardEffects.draw(
                                    immediate,
                                    positionMatrix,
                                    CORE_TEXTURE,
                                    IMinecraft.mc.gameRenderer.getCamera(),
                                    cameraPos,
                                    vec,
                                    0.09F * f,
                                    0.0F,
                                    withAlpha(i2, f5),
                                    true
                                );
                            }

                            continue;
                        }
                        case "Ripples" -> {
                            BillboardEffects.ground(
                                immediate, positionMatrix, BLOOM_TEXTURE, cameraPos, position, 0.32F * f, 0.32F * f, f4, withAlpha(i, f3 * 0.45)
                            );
                            for (int i4 = 0; i4 < 2; i4++) {
                                double d6 = d * 1.6 - i4 * 0.25;
                                if (!(d6 < 0.0) && !(d6 >= 1.0)) {
                                    float f6 = (float)(0.08 + d6 * 0.55) * f;
                                    drawRipple(
                                        immediate, positionMatrix, cameraPos, position, f6, 0.05F * f, withAlpha(i2, (1.0 - d6) * 0.8 * f2)
                                    );
                                }
                            }

                            continue;
                        }
                        case "Frost" -> {
                            int i5 = ColorUtil.interpolateColor(i, -1509633, 0.6F);
                            BillboardEffects.ground(
                                immediate, positionMatrix, BLOOM_TEXTURE, cameraPos, position, 0.3F * f, 0.42F * f, f4, withAlpha(i5, f3 * 0.5)
                            );
                            float f7 = (float)Math.min(1.0, d * 6.0);

                            for (int j = 0; j < 6; j++) {
                                double d7 = j * Math.PI / 3.0 + particle.phase();
                                double d8 = f * 0.2 * f7;
                                Vec3d vec3 = position.add(Math.cos(d7) * d8, 0.004, Math.sin(d7) * d8);
                                BillboardEffects.streak(
                                    immediate,
                                    positionMatrix,
                                    BLOOM_TEXTURE,
                                    cameraPos,
                                    position.add(0.0, 0.004, 0.0),
                                    vec3,
                                    0.05F * f,
                                    withAlpha(i5, f3 * 0.9)
                                );
                                BillboardEffects.draw(
                                    immediate,
                                    positionMatrix,
                                    SPARKLE_TEXTURE,
                                    IMinecraft.mc.gameRenderer.getCamera(),
                                    cameraPos,
                                    vec3.add(0.0, 0.03, 0.0),
                                    0.07F * f,
                                    (float)Math.toDegrees(d7),
                                    withAlpha(-1, f3 * (0.6 + 0.4 * Math.sin(currentTimeMillis * 0.01 + j))),
                                    true
                                );
                            }
                            continue;
                        }
                    }

                    BillboardEffects.ground(
                        immediate, positionMatrix, BLOOM_TEXTURE, cameraPos, position, 0.34F * f, 0.5F * f, f4, withAlpha(i, f3 * 0.55)
                    );
                    BillboardEffects.ground(
                        immediate,
                        positionMatrix,
                        BLOOM_TEXTURE,
                        cameraPos,
                        offsetForward(position, particle, 0.045 * f),
                        0.15F * f,
                        0.24F * f,
                        f4,
                        withAlpha(i2, f3)
                    );
                    BillboardEffects.ground(
                        immediate,
                        positionMatrix,
                        BLOOM_TEXTURE,
                        cameraPos,
                        offsetForward(position, particle, -0.1 * f),
                        0.12F * f,
                        0.13F * f,
                        f4,
                        withAlpha(i2, f3 * 0.9)
                    );
                }
            }
        }
    }

    private static Vec3d offsetForward(Vec3d vec, Particle particle, double d) {
        return vec.add(particle.forwardX() * d, 0.0, particle.forwardZ() * d);
    }

    private static void drawRipple(Immediate immediate, Matrix4f matrix4f, Vec3d vec, Vec3d vec2, float f, float f2, int argb) {
        int b = 24;

        for (int j = 0; j < b; j++) {
            double d = j * 2 * Math.PI / b;
            double d2 = (j + 1) * 2 * Math.PI / b;
            Vec3d vec3 = vec2.add(Math.cos(d) * f, 0.006, Math.sin(d) * f);
            Vec3d vec4 = vec2.add(Math.cos(d2) * f, 0.006, Math.sin(d2) * f);
            BillboardEffects.streak(immediate, matrix4f, BLOOM_TEXTURE, vec, vec3, vec4, f2, argb);
        }
    }

    private static int withAlpha(int i, double d) {
        return (int)(255.0 * Math.max(0.0, Math.min(1.0, d))) << 24 | i & 16777215;
    }

    @Environment(EnvType.CLIENT)
    private record Particle(Vec3d position, double forwardX, double forwardZ, double phase, long born) {
    }
}
