package zelesta.topka.features.module.impl.render.targetesp;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.util.math.MatrixStack.Entry;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import zelesta.topka.features.module.impl.render.TargetEsp;
import zelesta.topka.other.utils.colors.ColorUtil;

@Environment(EnvType.CLIENT)
public final class WarheadsRenderer {
    private static final Identifier GLOW_TEXTURE = Identifier.of("client", "textures/visuals/targetesps/glow.png");
    private static final float TWO_PI = (float) (Math.PI * 2);
    private static final int CONE_SEGMENTS = 8;
    private static final int MAX_PARTICLES = 120;
    private static final long LAUNCH_TIMEOUT_MS = 300L;
    private final Random random = new Random();
    private final List<Warhead> warheads = new ArrayList<>();
    private final List<Particle> particles = new ArrayList<>();
    private float orbitAngle;
    private LivingEntity target;
    private LivingEntity launchTarget;
    private int pendingLaunches;
    private long launchRequestedAt;
    private long lastFrameMillis;

    public void clear() {
        this.clearWarheads();
        this.target = null;
        this.launchTarget = null;
        this.pendingLaunches = 0;
    }

    private void clearWarheads() {
        this.warheads.clear();
        this.particles.clear();
        this.orbitAngle = 0.0F;
        this.lastFrameMillis = 0L;
    }

    public void requestLaunch(LivingEntity launchTarget) {
        long measuringTimeMs = Util.getMeasuringTimeMs();
        if (this.launchTarget != launchTarget || measuringTimeMs - this.launchRequestedAt > 300L) {
            this.pendingLaunches = 0;
        }

        this.launchTarget = launchTarget;
        this.launchRequestedAt = measuringTimeMs;
        this.pendingLaunches = Math.min(this.pendingLaunches + 1, 3);
    }

