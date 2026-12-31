package zelesta.topka.features.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;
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
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.render.BillboardEffects;

@Environment(EnvType.CLIENT)
final class DeathParticles {
    private static final int MAX_TOTAL_CUBES = 9000;
    private static final float CUBES_PER_DENSITY = 50.0F;
    private static final float HALF_PI = (float) (Math.PI / 2);
    private static final BlendFunction ADDITIVE_BLEND = new BlendFunction(
        SourceFactor.SRC_ALPHA, DestFactor.ONE, SourceFactor.ZERO, DestFactor.ONE
    );
    private static final RenderLayer PARTICLE_LAYER = createLayer("kill_particles", DepthTestFunction.LEQUAL_DEPTH_TEST);
    private static final RenderLayer PARTICLE_XRAY_LAYER = createLayer("kill_particles_xray", DepthTestFunction.NO_DEPTH_TEST);
    private static final RenderLayer CUBE_LAYER = RenderLayer.of(
        "kill_collapse_cubes",
        RenderSetup.builder(
                RenderPipelines.register(
                    RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                        .withLocation(Identifier.of("client", "pipeline/kill_collapse_cubes"))
                        .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
                        .withCull(false)
                        .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                        .withDepthWrite(true)
                        .withBlend(BlendFunction.TRANSLUCENT)
                        .build()
                )
            )
            .translucent()
            .expectedBufferSize(262144)
            .build()
    );
    private static final Identifier BLOOM_TEXTURE = Identifier.of("client", "textures/effects/bk_bloom.png");
    private static final int INT_NEG_26052 = -26052;
    private static final int INT_NEG_11909564 = -11909564;
    private static final float BLACK_HOLE_BURST_START = 0.72F;
    private static final float DISC_ALPHA = 0.8F;
    private static final float HORIZON_RADIUS = 0.44F;
    private static final float DOT_ALPHA = 0.42F;
    private static final float DISC_TILT = 0.38F;
    private static final int RING_SEGMENTS = 64;
    private static final float[] RING_RADII = new float[]{1.12F, 1.4F, 1.9F, 2.5F, 3.3F};
    private static final float[] RING_ALPHAS = new float[]{0.0F, 1.0F, 0.6F, 0.24F, 0.0F};
    private static final int SPIRAL_COUNT = 4;
    private static final int SPIRAL_POINTS = 26;
    private static final int MAX_CUBES_PER_ENTITY = 700;
    private static final float GRAVITY = 9.8F;
    private static final int MAX_COINS = 30;
    private static final float COIN_RADIUS = 0.1F;
    private static final float COIN_FADE_START = 1.25F;
    private static final float COIN_FADE_DURATION = 0.45F;
    private static final int INT_NEG_14278 = -14278;
    private static final int INT_NEG_4620522 = -4620522;
    private final KillEffect killEffect;
    private final Random random = new Random();
    private final List<Death> deaths = new ArrayList<>();
    private final Set<Integer> capturedIds = new HashSet<>();
    private final Set<Integer> hiddenIds = new HashSet<>();
    private final LightMesh lightMesh = new LightMesh();
    private final BufferAllocator bufferAllocator = new BufferAllocator(1048576);
    private static final int[][] BOX_FACES = new int[][]{{4, 5, 6, 7}, {3, 2, 1, 0}, {0, 1, 5, 4}, {2, 3, 7, 6}, {1, 2, 6, 5}, {3, 0, 4, 7}};
    private static final float[] FACE_SHADES = new float[]{1.0F, 0.5F, 0.8F, 0.8F, 0.65F, 0.65F};

    DeathParticles(KillEffect killEffect) {
        this.killEffect = killEffect;
    }

