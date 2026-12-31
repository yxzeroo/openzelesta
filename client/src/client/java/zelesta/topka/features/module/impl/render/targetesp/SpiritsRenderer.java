package zelesta.topka.features.module.impl.render.targetesp;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

@Environment(EnvType.CLIENT)
public final class SpiritsRenderer {
    public final Spirit config = new Spirit();
    private static final float TWO_PI = (float) (Math.PI * 2);
    private static final int MAX_SPARKS = 900;
    private static final float PHYSICS_STEP = 0.004166667F;
    private static final double MAX_FLARE_SPEED = 42.0;
    private static final double TELEPORT_DISTANCE = 12.0;
    private static final float SHOCKWAVE_SECONDS = 0.9F;
    private static final int MAX_TRAIL_POINTS = 170;
    private static final int MAX_SPIRITS = 32;
    private static final int GOLD_RGB = 16766042;
    private static final int CYAN_RGB = 8191899;
    private static final int WHITE_RGB = 16777215;
    private static final int[] FLAME_GRADIENT = new int[]{16774328, 16757820, 16734751, 14163514};
    private static final int[] PHANTOM_GRADIENT = new int[]{8255999, 11122943, 15923199, 8255999};
    private static final int[] ABYSS_GRADIENT = new int[]{10181887, 4922326, 16732120, 10181887};
    private static final Identifier BLOOM_TEXTURE = Identifier.of("client", "spirits/bloom");
    private static final Identifier SPARKLE_TEXTURE = Identifier.of("client", "spirits/sparkle");
    private static final Identifier RING_TEXTURE = Identifier.of("client", "spirits/ring");
    private static final Identifier GLOW_TEXTURE = Identifier.of("client", "spirits/glow");
    private static final RenderPipeline ADDITIVE_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/spirits"))
            .withBlend(new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE, SourceFactor.ZERO, DestFactor.ONE))
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static final RenderPipeline THROUGH_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/spirits_xray"))
            .withBlend(new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE, SourceFactor.ZERO, DestFactor.ONE))
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static final RenderLayer BLOOM_LAYER = layer("bloom", BLOOM_TEXTURE);
    private static final RenderLayer BLOOM_THROUGH_LAYER = RenderLayer.of(
        "client_spirits_bloom_xray",
        RenderSetup.builder(THROUGH_PIPELINE)
            .texture("Sampler0", BLOOM_TEXTURE, () -> RenderSystem.getSamplerCache().get(FilterMode.LINEAR))
            .translucent()
            .build()
    );
    private static final RenderLayer SPARKLE_LAYER = layer("sparkle", SPARKLE_TEXTURE);
    private static final RenderLayer RING_LAYER = layer("ring", RING_TEXTURE);
    private static final RenderLayer GLOW_LAYER = layer("glow", GLOW_TEXTURE);
    private static boolean texturesRegistered;
    private final Random random = new Random();
    private final List<Flare> flares = new ArrayList<>();
    private final List<Spark> sparks = new ArrayList<>();
    private Type type = Type.ORBIT;
    private float formationAge;
    private float clock;
    private long lastFrameNanos;
    private float opacity = 1.0F;
    private LivingEntity target;
    private boolean hasTargetPos;
    private double targetX;
    private double targetY;
    private double targetZ;
    private double targetVelocityX;
    private double targetVelocityY;
    private double targetVelocityZ;
    private float height = 1.8F;
    private float targetYawRadians;
    private boolean gliding;
    private float restTime;
    private LivingEntity victim;
    private float victimTimeLeft;
    private float timeSinceAttack = 99.0F;
    private int pendingDashes;
    private boolean hasVictimPos;
    private double victimX;
    private double victimY;
    private double victimZ;
    private double victimVelocityX;
    private double victimVelocityY;
    private double victimVelocityZ;
    private float victimRadius = 1.0F;
    private float chargeLevel;
    private boolean charging;
    private boolean fullChargeSignalled;
    private float chargeCooldown;
    private float totemGlow;
    private float linkStrength;
    private float linkDistance = 1.0F;
    private float shockwaveAge = -1.0F;
    private float shockwaveScale;
    private double shockwaveX;
    private double shockwaveY;
    private double shockwaveZ;
    private final float[] pointXs = new float[170];
    private final float[] pointYs = new float[170];
    private final float[] pointZs = new float[170];
    private final float[] pointDistances = new float[170];
    private final float[] sideXs = new float[170];
    private final float[] sideYs = new float[170];
    private final float[] sideZs = new float[170];
    private final float[] widthScales = new float[170];
    private final float[] pointAlphas = new float[170];
    private final int[] primaryColors = new int[32];
    private final int[] secondaryColors = new int[32];
    private final ArrayList<Spark> arrayList = new ArrayList<>();
    private double randomDirX;
    private double randomDirY;
    private double randomDirZ;
    private Matrix4f positionMatrix;
    private float cameraRightX;
    private float cameraRightY;
    private float cameraRightZ;
    private float cameraUpX;
    private float cameraUpY;
    private float cameraUpZ;
    private double cameraX;
    private double cameraY;
    private double cameraZ;

    public static RenderLayer bloomLayer(boolean flag6) {
        ensureTextures();
        return flag6 ? BLOOM_THROUGH_LAYER : BLOOM_LAYER;
    }

    private static RenderLayer layer(String text, Identifier id) {
        return RenderLayer.of(
            "client_spirits_" + text,
            RenderSetup.builder(ADDITIVE_PIPELINE)
                .texture("Sampler0", id, () -> RenderSystem.getSamplerCache().get(FilterMode.LINEAR))
                .translucent()
                .build()
        );
    }

    public void reset() {
        this.flares.clear();
        this.sparks.clear();
        this.type = Type.ORBIT;
        this.formationAge = 0.0F;
        this.clock = 0.0F;
        this.lastFrameNanos = 0L;
        this.target = null;
        this.hasTargetPos = false;
        this.targetVelocityX = this.targetVelocityY = this.targetVelocityZ = 0.0;
        this.restTime = 0.0F;
        this.victim = null;
        this.victimTimeLeft = 0.0F;
        this.pendingDashes = 0;
        this.hasVictimPos = false;
        this.chargeLevel = 0.0F;
        this.charging = false;
        this.fullChargeSignalled = false;
        this.chargeCooldown = 0.0F;
        this.totemGlow = 0.0F;
        this.linkStrength = 0.0F;
        this.shockwaveAge = -1.0F;
    }

    public void onTick() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null && this.victim != null) {
            boolean flag6 = this.victim.isDead() || this.victim.getHealth() <= 0.0F;
            boolean flag7 = this.victim.isRemoved() && this.timeSinceAttack < 1.0F;
            if (!flag6 && !flag7) {
                if (this.victim.isRemoved() || this.victim.squaredDistanceTo(client.player) > 576.0) {
                    this.victim = null;
                }
            } else {
                this.burstAtVictim();
                this.victim = null;
            }
        }
    }

    public void onAttack(Entity entity) {
        if (entity instanceof LivingEntity victim && entity != MinecraftClient.getInstance().player) {
            if (this.victim != victim) {
                this.hasVictimPos = false;
            }

            this.victim = victim;
            this.victimTimeLeft = 4.0F;
            this.timeSinceAttack = 0.0F;
            this.pendingDashes = MathHelper.clamp(this.flares.size() / 3, 1, 4);
        }
    }

    public void onTotemPop(Entity entity) {
        if (entity == this.target && !this.flares.isEmpty()) {
            this.chargeCooldown = 0.85F;
            this.totemGlow = 1.0F;
            this.charging = false;
            this.chargeLevel = 0.0F;

            for (Flare flare : this.flares) {
                this.randomDirection(0.45);
                double d = 10.0 + this.random.nextDouble() * 7.0;
                flare.velocityX = this.randomDirX * d;
                flare.velocityY = this.randomDirY * d;
                flare.velocityZ = this.randomDirZ * d;
                flare.stun = 0.55F + this.random.nextFloat() * 0.25F;
                flare.recover = 0.0F;
                flare.dashTime = 0.0F;
                flare.flash = 1.0F;
            }

            this.emitBurst(this.targetX, this.targetY + this.height * 0.55, this.targetZ, 150, 9.0F, GOLD_RGB, CYAN_RGB, 0.35F, true, 2.4F);
            this.startShockwave(this.targetX, this.targetY + 0.03, this.targetZ, 1.35F);
        }
    }

    public void render(MatrixStack matrices, Immediate immediate, LivingEntity entity, float opacity, float deltaTicks) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null && client.world != null && entity != null) {
            ensureTextures();
            this.opacity = opacity;
            this.update(entity, deltaTicks);
            this.draw(matrices, immediate);
        }
    }

    private void burstAtVictim() {
        if (this.hasVictimPos) {
            for (Flare flare : this.flares) {
                flare.flash = 1.0F;
                flare.dashTime = 0.0F;
            }

            int i = Math.max(1, this.flares.size());

            for (int j = 0; j < 80; j++) {
                double d = this.random.nextDouble() * (float) (Math.PI * 2);
                double d2 = this.random.nextDouble() * 1.4;
                Spark particle = this.spawnSpark(
                    this.victimX + Math.cos(d) * 0.2, this.victimY - 0.3, this.victimZ + Math.sin(d) * 0.2
                );
                if (particle == null) {
                    break;
                }

                particle.velocityX = Math.cos(d) * d2;
                particle.velocityZ = Math.sin(d) * d2;
                particle.velocityY = 3.5 + this.random.nextDouble() * 5.0;
                particle.life = 1.1F + this.random.nextFloat() * 0.8F;
                particle.size = 0.05F + this.random.nextFloat() * 0.07F;
                particle.gravity = 4.0F;
                particle.drag = 1.1F;
                particle.star = this.random.nextFloat() < 0.35F;
                particle.color = mixRgb(this.primaryColors[this.random.nextInt(i)], 16777215, this.random.nextFloat() * 0.5F);
            }

            this.startShockwave(this.victimX, this.victimY - this.victim.getHeight() * 0.55 + 0.03, this.victimZ, 0.9F);
            playSound(SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, this.victimX, this.victimY, this.victimZ, 0.7F, 1.4F);
        }
    }

    private void update(LivingEntity livingEntity, float deltaTicks) {
        long nanoTime = System.nanoTime();
        float value22 = this.lastFrameNanos == 0L ? 0.0F : (float)(nanoTime - this.lastFrameNanos) / 1.0E9F;
        this.lastFrameNanos = nanoTime;
        value22 = MathHelper.clamp(value22, 0.0F, 0.05F);
        if (MinecraftClient.getInstance().isPaused()) {
            value22 = 0.0F;
        }

        Vec3d lerpedPos = livingEntity.getLerpedPos(deltaTicks);
        this.height = livingEntity.getHeight();
        this.targetYawRadians = (float)Math.toRadians(livingEntity.getBodyYaw());
        this.gliding = livingEntity.isGliding();
        this.target = livingEntity;
        boolean flag6 = !this.hasTargetPos || lengthSquared(lerpedPos.x - this.targetX, lerpedPos.y - this.targetY, lerpedPos.z - this.targetZ) > 144.0;
        if (flag6) {
            this.targetVelocityX = this.targetVelocityY = this.targetVelocityZ = 0.0;
        } else if (value22 > 0.0F) {
            float f = 1.0F - (float)Math.exp(-value22 * 10.0F);
            this.targetVelocityX = this.targetVelocityX + ((lerpedPos.x - this.targetX) / value22 - this.targetVelocityX) * f;
            this.targetVelocityY = this.targetVelocityY + ((lerpedPos.y - this.targetY) / value22 - this.targetVelocityY) * f;
            this.targetVelocityZ = this.targetVelocityZ + ((lerpedPos.z - this.targetZ) / value22 - this.targetVelocityZ) * f;
        }

        this.targetX = lerpedPos.x;
        this.targetY = lerpedPos.y;
        this.targetZ = lerpedPos.z;
        this.hasTargetPos = true;
        this.syncFlareCount();
        this.updateColors();
        if (flag6) {
            this.resetFlares();
        }

        if (!(value22 <= 0.0F)) {
            this.clock += value22;
            this.trackVictim(deltaTicks, value22);
            this.updateFormation(livingEntity, value22);
            this.simulateFlares(value22);
            this.updateSparks(value22);
            if (this.shockwaveAge >= 0.0F) {
                this.shockwaveAge += value22;
                if (this.shockwaveAge > 0.9F) {
                    this.shockwaveAge = -1.0F;
                }
            }
        }
    }

    private void updateColors() {
        int i = this.flares.size();

        for (int j = 0; j < i; j++) {
            this.primaryColors[j] = this.primaryColorFor(j, i);
            this.secondaryColors[j] = this.secondaryColorFor(j, i);
        }
    }

    private void syncFlareCount() {
        int i = MathHelper.clamp(this.config.count, 1, 32);
        boolean isEmpty = this.flares.isEmpty();

        while (this.flares.size() < i) {
            Flare particle = new Flare(this.random);
            this.resetToTarget(particle);
            particle.spawnDelay = isEmpty ? 0.02F + this.flares.size() * 0.075F : 0.01F;
            this.flares.add(particle);
        }

        while (this.flares.size() > i) {
            Flare particle22 = this.flares.remove(this.flares.size() - 1);
            if (particle22.spawn > 0.2F) {
                this.emitBurst(particle22.x, particle22.y, particle22.z, 10, 2.2F, this.primaryColorFor(this.flares.size(), i + 1), 16777215, 0.2F, true, 0.8F);
            }
        }
    }

    private void resetToTarget(Flare particle) {
        particle.x = this.targetX + (this.random.nextDouble() - 0.5) * 0.1;
        particle.y = this.targetY + this.height * 0.6;
        particle.z = this.targetZ + (this.random.nextDouble() - 0.5) * 0.1;
        particle.velocityX = particle.velocityY = particle.velocityZ = 0.0;
        particle.trail.clear();
    }

    private void resetFlares() {
        for (Flare flare : this.flares) {
            this.resetToTarget(flare);
            flare.dashTime = 0.0F;
            flare.stun = 0.0F;
        }

        this.sparks.clear();
    }

    private void trackVictim(float deltaTicks, float f) {
        this.timeSinceAttack += f;
        if (this.victimTimeLeft > 0.0F) {
            this.victimTimeLeft -= f;
        }

        if (this.victim != null && !(this.victimTimeLeft <= 0.0F)) {
            Vec3d lerpedPos = this.victim.getLerpedPos(deltaTicks);
            double x = lerpedPos.x;
            double victimY = lerpedPos.y + this.victim.getHeight() * 0.55;
            double z = lerpedPos.z;
            if (this.hasVictimPos) {
                float f2 = 1.0F - (float)Math.exp(-f * 10.0F);
                this.victimVelocityX = this.victimVelocityX + ((x - this.victimX) / f - this.victimVelocityX) * f2;
                this.victimVelocityY = this.victimVelocityY + ((victimY - this.victimY) / f - this.victimVelocityY) * f2;
                this.victimVelocityZ = this.victimVelocityZ + ((z - this.victimZ) / f - this.victimVelocityZ) * f2;
            } else {
                this.victimVelocityX = this.victimVelocityY = this.victimVelocityZ = 0.0;
            }

            this.victimX = x;
            this.victimY = victimY;
            this.victimZ = z;
            this.hasVictimPos = true;
            this.victimRadius = this.victim.getWidth() * 0.7F + 0.5F * this.config.radius;
            if (this.pendingDashes > 0) {
                this.launchDashes();
            }
        } else {
            this.victim = null;
            this.hasVictimPos = false;
            this.pendingDashes = 0;
        }
    }

    private void launchDashes() {
        for (int i = 0; i < this.pendingDashes; i++) {
            Flare particle = null;
            double maxValue = Double.MAX_VALUE;

            for (Flare flare : this.flares) {
                if (!(flare.dashTime > 0.0F) && !(flare.spawn < 0.9F) && !(flare.stun > 0.0F)) {
                    double d = lengthSquared(flare.x - this.victimX, flare.y - this.victimY, flare.z - this.victimZ);
                    if (d < maxValue) {
                        maxValue = d;
                        particle = flare;
                    }
                }
            }

            if (particle == null) {
                break;
            }

            double randomDirX = this.victimX - particle.x;
            double randomDirY = this.victimY - particle.y;
            double randomDirZ = this.victimZ - particle.z;
            double d5 = Math.sqrt(randomDirX * randomDirX + randomDirY * randomDirY + randomDirZ * randomDirZ);
            if (d5 < 0.2) {
                this.randomDirection(0.0);
                randomDirX = this.randomDirX;
                randomDirY = this.randomDirY;
                randomDirZ = this.randomDirZ;
                d5 = 1.0;
            }

            randomDirX /= d5;
            randomDirY /= d5;
            randomDirZ /= d5;
            double d6 = this.victimRadius * 0.9 + 0.6;
            particle.dashX = this.victimX + randomDirX * d6;
            particle.dashY = this.victimY + randomDirY * d6 * 0.5;
            particle.dashZ = this.victimZ + randomDirZ * d6;
            particle.dashTime = 0.32F;
            particle.dashHit = false;
            particle.velocityX += randomDirX * 6.0;
            particle.velocityY += randomDirY * 6.0;
            particle.velocityZ += randomDirZ * 6.0;
        }

        this.pendingDashes = 0;
    }

    private void updateFormation(LivingEntity entity, float f) {
        double d = Math.sqrt(this.targetVelocityX * this.targetVelocityX + this.targetVelocityZ * this.targetVelocityZ);
        boolean onGround = entity.isOnGround();
        if (d < 0.8 && onGround) {
            this.restTime += f;
        } else {
            this.restTime = 0.0F;
        }

        this.updateCharge(entity, d, onGround, f);
        if (this.chargeCooldown > 0.0F) {
            this.chargeCooldown -= f;
        }

        this.totemGlow = Math.max(0.0F, this.totemGlow - f * 0.55F);
        Type type;
        if (this.chargeCooldown > 0.0F) {
            type = Type.NOVA;
        } else if (this.charging) {
            type = Type.CHARGE;
        } else if (this.victim != null && this.hasVictimPos) {
            type = Type.HUNT;
        } else if ((!entity.isSprinting() || !(d > 4.5)) && (!this.gliding || !(d > 3.0)) && !(d > 8.0)) {
            if (this.restTime > 1.6F) {
                type = Type.HALO;
            } else {
                type = Type.ORBIT;
            }
        } else {
            type = Type.STREAM;
        }

        if (type != this.type) {
            this.type = type;
            this.formationAge = 0.0F;
        } else {
            this.formationAge += f;
        }
        float f2 = switch (this.type) {
            case CHARGE -> 0.75F;
            case HALO -> 1.0F;
            default -> 0.0F;
        };
        this.linkStrength = moveTowards(this.linkStrength, f2, f * 2.5F);
    }

    private void updateCharge(LivingEntity entity, double d, boolean flag6, float f) {
        boolean flag7 = entity.isSneaking() && flag6 && d < 1.2 && this.chargeCooldown <= 0.0F;
        if (flag7) {
            this.charging = true;
            this.chargeLevel = Math.min(1.0F, this.chargeLevel + f / 1.25F);
            if (this.chargeLevel >= 1.0F && !this.fullChargeSignalled) {
                this.fullChargeSignalled = true;

                for (Flare flare : this.flares) {
                    flare.flash = Math.max(flare.flash, 0.6F);
                }

                this.emitBurst(
                    this.targetX,
                    this.targetY + this.height * 0.45,
                    this.targetZ,
                    24,
                    2.5F,
                    this.primaryColorFor(0, this.flares.size()),
                    16777215,
                    0.6F,
                    true,
                    0.8F
                );
                playSound(SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, this.targetX, this.targetY, this.targetZ, 0.9F, 1.6F);
            }

            if (this.random.nextFloat() < f * 40.0F * this.chargeLevel * this.config.sparkDensity) {
                double d2 = this.random.nextDouble() * (float) (Math.PI * 2);
                double d3 = 0.6 + this.chargeLevel * 1.3;
                Spark particle = this.spawnSpark(
                    this.targetX + Math.cos(d2) * d3, this.targetY + 0.05, this.targetZ + Math.sin(d2) * d3
                );
                if (particle != null) {
                    particle.velocityX = -Math.cos(d2) * d3 * 2.2;
                    particle.velocityZ = -Math.sin(d2) * d3 * 2.2;
                    particle.velocityY = 0.6 + this.random.nextDouble() * 1.2;
                    particle.life = 0.45F;
                    particle.size = 0.04F + this.random.nextFloat() * 0.03F;
                    particle.gravity = 0.0F;
                    particle.drag = 0.4F;
                    particle.color = this.primaryColors[this.random.nextInt(Math.max(1, this.flares.size()))];
                }
            }
        } else {
            if (this.charging && this.chargeLevel > 0.3F) {
                this.releaseCharge(this.chargeLevel);
            }

            this.charging = false;
            this.fullChargeSignalled = false;
            this.chargeLevel = Math.max(0.0F, this.chargeLevel - f * 4.0F);
        }
    }

    private void releaseCharge(float f) {
        int i = this.flares.size();

        for (int j = 0; j < i; j++) {
            Flare flare = this.flares.get(j);
            double d = (float) (Math.PI * 2) * j / Math.max(1, i) + this.random.nextDouble() * 0.3;
            double d2 = 7.0 + f * 11.0;
            flare.velocityX = Math.cos(d) * d2;
            flare.velocityZ = Math.sin(d) * d2;
            flare.velocityY = 2.0 + f * 3.0;
            flare.stun = 0.25F + f * 0.2F;
            flare.recover = 0.0F;
            flare.flash = 1.0F;
            flare.dashTime = 0.0F;
        }

        int i2 = (int)((30.0F + 70.0F * f) * this.config.sparkDensity);

        for (int k = 0; k < i2; k++) {
            double d3 = this.random.nextDouble() * (float) (Math.PI * 2);
            double d4 = (5.0 + this.random.nextDouble() * 6.0) * f;
            Spark particle = this.spawnSpark(
                this.targetX + Math.cos(d3) * 0.3, this.targetY + 0.1 + this.random.nextDouble() * 0.2, this.targetZ + Math.sin(d3) * 0.3
            );
            if (particle == null) {
                break;
            }

            particle.velocityX = Math.cos(d3) * d4;
            particle.velocityZ = Math.sin(d3) * d4;
            particle.velocityY = this.random.nextDouble() * 1.5;
            particle.life = 0.6F + this.random.nextFloat() * 0.4F;
            particle.size = 0.05F + this.random.nextFloat() * 0.05F;
            particle.gravity = 2.0F;
            particle.drag = 2.0F;
            particle.star = this.random.nextFloat() < 0.25F;
            particle.color = mixRgb(this.primaryColors[this.random.nextInt(Math.max(1, i))], 16777215, this.random.nextFloat() * 0.4F);
        }

        this.startShockwave(this.targetX, this.targetY + 0.03, this.targetZ, 0.5F + f * 0.8F);
        playSound(
            SoundEvents.ENTITY_EVOKER_CAST_SPELL, this.targetX, this.targetY, this.targetZ, 0.6F + f * 0.4F, 1.5F - f * 0.4F
        );
        this.chargeLevel = 0.0F;
    }

    private void simulateFlares(float f) {
        int i = this.flares.size();
        if (i != 0) {
            float f2 = 46.0F * (0.55F + 0.45F * this.config.speed);
            float f3 = 0.3F + 0.7F * smooth01(Math.min(1.0F, this.formationAge / 0.6F));
            float f4 = 0.28F * this.config.size * (1.0F - this.chargeLevel * 0.6F);
            float f5 = f4 * f4;

            for (int j = 0; j < i; j++) {
                this.updateFlareGoal(this.flares.get(j), j, i);
            }

            this.linkDistance = this.linkDistanceFor(i);
            int i2 = Math.max(1, Math.min(12, (int)Math.ceil(f / PHYSICS_STEP)));
            float f6 = f / i2;

            for (int k = 0; k < i2; k++) {
                for (int l = 0; l < i; l++) {
                    Flare flare = this.flares.get(l);
                    if (!(flare.spawnDelay > 0.0F)) {
                        double d;
                        double d2;
                        double d3;
                        if (flare.dashTime > 0.0F) {
                            float value22 = 380.0F;
                            float f7 = 2.0F * MathHelper.sqrt(value22) * 0.42F;
                            d = value22 * (flare.dashX - flare.x) - f7 * flare.velocityX;
                            d2 = value22 * (flare.dashY - flare.y) - f7 * flare.velocityY;
                            d3 = value22 * (flare.dashZ - flare.z) - f7 * flare.velocityZ;
                        } else if (flare.stun > 0.0F) {
                            d = -1.2 * flare.velocityX;
                            d2 = -1.2 * flare.velocityY - 6.0;
                            d3 = -1.2 * flare.velocityZ;
                        } else {
                            float value23 = f2 * flare.kMul * f3 * (0.12F + 0.88F * flare.recover);
                            float f8 = 2.0F * MathHelper.sqrt(value23) * 0.7F;
                            d = value23 * (flare.goalX - flare.x) + f8 * (flare.tvx - flare.velocityX);
                            d2 = value23 * (flare.goalY - flare.y) + f8 * (flare.tvy - flare.velocityY);
                            d3 = value23 * (flare.goalZ - flare.z) + f8 * (flare.tvz - flare.velocityZ);
                        }

                        for (int m = 0; m < i; m++) {
                            if (m != l) {
                                Flare particle = this.flares.get(m);
                                if (!(particle.spawnDelay > 0.0F)) {
                                    double d4 = flare.x - particle.x;
                                    double d5 = flare.y - particle.y;
                                    double d6 = flare.z - particle.z;
                                    double d7 = d4 * d4 + d5 * d5 + d6 * d6;
                                    if (!(d7 >= f5) && !(d7 < 1.0E-8)) {
                                        double d8 = Math.sqrt(d7);
                                        double d9 = (f4 - d8) / f4 * 14.0 / d8;
                                        d += d4 * d9;
                                        d2 += d5 * d9;
                                        d3 += d6 * d9;
                                    }
                                }
                            }
                        }

                        flare.velocityX += d * f6;
                        flare.velocityY += d2 * f6;
                        flare.velocityZ += d3 * f6;
                        double speed = flare.speed();
                        if (speed > 42.0) {
                            double d10 = 42.0 / speed;
                            flare.velocityX *= d10;
                            flare.velocityY *= d10;
                            flare.velocityZ *= d10;
                        }

                        flare.x = flare.x + flare.velocityX * f6;
                        flare.y = flare.y + flare.velocityY * f6;
                        flare.z = flare.z + flare.velocityZ * f6;
                        if (flare.dashTime > 0.0F && !flare.dashHit && this.hasVictimPos) {
                            double d11 = Math.max(0.45, this.victimRadius * 0.45);
                            if (lengthSquared(flare.x - this.victimX, flare.y - this.victimY, flare.z - this.victimZ) < d11 * d11) {
                                flare.dashHit = true;
                                flare.flash = 1.0F;
                                this.burstOnDashHit(flare, l, i);
                            }
                        }
                    }
                }
            }

            for (int n = 0; n < i; n++) {
                Flare particle23 = this.flares.get(n);
                if (particle23.spawnDelay > 0.0F) {
                    particle23.spawnDelay -= f;
                    this.resetToTarget(particle23);
                    if (particle23.spawnDelay <= 0.0F) {
                        this.randomDirection(0.5);
                        particle23.velocityX = this.randomDirX * 4.0;
                        particle23.velocityY = this.randomDirY * 4.0;
                        particle23.velocityZ = this.randomDirZ * 4.0;
                        particle23.flash = 1.0F;
                        this.emitBurst(particle23.x, particle23.y, particle23.z, 6, 1.8F, this.primaryColors[n], 16777215, 0.3F, false, 0.6F);
                    }
                } else {
                    particle23.spawn = Math.min(1.0F, particle23.spawn + f * 2.2F);
                    particle23.dashTime = Math.max(0.0F, particle23.dashTime - f);
                    if (particle23.stun > 0.0F) {
                        particle23.stun -= f;
                    } else if (particle23.recover < 1.0F) {
                        particle23.recover = Math.min(1.0F, particle23.recover + f / 0.9F);
                    }

                    particle23.flash = Math.max(0.0F, particle23.flash - f * 2.2F);
                    particle23.flareRot = particle23.flareRot + f * (particle23.flareSpin + (float)particle23.speed() * 0.25F);
                    particle23.trail.push(particle23.x, particle23.y, particle23.z, this.clock);
                    particle23.trail.trim(this.clock, this.config.trailLength);
                    this.emitTrailSparks(particle23, n, i, f);
                }
            }
        }
    }

    private void updateFlareGoal(Flare particle, int i, int i2) {
        float speed = this.config.speed;
        float radius = this.config.radius;
        float clock = this.clock;
        float f2 = (float) (Math.PI * 2) * i / i2;
        double targetX = this.targetX;
        double d2 = this.targetY + this.height * 0.55;
        double targetZ = this.targetZ;
        particle.tvx = this.targetVelocityX;
        particle.tvy = this.targetVelocityY;
        particle.tvz = this.targetVelocityZ;
        particle.kMul = 1.0F;
        switch (this.type) {
            case NOVA:
            case ORBIT:
                float f3 = clock * 1.35F * speed * particle.speedMul + f2;
                setOrbitGoal(particle, targetX, d2, targetZ, f3, radius * particle.radiusMul, particle.tilt, particle.azimuth + clock * 0.25F * speed);
                particle.goalY = particle.goalY + MathHelper.sin(clock * 1.6F + particle.phase) * 0.12F;
                particle.kMul = this.type == Type.NOVA ? 0.6F : 1.0F;
                break;
            case CHARGE:
                float chargeLevel = this.chargeLevel;
                float value22 = clock * speed * (1.4F + chargeLevel * 8.0F) + f2;
                float f5 = radius * (1.0F - chargeLevel * 0.7F) * (0.9F + 0.1F * MathHelper.sin(clock * 5.0F + particle.phase));
                particle.goalX = this.targetX + MathHelper.cos(value22) * f5;
                particle.goalY = this.targetY + 0.2F + chargeLevel * this.height * 0.42F + MathHelper.sin(value22 * 3.0F) * 0.04F * (1.0F - chargeLevel);
                particle.goalZ = this.targetZ + MathHelper.sin(value22) * f5;
                particle.kMul = 2.2F;
                break;
            case HUNT:
                float f6 = (i & 1) == 0 ? 1.0F : -1.0F;
                float f7 = f6 * clock * 3.4F * speed * particle.speedMul + f2;
                setOrbitGoal(
                    particle,
                    this.victimX,
                    this.victimY,
                    this.victimZ,
                    f7,
                    this.victimRadius * particle.radiusMul,
                    0.35F + particle.tilt * 1.2F,
                    particle.azimuth + clock * 0.9F
                );
                particle.tvx = this.victimVelocityX;
                particle.tvy = this.victimVelocityY;
                particle.tvz = this.victimVelocityZ;
                particle.kMul = 1.7F;
                break;
            case STREAM:
                double d4 = Math.sqrt(this.targetVelocityX * this.targetVelocityX + this.targetVelocityZ * this.targetVelocityZ);
                double d5;
                double d6;
                double d7;
                if (this.gliding) {
                    double d8 = Math.sqrt(this.targetVelocityX * this.targetVelocityX + this.targetVelocityY * this.targetVelocityY + this.targetVelocityZ * this.targetVelocityZ);
                    if (d8 < 0.1) {
                        d7 = -Math.sin(this.targetYawRadians);
                        d5 = 0.0;
                        d6 = Math.cos(this.targetYawRadians);
                    } else {
                        d7 = this.targetVelocityX / d8;
                        d5 = this.targetVelocityY / d8;
                        d6 = this.targetVelocityZ / d8;
                    }
                } else if (d4 > 0.1) {
                    d7 = this.targetVelocityX / d4;
                    d5 = 0.0;
                    d6 = this.targetVelocityZ / d4;
                } else {
                    d7 = -Math.sin(this.targetYawRadians);
                    d5 = 0.0;
                    d6 = Math.cos(this.targetYawRadians);
                }

                double d9 = -d6;
                double d10 = 0.0;
                double d11 = d7;
                double d12 = Math.sqrt(d9 * d9 + d7 * d7);
                if (d12 < 1.0E-4) {
                    d9 = 1.0;
                    d11 = 0.0;
                    d12 = 1.0;
                }

                d9 /= d12;
                d11 /= d12;
                double d13 = d5 * d11 - d6 * d10;
                double d14 = d6 * d9 - d7 * d11;
                double d15 = d7 * d10 - d5 * d9;
                int i3 = i + 1;
                double d16 = 0.45 + i3 * 0.3 * (0.65 + radius * 0.3);
                float value23 = clock * 7.5F * speed + i * 1.7F;
                float f8 = 0.1F + 0.045F * i3;
                float f9 = MathHelper.cos(value23) * f8;
                float f10 = MathHelper.sin(value23) * f8;
                particle.goalX = targetX - d7 * d16 + d9 * f9 + d13 * f10;
                particle.goalY = d2 - 0.05 - d5 * d16 + d10 * f9 + d14 * f10;
                particle.goalZ = targetZ - d6 * d16 + d11 * f9 + d15 * f10;
                particle.kMul = 1.6F;
                break;
            case HALO:
                float value24 = clock * 0.85F * speed + f2;
                float f11 = 0.34F + 0.025F * i2;
                particle.goalX = this.targetX + MathHelper.cos(value24) * f11;
                particle.goalY = this.targetY + this.height + 0.3F + MathHelper.sin(clock * 2.4F + f2 * 2.0F) * 0.035F;
                particle.goalZ = this.targetZ + MathHelper.sin(value24) * f11;
                particle.kMul = 0.9F;
        }

        float f12 = particle.wander * (this.type == Type.HALO ? 0.4F : 1.0F);
        particle.goalX = particle.goalX + MathHelper.sin(clock * 1.9F + particle.phase * 5.0F) * 0.05F * f12;
        particle.goalY = particle.goalY + MathHelper.sin(clock * 2.3F + particle.phase * 3.0F) * 0.04F * f12;
        particle.goalZ = particle.goalZ + MathHelper.cos(clock * 1.7F + particle.phase * 4.0F) * 0.05F * f12;
    }

    private static void setOrbitGoal(
        Flare particle, double d, double d2, double d3, float value22, float f, float value23, float value24
    ) {
        double d4 = MathHelper.cos(value22) * f;
        double d5 = MathHelper.sin(value22) * f;
        double d6 = d5 * MathHelper.sin(value23);
        double d7 = d5 * MathHelper.cos(value23);
        float f2 = MathHelper.cos(value24);
        float f3 = MathHelper.sin(value24);
        particle.goalX = d + d4 * f2 - d7 * f3;
        particle.goalY = d2 + d6;
        particle.goalZ = d3 + d4 * f3 + d7 * f2;
    }

    private float linkDistanceFor(int i) {
        return switch (this.type) {
            case CHARGE -> 2.0F * this.config.radius * (1.0F - this.chargeLevel * 0.7F) * MathHelper.sin((float) Math.PI / i) * 1.6F + 0.1F;
            case HALO -> 2.0F * (0.34F + 0.025F * i) * MathHelper.sin((float) Math.PI / i) * 1.45F + 0.05F;
            default -> this.linkDistance;
        };
    }

    private void burstOnDashHit(Flare particle2, int i, int i2) {
        double d = Math.max(0.1, particle2.speed());
        int i3 = (int)(16.0F * this.config.sparkDensity);

        for (int j = 0; j < i3; j++) {
            Spark particle = this.spawnSpark(particle2.x, particle2.y, particle2.z);
            if (particle == null) {
                break;
            }

            this.randomDirection(0.0);
            particle.velocityX = particle2.velocityX / d * 3.0 + this.randomDirX * 3.0;
            particle.velocityY = particle2.velocityY / d * 3.0 + this.randomDirY * 3.0 + 1.0;
            particle.velocityZ = particle2.velocityZ / d * 3.0 + this.randomDirZ * 3.0;
            particle.life = 0.35F + this.random.nextFloat() * 0.35F;
            particle.size = 0.04F + this.random.nextFloat() * 0.05F;
            particle.gravity = 5.0F;
            particle.drag = 2.5F;
            particle.star = this.random.nextFloat() < 0.3F;
            particle.color = mixRgb(this.primaryColors[i], 16777215, this.random.nextFloat() * 0.6F);
        }
    }

    private void emitTrailSparks(Flare particle2, int i, int i2, float f) {
        if (!(particle2.spawn < 0.5F)) {
            float f2 = (1.5F + (float)particle2.speed() * 0.9F) * this.config.sparkDensity;
            particle2.sparkAccumulator += f2 * f;

            while (particle2.sparkAccumulator >= 1.0F) {
                particle2.sparkAccumulator--;
                Spark particle = this.spawnSpark(
                    particle2.x + (this.random.nextDouble() - 0.5) * 0.08,
                    particle2.y + (this.random.nextDouble() - 0.5) * 0.08,
                    particle2.z + (this.random.nextDouble() - 0.5) * 0.08
                );
                if (particle == null) {
                    return;
                }

                particle.velocityX = -particle2.velocityX * 0.04 + (this.random.nextDouble() - 0.5) * 0.35;
                particle.velocityY = -particle2.velocityY * 0.04 + (this.random.nextDouble() - 0.5) * 0.35 + 0.25;
                particle.velocityZ = -particle2.velocityZ * 0.04 + (this.random.nextDouble() - 0.5) * 0.35;
                particle.life = 0.45F + this.random.nextFloat() * 0.45F;
                particle.size = (0.03F + this.random.nextFloat() * 0.03F) * this.config.size;
                particle.gravity = -0.35F;
                particle.drag = 2.2F;
                particle.star = this.random.nextFloat() < 0.1F;
                particle.color = mixRgb(this.primaryColors[i], 16777215, this.random.nextFloat() * 0.35F);
            }
        }
    }

    private void updateSparks(float f) {
        for (int i = this.sparks.size() - 1; i >= 0; i--) {
            Spark particle = this.sparks.get(i);
            particle.age += f;
            if (particle.age >= particle.life) {
                this.arrayList.add(particle);
                int i2 = this.sparks.size() - 1;
                this.sparks.set(i, this.sparks.get(i2));
                this.sparks.remove(i2);
            } else {
                double d = Math.exp(-particle.drag * f);
                particle.velocityX *= d;
                particle.velocityY = particle.velocityY * d - particle.gravity * f;
                particle.velocityZ *= d;
                particle.x = particle.x + particle.velocityX * f;
                particle.y = particle.y + particle.velocityY * f;
                particle.z = particle.z + particle.velocityZ * f;
                particle.rot = particle.rot + particle.spin * f;
            }
        }
    }

    private void emitBurst(
        double d, double d2, double d3, int i, float f, int i2, int i3, float f2, boolean flag6, float f3
    ) {
        i = (int)(i * this.config.sparkDensity);

        for (int j = 0; j < i; j++) {
            Spark particle = this.spawnSpark(d, d2, d3);
            if (particle == null) {
                return;
            }

            this.randomDirection(f2);
            double d4 = f * (0.35 + this.random.nextDouble() * 0.65);
            particle.velocityX = this.randomDirX * d4;
            particle.velocityY = this.randomDirY * d4;
            particle.velocityZ = this.randomDirZ * d4;
            particle.life = f3 * (0.6F + this.random.nextFloat() * 0.6F);
            particle.size = 0.04F + this.random.nextFloat() * 0.06F;
            particle.gravity = 2.5F;
            particle.drag = 1.8F;
            particle.star = flag6 && this.random.nextFloat() < 0.4F;
            particle.color = mixRgb(i2, i3, this.random.nextFloat() * 0.6F);
        }
    }

    private Spark spawnSpark(double x, double y, double z) {
        if (this.sparks.size() >= MAX_SPARKS) {
            return null;
        } else {
            Spark particle = this.arrayList.isEmpty()
                ? new Spark()
                : this.arrayList.remove(this.arrayList.size() - 1);
            particle.x = x;
            particle.y = y;
            particle.z = z;
            particle.velocityX = particle.velocityY = particle.velocityZ = 0.0;
            particle.age = 0.0F;
            particle.life = 0.5F;
            particle.size = 0.05F;
            particle.gravity = 0.0F;
            particle.drag = 0.0F;
            particle.color = 16777215;
            particle.star = false;
            particle.rot = this.random.nextFloat() * (float) (Math.PI * 2);
            particle.spin = (this.random.nextFloat() - 0.5F) * 8.0F;
            this.sparks.add(particle);
            return particle;
        }
    }

    private void startShockwave(double shockwaveX, double shockwaveY, double shockwaveZ, float shockwaveScale) {
        this.shockwaveX = shockwaveX;
        this.shockwaveY = shockwaveY;
        this.shockwaveZ = shockwaveZ;
        this.shockwaveAge = 0.0F;
        this.shockwaveScale = shockwaveScale;
    }

    private void randomDirection(double d) {
        double d2 = this.random.nextDouble() * (float) (Math.PI * 2);
        double d3 = this.random.nextDouble() * 2.0 - 1.0;
        double d4 = Math.sqrt(1.0 - d3 * d3);
        double d5 = d4 * Math.cos(d2);
        double d6 = d3 + d;
        double d7 = d4 * Math.sin(d2);
        double d8 = Math.sqrt(d5 * d5 + d6 * d6 + d7 * d7);
        this.randomDirX = d5 / d8;
        this.randomDirY = d6 / d8;
        this.randomDirZ = d7 / d8;
    }

    private static void playSound(SoundEvent sound, double x, double y, double z, float volume, float pitch) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world != null && client.player != null) {
            client.world.playSound(client.player, x, y, z, sound, SoundCategory.PLAYERS, volume, pitch);
        }
    }

    private int primaryColorFor(int i, int i2) {
        float f = i2 <= 1 ? 0.0F : (float)i / i2;
        int paletteColor = this.paletteColor(f);
        if (this.totemGlow > 0.001F) {
            paletteColor = mixRgb(paletteColor, GOLD_RGB, this.totemGlow * 0.8F);
        }

        return this.applyHitFlash(paletteColor);
    }

    private int secondaryColorFor(int i, int i2) {
        float f = (i2 <= 1 ? 0.0F : (float)i / i2) + 0.35F;
        int paletteColor = this.paletteColor(f);
        if (this.totemGlow > 0.001F) {
            paletteColor = mixRgb(paletteColor, CYAN_RGB, this.totemGlow * 0.6F);
        }

        return this.applyHitFlash(paletteColor);
    }

    private int applyHitFlash(int i) {
        return this.config.hitFlash > 0.0F ? mixRgb(i, this.config.hitColor & 16777215, this.config.hitFlash) : i;
    }

    private int paletteColor(float f) {
        return switch (this.config.palette) {
            case "Rainbow" -> hsvToRgb(fract(f + this.clock * 0.12F), 0.62F, 1.0F);
            case "Abyss" -> sampleGradient(ABYSS_GRADIENT, fract(f + this.clock * 0.1F));
            case "Flame" -> sampleGradient(
                FLAME_GRADIENT, pingPong(f + this.clock * 0.2F + MathHelper.sin(this.clock * 3.1F + f * 9.0F) * 0.08F)
            );
            case "Phantom" -> sampleGradient(PHANTOM_GRADIENT, fract(f * 0.7F + this.clock * 0.08F));
            default -> mixRgb(this.config.color1 & 16777215, this.config.color2 & 16777215, pingPong(f + this.clock * 0.15F));
        };
    }

    private static int mixRgb(int i, int i2, float value22) {
        value22 = MathHelper.clamp(value22, 0.0F, 1.0F);
        int i3 = (int)((i >> 16 & 0xFF) + ((i2 >> 16 & 0xFF) - (i >> 16 & 0xFF)) * value22);
        int i4 = (int)((i >> 8 & 0xFF) + ((i2 >> 8 & 0xFF) - (i >> 8 & 0xFF)) * value22);
        int i5 = (int)((i & 0xFF) + ((i2 & 0xFF) - (i & 0xFF)) * value22);
        return i3 << 16 | i4 << 8 | i5;
    }

    private static int sampleGradient(int[] ints, float value22) {
        value22 = MathHelper.clamp(value22, 0.0F, 1.0F) * (ints.length - 1);
        int i = Math.min((int)value22, ints.length - 2);
        return mixRgb(ints[i], ints[i + 1], value22 - i);
    }

    private static int hsvToRgb(float f, float f2, float f3) {
        float f4 = f3 * f2;
        float f5 = f * 6.0F;
        float f6 = f4 * (1.0F - Math.abs(f5 % 2.0F - 1.0F));
        float f7;
        float f8;
        float f9;
        if (f5 < 1.0F) {
            f7 = f4;
            f8 = f6;
            f9 = 0.0F;
        } else if (f5 < 2.0F) {
            f7 = f6;
            f8 = f4;
            f9 = 0.0F;
        } else if (f5 < 3.0F) {
            f7 = 0.0F;
            f8 = f4;
            f9 = f6;
        } else if (f5 < 4.0F) {
            f7 = 0.0F;
            f8 = f6;
            f9 = f4;
        } else if (f5 < 5.0F) {
            f7 = f6;
            f8 = 0.0F;
            f9 = f4;
        } else {
            f7 = f4;
            f8 = 0.0F;
            f9 = f6;
        }

        float f10 = f3 - f4;
        return (int)((f7 + f10) * 255.0F) << 16 | (int)((f8 + f10) * 255.0F) << 8 | (int)((f9 + f10) * 255.0F);
    }

    private void draw(MatrixStack matrices, Immediate immediate) {
        Camera camera = MinecraftClient.getInstance().gameRenderer.getCamera();
        Vec3d cameraPos = camera.getCameraPos();
        this.cameraX = cameraPos.x;
        this.cameraY = cameraPos.y;
        this.cameraZ = cameraPos.z;
        this.positionMatrix = matrices.peek().getPositionMatrix();
        Quaternionf rotation = camera.getRotation();
        this.cameraRightX = 1.0F - 2.0F * (rotation.y * rotation.y + rotation.z * rotation.z);
        this.cameraRightY = 2.0F * (rotation.x * rotation.y + rotation.w * rotation.z);
        this.cameraRightZ = 2.0F * (rotation.x * rotation.z - rotation.w * rotation.y);
        this.cameraUpX = 2.0F * (rotation.x * rotation.y - rotation.w * rotation.z);
        this.cameraUpY = 1.0F - 2.0F * (rotation.x * rotation.x + rotation.z * rotation.z);
        this.cameraUpZ = 2.0F * (rotation.y * rotation.z + rotation.w * rotation.x);
        float f = this.config.brightness * this.opacity;
        if (this.chargeLevel > 0.01F || this.shockwaveAge >= 0.0F) {
            this.drawGroundGlow(immediate.getBuffer(GLOW_LAYER), f);
            immediate.draw(GLOW_LAYER);
            this.drawGroundRings(immediate.getBuffer(RING_LAYER), f);
            immediate.draw(RING_LAYER);
        }

        VertexConsumer buffer = immediate.getBuffer(BLOOM_LAYER);
        this.drawTrails(buffer, f);
        this.drawLinks(buffer, f);
        this.drawFlareGlows(buffer, f);
        this.drawSparks(buffer, f, false);
        immediate.draw(BLOOM_LAYER);
        VertexConsumer vertexConsumer = immediate.getBuffer(SPARKLE_LAYER);
        this.drawFlareSparkles(vertexConsumer, f);
        this.drawSparks(vertexConsumer, f, true);
        immediate.draw(SPARKLE_LAYER);
    }

    private void drawGroundGlow(VertexConsumer vertexConsumer, float f) {
        int i = Math.max(1, this.flares.size());
        if (this.chargeLevel > 0.01F) {
            float f2 = (float)(this.targetX - this.cameraX);
            float f3 = (float)(this.targetY + 0.02 - this.cameraY);
            float f4 = (float)(this.targetZ - this.cameraZ);
            this.drawFlatQuad(vertexConsumer, f2, f3, f4, 0.8F + this.chargeLevel * 1.6F, 0.0F, this.primaryColorFor(0, i), this.chargeLevel * 0.45F * f);
        }

        if (this.shockwaveAge >= 0.0F) {
            float f5 = this.shockwaveAge / 0.9F;
            float f6 = (float)(this.shockwaveX - this.cameraX);
            float f7 = (float)(this.shockwaveY - this.cameraY);
            float f8 = (float)(this.shockwaveZ - this.cameraZ);
            float f9 = (1.0F - f5) * (1.0F - f5) * Math.min(1.0F, this.shockwaveScale) * 0.55F * f;
            this.drawFlatQuad(vertexConsumer, f6, f7, f8, (0.8F + easeOutCubic(f5) * 3.0F) * this.shockwaveScale, 0.0F, this.primaryColorFor(0, i), f9);
        }
    }

    private void drawGroundRings(VertexConsumer vertexConsumer, float f) {
        int i = Math.max(1, this.flares.size());
        if (this.chargeLevel > 0.01F) {
            float f2 = (float)(this.targetX - this.cameraX);
            float f3 = (float)(this.targetY + 0.025 - this.cameraY);
            float f4 = (float)(this.targetZ - this.cameraZ);
            float f5 = this.clock * (0.6F + this.chargeLevel * 4.0F);
            float f6 = 0.6F + this.chargeLevel * 1.2F;
            int i2 = this.primaryColorFor(0, i);
            int i3 = this.secondaryColorFor(i / 2, i);
            this.drawFlatQuad(vertexConsumer, f2, f3, f4, f6, f5, i2, this.chargeLevel * 0.85F * f);
            this.drawFlatQuad(vertexConsumer, f2, f3 + 0.003F, f4, f6 * 0.62F, -f5 * 1.7F, i3, this.chargeLevel * 0.7F * f);
            this.drawFlatQuad(
                vertexConsumer,
                f2,
                f3 + 0.006F,
                f4,
                f6 * 1.25F * (0.97F + 0.03F * MathHelper.sin(this.clock * 9.0F)),
                f5 * 0.4F,
                mixRgb(i2, 16777215, 0.5F),
                this.chargeLevel * this.chargeLevel * 0.35F * f
            );
        }

        if (this.shockwaveAge >= 0.0F) {
            float f7 = this.shockwaveAge / 0.9F;
            float f8 = (float)(this.shockwaveX - this.cameraX);
            float f9 = (float)(this.shockwaveY + 0.01 - this.cameraY);
            float f10 = (float)(this.shockwaveZ - this.cameraZ);
            float f11 = (0.5F + easeOutCubic(f7) * 4.2F) * this.shockwaveScale;
            float f12 = (1.0F - f7) * (1.0F - f7) * Math.min(1.2F, this.shockwaveScale) * 0.9F * f;
            this.drawFlatQuad(vertexConsumer, f8, f9, f10, f11, f7 * 2.0F, this.primaryColorFor(0, i), f12);
            this.drawFlatQuad(vertexConsumer, f8, f9 + 0.004F, f10, f11 * 0.7F, -f7 * 3.0F, 16777215, f12 * 0.5F);
        }
    }

    private void drawTrails(VertexConsumer vertexConsumer, float f) {
        float trailLength = this.config.trailLength;
        if (!(trailLength <= 0.01F)) {
            float f2 = 0.11F * this.config.trailWidth * this.config.size;
            int i = this.flares.size();

            for (int j = 0; j < i; j++) {
                Flare flare = this.flares.get(j);
                if (!(flare.spawnDelay > 0.0F) && !(flare.spawn <= 0.01F)) {
                    int trailPoints = this.collectTrailPoints(flare, trailLength);
                    if (trailPoints >= 2) {
                        int i3 = this.primaryColors[j];
                        int i4 = this.secondaryColors[j];
                        float f3 = f2 * flare.sizeMul * flare.spawn * (1.0F + flare.flash * 0.6F) * (1.0F + this.chargeLevel * 0.3F);
                        this.drawRibbon(vertexConsumer, trailPoints, f3, i3, i4, 0.5F * f);
                        this.drawRibbon(
                            vertexConsumer,
                            trailPoints,
                            f3 * 0.32F,
                            mixRgb(i3, 16777215, 0.65F),
                            mixRgb(i4, 16777215, 0.3F),
                            0.85F * f
                        );
                    }
                }
            }
        }
    }

    private int collectTrailPoints(Flare particle, float f) {
        int i = 0;
        this.pointXs[0] = (float)(particle.x - this.cameraX);
        this.pointYs[0] = (float)(particle.y - this.cameraY);
        this.pointZs[0] = (float)(particle.z - this.cameraZ);
        this.pointDistances[0] = 0.0F;
        this.widthScales[0] = 1.0F;
        this.pointAlphas[0] = nearCameraFade(this.pointXs[0], this.pointYs[0], this.pointZs[0]);
        i++;
        Trail trail = particle.trail;

        for (int j = 0; j < trail.size() && i < 170; j++) {
            float f2 = (float)(trail.x(j) - this.cameraX);
            float f3 = (float)(trail.y(j) - this.cameraY);
            float f4 = (float)(trail.z(j) - this.cameraZ);
            float f5 = f2 - this.pointXs[i - 1];
            float f6 = f3 - this.pointYs[i - 1];
            float f7 = f4 - this.pointZs[i - 1];
            if (!(f5 * f5 + f6 * f6 + f7 * f7 < 1.0E-4F)) {
                float f8 = MathHelper.clamp(trail.age(j, this.clock) / f, 0.0F, 1.0F);
                this.pointXs[i] = f2;
                this.pointYs[i] = f3;
                this.pointZs[i] = f4;
                this.pointDistances[i] = f8;
                this.widthScales[i] = (float)Math.pow(1.0F - f8, 0.7F);
                this.pointAlphas[i] = (float)Math.pow(1.0F - f8, 1.6F) * nearCameraFade(f2, f3, f4);
                i++;
                if (f8 >= 1.0F) {
                    break;
                }
            }
        }

        return i;
    }

    private void drawRibbon(VertexConsumer vertexConsumer, int i, float f, int i2, int i3, float f2) {
        float f3 = 0.0F;
        float f4 = 1.0F;
        float f5 = 0.0F;

        for (int j = 0; j < i; j++) {
            int i4 = Math.max(0, j - 1);
            int i5 = Math.min(i - 1, j + 1);
            float f6 = this.pointXs[i4] - this.pointXs[i5];
            float f7 = this.pointYs[i4] - this.pointYs[i5];
            float f8 = this.pointZs[i4] - this.pointZs[i5];
            float f9 = f7 * this.pointZs[j] - f8 * this.pointYs[j];
            float f10 = f8 * this.pointXs[j] - f6 * this.pointZs[j];
            float f11 = f6 * this.pointYs[j] - f7 * this.pointXs[j];
            float f12 = MathHelper.sqrt(f9 * f9 + f10 * f10 + f11 * f11);
            if (f12 > 1.0E-6F) {
                f3 = f9 / f12;
                f4 = f10 / f12;
                f5 = f11 / f12;
            }

            float f13 = f * this.widthScales[j];
            this.sideXs[j] = f3 * f13;
            this.sideYs[j] = f4 * f13;
            this.sideZs[j] = f5 * f13;
        }

        for (int k = 0; k < i - 1; k++) {
            float f14 = this.pointDistances[k];
            float f15 = this.pointDistances[k + 1];
            int i6 = mixRgb(i2, i3, f14);
            int i7 = mixRgb(i2, i3, f15);
            float f16 = f2 * this.pointAlphas[k];
            float f17 = f2 * this.pointAlphas[k + 1];
            if (!(f16 <= 0.004F) || !(f17 <= 0.004F)) {
                this.vertex(
                    vertexConsumer,
                    this.pointXs[k] - this.sideXs[k],
                    this.pointYs[k] - this.sideYs[k],
                    this.pointZs[k] - this.sideZs[k],
                    0.0F,
                    0.5F,
                    i6,
                    f16
                );
                this.vertex(
                    vertexConsumer,
                    this.pointXs[k] + this.sideXs[k],
                    this.pointYs[k] + this.sideYs[k],
                    this.pointZs[k] + this.sideZs[k],
                    1.0F,
                    0.5F,
                    i6,
                    f16
                );
                this.vertex(
                    vertexConsumer,
                    this.pointXs[k + 1] + this.sideXs[k + 1],
                    this.pointYs[k + 1] + this.sideYs[k + 1],
                    this.pointZs[k + 1] + this.sideZs[k + 1],
                    1.0F,
                    0.5F,
                    i7,
                    f17
                );
                this.vertex(
                    vertexConsumer,
                    this.pointXs[k + 1] - this.sideXs[k + 1],
                    this.pointYs[k + 1] - this.sideYs[k + 1],
                    this.pointZs[k + 1] - this.sideZs[k + 1],
                    0.0F,
                    0.5F,
                    i7,
                    f17
                );
            }
        }
    }

    private void drawLinks(VertexConsumer vertexConsumer, float f) {
        if (!(this.linkStrength <= 0.01F) && !(this.linkDistance <= 0.01F)) {
            int i = this.flares.size();

            for (int j = 0; j < i; j++) {
                Flare flare = this.flares.get(j);
                if (!(flare.spawn < 0.5F)) {
                    for (int k = j + 1; k < i; k++) {
                        Flare particle = this.flares.get(k);
                        if (!(particle.spawn < 0.5F)) {
                            double d = particle.x - flare.x;
                            double d2 = particle.y - flare.y;
                            double d3 = particle.z - flare.z;
                            float f2 = (float)Math.sqrt(d * d + d2 * d2 + d3 * d3);
                            if (!(f2 > this.linkDistance) && !(f2 < 0.01F)) {
                                float f3 = MathHelper.sqrt(1.0F - f2 / this.linkDistance)
                                    * this.linkStrength
                                    * Math.min(flare.spawn, particle.spawn);
                                float f4 = f3 * 0.45F * f;
                                int i2 = this.primaryColors[j];
                                int i3 = this.primaryColors[k];
                                float f5 = (float)(flare.x - this.cameraX);
                                float f6 = (float)(flare.y - this.cameraY);
                                float f7 = (float)(flare.z - this.cameraZ);
                                float f8 = (float)(particle.x - this.cameraX);
                                float f9 = (float)(particle.y - this.cameraY);
                                float f10 = (float)(particle.z - this.cameraZ);
                                this.drawLinkSegment(vertexConsumer, f5, f6, f7, f8, f9, f10, 0.022F, i2, i3, f4);
                                float f11 = fract(this.clock * 0.7F + (j * 7 + k * 13) * 0.137F);
                                float f12 = f5 + (f8 - f5) * f11;
                                float f13 = f6 + (f9 - f6) * f11;
                                float f14 = f7 + (f10 - f7) * f11;
                                float f15 = MathHelper.sin(f11 * (float) Math.PI);
                                this.drawBillboard(
                                    vertexConsumer,
                                    f12,
                                    f13,
                                    f14,
                                    0.09F,
                                    0.0F,
                                    mixRgb(mixRgb(i2, i3, f11), 16777215, 0.5F),
                                    f4 * 1.6F * f15
                                );
                            }
                        }
                    }
                }
            }
        }
    }

    private void drawLinkSegment(
        VertexConsumer vertexConsumer,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        int i,
        int i2,
        float f8
    ) {
        float f9 = f4 - f;
        float f10 = f5 - f2;
        float f11 = f6 - f3;
        float f12 = (f + f4) * 0.5F;
        float f13 = (f2 + f5) * 0.5F;
        float f14 = (f3 + f6) * 0.5F;
        float f15 = f10 * f14 - f11 * f13;
        float f16 = f11 * f12 - f9 * f14;
        float f17 = f9 * f13 - f10 * f12;
        float f18 = MathHelper.sqrt(f15 * f15 + f16 * f16 + f17 * f17);
        if (!(f18 < 1.0E-6F)) {
            f15 = f15 / f18 * f7;
            f16 = f16 / f18 * f7;
            f17 = f17 / f18 * f7;
            float f19 = f8 * nearCameraFade(f, f2, f3);
            float f20 = f8 * nearCameraFade(f4, f5, f6);
            this.vertex(vertexConsumer, f - f15, f2 - f16, f3 - f17, 0.0F, 0.5F, i, f19);
            this.vertex(vertexConsumer, f + f15, f2 + f16, f3 + f17, 1.0F, 0.5F, i, f19);
            this.vertex(vertexConsumer, f4 + f15, f5 + f16, f6 + f17, 1.0F, 0.5F, i2, f20);
            this.vertex(vertexConsumer, f4 - f15, f5 - f16, f6 - f17, 0.0F, 0.5F, i2, f20);
        }
    }

    private void drawFlareGlows(VertexConsumer vertexConsumer, float f) {
        int i = this.flares.size();
        float f2 = 1.0F + this.chargeLevel * 0.35F;

        for (int j = 0; j < i; j++) {
            Flare flare = this.flares.get(j);
            if (!(flare.spawnDelay > 0.0F) && !(flare.spawn <= 0.01F)) {
                float f3 = (float)(flare.x - this.cameraX);
                float f4 = (float)(flare.y - this.cameraY);
                float f5 = (float)(flare.z - this.cameraZ);
                float f6 = nearCameraFade(f3, f4, f5);
                if (!(f6 <= 0.01F)) {
                    int i2 = this.primaryColors[j];
                    float f7 = 0.88F
                        + 0.12F
                            * MathHelper.sin(this.clock * 13.0F + flare.phase * 7.0F)
                            * MathHelper.sin(this.clock * 7.3F + flare.phase);
                    float f8 = this.config.size * flare.sizeMul * easeOutBack(flare.spawn) * f2;
                    float f9 = f * f6 * Math.min(1.0F, flare.spawn * 1.5F) * (1.0F + this.chargeLevel * 0.4F);
                    this.drawBillboard(vertexConsumer, f3, f4, f5, 1.3F * f8, 0.0F, i2, 0.11F * f9);
                    this.drawBillboard(vertexConsumer, f3, f4, f5, 0.58F * f8 * (1.0F + flare.flash * 0.9F) * f7, 0.0F, i2, 0.5F * f9);
                    this.drawBillboard(
                        vertexConsumer,
                        f3,
                        f4,
                        f5,
                        0.18F * f8 * (1.0F + flare.flash * 0.5F),
                        0.0F,
                        mixRgb(i2, 16777215, 0.75F),
                        Math.min(1.0F, 0.95F * f9)
                    );
                }
            }
        }
    }

    private void drawFlareSparkles(VertexConsumer vertexConsumer, float f) {
        int i = this.flares.size();

        for (int j = 0; j < i; j++) {
            Flare flare = this.flares.get(j);
            if (!(flare.spawnDelay > 0.0F) && !(flare.spawn <= 0.01F)) {
                float f2 = (float)(flare.x - this.cameraX);
                float f3 = (float)(flare.y - this.cameraY);
                float f4 = (float)(flare.z - this.cameraZ);
                float f5 = nearCameraFade(f2, f3, f4);
                if (!(f5 <= 0.01F)) {
                    int i2 = mixRgb(this.primaryColors[j], 16777215, 0.5F);
                    float f6 = this.config.size * flare.sizeMul * easeOutBack(flare.spawn) * (1.0F + this.chargeLevel * 0.5F);
                    float f7 = 0.6F + 0.4F * MathHelper.sin(this.clock * 5.0F + flare.phase * 3.0F);
                    float f8 = f * f5 * flare.spawn;
                    this.drawBillboard(
                        vertexConsumer,
                        f2,
                        f3,
                        f4,
                        0.5F * f6 * (1.0F + flare.flash * 1.3F),
                        flare.flareRot,
                        i2,
                        0.55F * f8 * f7 + flare.flash * 0.4F * f8
                    );
                    this.drawBillboard(
                        vertexConsumer, f2, f3, f4, 0.3F * f6 * (1.0F + flare.flash), -flare.flareRot * 1.6F + 0.785F, i2, 0.35F * f8
                    );
                }
            }
        }
    }

    private void drawSparks(VertexConsumer vertexConsumer, float f, boolean flag6) {
        for (Spark particle : this.sparks) {
            if (particle.star == flag6) {
                float f2 = particle.age / particle.life;
                float f3 = (f2 < 0.1F ? f2 / 0.1F : (float)Math.pow(1.0F - f2, 1.3F)) * f;
                if (!(f3 <= 0.01F)) {
                    float f4 = (float)(particle.x - this.cameraX);
                    float f5 = (float)(particle.y - this.cameraY);
                    float f6 = (float)(particle.z - this.cameraZ);
                    f3 *= nearCameraFade(f4, f5, f6);
                    float f7 = particle.size * (flag6 ? 3.2F : 2.0F) * (0.6F + 0.4F * (1.0F - f2));
                    this.drawBillboard(vertexConsumer, f4, f5, f6, f7, flag6 ? particle.rot : 0.0F, particle.color, f3 * (flag6 ? 0.9F : 0.8F));
                }
            }
        }
    }

    private void drawBillboard(VertexConsumer vertexConsumer, float f, float f2, float f3, float f4, float value22, int i, float f5) {
        if (!(f5 <= 0.004F) && !(f4 <= 0.001F)) {
            float f6 = f4 * 0.5F;
            float f7;
            float f8;
            float f9;
            float f10;
            float f11;
            float f12;
            if (value22 != 0.0F) {
                float f13 = MathHelper.cos(value22);
                float f14 = MathHelper.sin(value22);
                f7 = (this.cameraRightX * f13 + this.cameraUpX * f14) * f6;
                f8 = (this.cameraRightY * f13 + this.cameraUpY * f14) * f6;
                f9 = (this.cameraRightZ * f13 + this.cameraUpZ * f14) * f6;
                f10 = (-this.cameraRightX * f14 + this.cameraUpX * f13) * f6;
                f11 = (-this.cameraRightY * f14 + this.cameraUpY * f13) * f6;
                f12 = (-this.cameraRightZ * f14 + this.cameraUpZ * f13) * f6;
            } else {
                f7 = this.cameraRightX * f6;
                f8 = this.cameraRightY * f6;
                f9 = this.cameraRightZ * f6;
                f10 = this.cameraUpX * f6;
                f11 = this.cameraUpY * f6;
                f12 = this.cameraUpZ * f6;
            }

            this.vertex(vertexConsumer, f - f7 - f10, f2 - f8 - f11, f3 - f9 - f12, 0.0F, 1.0F, i, f5);
            this.vertex(vertexConsumer, f - f7 + f10, f2 - f8 + f11, f3 - f9 + f12, 0.0F, 0.0F, i, f5);
            this.vertex(vertexConsumer, f + f7 + f10, f2 + f8 + f11, f3 + f9 + f12, 1.0F, 0.0F, i, f5);
            this.vertex(vertexConsumer, f + f7 - f10, f2 + f8 - f11, f3 + f9 - f12, 1.0F, 1.0F, i, f5);
        }
    }

    private void drawFlatQuad(VertexConsumer vertexConsumer, float f, float f2, float f3, float f4, float value22, int i, float f5) {
        if (!(f5 <= 0.004F) && !(f4 <= 0.001F)) {
            float f6 = MathHelper.cos(value22) * f4;
            float f7 = MathHelper.sin(value22) * f4;
            this.vertex(vertexConsumer, f - f6 + f7, f2, f3 - f7 - f6, 0.0F, 0.0F, i, f5);
            this.vertex(vertexConsumer, f - f6 - f7, f2, f3 - f7 + f6, 0.0F, 1.0F, i, f5);
            this.vertex(vertexConsumer, f + f6 - f7, f2, f3 + f7 + f6, 1.0F, 1.0F, i, f5);
            this.vertex(vertexConsumer, f + f6 + f7, f2, f3 + f7 - f6, 1.0F, 0.0F, i, f5);
        }
    }

    private void vertex(VertexConsumer vertexConsumer, float x, float y, float z, float u, float v, int i, float f) {
        int alpha = MathHelper.clamp((int)(f * 255.0F), 0, 255);
        vertexConsumer.vertex(this.positionMatrix, x, y, z)
            .texture(u, v)
            .color(i >> 16 & 0xFF, i >> 8 & 0xFF, i & 0xFF, alpha);
    }

    private static float nearCameraFade(float f, float f2, float f3) {
        float f4 = MathHelper.sqrt(f * f + f2 * f2 + f3 * f3);
        float f5 = MathHelper.clamp((f4 - 0.3F) / 0.8F, 0.0F, 1.0F);
        return f5 * f5 * (3.0F - 2.0F * f5);
    }

    private static float easeOutBack(float value22) {
        float f = MathHelper.clamp(value22, 0.0F, 1.0F);
        float f2 = 2.382212F;
        return 1.0F + (f2 + 1.0F) * (float)Math.pow(f - 1.0F, 3.0) + f2 * (float)Math.pow(f - 1.0F, 2.0);
    }

    private static void ensureTextures() {
        if (!texturesRegistered) {
            texturesRegistered = true;
            int width = 128;
            registerAlphaTexture(BLOOM_TEXTURE, width, (f, f2, f3) -> {
                float f4 = (float)((Math.exp(-f3 * f3 * 5.0) - Math.exp(-5.0)) / (1.0 - Math.exp(-5.0)));
                return Math.max(0.0F, f4);
            });
            registerAlphaTexture(GLOW_TEXTURE, width, (f5, f6, f7) -> {
                float f8 = 1.0F - f7;
                return f8 <= 0.0F ? 0.0F : (float)Math.pow(f8, 2.2);
            });
            registerAlphaTexture(SPARKLE_TEXTURE, width, (f9, f10, f11) -> {
                float f12 = (float)(Math.exp(-f10 * f10 * 600.0) * Math.pow(Math.max(0.0F, 1.0F - Math.abs(f9)), 2.0));
                float f13 = (float)(Math.exp(-f9 * f9 * 600.0) * Math.pow(Math.max(0.0F, 1.0F - Math.abs(f10)), 2.0));
                float f14 = (float)Math.exp(-f11 * f11 * 40.0);
                float f15 = (float)Math.exp(-f11 * f11 * 8.0) * 0.25F;
                return Math.min(1.0F, f12 + f13 + f14 + f15) * (f11 < 1.0F ? 1.0F : 0.0F);
            });
            registerAlphaTexture(RING_TEXTURE, width, (f16, f17, f18) -> {
                float f19 = smoothstep(0.8F, 0.84F, f18) * (1.0F - smoothstep(0.92F, 0.96F, f18));
                float f20 = smoothstep(0.55F, 0.57F, f18) * (1.0F - smoothstep(0.59F, 0.61F, f18)) * 0.8F;
                float f21 = (float)Math.atan2(f17, f16);
                float f22 = (float)Math.pow(Math.max(0.0, Math.cos(f21 * 16.0)), 40.0);
                float f23 = f22 * smoothstep(0.62F, 0.64F, f18) * (1.0F - smoothstep(0.76F, 0.78F, f18)) * 0.9F;
                float f24 = (1.0F - smoothstep(0.0F, 0.96F, f18)) * 0.08F;
                return Math.min(1.0F, f19 + f20 + f23 + f24);
            });
        }
    }

    private static void registerAlphaTexture(Identifier id, int width, AlphaFunction alphaFunction) {
        NativeImage image = new NativeImage(width, width, false);

        for (int i = 0; i < width; i++) {
            for (int j = 0; j < width; j++) {
                float f = (j + 0.5F) / width * 2.0F - 1.0F;
                float f2 = (i + 0.5F) / width * 2.0F - 1.0F;
                float f3 = MathHelper.sqrt(f * f + f2 * f2);
                int i2 = MathHelper.clamp((int)(alphaFunction.alpha(f, f2, f3) * 255.0F), 0, 255);
                image.setColorArgb(j, i, i2 << 24 | 16777215);
            }
        }

        MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(id::toString, image));
    }

    private static float smoothstep(float f, float f2, float f3) {
        float f4 = MathHelper.clamp((f3 - f) / (f2 - f), 0.0F, 1.0F);
        return f4 * f4 * (3.0F - 2.0F * f4);
    }

    private static float fract(float value22) {
        return value22 - MathHelper.floor(value22);
    }

    private static float pingPong(float f) {
        f = fract(f);
        return f < 0.5F ? f * 2.0F : 2.0F - f * 2.0F;
    }

    private static float moveTowards(float f, float f2, float f3) {
        return f < f2 ? Math.min(f2, f + f3) : Math.max(f2, f - f3);
    }

    private static float smooth01(float f) {
        return f * f * (3.0F - 2.0F * f);
    }

    private static float easeOutCubic(float f) {
        float f2 = 1.0F - f;
        return 1.0F - f2 * f2 * f2;
    }

    private static double lengthSquared(double d, double d2, double d3) {
        return d * d + d2 * d2 + d3 * d3;
    }

    @Environment(EnvType.CLIENT)
    private interface AlphaFunction {
        float alpha(float f, float f2, float f3);
    }

    @Environment(EnvType.CLIENT)
    private static final class Trail {
        private static final int CAPACITY = 160;
        private static final double MIN_SPACING_SQ = 6.250000000000001E-4;
        private final double[] pointXs = new double[160];
        private final double[] pointYs = new double[160];
        private final double[] pointZs = new double[160];
        private final float[] relativeXs = new float[160];
        private int head = -1;
        private int size;

        void clear() {
            this.head = -1;
            this.size = 0;
        }

        void push(double d, double d2, double d3, float f) {
            if (this.size > 0) {
                double d4 = d - this.pointXs[this.head];
                double d5 = d2 - this.pointYs[this.head];
                double d6 = d3 - this.pointZs[this.head];
                if (d4 * d4 + d5 * d5 + d6 * d6 < MIN_SPACING_SQ) {
                    return;
                }
            }

            this.head = (this.head + 1) % 160;
            this.pointXs[this.head] = d;
            this.pointYs[this.head] = d2;
            this.pointZs[this.head] = d3;
            this.relativeXs[this.head] = f;
            if (this.size < 160) {
                this.size++;
            }
        }

        void trim(float f, float f2) {
            while (this.size > 0 && f - this.relativeXs[this.slot(this.size - 1)] > f2) {
                this.size--;
            }
        }

        int size() {
            return this.size;
        }

        double x(int i) {
            return this.pointXs[this.slot(i)];
        }

        double y(int i) {
            return this.pointYs[this.slot(i)];
        }

        double z(int i) {
            return this.pointZs[this.slot(i)];
        }

        float age(int i, float f) {
            return f - this.relativeXs[this.slot(i)];
        }

        private int slot(int i) {
            return Math.floorMod(this.head - i, 160);
        }
    }

    @Environment(EnvType.CLIENT)
    public static final class Spirit {
        public int count = 8;
        public String palette = "Theme";
        public int color1 = 8255999;
        public int color2 = 11820287;
        public float size = 1.0F;
        public float speed = 1.0F;
        public float radius = 1.15F;
        public float trailLength = 0.55F;
        public float trailWidth = 1.0F;
        public float brightness = 1.0F;
        public float sparkDensity = 1.0F;
        public int hitColor = 16726843;
        public float hitFlash;
    }

    @Environment(EnvType.CLIENT)
    private static final class Spark {
        double x;
        double y;
        double z;
        double velocityX;
        double velocityY;
        double velocityZ;
        float age;
        float life;
        float size;
        float gravity;
        float drag;
        float rot;
        float spin;
        int color;
        boolean star;
    }

    @Environment(EnvType.CLIENT)
    private static final class Flare {
        final float phase;
        final float tilt;
        final float azimuth;
        final float radiusMul;
        final float speedMul;
        final float flareSpin;
        final float wander;
        final float sizeMul;
        double x;
        double y;
        double z;
        double velocityX;
        double velocityY;
        double velocityZ;
        double goalX;
        double goalY;
        double goalZ;
        double tvx;
        double tvy;
        double tvz;
        float kMul = 1.0F;
        float spawn;
        float spawnDelay;
        float flash;
        float dashTime;
        double dashX;
        double dashY;
        double dashZ;
        boolean dashHit;
        float stun;
        float recover = 1.0F;
        float flareRot;
        float sparkAccumulator;
        final Trail trail = new Trail();

        Flare(Random random) {
            this.phase = random.nextFloat() * (float) (Math.PI * 2);
            this.tilt = 0.25F + random.nextFloat() * 0.55F;
            this.azimuth = random.nextFloat() * (float) (Math.PI * 2);
            this.radiusMul = 0.85F + random.nextFloat() * 0.3F;
            this.speedMul = 0.8F + random.nextFloat() * 0.45F;
            this.flareSpin = (random.nextBoolean() ? 1.0F : -1.0F) * (0.6F + random.nextFloat() * 1.4F);
            this.wander = 0.6F + random.nextFloat() * 0.8F;
            this.sizeMul = 0.85F + random.nextFloat() * 0.3F;
            this.flareRot = random.nextFloat() * (float) (Math.PI * 2);
        }

        double speed() {
            return Math.sqrt(this.velocityX * this.velocityX + this.velocityY * this.velocityY + this.velocityZ * this.velocityZ);
        }
    }

    @Environment(EnvType.CLIENT)
    private static enum Type {
        NOVA,
        CHARGE,
        HUNT,
        STREAM,
        HALO,
        ORBIT;
    }
}