    public void render(
        MatrixStack matrices,
        Immediate immediate,
        LivingEntity livingEntity,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        int i,
        int i2,
        float f8,
        float deltaTicks
    ) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null && client.world != null && livingEntity != null && !(f8 <= 0.001F)) {
            if (livingEntity != this.target) {
                this.clearWarheads();
                this.target = livingEntity;
            }

            long measuringTimeMs = Util.getMeasuringTimeMs();
            if (measuringTimeMs - this.launchRequestedAt > 300L) {
                this.launchTarget = null;
                this.pendingLaunches = 0;
            }

            float value = this.lastFrameMillis == 0L ? 0.016F : (float)(measuringTimeMs - this.lastFrameMillis) / 1000.0F;
            this.lastFrameMillis = measuringTimeMs;
            value = MathHelper.clamp(value, 0.001F, 0.05F);
            int i3 = Math.round(f);
            this.resizeWarheads(i3);
            this.orbitAngle += value * f4 * (float) (Math.PI * 2);
            if (this.orbitAngle > (float) (Math.PI * 2)) {
                this.orbitAngle -= (float) (Math.PI * 2);
            }

            Vec3d lerpedPos = livingEntity.getLerpedPos(deltaTicks);
            float width = livingEntity.getWidth();
            float height = livingEntity.getHeight();
            double x = lerpedPos.x;
            double d = lerpedPos.y + height * 0.5;
            double z = lerpedPos.z;
            float f9 = width * 0.5F + f2;
            if (this.launchTarget == livingEntity && this.pendingLaunches > 0) {
                for (Warhead helper : this.warheads) {
                    if (helper.state == Type.ORBITING) {
                        helper.state = Type.LAUNCHED;
                        helper.launchTime = 0.0F;
                        this.pendingLaunches--;
                        if (this.pendingLaunches <= 0) {
                            break;
                        }
                    }
                }
            }

            this.updateWarheads(value, x, d, z, f9, height, f5, f6);
            this.updateParticles(value);
            Camera camera = client.gameRenderer.getCamera();
            Vec3d cameraPos = camera.getCameraPos();
            VertexConsumer buffer = immediate.getBuffer(TargetEsp.ROMB_ESP.apply(GLOW_TEXTURE));
            Entry entry = matrices.peek();
            Matrix4f positionMatrix = entry.getPositionMatrix();
            float yaw = camera.getYaw();
            float pitch = camera.getPitch();
            float radians = (float)Math.toRadians(yaw);
            float radians2 = (float)Math.toRadians(pitch);
            float f10 = (float)Math.cos(radians);
            float f11 = (float)Math.sin(radians);
            float f12 = -f11 * (float)Math.sin(radians2);
            float f13 = (float)Math.cos(radians2);
            float f14 = f10 * (float)Math.sin(radians2);
            int i4 = this.warheads.size();

            for (int j = 0; j < i4; j++) {
                Warhead warhead = this.warheads.get(j);
                if (!(warhead.scale <= 0.01F)) {
                    float f15 = (float)j / Math.max(1, i4);
                    int i5 = ColorUtil.interpolateColor(i, i2, f15);
                    int argb3 = ColorUtil.replAlpha(i5, f8 * warhead.scale * f7);
                    this.drawCone(buffer, positionMatrix, warhead, cameraPos, f3 * warhead.scale * 0.4F, argb3);
                    float f16 = f3 * warhead.scale * 0.25F;
                    float f17 = (float)(warhead.x - cameraPos.x);
                    float f18 = (float)(warhead.y - cameraPos.y);
                    float f19 = (float)(warhead.z - cameraPos.z);
                    int argb = ColorUtil.replAlpha(i5, f8 * warhead.scale);
                    buffer.vertex(positionMatrix, f17 - f10 * f16 - f12 * f16, f18 - f13 * f16, f19 - f11 * f16 - f14 * f16)
                        .texture(0.0F, 0.0F)
                        .color(argb);
                    buffer.vertex(positionMatrix, f17 - f10 * f16 + f12 * f16, f18 + f13 * f16, f19 - f11 * f16 + f14 * f16)
                        .texture(0.0F, 1.0F)
                        .color(argb);
                    buffer.vertex(positionMatrix, f17 + f10 * f16 + f12 * f16, f18 + f13 * f16, f19 + f11 * f16 + f14 * f16)
                        .texture(1.0F, 1.0F)
                        .color(argb);
                    buffer.vertex(positionMatrix, f17 + f10 * f16 - f12 * f16, f18 - f13 * f16, f19 + f11 * f16 - f14 * f16)
                        .texture(1.0F, 0.0F)
                        .color(argb);
                }
            }

            for (Particle particle : this.particles) {
                float f20 = particle.life / particle.maxLife * f8;
                int argb2 = ColorUtil.replAlpha(particle.color, f20);
                float size = particle.size;
                float f21 = f10 * size;
                float f22 = f11 * size;
                float f23 = f12 * size;
                float f24 = f13 * size;
                float f25 = f14 * size;
                float f26 = (float)(particle.x - cameraPos.x);
                float f27 = (float)(particle.y - cameraPos.y);
                float f28 = (float)(particle.z - cameraPos.z);
                buffer.vertex(positionMatrix, f26 - f21 - f23, f27 - f24, f28 - f22 - f25).texture(0.0F, 0.0F).color(argb2);
                buffer.vertex(positionMatrix, f26 - f21 + f23, f27 + f24, f28 - f22 + f25).texture(0.0F, 1.0F).color(argb2);
                buffer.vertex(positionMatrix, f26 + f21 + f23, f27 + f24, f28 + f22 + f25).texture(1.0F, 1.0F).color(argb2);
                buffer.vertex(positionMatrix, f26 + f21 - f23, f27 - f24, f28 + f22 - f25).texture(1.0F, 0.0F).color(argb2);
            }
        }
    }

    private void resizeWarheads(int i) {
        while (this.warheads.size() < i) {
            Warhead helper = new Warhead(this.warheads.size());
            this.warheads.add(helper);
        }

        while (this.warheads.size() > i) {
            this.warheads.remove(this.warheads.size() - 1);
        }
    }

    private void updateWarheads(float f, double d, double y, double d2, float f2, float f3, float f4, float f5) {
        int i = this.warheads.size();

        for (int j = 0; j < i; j++) {
            Warhead helper = this.warheads.get(j);
            if (helper.state == Type.ORBITING) {
                if (helper.scale < 1.0F) {
                    helper.scale = Math.min(1.0F, helper.scale + f * 2.5F);
                }

                float f6 = this.orbitAngle + (float) (Math.PI * 2) * j / Math.max(1, i);
                float f7 = (float)Math.sin(this.orbitAngle * 1.5F + j * 1.2F) * (f3 * 0.25F);
                helper.targetX = d + Math.cos(f6) * f2;
                helper.targetY = y + f7;
                helper.targetZ = d2 + Math.sin(f6) * f2;
                if (!helper.placed) {
                    helper.x = helper.targetX;
                    helper.y = helper.targetY;
                    helper.z = helper.targetZ;
                    helper.placed = true;
                }

                helper.x = helper.x + (helper.targetX - helper.x) * Math.min(1.0, f * 10.0);
                helper.y = helper.y + (helper.targetY - helper.y) * Math.min(1.0, f * 10.0);
                helper.z = helper.z + (helper.targetZ - helper.z) * Math.min(1.0, f * 10.0);
                helper.dirX = -Math.sin(f6);
                helper.dirY = 0.0;
                helper.dirZ = Math.cos(f6);
            } else if (helper.state == Type.LAUNCHED) {
                helper.launchTime += f;
                double d3 = d - helper.x;
                double d4 = y - helper.y;
                double d5 = d2 - helper.z;
                double d6 = Math.sqrt(d3 * d3 + d4 * d4 + d5 * d5);
                if (!(d6 < 0.35) && !(helper.launchTime > 1.2F)) {
                    double dirX = d3 / d6;
                    double dirY = d4 / d6;
                    double dirZ = d5 / d6;
                    helper.dirX = dirX;
                    helper.dirY = dirY;
                    helper.dirZ = dirZ;
                    double d7 = 6.0 * f4 * f;
                    helper.x += dirX * d7;
                    helper.y += dirY * d7;
                    helper.z += dirZ * d7;
                } else {
                    this.spawnExplosion(helper.x, helper.y, helper.z, Math.round(f5));
                    helper.state = Type.COOLDOWN;
                    helper.cooldown = 0.5F;
                    helper.scale = 0.0F;
                }
            } else if (helper.state == Type.COOLDOWN) {
                helper.cooldown -= f;
                if (helper.cooldown <= 0.0F) {
                    helper.state = Type.ORBITING;
                    helper.scale = 0.0F;
                    float f8 = this.orbitAngle + (float) (Math.PI * 2) * j / Math.max(1, i);
                    helper.x = d + Math.cos(f8) * f2;
                    helper.y = y;
                    helper.z = d2 + Math.sin(f8) * f2;
                }
            }
        }
    }

    private void spawnExplosion(double x, double y, double z, int i) {
        int i2 = Math.min(i, MAX_PARTICLES - this.particles.size());

        for (int j = 0; j < i2; j++) {
            Particle particle = new Particle();
            particle.x = x;
            particle.y = y;
            particle.z = z;
            particle.velocityX = (this.random.nextDouble() - 0.5) * 4.0;
            particle.velocityY = this.random.nextDouble() * 3.0 + 1.0;
            particle.velocityZ = (this.random.nextDouble() - 0.5) * 4.0;
            particle.life = 0.5F + this.random.nextFloat() * 0.4F;
            particle.maxLife = particle.life;
            particle.size = 0.04F + this.random.nextFloat() * 0.04F;
            particle.color = 16777215;
            this.particles.add(particle);
        }
    }

    private void updateParticles(float f) {
        Iterator<Particle> iterator = this.particles.iterator();

        while (iterator.hasNext()) {
            Particle particle = iterator.next();
            particle.life -= f;
            if (particle.life <= 0.0F) {
                iterator.remove();
            } else {
                particle.x = particle.x + particle.velocityX * f;
                particle.y = particle.y + particle.velocityY * f;
                particle.z = particle.z + particle.velocityZ * f;
                particle.velocityY -= 6.0 * f;
                particle.velocityX = particle.velocityX * Math.pow(0.5, f);
                particle.velocityZ = particle.velocityZ * Math.pow(0.5, f);
            }
        }
    }

    private void drawCone(VertexConsumer vertexConsumer, Matrix4f matrix, Warhead helper, Vec3d vec, float f, int argb) {
        float x = (float)(helper.x - vec.x);
        float y = (float)(helper.y - vec.y);
        float z = (float)(helper.z - vec.z);
        double d = Math.sqrt(helper.dirX * helper.dirX + helper.dirY * helper.dirY + helper.dirZ * helper.dirZ);
        if (!(d < 1.0E-5)) {
            float f2 = (float)(helper.dirX / d);
            float f3 = (float)(helper.dirY / d);
            float f4 = (float)(helper.dirZ / d);
            float f5 = x - f2 * f;
            float f6 = y - f3 * f;
            float f7 = z - f4 * f;
            float f8 = 0.0F;
            float f9 = 1.0F;
            float f10 = 0.0F;
            if (Math.abs(f3) > 0.9F) {
                f8 = 1.0F;
                f9 = 0.0F;
            }

            float f11 = f3 * f10 - f4 * f9;
            float f12 = f4 * f8 - f2 * f10;
            float f13 = f2 * f9 - f3 * f8;
            float f14 = (float)Math.sqrt(f11 * f11 + f12 * f12 + f13 * f13);
            f11 /= f14;
            f12 /= f14;
            f13 /= f14;
            float f15 = f12 * f4 - f13 * f3;
            float f16 = f13 * f2 - f11 * f4;
            float f17 = f11 * f3 - f12 * f2;
            float f18 = f * 0.35F;
            float f19 = (float) (Math.PI / 4);

            for (int i = 0; i < CONE_SEGMENTS; i++) {
                float f20 = i * f19;
                float f21 = (i + 1) * f19;
                float f22 = (float)Math.cos(f20) * f18;
                float f23 = (float)Math.sin(f20) * f18;
                float f24 = (float)Math.cos(f21) * f18;
                float f25 = (float)Math.sin(f21) * f18;
                float x2 = f5 + f11 * f22 + f15 * f23;
                float y2 = f6 + f12 * f22 + f16 * f23;
                float z2 = f7 + f13 * f22 + f17 * f23;
                float x3 = f5 + f11 * f24 + f15 * f25;
                float y3 = f6 + f12 * f24 + f16 * f25;
                float z3 = f7 + f13 * f24 + f17 * f25;
                vertexConsumer.vertex(matrix, x, y, z).texture(0.5F, 0.5F).color(argb);
                vertexConsumer.vertex(matrix, x2, y2, z2).texture(0.5F, 0.5F).color(argb);
                vertexConsumer.vertex(matrix, x3, y3, z3).texture(0.5F, 0.5F).color(argb);
                vertexConsumer.vertex(matrix, x, y, z).texture(0.5F, 0.5F).color(argb);
            }
        }
    }

    @Environment(EnvType.CLIENT)
    private static class Warhead {
        final int index;
        Type state = Type.ORBITING;
        double x;
        double y;
        double z;
        double targetX;
        double targetY;
        double targetZ;
        double dirX;
        double dirY;
        double dirZ;
        float scale = 1.0F;
        boolean placed;
        float launchTime;
        float cooldown;

        Warhead(int index) {
            this.index = index;
        }
    }

    @Environment(EnvType.CLIENT)
    private static class Particle {
        double x;
        double y;
        double z;
        double velocityX;
        double velocityY;
        double velocityZ;
        float life;
        float maxLife;
        float size;
        int color;
    }

    @Environment(EnvType.CLIENT)
    private static enum Type {
        ORBITING,
        LAUNCHED,
        COOLDOWN;
    }
}
