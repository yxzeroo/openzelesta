package zelesta.topka.features.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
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
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos.Mutable;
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
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "World Particles",
    desc = "Ambient world particles",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class WorldParticles extends Module {
    public final ModeSetting mode = new ModeSetting(
        this,
        "Type",
        "Star",
        "3D Cubes",
        "Crown",
        "Cube",
        "Heart",
        "Lightning",
        "Line",
        "Rhombus",
        "Snowflake",
        "Star 2",
        "Triangle",
        "Glow",
        "Dollar",
        "Random"
    );
    public final SliderSetting cubeCount = new SliderSetting(this, "Count", 100.0F, 10.0F, 500.0F, 1.0F);
    public final SliderSetting lifeTime = new SliderSetting(this, "Lifetime", 10.0F, 2.0F, 60.0F, 0.5F);
    public final SliderSetting size = new SliderSetting(this, "Size", 1.5F, 0.1F, 1.5F, 0.05F).withManualMax(2.0F);
    public final SliderSetting glowSize = new SliderSetting(this, "Glow", 3.0F, 0.1F, 5.0F, 0.1F);
    public final MultiBooleanSetting physics = new MultiBooleanSetting(
        this, "Physics", new BooleanSetting("Fly", true), new BooleanSetting("Fall", false), new BooleanSetting("Emerge", false)
    );
    public final BooleanSetting links = new BooleanSetting(this, "Links", false);
    public final SliderSetting linkDistance = new SliderSetting(this, "Link distance", 3.0F, 1.0F, 8.0F, 0.1F)
        .setVisible(() -> this.links.getValue());
    public final BooleanSetting randomColor = new BooleanSetting(this, "Random color", false);
    public final BooleanSetting whiteOnSpawn = new BooleanSetting(this, "White on spawn", true);
    public final BooleanSetting whiteCenter = new BooleanSetting(this, "White center", false).setVisible(() -> !this.mode.is("3D Cubes"));
    public final ModeSetting colorMode = new ModeSetting(this, "Color", "Theme", "Rainbow", "Custom");
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.colorMode.is("Rainbow") && !this.randomColor.getValue());
    public final ColorSetting cubeColor = new ColorSetting(this, "Color", -7773880)
        .setVisible(() -> this.colorMode.is("Custom") && !this.randomColor.getValue());
    private static final double MIN_SPAWN_RADIUS = 2.0;
    private static final double BASE_SPAWN_RADIUS = 28.0;
    private static final double MAX_SPEED_RADIUS_BONUS = 14.0;
    private static final double DOUBLE_NEG_2_5 = -2.5;
    private static final double SPAWN_MAX_HEIGHT = 11.0;
    private static final double DESPAWN_MARGIN = 14.0;
    private static final double RENDER_DISTANCE_MARGIN = 18.0;
    private static final double TELEPORT_DISTANCE_SQ = 4096.0;
    private static final double VELOCITY_LOOKAHEAD_TICKS = 10.0;
    private static final float FADE_IN_MS = 420.0F;
    private static final float FADE_OUT_MS = 380.0F;
    private static final long WHITE_FLASH_MS = 600L;
    private static final int MAX_SPAWNS_PER_TICK = 96;
    private static final int SPAWN_ATTEMPTS = 8;
    private static final Identifier CROWN_TEXTURE = Identifier.of("client", "textures/worldparticles/crown.png");
    private static final Identifier CUBE_TEXTURE = Identifier.of("client", "textures/worldparticles/cubeblast1.png");
    private static final Identifier DOLLAR_TEXTURE = Identifier.of("client", "textures/worldparticles/dollar.png");
    private static final Identifier HEART_TEXTURE = Identifier.of("client", "textures/worldparticles/heart.png");
    private static final Identifier LIGHTNING_TEXTURE = Identifier.of("client", "textures/worldparticles/lightning.png");
    private static final Identifier LINE_TEXTURE = Identifier.of("client", "textures/worldparticles/line.png");
    private static final Identifier RHOMBUS_TEXTURE = Identifier.of("client", "textures/worldparticles/rhombus.png");
    private static final Identifier SNOWFLAKE_TEXTURE = Identifier.of("client", "textures/worldparticles/snowflake.png");
    private static final Identifier STAR_TEXTURE = Identifier.of("client", "textures/worldparticles/star.png");
    private static final Identifier STAR2_TEXTURE = Identifier.of("client", "textures/worldparticles/star1.png");
    private static final Identifier TRIANGLE_TEXTURE = Identifier.of("client", "textures/worldparticles/triangle.png");
    private static final Identifier GLOW_TEXTURE = Identifier.of("client", "textures/particles/glow.png");
    private static final Identifier BLOOM_TEXTURE = Identifier.of("client", "textures/worldparticles/dashbloomsample.png");
    private static final RenderPipeline TEXTURE_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/world_particles_texture"))
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final BlendFunction GLOW_BLEND = new BlendFunction(
        SourceFactor.SRC_ALPHA, DestFactor.ONE_MINUS_SRC_ALPHA, SourceFactor.ZERO, DestFactor.ONE
    );
    private static final RenderPipeline GLOW_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/world_particles_glow"))
            .withFragmentShader(Identifier.of("client", "core/world_particles_glow"))
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(GLOW_BLEND)
            .build()
    );
    private static final RenderPipeline QUADS_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/world_particles_quads"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderPipeline LINES_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/world_particles_lines"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.DEBUG_LINES)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderLayer QUADS_LAYER = RenderLayer.of(
        "world_particles_quads", RenderSetup.builder(QUADS_PIPELINE).expectedBufferSize(65536).build()
    );
    private static final RenderLayer LINES_LAYER = RenderLayer.of(
        "world_particles_lines", RenderSetup.builder(LINES_PIPELINE).expectedBufferSize(65536).build()
    );
    private static final Function<Identifier, RenderLayer> TEXTURE_LAYER = Util.memoize(
        id -> RenderLayer.of(
            "world_particles_texture",
            RenderSetup.builder(TEXTURE_PIPELINE).texture("Sampler0", id).translucent().expectedBufferSize(65536).build()
        )
    );
    private static final Function<Identifier, RenderLayer> GLOW_LAYER = Util.memoize(
        id -> RenderLayer.of(
            "world_particles_glow", RenderSetup.builder(GLOW_PIPELINE).texture("Sampler0", id).expectedBufferSize(65536).build()
        )
    );
    private final List<Particle> particles = new ArrayList<>();
    private final BufferAllocator bufferAllocator = new BufferAllocator(1048576);
    private final Mutable mutable = new Mutable();
    private Vec3d lastPos = Vec3d.ZERO;
    private boolean hasLastPosition;
    private Vec3d smoothedVelocity = Vec3d.ZERO;
    private double smoothedSpeed;
    private double spawnRadius = 28.0;
    private final Matrix4f billboardMatrix = new Matrix4f();
    private final Vector3f cameraRight = new Vector3f();
    private final Vector3f cameraUp = new Vector3f();
    private final Vector3f spriteRight = new Vector3f();
    private final Vector3f spriteUp = new Vector3f();
    private final Vector3f spriteForward = new Vector3f();
    private final Vector3f transformedPosition = new Vector3f();
    private final List<Particle> visibleSprites = new ArrayList<>();
    private final List<Particle> visibleCubes = new ArrayList<>();
    private final Map<Identifier, List<Particle>> spritesByTexture = new HashMap<>();
    private long renderTimeMs;
    private float[] particlePositions = new float[0];
    private int nextTextureIndex;
    private static final Identifier[] PARTICLE_TEXTURES = new Identifier[]{
        CROWN_TEXTURE,
        CUBE_TEXTURE,
        HEART_TEXTURE,
        LIGHTNING_TEXTURE,
        LINE_TEXTURE,
        RHOMBUS_TEXTURE,
        SNOWFLAKE_TEXTURE,
        STAR_TEXTURE,
        STAR2_TEXTURE,
        TRIANGLE_TEXTURE,
        GLOW_TEXTURE,
        DOLLAR_TEXTURE
    };
    private static final int[] RANDOM_COLORS = new int[]{
        -65536, -33024, -256, -16711936, -16711681, -16776961, -7667457, -65281, -60269, -1, -16711809, -40121
    };

    public static WorldParticles get() {
        return Instance.get(WorldParticles.class);
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            Vec3d entityPos = mc.player.getEntityPos();
            if (this.hasLastPosition) {
                Vec3d vec = entityPos.subtract(this.lastPos);
                if (vec.lengthSquared() > TELEPORT_DISTANCE_SQ) {
                    this.particles.clear();
                    this.smoothedVelocity = Vec3d.ZERO;
                    this.smoothedSpeed = 0.0;
                } else {
                    this.smoothedVelocity = this.smoothedVelocity.multiply(0.5).add(vec.multiply(0.5));
                    this.smoothedSpeed = this.smoothedVelocity.length();
                }
            } else {
                this.hasLastPosition = true;
                this.smoothedVelocity = Vec3d.ZERO;
                this.smoothedSpeed = 0.0;
            }

            this.lastPos = entityPos;
            double d = 28.0 + Math.min(this.smoothedSpeed * 8.0, 14.0);
            this.spawnRadius = this.spawnRadius + (d - this.spawnRadius) * 0.15;
            double d2 = this.spawnRadius + 14.0;
            double d3 = d2 * d2;
            double d4 = d2 + 18.0;
            double d5 = d4 * d4;
            long currentTimeMillis = System.currentTimeMillis();
            Iterator<Particle> iterator = this.particles.iterator();

            while (iterator.hasNext()) {
                Particle helper = iterator.next();
                double squaredDistanceTo = helper.squaredDistanceTo(entityPos);
                if (squaredDistanceTo > d5) {
                    iterator.remove();
                } else {
                    if (!helper.fadingOut && squaredDistanceTo > d3) {
                        helper.startFadeOut(currentTimeMillis);
                    }

                    helper.update(currentTimeMillis);
                    if (helper.isExpired()) {
                        iterator.remove();
                    }
                }
            }

            int intValue = this.cubeCount.getValue().intValue();
            int i = intValue - this.particles.size();
            if (i > 0) {
                long l = (long)(this.lifeTime.getValue() * 1000.0F);
                Identifier identifier = this.mode.is("Random") ? null : this.textureFor(this.mode.getValue());
                int i2 = Math.min(i, MAX_SPAWNS_PER_TICK);
                int i3 = 0;
                int i4 = 0;
                int i5 = i2 * 8;

                while (i3 < i2 && i4 < i5) {
                    i4++;
                    Particle helper2 = this.spawnParticle(entityPos, l, identifier);
                    if (helper2 != null) {
                        this.particles.add(helper2);
                        i3++;
                    }
                }
            }
        }
    }

    private String pickMotionType() {
        boolean flag2 = this.physics.getValue("Fly");
        boolean flag3 = this.physics.getValue("Fall");
        boolean flag4 = this.physics.getValue("Emerge");
        int i = (flag2 ? 1 : 0) + (flag3 ? 1 : 0) + (flag4 ? 1 : 0);
        if (i == 0) {
            return "Fly";
        } else {
            int i2 = i == 1 ? 0 : ThreadLocalRandom.current().nextInt(i);
            if (flag2) {
                if (i2 == 0) {
                    return "Fly";
                }

                i2--;
            }

            return flag3 && i2 == 0 ? "Fall" : "Emerge";
        }
    }

    private Particle spawnParticle(Vec3d vec, long lifetimeMs, Identifier identifier) {
        double spawnRadius = this.spawnRadius;
        double d2 = 2.0 + Math.sqrt(Math.random()) * Math.max(1.0, spawnRadius - 2.0);
        double d3 = Math.random() * Math.PI * 2.0;
        double x = vec.x;
        double y = vec.y;
        double z = vec.z;
        double d4 = -2.5;
        double d5 = 11.0;
        if (this.smoothedSpeed > 0.12 && Math.random() < 0.72) {
            double d6 = spawnRadius * 0.75;
            double d7 = this.smoothedSpeed * 10.0;
            double d8 = d7 > d6 ? d6 / d7 : 1.0;
            x += this.smoothedVelocity.x * 10.0 * d8;
            y += this.smoothedVelocity.y * 10.0 * d8;
            z += this.smoothedVelocity.z * 10.0 * d8;
            if (this.smoothedSpeed > 0.28) {
                d4 = Math.min(-2.5, -spawnRadius * 0.35);
                d5 = Math.max(11.0, spawnRadius * 0.4);
            }
        }

        double prevX = x + Math.cos(d3) * d2;
        double prevZ = z + Math.sin(d3) * d2;
        double prevY = y + d4 + Math.random() * (d5 - d4);
        this.mutable.set(prevX, prevY, prevZ);
        if (mc.world.isChunkLoaded(this.mutable.getX() >> 4, this.mutable.getZ() >> 4)
            && !mc.world.getBlockState(this.mutable).isFullCube(mc.world, this.mutable)) {
            String motionType = this.pickMotionType();
            double velocityX;
            double velocityY;
            double velocityZ;
            if ("Fall".equals(motionType)) {
                velocityX = (Math.random() - 0.5) * 0.04;
                velocityY = -0.04 - Math.random() * 0.06;
                velocityZ = (Math.random() - 0.5) * 0.04;
            } else if ("Emerge".equals(motionType)) {
                velocityX = (Math.random() - 0.5) * 0.05;
                velocityY = 0.04 + Math.random() * 0.08;
                velocityZ = (Math.random() - 0.5) * 0.05;
            } else {
                velocityX = (Math.random() - 0.5) * 0.08;
                velocityY = (Math.random() - 0.5) * 0.02;
                velocityZ = (Math.random() - 0.5) * 0.08;
            }

            return new Particle(prevX, prevY, prevZ, velocityX, velocityY, velocityZ, lifetimeMs, identifier, motionType);
        } else {
            return null;
        }
    }

    private Identifier nextRandomTexture() {
        Identifier identifier = PARTICLE_TEXTURES[this.nextTextureIndex % PARTICLE_TEXTURES.length];
        this.nextTextureIndex = (this.nextTextureIndex + 1) % PARTICLE_TEXTURES.length;
        return identifier;
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (!this.particles.isEmpty() && mc.world != null) {
            MatrixStack matrices = event.getMatrixStack();
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            float yaw = mc.gameRenderer.getCamera().getYaw();
            float pitch = mc.gameRenderer.getCamera().getPitch();
            float delta = event.getTickDelta();
            long now = System.currentTimeMillis();
            float f3 = (float)(now % 9000L) / 9000.0F * 360.0F;
            int i2 = switch (this.colorMode.getValue()) {
                case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
                case "Custom" -> this.cubeColor.getValue();
                default -> ColorUtil.getClientColor1(1);
            };
            float glowSize = this.glowSize.getValue();
            Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
            Matrix4f positionMatrix = matrices.peek().getPositionMatrix();
            Matrix4f matrix4f = this.billboardMatrix.set(positionMatrix).rotateY((float)Math.toRadians(-yaw)).rotateX((float)Math.toRadians(pitch));
            matrix4f.transformDirection(1.0F, 0.0F, 0.0F, this.cameraRight);
            matrix4f.transformDirection(0.0F, 1.0F, 0.0F, this.cameraUp);
            matrix4f.rotateZ((float)Math.toRadians(f3));
            matrix4f.transformDirection(1.0F, 0.0F, 0.0F, this.spriteRight);
            matrix4f.transformDirection(0.0F, 1.0F, 0.0F, this.spriteUp);
            matrix4f.transformDirection(0.0F, 0.0F, 1.0F, this.spriteForward);
            this.renderTimeMs = now;
            this.visibleSprites.clear();

            for (List<Particle> helpers : this.spritesByTexture.values()) {
                helpers.clear();
            }

            this.visibleCubes.clear();
            double d = this.spawnRadius + 4.0;
            double d2 = Math.max(6.0, 12.0);
            double d3 = (this.spawnRadius + 14.0 + 18.0) * (this.spawnRadius + 14.0 + 18.0);

            for (Particle helper : this.particles) {
                double squaredDistanceTo = helper.squaredDistanceTo(cameraPos);
                if (!(squaredDistanceTo >= d3)) {
                    double d5 = Math.sqrt(squaredDistanceTo);
                    float f5 = d5 <= d ? 1.0F : 1.0F - MathHelper.clamp((float)((d5 - d) / d2), 0.0F, 1.0F);
                    helper.opacity = helper.fade * f5;
                    if (!(helper.opacity <= 0.004F)) {
                        helper.distanceScale = 1.0F + (float)Math.min(d5 / 26.0, 1.0) * 0.9F;
                        this.visibleSprites.add(helper);
                        if (helper.textured) {
                            List<Particle> helpers2 = this.spritesByTexture.get(helper.texture);
                            if (helpers2 == null) {
                                helpers2 = new ArrayList();
                                this.spritesByTexture.put(helper.texture, helpers2);
                            }

                            helpers2.add(helper);
                        } else {
                            this.visibleCubes.add(helper);
                        }
                    }
                }
            }

            for (Entry<Identifier, List<Particle>> entry : this.spritesByTexture.entrySet()) {
                if (!((List)entry.getValue()).isEmpty()) {
                    boolean flag2 = entry.getKey().equals(GLOW_TEXTURE);
                    VertexConsumer buffer = immediate.getBuffer(
                        flag2 ? GLOW_LAYER.apply(entry.getKey()) : TEXTURE_LAYER.apply(entry.getKey())
                    );

                    for (Particle helper2 : entry.getValue()) {
                        helper2.addBillboard(buffer, positionMatrix, cameraPos, delta, i2);
                    }
                }
            }

            if (!this.visibleCubes.isEmpty()) {
                VertexConsumer vertexConsumer = immediate.getBuffer(QUADS_LAYER);

                for (Particle visibleCube : this.visibleCubes) {
                    visibleCube.addCube(vertexConsumer, positionMatrix, cameraPos, delta, i2, f3);
                }

                VertexConsumer buffer3 = immediate.getBuffer(LINES_LAYER);

                for (Particle helper4 : this.visibleCubes) {
                    helper4.addCubeOutline(buffer3, positionMatrix, cameraPos, delta, i2, f3);
                }
            }

            if (!this.visibleSprites.isEmpty()) {
                VertexConsumer buffer4 = immediate.getBuffer(GLOW_LAYER.apply(GLOW_TEXTURE));

                for (Particle visibleSprite : this.visibleSprites) {
                    visibleSprite.addGlow(buffer4, positionMatrix, cameraPos, delta, i2, glowSize, false);
                }

                VertexConsumer buffer5 = immediate.getBuffer(GLOW_LAYER.apply(BLOOM_TEXTURE));

                for (Particle helper6 : this.visibleSprites) {
                    helper6.addGlow(buffer5, positionMatrix, cameraPos, delta, i2, glowSize, true);
                }
            }

            if (this.links.getValue() && this.visibleSprites.size() > 1) {
                float linkDistance = this.linkDistance.getValue();
                float f7 = linkDistance * linkDistance;
                int red = i2 >> 16 & 0xFF;
                int green = i2 >> 8 & 0xFF;
                int blue = i2 & 0xFF;
                VertexConsumer buffer6 = immediate.getBuffer(LINES_LAYER);
                int i3 = this.visibleSprites.size();
                if (this.particlePositions.length < i3 * 3) {
                    this.particlePositions = new float[i3 * 3];
                }

                float[] amountArray = this.particlePositions;

                for (int j = 0; j < i3; j++) {
                    Particle helper7 = this.visibleSprites.get(j);
                    amountArray[j * 3] = (float)(MathHelper.lerp(delta, helper7.prevX, helper7.x) - cameraPos.x);
                    amountArray[j * 3 + 1] = (float)(MathHelper.lerp(delta, helper7.prevY, helper7.y) - cameraPos.y);
                    amountArray[j * 3 + 2] = (float)(MathHelper.lerp(delta, helper7.prevZ, helper7.z) - cameraPos.z);
                }

                for (int k = 0; k < i3; k++) {
                    Particle helper8 = this.visibleSprites.get(k);
                    float x = amountArray[k * 3];
                    float y = amountArray[k * 3 + 1];
                    float z = amountArray[k * 3 + 2];

                    for (int m = k + 1; m < i3; m++) {
                        float x2 = amountArray[m * 3];
                        float y2 = amountArray[m * 3 + 1];
                        float z2 = amountArray[m * 3 + 2];
                        float f8 = x - x2;
                        float f9 = y - y2;
                        float f10 = z - z2;
                        float f11 = f8 * f8 + f9 * f9 + f10 * f10;
                        if (!(f11 > f7)) {
                            Particle helper9 = this.visibleSprites.get(m);
                            int alpha = (int)(90.0F * helper8.opacity * helper9.opacity * (1.0F - f11 / f7));
                            if (alpha > 2) {
                                buffer6.vertex(positionMatrix, x, y, z).color(red, green, blue, alpha);
                                buffer6.vertex(positionMatrix, x2, y2, z2).color(red, green, blue, alpha);
                            }
                        }
                    }
                }
            }

            immediate.draw();
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.resetState();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.resetState();
    }

    private void resetState() {
        this.particles.clear();
        this.lastPos = Vec3d.ZERO;
        this.hasLastPosition = false;
        this.smoothedVelocity = Vec3d.ZERO;
        this.smoothedSpeed = 0.0;
        this.spawnRadius = 28.0;
    }

    private Identifier textureFor(String text) {
        return switch (text) {
            case "Star 2" -> STAR2_TEXTURE;
            case "Lightning" -> LIGHTNING_TEXTURE;
            case "Rhombus" -> RHOMBUS_TEXTURE;
            case "Cube" -> CUBE_TEXTURE;
            case "Glow" -> GLOW_TEXTURE;
            case "Line" -> LINE_TEXTURE;
            case "Star" -> STAR_TEXTURE;
            case "Crown" -> CROWN_TEXTURE;
            case "Heart" -> HEART_TEXTURE;
            case "Triangle" -> TRIANGLE_TEXTURE;
            case "Snowflake" -> SNOWFLAKE_TEXTURE;
            case "Dollar" -> DOLLAR_TEXTURE;
            default -> null;
        };
    }

    private static float easeInOutQuad(float f) {
        return f < 0.5F ? 2.0F * f * f : 1.0F - (float)Math.pow(-2.0 * f + 2.0, 2.0) / 2.0F;
    }

    @Environment(EnvType.CLIENT)
    private final class Particle {
        private double x;
        private double y;
        private double z;
        private double prevX;
        private double prevY;
        private double prevZ;
        private double velocityX;
        private double velocityY;
        private double velocityZ;
        private final long spawnMs;
        private final long lifetimeMs;
        private final float spinOffsetDegrees = (float)(Math.random() * 100.0);
        private final int randomColor = WorldParticles.RANDOM_COLORS[ThreadLocalRandom.current().nextInt(WorldParticles.RANDOM_COLORS.length)];
        private final long createdMs = System.currentTimeMillis();
        private final Identifier texture;
        private final boolean textured;
        private float fade;
        private float opacity;
        private float distanceScale = 1.0F;
        private long fadeOutStartMs;
        private boolean fadingOut;
        private final String motionType;

        private Particle(
            double prevX, double prevY, double prevZ, double velocityX, double velocityY, double velocityZ, long lifetimeMs, Identifier identifier, String motionType
        ) {
            this.x = prevX;
            this.y = prevY;
            this.z = prevZ;
            this.prevX = prevX;
            this.prevY = prevY;
            this.prevZ = prevZ;
            this.velocityX = velocityX;
            this.velocityY = velocityY;
            this.velocityZ = velocityZ;
            this.spawnMs = System.currentTimeMillis();
            this.lifetimeMs = lifetimeMs;
            this.textured = !WorldParticles.this.mode.is("3D Cubes");
            this.texture = this.textured ? (identifier != null ? identifier : WorldParticles.this.nextRandomTexture()) : null;
            this.fade = 0.0F;
            this.motionType = motionType;
        }

        private void startFadeOut(long fadeOutStartMs) {
            if (!this.fadingOut) {
                this.fadingOut = true;
                this.fadeOutStartMs = fadeOutStartMs;
            }
        }

        private void update(long fadeOutStartMs) {
            this.prevX = this.x;
            this.prevY = this.y;
            this.prevZ = this.z;
            double d = this.velocityX * this.velocityX + this.velocityY * this.velocityY + this.velocityZ * this.velocityZ;
            if (d > 1.0E-4) {
                if (this.isSolidBlock(this.x + this.velocityX, this.y, this.z)) {
                    this.velocityX *= -0.8;
                } else {
                    this.x = this.x + this.velocityX;
                }

                if (this.isSolidBlock(this.x, this.y + this.velocityY, this.z)) {
                    this.velocityY *= -0.8;
                } else {
                    this.y = this.y + this.velocityY;
                }

                if (this.isSolidBlock(this.x, this.y, this.z + this.velocityZ)) {
                    this.velocityZ *= -0.8;
                } else {
                    this.z = this.z + this.velocityZ;
                }
            } else {
                this.x = this.x + this.velocityX;
                this.y = this.y + this.velocityY;
                this.z = this.z + this.velocityZ;
            }

            if ("Fall".equals(this.motionType)) {
                this.velocityX *= 0.98;
                this.velocityZ *= 0.98;
                this.velocityY -= 0.0015;
            } else if ("Emerge".equals(this.motionType)) {
                this.velocityX *= 0.96;
                this.velocityZ *= 0.96;
                this.velocityY *= 0.93;
            } else {
                this.velocityX *= 0.99;
                this.velocityY *= 0.99;
                this.velocityZ *= 0.99;
            }

            if (!this.fadingOut && fadeOutStartMs - this.spawnMs > this.lifetimeMs) {
                this.startFadeOut(fadeOutStartMs);
            }

            if (this.fadingOut) {
                float f = MathHelper.clamp((float)(fadeOutStartMs - this.fadeOutStartMs) / FADE_OUT_MS, 0.0F, 1.0F);
                this.fade = 1.0F - WorldParticles.easeInOutQuad(f);
            } else {
                this.fade = WorldParticles.easeInOutQuad(MathHelper.clamp((float)(fadeOutStartMs - this.spawnMs) / FADE_IN_MS, 0.0F, 1.0F));
            }
        }

        private boolean isSolidBlock(double x, double y, double z) {
            if (IMinecraft.mc.world == null) {
                return false;
            } else {
                WorldParticles.this.mutable.set(x, y, z);
                return IMinecraft.mc
                    .world
                    .getBlockState(WorldParticles.this.mutable)
                    .isFullCube(IMinecraft.mc.world, WorldParticles.this.mutable);
            }
        }

        private boolean isExpired() {
            return this.fadingOut && this.fade <= 0.0F;
        }

        private double squaredDistanceTo(Vec3d vec) {
            double d = this.x - vec.x;
            double d2 = this.y - vec.y;
            double d3 = this.z - vec.z;
            return d * d + d2 * d2 + d3 * d3;
        }

        private int argb(int i) {
            int i2 = WorldParticles.this.randomColor.getValue() ? this.randomColor : i;
            if (WorldParticles.this.whiteOnSpawn.getValue() && !this.fadingOut) {
                long l = WorldParticles.this.renderTimeMs - this.createdMs;
                if (l < WHITE_FLASH_MS) {
                    float f = (float)l / 600.0F;
                    int i3 = i2 >> 16 & 0xFF;
                    int i4 = i2 >> 8 & 0xFF;
                    int i5 = i2 & 0xFF;
                    int i6 = (int)(255.0F + (i3 - 255) * f);
                    int i7 = (int)(255.0F + (i4 - 255) * f);
                    int i8 = (int)(255.0F + (i5 - 255) * f);
                    i2 = i6 << 16 | i7 << 8 | i8;
                }
            }

            return i2 & 16777215 | MathHelper.clamp((int)(this.opacity * 255.0F), 0, 255) << 24;
        }

        private void addBillboard(VertexConsumer vertexConsumer, Matrix4f matrix4f, Vec3d vec, float f, int i) {
            float opacity = this.opacity;
            if (!(opacity <= 0.0F)) {
                int argb = this.argb(i);
                int alpha = argb >> 24 & 0xFF;
                int red = argb >> 16 & 0xFF;
                int green = argb >> 8 & 0xFF;
                int blue = argb & 0xFF;
                Vector3f vector3f = this.viewPosition(matrix4f, vec, f);
                float f3 = WorldParticles.this.size.getValue() * 0.5F / 2.0F * this.distanceScale;
                this.addTexturedQuad(
                    vertexConsumer,
                    vector3f.x,
                    vector3f.y,
                    vector3f.z,
                    WorldParticles.this.spriteRight,
                    WorldParticles.this.spriteUp,
                    f3,
                    red,
                    green,
                    blue,
                    alpha
                );
                if (WorldParticles.this.whiteCenter.getValue()) {
                    this.addTexturedQuad(
                        vertexConsumer,
                        vector3f.x + WorldParticles.this.spriteForward.x * 0.001F,
                        vector3f.y + WorldParticles.this.spriteForward.y * 0.001F,
                        vector3f.z + WorldParticles.this.spriteForward.z * 0.001F,
                        WorldParticles.this.spriteRight,
                        WorldParticles.this.spriteUp,
                        f3 * 0.5F,
                        255,
                        255,
                        255,
                        (int)(200.0F * opacity)
                    );
                }
            }
        }

        private Vector3f viewPosition(Matrix4f matrix4f, Vec3d vec, float f) {
            return matrix4f.transformPosition(
                (float)(MathHelper.lerp((double)f, this.prevX, this.x) - vec.x),
                (float)(MathHelper.lerp((double)f, this.prevY, this.y) - vec.y),
                (float)(MathHelper.lerp((double)f, this.prevZ, this.z) - vec.z),
                WorldParticles.this.transformedPosition
            );
        }

        private void addTexturedQuad(
            VertexConsumer vertexConsumer,
            float f,
            float f2,
            float f3,
            Vector3f vector3f,
            Vector3f vector3f8,
            float f4,
            int red,
            int green,
            int blue,
            int alpha
        ) {
            float f5 = vector3f.x * f4;
            float f6 = vector3f.y * f4;
            float f7 = vector3f.z * f4;
            float f8 = vector3f8.x * f4;
            float f9 = vector3f8.y * f4;
            float f10 = vector3f8.z * f4;
            vertexConsumer.vertex(f - f5 - f8, f2 - f6 - f9, f3 - f7 - f10)
                .texture(0.0F, 0.0F)
                .color(red, green, blue, alpha);
            vertexConsumer.vertex(f - f5 + f8, f2 - f6 + f9, f3 - f7 + f10)
                .texture(0.0F, 1.0F)
                .color(red, green, blue, alpha);
            vertexConsumer.vertex(f + f5 + f8, f2 + f6 + f9, f3 + f7 + f10)
                .texture(1.0F, 1.0F)
                .color(red, green, blue, alpha);
            vertexConsumer.vertex(f + f5 - f8, f2 + f6 - f9, f3 + f7 - f10)
                .texture(1.0F, 0.0F)
                .color(red, green, blue, alpha);
        }

        private void addCube(VertexConsumer vertexConsumer, Matrix4f matrix4f, Vec3d vec, float f, int i, float f2) {
            float opacity = this.opacity;
            if (!(opacity <= 0.0F)) {
                int argb = this.argb(i);
                int i3 = argb >> 16 & 0xFF;
                int i4 = argb >> 8 & 0xFF;
                int i5 = argb & 0xFF;
                int i6 = argb >> 24 & 0xFF;
                int alpha = (int)(i6 * opacity * 0.2F);
                float f4 = (float)(MathHelper.lerp((double)f, this.prevX, this.x) - vec.x);
                float f5 = (float)(MathHelper.lerp((double)f, this.prevY, this.y) - vec.y);
                float f6 = (float)(MathHelper.lerp((double)f, this.prevZ, this.z) - vec.z);
                Matrix4f matrix = WorldParticles.this.billboardMatrix
                    .set(matrix4f)
                    .translate(f4, f5, f6)
                    .rotateY((float)Math.toRadians(f2 + this.spinOffsetDegrees))
                    .rotateX((float)Math.toRadians(f2 * 0.5F));
                float f7 = WorldParticles.this.size.getValue() * 0.5F * this.distanceScale;
                this.addShadedCube(vertexConsumer, matrix, i3, i4, i5, alpha, f7);
            }
        }

        private void addCubeOutline(VertexConsumer vertexConsumer, Matrix4f matrix4f, Vec3d vec, float f, int i, float f2) {
            float opacity = this.opacity;
            if (!(opacity <= 0.0F)) {
                int argb = this.argb(i);
                int i3 = argb >> 16 & 0xFF;
                int i4 = argb >> 8 & 0xFF;
                int i5 = argb & 0xFF;
                int i6 = argb >> 24 & 0xFF;
                int alpha = (int)(i6 * opacity * 0.28F);
                int i8 = ColorUtil.overCol((i6 & 0xFF) << 24 | i3 << 16 | i4 << 8 | i5, -1, 0.35F) & 16777215;
                int red = i8 >> 16 & 0xFF;
                int green = i8 >> 8 & 0xFF;
                int blue = i8 & 0xFF;
                float f4 = (float)(MathHelper.lerp((double)f, this.prevX, this.x) - vec.x);
                float f5 = (float)(MathHelper.lerp((double)f, this.prevY, this.y) - vec.y);
                float f6 = (float)(MathHelper.lerp((double)f, this.prevZ, this.z) - vec.z);
                Matrix4f matrix = WorldParticles.this.billboardMatrix
                    .set(matrix4f)
                    .translate(f4, f5, f6)
                    .rotateY((float)Math.toRadians(f2 + this.spinOffsetDegrees))
                    .rotateX((float)Math.toRadians(f2 * 0.5F));
                float f7 = WorldParticles.this.size.getValue() * 0.5F * this.distanceScale;
                this.addCubeEdges(vertexConsumer, matrix, red, green, blue, alpha, f7);
            }
        }

        private void addGlow(VertexConsumer vertexConsumer, Matrix4f matrix4f, Vec3d vec, float f, int i, float f2, boolean flag3) {
            float opacity = this.opacity;
            if (!(opacity <= 0.0F)) {
                int alpha = (int)((flag3 ? 170.0F : 105.0F) * opacity);
                if (alpha > 0) {
                    int argb = this.argb(i);
                    int red = argb >> 16 & 0xFF;
                    int green = argb >> 8 & 0xFF;
                    int blue = argb & 0xFF;
                    float f4 = WorldParticles.this.size.getValue() * 0.5F * this.distanceScale;
                    float f5 = this.textured ? f4 * f2 * (flag3 ? 0.2F : 0.5F) : f4 * f2 / (flag3 ? 3.0F : 1.0F);
                    Vector3f vector3f = this.viewPosition(matrix4f, vec, f);
                    this.addTexturedQuad(
                        vertexConsumer,
                        vector3f.x,
                        vector3f.y,
                        vector3f.z,
                        WorldParticles.this.cameraRight,
                        WorldParticles.this.cameraUp,
                        f5 / 2.0F,
                        red,
                        green,
                        blue,
                        alpha
                    );
                }
            }
        }

        private void addShadedCube(VertexConsumer vertexConsumer, Matrix4f matrix, int i, int i2, int i3, int alpha, float f) {
            float y = f / 2.0F;
            int i4 = shadeRgb(i, i2, i3, 1.0F);
            int i5 = shadeRgb(i, i2, i3, 0.55F);
            int i6 = shadeRgb(i, i2, i3, 0.82F);
            int i7 = shadeRgb(i, i2, i3, 0.68F);
            int red = i4 >> 16 & 0xFF;
            int green = i4 >> 8 & 0xFF;
            int blue = i4 & 0xFF;
            int red2 = i5 >> 16 & 0xFF;
            int green2 = i5 >> 8 & 0xFF;
            int blue2 = i5 & 0xFF;
            int red3 = i6 >> 16 & 0xFF;
            int green3 = i6 >> 8 & 0xFF;
            int blue3 = i6 & 0xFF;
            int red4 = i7 >> 16 & 0xFF;
            int green4 = i7 >> 8 & 0xFF;
            int blue4 = i7 & 0xFF;
            vertexConsumer.vertex(matrix, -y, y, -y).color(red, green, blue, alpha);
            vertexConsumer.vertex(matrix, -y, y, y).color(red, green, blue, alpha);
            vertexConsumer.vertex(matrix, y, y, y).color(red, green, blue, alpha);
            vertexConsumer.vertex(matrix, y, y, -y).color(red, green, blue, alpha);
            vertexConsumer.vertex(matrix, -y, -y, -y).color(red2, green2, blue2, alpha);
            vertexConsumer.vertex(matrix, y, -y, -y).color(red2, green2, blue2, alpha);
            vertexConsumer.vertex(matrix, y, -y, y).color(red2, green2, blue2, alpha);
            vertexConsumer.vertex(matrix, -y, -y, y).color(red2, green2, blue2, alpha);
            vertexConsumer.vertex(matrix, -y, y, y).color(red3, green3, blue3, alpha);
            vertexConsumer.vertex(matrix, -y, -y, y).color(red3, green3, blue3, alpha);
            vertexConsumer.vertex(matrix, y, -y, y).color(red3, green3, blue3, alpha);
            vertexConsumer.vertex(matrix, y, y, y).color(red3, green3, blue3, alpha);
            vertexConsumer.vertex(matrix, -y, y, -y).color(red3, green3, blue3, alpha);
            vertexConsumer.vertex(matrix, y, y, -y).color(red3, green3, blue3, alpha);
            vertexConsumer.vertex(matrix, y, -y, -y).color(red3, green3, blue3, alpha);
            vertexConsumer.vertex(matrix, -y, -y, -y).color(red3, green3, blue3, alpha);
            vertexConsumer.vertex(matrix, -y, y, -y).color(red4, green4, blue4, alpha);
            vertexConsumer.vertex(matrix, -y, -y, -y).color(red4, green4, blue4, alpha);
            vertexConsumer.vertex(matrix, -y, -y, y).color(red4, green4, blue4, alpha);
            vertexConsumer.vertex(matrix, -y, y, y).color(red4, green4, blue4, alpha);
            vertexConsumer.vertex(matrix, y, y, -y).color(red4, green4, blue4, alpha);
            vertexConsumer.vertex(matrix, y, y, y).color(red4, green4, blue4, alpha);
            vertexConsumer.vertex(matrix, y, -y, y).color(red4, green4, blue4, alpha);
            vertexConsumer.vertex(matrix, y, -y, -y).color(red4, green4, blue4, alpha);
        }

        private static int shadeRgb(int i, int i2, int i3, float f) {
            return MathHelper.clamp((int)(i * f), 0, 255) << 16
                | MathHelper.clamp((int)(i2 * f), 0, 255) << 8
                | MathHelper.clamp((int)(i3 * f), 0, 255);
        }

        private void addCubeEdges(VertexConsumer vertexConsumer, Matrix4f matrix, int red, int green, int blue, int alpha, float f) {
            if (alpha > 0) {
                float f2 = f / 2.0F;
                this.addLine(vertexConsumer, matrix, -f2, -f2, -f2, f2, -f2, -f2, red, green, blue, alpha);
                this.addLine(vertexConsumer, matrix, f2, -f2, -f2, f2, -f2, f2, red, green, blue, alpha);
                this.addLine(vertexConsumer, matrix, f2, -f2, f2, -f2, -f2, f2, red, green, blue, alpha);
                this.addLine(vertexConsumer, matrix, -f2, -f2, f2, -f2, -f2, -f2, red, green, blue, alpha);
                this.addLine(vertexConsumer, matrix, -f2, f2, -f2, f2, f2, -f2, red, green, blue, alpha);
                this.addLine(vertexConsumer, matrix, f2, f2, -f2, f2, f2, f2, red, green, blue, alpha);
                this.addLine(vertexConsumer, matrix, f2, f2, f2, -f2, f2, f2, red, green, blue, alpha);
                this.addLine(vertexConsumer, matrix, -f2, f2, f2, -f2, f2, -f2, red, green, blue, alpha);
                this.addLine(vertexConsumer, matrix, -f2, -f2, -f2, -f2, f2, -f2, red, green, blue, alpha);
                this.addLine(vertexConsumer, matrix, f2, -f2, -f2, f2, f2, -f2, red, green, blue, alpha);
                this.addLine(vertexConsumer, matrix, f2, -f2, f2, f2, f2, f2, red, green, blue, alpha);
                this.addLine(vertexConsumer, matrix, -f2, -f2, f2, -f2, f2, f2, red, green, blue, alpha);
            }
        }

        private void addLine(
            VertexConsumer vertexConsumer,
            Matrix4f matrix,
            float x,
            float y,
            float z,
            float x2,
            float y2,
            float z2,
            int red,
            int green,
            int blue,
            int alpha
        ) {
            vertexConsumer.vertex(matrix, x, y, z).color(red, green, blue, alpha);
            vertexConsumer.vertex(matrix, x2, y2, z2).color(red, green, blue, alpha);
        }
    }
}