    private static RenderLayer createLayer(String name, DepthTestFunction depthTestFunction) {
        RenderPipeline renderPipeline = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                .withLocation(Identifier.of("client", "pipeline/" + name))
                .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
                .withCull(false)
                .withDepthTestFunction(depthTestFunction)
                .withDepthWrite(false)
                .withBlend(ADDITIVE_BLEND)
                .build()
        );
        return RenderLayer.of(name, RenderSetup.builder(renderPipeline).translucent().expectedBufferSize(1048576).build());
    }

    void clear() {
        if (IMinecraft.mc.world != null) {
            for (int hiddenId : this.hiddenIds) {
                Entity entityById = IMinecraft.mc.world.getEntityById(hiddenId);
                if (entityById != null) {
                    entityById.setInvisible(false);
                }
            }
        }

        this.hiddenIds.clear();
        this.deaths.clear();
        this.capturedIds.clear();
    }

    boolean isCaptured(LivingEntity entity) {
        return this.capturedIds.contains(entity.getId());
    }

    void scan(float deltaTicks, Predicate<LivingEntity> predicate) {
        this.capturedIds.removeIf(i -> {
            Entity entityById = IMinecraft.mc.world.getEntityById(i);
            if (entityById instanceof LivingEntity entity && entity.isDead()) {
                return false;
            } else {
                if (this.hiddenIds.remove(i) && entityById != null) {
                    entityById.setInvisible(false);
                }

                return true;
            }
        });
        if (predicate != null) {
            for (Entity entity2 : IMinecraft.mc.world.getEntities()) {
                if (entity2 instanceof LivingEntity entity3 && entity3.isDead() && !this.capturedIds.contains(entity3.getId()) && predicate.test(entity3)) {
                    if (entity3.deathTime > 3) {
                        this.captureBody(entity3);
                    } else {
                        this.spawn(entity3, deltaTicks);
                    }
                }
            }
        }
    }

    void spawn(LivingEntity entity, float deltaTicks) {
        this.captureBody(entity);
        Vec3d lerpedPos = entity.getLerpedPos(deltaTicks);
        float height = Math.max(0.3F, entity.getHeight());
        Vector3f vector3f = new Vector3f(0.0F, height * 0.5F, 0.0F);
        float f = CUBES_PER_DENSITY * this.killEffect.density.getValue();
        float f2 = MathHelper.lerpAngleDegrees(deltaTicks, entity.lastBodyYaw, entity.bodyYaw);
        float radians = (float)Math.toRadians(-f2 + 90.0F);
        float sinYaw = MathHelper.sin(radians);
        float cosYaw = MathHelper.cos(radians);
        float sinFwd = MathHelper.sin(radians + (float) (Math.PI / 2));
        float cosFwd = MathHelper.cos(radians + (float) (Math.PI / 2));
        List<Dot> dots = new ArrayList<>();
        List<Cube> cubes = new ArrayList<>();
        List<Coin> coins = new ArrayList<>();
        Ghost ghost = null;
        float ground = this.groundOffset(entity, lerpedPos);
        boolean isEmpty = true;
        String style = this.killEffect.effect.getValue();
        if (style.equals("Collapse")) {
            this.spawnCubes(entity, height, ground, sinYaw, cosYaw, sinFwd, cosFwd, cubes);
            isEmpty = cubes.isEmpty();
        } else if (style.equals("Coins")) {
            this.spawnCoins(height, coins);
            isEmpty = false;
        } else if (style.equals("Soul")) {
            float value = this.random.nextFloat() * (float) (Math.PI * 2);
            ghost = new Ghost(this.bodyParts(entity), sinYaw, cosYaw, sinFwd, cosFwd, MathHelper.cos(value), MathHelper.sin(value));
            isEmpty = false;
        }

        for (Piece bounds : isEmpty ? this.bodyParts(entity) : List.<Piece>of()) {
            float f3 = Math.abs(bounds.maxX() - bounds.minX());
            float f4 = Math.abs(bounds.maxY() - bounds.minY());
            float f5 = Math.abs(bounds.maxZ() - bounds.minZ());
            float f6 = f3 * f4 + f4 * f5 + f3 * f5;
            int i = Math.max(3, Math.round(2.0F * f6 * f));

            for (int j = 0; j < i; j++) {
                float delta = this.random.nextFloat();
                float f8 = this.random.nextFloat();
                float f9 = this.random.nextFloat() * f6;
                boolean flag2 = this.random.nextBoolean();
                Vector3f pos;
                if (f9 < f3 * f4) {
                    pos = bounds.point(delta, f8, flag2 ? 1.0F : 0.0F);
                } else if (f9 < f3 * f4 + f4 * f5) {
                    pos = bounds.point(flag2 ? 1.0F : 0.0F, delta, f8);
                } else {
                    pos = bounds.point(delta, flag2 ? 1.0F : 0.0F, f8);
                }

                float y = pos.y;
                pos.set(pos.x * sinYaw + pos.z * sinFwd, y, pos.x * cosYaw + pos.z * cosFwd);
                Vector3f vel = new Vector3f(pos).sub(vector3f);
                if (vel.lengthSquared() < 1.0E-4F) {
                    vel.set(this.random.nextFloat() - 0.5F, 0.2F, this.random.nextFloat() - 0.5F);
                }

                vel.normalize()
                    .add(
                        (this.random.nextFloat() - 0.5F) * 0.6F,
                        (this.random.nextFloat() - 0.5F) * 0.6F,
                        (this.random.nextFloat() - 0.5F) * 0.6F
                    );
                dots.add(
                    new Dot(
                        pos,
                        vel,
                        MathHelper.clamp(y / height, 0.0F, 1.0F),
                        this.random.nextFloat(),
                        0.7F + this.random.nextFloat() * 0.6F
                    )
                );
            }
        }

        this.deaths
            .add(new Death(style, dots, cubes, coins, ghost, lerpedPos, height, System.currentTimeMillis(), entity.getId(), ground));
        int i2 = 0;

        for (Death particle : this.deaths) {
            i2 += particle.size();
        }

        while ((i2 > MAX_TOTAL_CUBES || this.deaths.size() > 24) && this.deaths.size() > 1) {
            i2 -= this.deaths.removeFirst().size();
        }
    }

    private void spawnCubes(
        LivingEntity entity, float f, float f2, float f3, float f4, float f5, float f6, List<Cube> spot3s
    ) {
        List<Piece> bodyParts = this.bodyParts(entity);
        float f7 = 0.0F;

        for (Piece bounds : bodyParts) {
            f7 += Math.abs((bounds.maxX() - bounds.minX()) * (bounds.maxY() - bounds.minY()) * (bounds.maxZ() - bounds.minZ()));
        }

        float f8 = Math.max(0.11F * this.killEffect.cubeSize.getValue(), (float)Math.cbrt(f7 / 700.0F));
        float power = this.killEffect.power.getValue();
        String collapseWave = this.killEffect.collapseWave.getValue();
        float f10 = Math.max(0.5F, entity.getWidth() * 1.4F) * (0.8F + 0.4F * power);

        for (Piece bodyPart : bodyParts) {
            int i = Math.max(1, Math.round(Math.abs(bodyPart.maxX() - bodyPart.minX()) / f8));
            int i2 = Math.max(1, Math.round(Math.abs(bodyPart.maxY() - bodyPart.minY()) / f8));
            int i3 = Math.max(1, Math.round(Math.abs(bodyPart.maxZ() - bodyPart.minZ()) / f8));

            for (int j = 0; j < i; j++) {
                for (int k = 0; k < i2; k++) {
                    for (int l = 0; l < i3; l++) {
                        if (spot3s.size() >= MAX_CUBES_PER_ENTITY) {
                            return;
                        }

                        Vector3f vector3f = bodyPart.point((j + 0.5F) / i, (k + 0.5F) / i2, (l + 0.5F) / i3);
                        float y = vector3f.y;
                        Vector3f pos = new Vector3f(vector3f.x * f3 + vector3f.z * f5, y, vector3f.x * f4 + vector3f.z * f6);
                        float heightFrac = MathHelper.clamp(y / f, 0.0F, 1.0F);
                        float phase = this.random.nextFloat();
                        float delay = switch (collapseWave) {
                            case "Top down" -> (1.0F - heightFrac) * 0.55F + phase * 0.08F;
                            case "All at once" -> phase * 0.06F;
                            default -> heightFrac * 0.55F + phase * 0.08F;
                        };
                        float f12 = pos.x + (this.random.nextFloat() - 0.5F) * 0.3F;
                        float f13 = pos.z + (this.random.nextFloat() - 0.5F) * 0.3F;
                        float f14 = Math.max(0.05F, (float)Math.sqrt(f12 * f12 + f13 * f13));
                        float f15 = (0.4F + this.random.nextFloat() * 0.9F) * power;
                        Vector3f vel = new Vector3f(
                            f12 / f14 * f15, (0.3F + this.random.nextFloat() * 1.2F) * power, f13 / f14 * f15
                        );
                        Vector3f axis = new Vector3f(
                            this.random.nextFloat() - 0.5F, this.random.nextFloat() - 0.5F, this.random.nextFloat() - 0.5F
                        );
                        if (axis.lengthSquared() < 1.0E-4F) {
                            axis.set(0.0F, 1.0F, 0.0F);
                        }

                        axis.normalize();
                        float f16 = Math.min(f10, f14 * 0.6F + f15 * 0.35F);
                        float f17 = Math.max(0.0F, 1.0F - f16 / f10) * f * 0.22F * this.random.nextFloat();
                        float size = f8 * (0.82F + this.random.nextFloat() * 0.12F);
                        float rest = Math.max(f2, -8.0F) + size * 0.5F + f17;
                        spot3s.add(
                            new Cube(
                                pos,
                                vel,
                                axis,
                                (2.0F + this.random.nextFloat() * 6.0F) * (this.random.nextBoolean() ? 1.0F : -1.0F),
                                delay,
                                rest,
                                size,
                                heightFrac,
                                phase
                            )
                        );
                    }
                }
            }
        }
    }

    private void spawnCoins(float f, List<Coin> spot2s) {
        float power = this.killEffect.power.getValue();
        int i = MathHelper.clamp(Math.round(10.0F * this.killEffect.density.getValue()), 4, MAX_COINS);

        for (int j = 0; j < i; j++) {
            float value = this.random.nextFloat() * (float) (Math.PI * 2);
            float f3 = (0.8F + this.random.nextFloat() * 1.4F) * power;
            Vector3f pos = new Vector3f(0.0F, f * (0.35F + this.random.nextFloat() * 0.4F), 0.0F);
            Vector3f vel = new Vector3f(
                MathHelper.cos(value) * f3, (3.2F + this.random.nextFloat() * 2.2F) * power, MathHelper.sin(value) * f3
            );
            spot2s.add(
                new Coin(
                    pos,
                    vel,
                    (9.0F + this.random.nextFloat() * 8.0F) * (this.random.nextBoolean() ? 1.0F : -1.0F),
                    this.random.nextFloat()
                )
            );
        }
    }

    private static boolean simulateCoin(Coin spot, float f, float f2, Vector3f vector3f) {
        float f3 = Math.max(f, -8.0F) + 0.03F;
        float y = spot.vel().y;
        float f4 = spot.pos().y - f3;
        float f5 = (y + (float)Math.sqrt(y * y + 19.6F * Math.max(0.0F, f4))) / 9.8F;
        float f6 = 0.35F * Math.abs(y - 9.8F * f5);
        float f7 = 2.0F * f6 / 9.8F;
        float f8 = Math.min(f2, f5 + f7);
        float f9 = Math.min(f8, f5) + Math.max(0.0F, f8 - f5) * 0.35F;
        vector3f.set(spot.pos().x + spot.vel().x * f9, f3, spot.pos().z + spot.vel().z * f9);
        if (f8 < f5) {
            vector3f.y = spot.pos().y + y * f8 - 4.9F * f8 * f8;
        } else if (f8 < f5 + f7) {
            float f10 = f8 - f5;
            vector3f.y = f3 + f6 * f10 - 4.9F * f10 * f10;
        }

        return f2 <= f5 + f7;
    }

    private void captureBody(LivingEntity entity) {
        this.capturedIds.add(entity.getId());
        if (this.killEffect.hideBody.getValue() && !entity.isInvisible()) {
            entity.setInvisible(true);
            this.hiddenIds.add(entity.getId());
        }
    }

    private float groundOffset(LivingEntity entity, Vec3d vec) {
        BlockHitResult blockHitResult = IMinecraft.mc
            .world
            .raycast(
                new RaycastContext(vec.add(0.0, 0.5, 0.0), vec.subtract(0.0, 8.0, 0.0), ShapeType.COLLIDER, FluidHandling.NONE, entity)
            );
        return blockHitResult.getType() == Type.MISS ? -8.0F : (float)(blockHitResult.getPos().y - vec.y);
    }

    private List<Piece> bodyParts(LivingEntity entity) {
        float f = Math.max(0.5F, entity.getHeight());
        float f2 = Math.max(0.2F, entity.getWidth() * 0.5F);
        float maxY = f * 0.417F;
        float f3 = f * 0.834F;
        float minX = f2 * 0.83F;
        float maxZ2 = f2 * 0.55F;
        float maxZ = minX * 0.25F;
        float f5 = (f3 - maxY) * COIN_FADE_START;
        float f6 = entity.isInSneakingPose() ? f * 0.12F : 0.0F;
        float f7 = MathHelper.clamp(entity.limbAnimator.getSpeed(), 0.0F, 1.0F);
        float animationProgress = entity.limbAnimator.getAnimationProgress();
        float swing = MathHelper.sin(animationProgress * 0.6662F) * f7 * 0.9F;
        float swing2 = MathHelper.sin(animationProgress * 0.6662F) * 1.4F * f7;
        List<Piece> bounds = new ArrayList<>();
        bounds.add(new Piece(-minX, maxY - f6, -maxZ2, minX, f3 - f6, maxZ2));
        bounds.add(new Piece(-minX, f3 - f6, -minX, minX, f - f6 * 0.4F, minX));
        bounds.add(
            new Piece(
                minX, f3 - f5 - f6, -maxZ, minX + maxZ * 2.0F, f3 + maxZ - f6, maxZ, f3 - f6, 0.0F, -swing
            )
        );
        bounds.add(
            new Piece(
                -minX - maxZ * 2.0F, f3 - f5 - f6, -maxZ, -minX, f3 + maxZ - f6, maxZ, f3 - f6, 0.0F, swing
            )
        );
        bounds.add(new Piece(0.0F, 0.0F, -maxZ2 * 0.8F, minX, maxY, maxZ2 * 0.8F, maxY, 0.0F, -swing2));
        bounds.add(new Piece(-minX, 0.0F, -maxZ2 * 0.8F, 0.0F, maxY, maxZ2 * 0.8F, maxY, 0.0F, swing2));
        return bounds;
    }

    void render(EventRender3D event) {
        long currentTimeMillis = System.currentTimeMillis();
        float f = this.killEffect.duration.getValue() * 1000.0F;
        float f2 = 2050.0F;
        this.deaths.removeIf(particle -> (float)(currentTimeMillis - particle.born()) > (particle.coins().isEmpty() ? f : f2));
        if (!this.deaths.isEmpty()) {
            Camera camera = IMinecraft.mc.gameRenderer.getCamera();
            Vec3d cameraPos = camera.getCameraPos();
            Matrix4f positionMatrix = event.getMatrixStack().peek().getPositionMatrix();
            this.renderCubes(positionMatrix, cameraPos, currentTimeMillis, f);
            this.renderCoins(positionMatrix, cameraPos, currentTimeMillis, event.getTickDelta());
            boolean throughWalls = this.killEffect.throughWalls.getValue();
            Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);

            for (Death death : this.deaths) {
                float f3 = Math.min(1.0F, (float)(currentTimeMillis - death.born()) / f);
                if (death.style().equals("Black Hole")) {
                    this.renderBlackHole(immediate, positionMatrix, camera, death, f3, currentTimeMillis, throughWalls);
                }

                if (death.ghost() != null) {
                    this.renderSpirals(immediate, positionMatrix, cameraPos, death, f3, throughWalls);
                }
            }

            float radians = (float)Math.toRadians(camera.getYaw());
            float radians2 = (float)Math.toRadians(camera.getPitch());
            float f4 = MathHelper.cos(radians2);
            float f5 = MathHelper.sin(radians2);
            float f6 = MathHelper.cos(radians);
            float f7 = MathHelper.sin(radians);
            float f8 = -f6;
            float f9 = -f7;
            float f10 = f7 * f5;
            float f11 = -f4;
            float f12 = -f6 * f5;
            float power = this.killEffect.power.getValue();
            float hold = this.killEffect.hold.getValue();
            float f15 = 0.028F * this.killEffect.particleSize.getValue();
            boolean glow = this.killEffect.glow.getValue();
            float f16 = f / 1000.0F;
            Vector3f vector3f = new Vector3f();

            for (Death particle3 : this.deaths) {
                float f17 = Math.min(1.0F, (float)(currentTimeMillis - particle3.born()) / f);
                float f18 = (float)(particle3.origin().x - cameraPos.x);
                float f19 = (float)(particle3.origin().y - cameraPos.y);
                float f20 = (float)(particle3.origin().z - cameraPos.z);
                if (particle3.ghost() != null) {
                    this.renderGhost(
                        immediate.getBuffer(throughWalls ? PARTICLE_XRAY_LAYER : PARTICLE_LAYER), positionMatrix, particle3, f18, f19, f20, f17, power, currentTimeMillis, glow
                    );
                }

                boolean flag3 = particle3.style().equals("Ashes");
                if (!particle3.dots().isEmpty()) {
                    VertexConsumer buffer = immediate.getBuffer(
                        flag3 ? (throughWalls ? LightMesh.FILL_XRAY : LightMesh.FILL) : (throughWalls ? PARTICLE_XRAY_LAYER : PARTICLE_LAYER)
                    );

                    for (Dot dot : particle3.dots()) {
                        float f21 = flag3
                            ? Math.min(0.82F, hold * 0.4F + dot.heightFrac() * 0.57F + dot.phase() * 0.07F)
                            : hold * 0.4F + dot.phase() * 0.25F;
                        float f22 = flag3 ? 1.0F : 0.72F;
                        float f23 = MathHelper.clamp((f17 - f21) / Math.max(0.05F, f22 - f21), 0.0F, 1.0F);
                        float f24 = f23 * f16 * (1.0F - f21);
                        positionDot(particle3.style(), dot, particle3.height(), f24, f23, power, vector3f);
                        if (flag3 && vector3f.y < particle3.ground() + 0.02F) {
                            vector3f.y = particle3.ground() + 0.02F;
                        }

                        float f25 = flag3
                            ? 1.0F - LightMesh.smoothstep((f23 - 0.35F) / 0.65F)
                            : DOT_ALPHA * (1.0F - LightMesh.smoothstep((f23 - 0.88F) / 0.12F));
                        if (!(f25 <= 0.01F)) {
                            double d = f15 * dot.size() * (1.0F + f23 * 0.4F);
                            float f26 = 0.75F + 0.25F * (float)Math.sin(currentTimeMillis * 0.012 + dot.phase() * 40.0F);
                            int i = this.killEffect
                                .particleColor(dot.heightFrac() * 0.8F + dot.phase() * 0.2F + f17 * 0.3F, particle3.id());
                            if (flag3 && f17 >= f21) {
                                i = f23 < 0.22F
                                    ? ColorUtil.interpolateColor(i, -26052, LightMesh.smoothstep(f23 / 0.08F))
                                    : ColorUtil.interpolateColor(-26052, -11909564, LightMesh.smoothstep((f23 - 0.22F) / 0.2F));
                                d *= 1.25;
                                d *= 1.0 - f23 * 0.6;
                            }

                            float f27 = f18 + vector3f.x;
                            float f28 = f19 + vector3f.y;
                            float f29 = f20 + vector3f.z;
                            if (glow && (!flag3 || f23 > 0.0F && f23 < 0.4F)) {
                                drawCircle(
                                    buffer,
                                    positionMatrix,
                                    f27,
                                    f28,
                                    f29,
                                    d * 3.2,
                                    f8,
                                    f9,
                                    f10,
                                    f11,
                                    f12,
                                    ColorUtil.reAlphaInt(i, Math.round(f25 * 0.22F * f26 * 255.0F)),
                                    6
                                );
                            }

                            drawCircle(
                                buffer,
                                positionMatrix,
                                f27,
                                f28,
                                f29,
                                d,
                                f8,
                                f9,
                                f10,
                                f11,
                                f12,
                                ColorUtil.reAlphaInt(
                                    ColorUtil.interpolateColor(i, -1, flag3 ? 0.0F : 0.15F),
                                    Math.round(f25 * (flag3 ? 1.0F : f26) * 255.0F)
                                ),
                                5
                            );
                        }
                    }
                }
            }

            immediate.draw();
        }
    }

    private void renderCubes(Matrix4f matrix4f, Vec3d vec, long l, float f) {
        boolean flag = false;

        for (Death particle : this.deaths) {
            if (!particle.cubes().isEmpty()) {
                flag = true;
                break;
            }
        }

        if (flag) {
            Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
            VertexConsumer buffer = immediate.getBuffer(CUBE_LAYER);
            Vector3f vector3f = new Vector3f();
            Quaternionf quaternionf = new Quaternionf();
            Vector3f[] vector3fs = new Vector3f[8];

            for (int i = 0; i < 8; i++) {
                vector3fs[i] = new Vector3f();
            }

            for (Death death : this.deaths) {
                if (!death.cubes().isEmpty()) {
                    float f2 = (float)(l - death.born()) / 1000.0F;
                    float f3 = Math.min(1.0F, (float)(l - death.born()) / f);
                    float f4 = f3 < 0.7F ? 1.0F : 1.0F - (f3 - 0.7F) / 0.3F;
                    if (!(f4 <= 0.01F)) {
                        float f5 = (float)(death.origin().x - vec.x);
                        float f6 = (float)(death.origin().y - vec.y);
                        float f7 = (float)(death.origin().z - vec.z);

                        for (Cube cube : death.cubes()) {
                            float f8 = Math.max(0.0F, f2 - cube.delay());
                            float timeToRest2 = timeToRest(cube);
                            float f10 = Math.min(f8, timeToRest2);
                            vector3f.set(
                                cube.pos().x + cube.vel().x * f10,
                                cube.pos().y + cube.vel().y * f10 - 4.9F * f10 * f10,
                                cube.pos().z + cube.vel().z * f10
                            );
                            if (f8 > timeToRest2) {
                                float f11 = f8 - timeToRest2;
                                float f12 = Math.abs(cube.vel().y - 9.8F * timeToRest2);
                                float f13 = 0.22F;
                                if (f11 < f13) {
                                    vector3f.y = cube.rest()
                                        + MathHelper.sin(f11 / f13 * (float) Math.PI) * Math.min(0.12F, f12 * 0.015F);
                                } else {
                                    vector3f.y = cube.rest();
                                }
                            }

                            float f14 = f8 <= 0.0F ? 0.0F : cube.spin() * f10;
                            quaternionf.identity().rotateAxis(f14, cube.axis().x, cube.axis().y, cube.axis().z);
                            float f15 = cube.size() * 0.5F * (f3 < 0.7F ? 1.0F : 0.4F + 0.6F * f4);
                            int i2 = this.killEffect.particleColor(cube.heightFrac() * 0.8F + cube.phase() * 0.2F, death.id());
                            drawCube(buffer, matrix4f, f5 + vector3f.x, f6 + vector3f.y, f7 + vector3f.z, f15, quaternionf, vector3fs, i2, f4);
                        }
                    }
                }
            }

            immediate.draw();
        }
    }

    private void renderGhost(
        VertexConsumer vertexConsumer,
        Matrix4f matrix4f,
        Death particle,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        long l,
        boolean flag
    ) {
        Ghost ghost = particle.ghost();
        float f6 = 1.0F - (1.0F - f4) * (1.0F - f4);
        float f7 = f6 * 2.6F * f5;
        float f8 = f6 * 0.35F * f5;
        float f9 = MathHelper.sin(f4 * 7.0F + particle.id()) * 0.08F * f4;
        float f10 = 1.0F + 0.18F * f6;
        float f11 = 0.85F + 0.15F * MathHelper.sin((float)l * 0.02F + particle.id() * 3.0F);
        float f12 = (float)Math.pow(1.0F - f4, 1.2) * f11;
        if (!(f12 <= 0.01F)) {
            float f13 = f + ghost.driftX() * f8 + f9;
            float f14 = f2 + f7;
            float f15 = f3 + ghost.driftZ() * f8 - f9;
            float f16 = particle.height() * 0.5F;
            Vector3f[] vector3fs = new Vector3f[8];
            float[] floats = new float[8];

            for (Piece piece : ghost.pieces()) {
                for (int i = 0; i < 8; i++) {
                    Vector3f vector3f = piece.point(
                        (i & 1) == (i >> 1 & 1) ? 0.0F : 1.0F, i < 4 ? 0.0F : 1.0F, (i & 2) == 0 ? 0.0F : 1.0F
                    );
                    float f17 = vector3f.x * ghost.sinYaw() + vector3f.z * ghost.sinFwd();
                    float f18 = vector3f.x * ghost.cosYaw() + vector3f.z * ghost.cosFwd();
                    floats[i] = 1.0F - (1.0F - LightMesh.smoothstep(vector3f.y / particle.height() * 1.6F)) * LightMesh.smoothstep(f4 * 5.0F);
                    vector3fs[i] = new Vector3f(f13 + f17 * f10, f14 + f16 + (vector3f.y - f16) * f10, f15 + f18 * f10);
                }

                int i2 = this.killEffect.particleColor(piece.maxY() / Math.max(0.01F, particle.height()), particle.id());
                int i3 = ColorUtil.reAlphaInt(ColorUtil.interpolateColor(i2, -1, 0.1F), Math.round(f12 * 34.0F));
                drawShadedBox(vertexConsumer, matrix4f, vector3fs, floats, i3);
                if (flag) {
                    int i4 = ColorUtil.reAlphaInt(i2, Math.round(f12 * 14.0F));
                    float f19 = 1.12F;
                    Vector3f vector3f2 = new Vector3f();

                    for (Vector3f vector3f3 : vector3fs) {
                        vector3f2.add(vector3f3);
                    }

                    vector3f2.div(8.0F);

                    for (Vector3f vector3f4 : vector3fs) {
                        vector3f4.sub(vector3f2).mul(f19).add(vector3f2);
                    }

                    drawShadedBox(vertexConsumer, matrix4f, vector3fs, floats, i4);
                }
            }
        }
    }

    private static void drawShadedBox(VertexConsumer vertexConsumer, Matrix4f matrix, Vector3f[] vector3fs, float[] floats, int i) {
        int i2 = i >>> 24;

        for (int[] ints : BOX_FACES) {
            for (int i3 : ints) {
                Vector3f vector3f = vector3fs[i3];
                vertexConsumer.vertex(matrix, vector3f.x, vector3f.y, vector3f.z).color(ColorUtil.reAlphaInt(i, Math.round(i2 * floats[i3])));
            }
        }
    }

    private void renderSpirals(Immediate immediate, Matrix4f matrix4f, Vec3d vec, Death particle, float f, boolean flag) {
        float f2 = 1.0F - (1.0F - f) * (1.0F - f);
        float f3 = LightMesh.smoothstep(f * 8.0F) * (float)Math.pow(1.0F - f, 1.1);
        float power = this.killEffect.power.getValue();
        float f5 = Math.max(0.3F, particle.height() * 0.28F);
        float f6 = (float)(particle.origin().y - vec.y) + f2 * 2.6F * power - particle.height() * 0.45F * f2;

        for (int i = 0; i < 4; i++) {
            this.lightMesh.begin(26);

            for (int j = 0; j < 26; j++) {
                float f7 = j / 25.0F;
                float value = f7 * 4.4F + f * 8.0F + i * (float) (Math.PI * 2) / 4.0F;
                float f8 = f5 * (1.5F - 0.7F * f7) * (0.6F + 0.4F * MathHelper.sin(f7 * (float) Math.PI));
                this.lightMesh
                    .add(
                        (float)(particle.origin().x - vec.x) + MathHelper.cos(value) * f8,
                        f6 + f7 * particle.height() * 1.1F,
                        (float)(particle.origin().z - vec.z) + MathHelper.sin(value) * f8,
                        0.018F * (0.3F + f7),
                        MathHelper.sin(f7 * (float) Math.PI) * f3
                    );
            }

            this.lightMesh.drawLight(immediate, matrix4f, this.killEffect.particleColor(i / 4.0F, particle.id()), 1.0F, flag);
        }
    }

    private void renderBlackHole(Immediate immediate, Matrix4f matrix, Camera camera, Death particle, float f, long l, boolean flag) {
        Vec3d cameraPos = camera.getCameraPos();
        Vec3d vec = particle.origin().add(0.0, coreHeight(particle.height()), 0.0);
        float x = (float)(vec.x - cameraPos.x);
        float y = (float)(vec.y - cameraPos.y);
        float z = (float)(vec.z - cameraPos.z);
        float power = this.killEffect.power.getValue();
        int i = this.killEffect.particleColor(0.2F, particle.id());
        Vector3f vector3f = camera.getRotation().transform(new Vector3f(1.0F, 0.0F, 0.0F));
        Vector3f vector3f2 = camera.getRotation().transform(new Vector3f(0.0F, 1.0F, 0.0F));
        float f3 = LightMesh.smoothstep(f / 0.18F) * (1.0F - LightMesh.smoothstep((f - 0.72F) / 0.07999998F));
        if (f3 > 0.01F) {
            float f4 = HORIZON_RADIUS * power * f3;
            VertexConsumer buffer = immediate.getBuffer(CUBE_LAYER);

            for (int j = 0; j < 64; j++) {
                buffer.vertex(matrix, x, y, z).color(-16777216);
                buffer.vertex(matrix, x, y, z).color(-16777216);

                for (int k = 0; k < 2; k++) {
                    float value = (float) (Math.PI * 2) * (j + k) / 64.0F;
                    float f5 = MathHelper.cos(value) * f4;
                    float f6 = MathHelper.sin(value) * f4;
                    buffer.vertex(
                            matrix,
                            x + vector3f.x * f5 + vector3f2.x * f6,
                            y + vector3f.y * f5 + vector3f2.y * f6,
                            z + vector3f.z * f5 + vector3f2.z * f6
                        )
                        .color(-16777216);
                }
            }

            VertexConsumer vertexConsumer = immediate.getBuffer(flag ? PARTICLE_XRAY_LAYER : PARTICLE_LAYER);
            float f7 = (float)(l % 100000L) / 1000.0F * 5.0F;

            for (int m = 0; m < RING_RADII.length - 1; m++) {
                for (int n = 0; n < 64; n++) {
                    discVertex(vertexConsumer, matrix, x, y, z, f4, m, n, f7, f3, i);
                    discVertex(vertexConsumer, matrix, x, y, z, f4, m + 1, n, f7, f3, i);
                    discVertex(vertexConsumer, matrix, x, y, z, f4, m + 1, n + 1, f7, f3, i);
                    discVertex(vertexConsumer, matrix, x, y, z, f4, m, n + 1, f7, f3, i);
                }
            }

            this.buildRing(x, y, z, vector3f, vector3f2, f4 * 1.04F, 0.022F * power, f3);
            this.lightMesh.drawLight(immediate, matrix, i, 1.0F, flag);
        }

        float f8 = (f - 0.72F) / 0.27999997F;
        if (!(f8 <= 0.0F) && !(f8 >= 1.0F)) {
            float f9 = 1.0F - (1.0F - f8) * (1.0F - f8) * (1.0F - f8);
            this.buildRing(
                x,
                y,
                z,
                vector3f,
                vector3f2,
                0.1F + f9 * 2.8F * power,
                0.05F * (1.0F - f8) + 0.005F,
                (1.0F - f8) * (1.0F - f8)
            );
            this.lightMesh.drawLight(immediate, matrix, i, 1.0F, flag);
            float f10 = Math.max(0.0F, 1.0F - f8 * 2.2F);
            if (f10 > 0.0F) {
                BillboardEffects.draw(
                    immediate,
                    matrix,
                    BLOOM_TEXTURE,
                    camera,
                    cameraPos,
                    vec,
                    (1.2F + f9 * 2.4F) * power,
                    0.0F,
                    ColorUtil.replAlpha(ColorUtil.interpolateColor(i, -1, 0.6F), LightMesh.toByte(f10 * f10)),
                    !flag
                );
            }
        }
    }

    private static void discVertex(
        VertexConsumer vertexConsumer,
        Matrix4f matrix,
        float f,
        float f2,
        float f3,
        float f4,
        int i,
        int i2,
        float f5,
        float f6,
        int i3
    ) {
        float value = (float) (Math.PI * 2) * i2 / 64.0F;
        float f7 = f4 * RING_RADII[i];
        float f8 = 0.68F + 0.32F * MathHelper.sin(value * 3.0F + f5 - RING_RADII[i] * 2.6F);
        float f9 = MathHelper.cos(value) * f7;
        float f10 = MathHelper.sin(value) * f7;
        int i4 = ColorUtil.interpolateColor(-1, i3, Math.min(1.0F, i * 0.45F));
        vertexConsumer.vertex(matrix, f + f9, f2 + f10 * MathHelper.sin(0.38F), f3 + f10 * MathHelper.cos(0.38F))
            .color(ColorUtil.reAlphaInt(i4, LightMesh.toByte(RING_ALPHAS[i] * f8 * f6 * 0.8F)));
    }

    private void buildRing(float f, float f2, float f3, Vector3f vector3f, Vector3f vector3f2, float f4, float f5, float f6) {
        this.lightMesh.begin(65);

        for (int i = 0; i <= 64; i++) {
            float value = (float) (Math.PI * 2) * i / 64.0F;
            float f7 = MathHelper.cos(value) * f4;
            float f8 = MathHelper.sin(value) * f4;
            this.lightMesh
                .add(
                    f + vector3f.x * f7 + vector3f2.x * f8,
                    f2 + vector3f.y * f7 + vector3f2.y * f8,
                    f3 + vector3f.z * f7 + vector3f2.z * f8,
                    f5,
                    f6
                );
        }
    }

    private static float coreHeight(float f) {
        return Math.max(0.6F, f * 0.6F);
    }

    private void renderCoins(Matrix4f matrix4f, Vec3d vec, long l, float deltaTicks) {
        boolean flag = false;

        for (Death particle : this.deaths) {
            if (!particle.coins().isEmpty()) {
                flag = true;
                break;
            }
        }

        if (flag && IMinecraft.mc.player != null) {
            Vec3d vec2 = IMinecraft.mc
                .player
                .getLerpedPos(deltaTicks)
                .add(0.0, IMinecraft.mc.player.getStandingEyeHeight() * 0.7, 0.0);
            Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
            VertexConsumer buffer = immediate.getBuffer(CUBE_LAYER);
            Vector3f vector3f = new Vector3f();

            for (Death death : this.deaths) {
                if (!death.coins().isEmpty()) {
                    float f = (float)(l - death.born()) / 1000.0F;
                    float f2 = (float)(death.origin().x - vec.x);
                    float f3 = (float)(death.origin().y - vec.y);
                    float f4 = (float)(death.origin().z - vec.z);
                    float end = (float)(vec2.x - death.origin().x);
                    float end2 = (float)(vec2.y - death.origin().y);
                    float end3 = (float)(vec2.z - death.origin().z);

                    for (Coin coin : death.coins()) {
                        float f5 = COIN_FADE_START + coin.phase() * 0.35F;
                        float f6 = Math.min(f, f5);
                        boolean flag2 = simulateCoin(coin, death.ground(), f6, vector3f);
                        float f7 = 1.0F;
                        if (f > f5) {
                            float f8 = (f - f5) / 0.45F;
                            if (f8 >= 1.0F) {
                                continue;
                            }

                            float delta = f8 * f8;
                            vector3f.set(
                                MathHelper.lerp(delta, vector3f.x, end),
                                MathHelper.lerp(delta, vector3f.y, end2) + MathHelper.sin(f8 * (float) Math.PI) * 0.6F,
                                MathHelper.lerp(delta, vector3f.z, end3)
                            );
                            f7 = 1.0F - 0.6F * delta;
                            flag2 = true;
                        }

                        float f9 = flag2 ? coin.spin() * f : coin.spin() * f6 * 0.2F;
                        drawCoin(buffer, matrix4f, f2 + vector3f.x, f3 + vector3f.y, f4 + vector3f.z, f9, !flag2, 0.1F * f7);
                    }
                }
            }

            immediate.draw();
        }
    }

    private static void drawCoin(
        VertexConsumer vertexConsumer, Matrix4f matrix, float f, float f2, float f3, float value, boolean flag, float f4
    ) {
        float f5 = f4 * 0.22F;
        float f6 = MathHelper.cos(value);
        float f7 = MathHelper.sin(value);
        Vector3f vector3f = flag ? new Vector3f(0.0F, 1.0F, 0.0F) : new Vector3f(f6, 0.0F, f7);
        Vector3f vector3f2 = flag ? new Vector3f(f6, 0.0F, f7) : new Vector3f(-f7, 0.0F, f6);
        Vector3f vector3f3 = flag ? new Vector3f(-f7, 0.0F, f6) : new Vector3f(0.0F, 1.0F, 0.0F);
        float f8 = flag ? f2 + f5 : f2;
        float f9 = 0.6F + 0.4F * Math.abs(vector3f.x * 0.4F + vector3f.y * 0.8F + vector3f.z * 0.45F);
        int argb = shade(-14278, f9);
        int argb2 = shade(-4620522, 0.85F);

        for (int i = 0; i < 10; i++) {
            float value2 = (float) (Math.PI * 2) * i / 10.0F;
            float value3 = (float) (Math.PI * 2) * (i + 1) / 10.0F;
            float f10 = MathHelper.cos(value2) * f4;
            float f11 = MathHelper.sin(value2) * f4;
            float f12 = MathHelper.cos(value3) * f4;
            float f13 = MathHelper.sin(value3) * f4;

            for (int b = -1; b <= 1; b += 2) {
                float f14 = vector3f.x * f5 * b;
                float f15 = vector3f.y * f5 * b;
                float f16 = vector3f.z * f5 * b;
                vertexConsumer.vertex(matrix, f + f14, f8 + f15, f3 + f16).color(argb);
                vertexConsumer.vertex(
                        matrix,
                        f + f14 + vector3f2.x * f10 + vector3f3.x * f11,
                        f8 + f15 + vector3f3.y * f11,
                        f3 + f16 + vector3f2.z * f10 + vector3f3.z * f11
                    )
                    .color(argb);
                vertexConsumer.vertex(
                        matrix,
                        f + f14 + vector3f2.x * f12 + vector3f3.x * f13,
                        f8 + f15 + vector3f3.y * f13,
                        f3 + f16 + vector3f2.z * f12 + vector3f3.z * f13
                    )
                    .color(argb);
                vertexConsumer.vertex(matrix, f + f14, f8 + f15, f3 + f16).color(argb);
            }

            float f17 = vector3f.x * f5;
            float f18 = vector3f.y * f5;
            float f19 = vector3f.z * f5;
            vertexConsumer.vertex(
                    matrix,
                    f + f17 + vector3f2.x * f10 + vector3f3.x * f11,
                    f8 + f18 + vector3f3.y * f11,
                    f3 + f19 + vector3f2.z * f10 + vector3f3.z * f11
                )
                .color(argb2);
            vertexConsumer.vertex(
                    matrix,
                    f - f17 + vector3f2.x * f10 + vector3f3.x * f11,
                    f8 - f18 + vector3f3.y * f11,
                    f3 - f19 + vector3f2.z * f10 + vector3f3.z * f11
                )
                .color(argb2);
            vertexConsumer.vertex(
                    matrix,
                    f - f17 + vector3f2.x * f12 + vector3f3.x * f13,
                    f8 - f18 + vector3f3.y * f13,
                    f3 - f19 + vector3f2.z * f12 + vector3f3.z * f13
                )
                .color(argb2);
            vertexConsumer.vertex(
                    matrix,
                    f + f17 + vector3f2.x * f12 + vector3f3.x * f13,
                    f8 + f18 + vector3f3.y * f13,
                    f3 + f19 + vector3f2.z * f12 + vector3f3.z * f13
                )
                .color(argb2);
        }
    }

    private static int shade(int i, float f) {
        int i2 = Math.min(255, Math.round((i >> 16 & 0xFF) * f));
        int i3 = Math.min(255, Math.round((i >> 8 & 0xFF) * f));
        int i4 = Math.min(255, Math.round((i & 0xFF) * f));
        return 0xFF000000 | i2 << 16 | i3 << 8 | i4;
    }

    private static float timeToRest(Cube spot) {
        float f = spot.pos().y - spot.rest();
        if (f <= 0.0F) {
            return 0.0F;
        } else {
            float y = spot.vel().y;
            return (y + (float)Math.sqrt(y * y + 19.6F * f)) / 9.8F;
        }
    }

    private static void drawCube(
        VertexConsumer vertexConsumer,
        Matrix4f matrix,
        float f,
        float f2,
        float f3,
        float f4,
        Quaternionf quaternionf,
        Vector3f[] vector3fs,
        int i,
        float f5
    ) {
        for (int j = 0; j < 8; j++) {
            float f6 = (j & 1) == (j >> 1 & 1) ? -f4 : f4;
            float f7 = j < 4 ? -f4 : f4;
            float f8 = (j & 2) == 0 ? -f4 : f4;
            quaternionf.transform(vector3fs[j].set(f6, f7, f8)).add(f, f2, f3);
        }

        int alpha = Math.round(f5 * 255.0F);

        for (int k = 0; k < 6; k++) {
            float f9 = FACE_SHADES[k];
            int red = Math.round((i >> 16 & 0xFF) * f9);
            int green = Math.round((i >> 8 & 0xFF) * f9);
            int blue = Math.round((i & 0xFF) * f9);

            for (int i2 : BOX_FACES[k]) {
                Vector3f vector3f = vector3fs[i2];
                vertexConsumer.vertex(matrix, vector3f.x, vector3f.y, vector3f.z).color(red, green, blue, alpha);
            }
        }
    }

    private static void positionDot(String text, Dot spot, float f, float f2, float f3, float f4, Vector3f vector3f) {
        Vector3f pos = spot.pos();
        Vector3f vel = spot.vel();
        if (text.equals("Black Hole")) {
            float f5 = MathHelper.sqrt(pos.x * pos.x + pos.z * pos.z);
            float f6 = MathHelper.sin(f3 * (float) Math.PI) * (0.6F + spot.phase() * 0.7F) * f4;
            float f7 = f5 * (1.0F - f3) + f6;
            float value = (float)MathHelper.atan2(pos.z, pos.x) + f3 * f3 * 8.0F;
            float f8 = MathHelper.cos(value) * f7;
            float f9 = MathHelper.sin(value) * f7;
            float delta = LightMesh.smoothstep(f3 * 1.5F);
            vector3f.set(f8, MathHelper.lerp(delta, pos.y, coreHeight(f) + f9 * MathHelper.sin(0.38F)), f9);
        } else {
            float f10 = MathHelper.sin(f2 * 3.0F + spot.phase() * (float) (Math.PI * 2)) * f3 * 0.18F;
            float f11 = f2 * f2 * (0.35F + spot.phase() * 0.45F) * f4;
            vector3f.set(
                pos.x + vel.x * f2 * 0.2F * f4 + f10 + f11 * 0.8F,
                pos.y + f2 * (0.35F + spot.phase() * 0.6F) * f4,
                pos.z + vel.z * f2 * 0.2F * f4 - f10 + f11 * 0.6F
            );
        }
    }

    private static void drawCircle(
        VertexConsumer vertexConsumer,
        Matrix4f matrix,
        float x,
        float y,
        float z,
        double d,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        int argb,
        int i
    ) {
        float x2 = 0.0F;
        float y2 = 0.0F;
        float z2 = 0.0F;

        for (int j = 0; j <= i; j++) {
            double d2 = (Math.PI * 2) * j / i;
            float f6 = (float)(Math.cos(d2) * d);
            float f7 = (float)(Math.sin(d2) * d);
            float x3 = x + f * f6 + f3 * f7;
            float y3 = y + f4 * f7;
            float z3 = z + f2 * f6 + f5 * f7;
            if (j > 0) {
                vertexConsumer.vertex(matrix, x, y, z).color(argb);
                vertexConsumer.vertex(matrix, x2, y2, z2).color(argb);
                vertexConsumer.vertex(matrix, x3, y3, z3).color(argb);
                vertexConsumer.vertex(matrix, x, y, z).color(argb);
            }

            x2 = x3;
            y2 = y3;
            z2 = z3;
        }
    }

    @Environment(EnvType.CLIENT)
    private record Piece(float minX, float minY, float minZ, float maxX, float maxY, float maxZ, float pivotY, float pivotZ, float swing) {
        Piece(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
            this(minX, minY, minZ, maxX, maxY, maxZ, 0.0F, 0.0F, 0.0F);
        }

        Vector3f point(float delta, float delta2, float delta3) {
            float f = MathHelper.lerp(delta, this.minX, this.maxX);
            float f2 = MathHelper.lerp(delta2, this.minY, this.maxY);
            float f3 = MathHelper.lerp(delta3, this.minZ, this.maxZ);
            float f4 = f2 - this.pivotY;
            float f5 = f3 - this.pivotZ;
            float f6 = MathHelper.cos(this.swing);
            float f7 = MathHelper.sin(this.swing);
            return new Vector3f(f, this.pivotY + f4 * f6 - f5 * f7, this.pivotZ + f4 * f7 + f5 * f6);
        }
    }

    @Environment(EnvType.CLIENT)
    private record Ghost(
        List<Piece> pieces, float sinYaw, float cosYaw, float sinFwd, float cosFwd, float driftX, float driftZ
    ) {
    }

    @Environment(EnvType.CLIENT)
    private record Death(
        String style,
        List<Dot> dots,
        List<Cube> cubes,
        List<Coin> coins,
        Ghost ghost,
        Vec3d origin,
        float height,
        long born,
        int id,
        float ground
    ) {
        int size() {
            return this.dots.size() + this.cubes.size() + this.coins.size() + (this.ghost == null ? 0 : this.ghost.pieces().size());
        }
    }

    @Environment(EnvType.CLIENT)
    private record Dot(Vector3f pos, Vector3f vel, float heightFrac, float phase, float size) {
    }

    @Environment(EnvType.CLIENT)
    private record Coin(Vector3f pos, Vector3f vel, float spin, float phase) {
    }

    @Environment(EnvType.CLIENT)
    private record Cube(
        Vector3f pos, Vector3f vel, Vector3f axis, float spin, float delay, float rest, float size, float heightFrac, float phase
    ) {
    }
}
