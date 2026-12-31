package zelesta.topka.features.module.impl.render;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.AttackEvent;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.render.BillboardEffects;
import zelesta.topka.other.utils.render.GlowSceneRenderer;

@ModuleInfo(
    name = "Hit Particles",
    category = Category.RENDER,
    desc = "Particles on hit"
)
@Environment(EnvType.CLIENT)
public class HitParticles extends Module {
    public final ModeSetting particleType = new ModeSetting(
        this, "Type", "Star", "Heart", "Sparkle", "Snowflake", "Circle", "Dollar", "Pumpkin", "Random"
    );
    public final ModeSetting renderMode = new ModeSetting(this, "Render", "Texture", "Glow", "Streak").alias("Outline", "Glow");
    public final BooleanSetting links = new BooleanSetting(this, "Links", false);
    public final SliderSetting linkDistance = new SliderSetting(this, "Link distance", 1.5F, 0.5F, 4.0F, 0.1F)
        .setVisible(() -> this.links.getValue());
    public final ModeSetting colorMode = new ModeSetting(this, "Color", "Theme", "Rainbow", "Custom", "Damage");
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.colorMode.is("Rainbow"));
    public final ColorSetting customColor = new ColorSetting(this, "Custom color", -16711681).setVisible(() -> this.colorMode.is("Custom"));
    public final SliderSetting count = new SliderSetting(this, "Count", 12.0F, 1.0F, 50.0F, 1.0F);
    public final SliderSetting size = new SliderSetting(this, "Size", 8.0F, 3.0F, 20.0F, 0.5F);
    public final SliderSetting speed = new SliderSetting(this, "Speed", 0.5F, 0.1F, 2.0F, 0.05F);
    public final SliderSetting lifetime = new SliderSetting(this, "Lifetime", 800.0F, 200.0F, 2000.0F, 50.0F);
    public final SliderSetting gravity = new SliderSetting(this, "Gravity", 0.2F, -0.5F, 1.0F, 0.05F);
    public final ModeSetting flightMode = new ModeSetting(this, "Flight", "Random", "Outward", "Upward", "Spiral");
    public final BooleanSetting scaleWithAlpha = new BooleanSetting(this, "Scale with alpha", true);
    public final BooleanSetting onlyPlayers = new BooleanSetting(this, "Only players", false);
    public final BooleanSetting onlyOnCrit = new BooleanSetting(this, "Only on crit", false);
    public final BooleanSetting shaderGlow = new BooleanSetting(this, "Shader glow", false);
    public final SliderSetting glowRadius = new SliderSetting(this, "Glow radius", 0.4F, 0.05F, 1.0F, 0.05F)
        .setVisible(() -> this.shaderGlow.getValue());
    public final SliderSetting glowStrength = new SliderSetting(this, "Glow strength", 1.6F, 0.0F, 4.0F, 0.05F)
        .setVisible(() -> this.shaderGlow.getValue());
    private static final long FLASH_DURATION = 220L;
    private static final double VERTICAL_SPEED_SCALE = 4.0;
    private final List<Particle> flashes = new ArrayList<>();
    private final List<HitParticle> particles = new ArrayList<>();
    private final BufferAllocator bufferAllocator = new BufferAllocator(32768);
    private static final Identifier STAR_TEXTURE = Identifier.of("client", "textures/particles/star.png");
    private static final Identifier HEART_TEXTURE = Identifier.of("client", "textures/particles/heart.png");
    private static final Identifier SPARKLE_TEXTURE = Identifier.of("client", "textures/particles/sparkle.png");
    private static final Identifier SNOWFLAKE_TEXTURE = Identifier.of("client", "textures/particles/snowflake.png");
    private static final Identifier CIRCLE_TEXTURE = Identifier.of("client", "textures/particles/circle.png");
    private static final Identifier DOLLAR_TEXTURE = Identifier.of("client", "textures/particles/dollar.png");
    private static final Identifier PUMPKIN_TEXTURE = Identifier.of("client", "textures/particles/pumpkin.png");
    private static final Identifier GLOW_TEXTURE = Identifier.of("client", "textures/particles/glow.png");
    private static final Identifier CORE_TEXTURE = Identifier.of("client", "textures/particles/firefly_core.png");
    private static final Identifier[] PARTICLE_TEXTURES = new Identifier[]{
        STAR_TEXTURE, HEART_TEXTURE, SPARKLE_TEXTURE, SNOWFLAKE_TEXTURE, CIRCLE_TEXTURE, DOLLAR_TEXTURE, PUMPKIN_TEXTURE
    };

    public static HitParticles get() {
        return Instance.get(HitParticles.class);
    }

    private Identifier textureFor(HitParticle particle) {
        if (particle.texture != null) {
            return particle.texture;
        } else {
            return switch (this.particleType.getValue()) {
                case "Random" -> PARTICLE_TEXTURES[Math.floorMod(particle.seed, PARTICLE_TEXTURES.length)];
                case "Sparkle" -> SPARKLE_TEXTURE;
                case "Heart" -> HEART_TEXTURE;
                case "Pumpkin" -> PUMPKIN_TEXTURE;
                case "Snowflake" -> SNOWFLAKE_TEXTURE;
                case "Circle" -> CIRCLE_TEXTURE;
                case "Dollar" -> DOLLAR_TEXTURE;
                default -> STAR_TEXTURE;
            };
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.particles.clear();
        this.flashes.clear();
        GlowSceneRenderer.getInstance().invalidate();
    }

    private int resolveColor() {
        return switch (this.colorMode.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Custom" -> this.customColor.getValue();
            case "Damage" -> ColorUtil.getColor(255, 80, 80);
            default -> ColorUtil.getClientColor1(1);
        };
    }

    private int resolveEntityColor(LivingEntity entity) {
        return switch (this.colorMode.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Custom" -> this.customColor.getValue();
            case "Damage" -> entity.hurtTime > 0 ? ColorUtil.getColor(255, 80, 80) : ColorUtil.getClientColor1(1);
            default -> ColorUtil.getClientColor1(1);
        };
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (mc.player != null && mc.world != null) {
            if (event.getTarget() instanceof LivingEntity entity) {
                if (!this.onlyPlayers.getValue() || entity instanceof PlayerEntity) {
                    if (!this.onlyOnCrit.getValue() || !mc.player.isOnGround()) {
                        Vec3d pos = entity.getEntityPos().add(0.0, entity.getHeight() * 0.6, 0.0);
                        if (mc.crosshairTarget instanceof EntityHitResult entityHitResult && entityHitResult.getEntity() == entity) {
                            pos = entityHitResult.getPos();
                        }

                        int color = this.resolveEntityColor(entity);
                        this.flashes.add(new Particle(pos, System.currentTimeMillis(), color));
                        int intValue = this.count.getValue().intValue();

                        for (int i = 0; i < intValue; i++) {
                            double d = ThreadLocalRandom.current().nextDouble(0.0, Math.PI * 2);
                            double d2 = ThreadLocalRandom.current().nextDouble(-Math.PI / 4, Math.PI / 2);
                            double y = this.speed.getValue().floatValue() * VERTICAL_SPEED_SCALE * ThreadLocalRandom.current().nextDouble(0.5, 1.2);
                            Vec3d vel = switch (this.flightMode.getValue()) {
                                case "Spiral" -> new Vec3d(
                                    Math.cos(d + i * 0.5) * y, y * 0.8, Math.sin(d + i * 0.5) * y
                                );
                                case "Upward" -> new Vec3d(Math.cos(d) * y * 0.3, y, Math.sin(d) * y * 0.3);
                                case "Outward" -> new Vec3d(
                                    Math.cos(d) * y, Math.sin(d2) * y * 0.5, Math.sin(d) * y
                                );
                                default -> new Vec3d(
                                    ThreadLocalRandom.current().nextDouble(-1.0, 1.0) * y,
                                    ThreadLocalRandom.current().nextDouble(-0.3, 1.0) * y,
                                    ThreadLocalRandom.current().nextDouble(-1.0, 1.0) * y
                                );
                            };
                            Vec3d prevPos = pos.add(
                                ThreadLocalRandom.current().nextDouble(-0.3, 0.3),
                                ThreadLocalRandom.current().nextDouble(-0.3, 0.3),
                                ThreadLocalRandom.current().nextDouble(-0.3, 0.3)
                            );
                            this.particles
                                .add(
                                    new HitParticle(
                                        prevPos,
                                        vel,
                                        color,
                                        this.size.getValue() * (0.7F + ThreadLocalRandom.current().nextFloat() * 0.6F),
                                        ThreadLocalRandom.current().nextInt()
                                    )
                                );
                        }
                    }
                }
            }
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player != null && mc.world != null) {
            long currentTimeMillis = System.currentTimeMillis();
            float longValue = (float)this.lifetime.getValue().longValue();
            float f = 0.05F;
            this.particles.removeIf(particle -> (float)(currentTimeMillis - particle.spawnTime) > longValue);

            for (HitParticle particle22 : this.particles) {
                particle22.vel = particle22.vel.multiply(0.95);
                particle22.vel = particle22.vel.add(0.0, -this.gravity.getValue() * 0.4, 0.0);
                particle22.prevPos = particle22.pos;
                particle22.pos = particle22.pos.add(particle22.vel.x * f, particle22.vel.y * f, particle22.vel.z * f);
            }
        }
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (mc.player != null && mc.world != null && (!this.particles.isEmpty() || !this.flashes.isEmpty())) {
            long currentTimeMillis = System.currentTimeMillis();
            float longValue = (float)this.lifetime.getValue().longValue();
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            MatrixStack matrixStack = event.getMatrixStack();
            Matrix4f positionMatrix = matrixStack.peek().getPositionMatrix();
            Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
            GlowSceneRenderer glowSceneRenderer = null;
            if (this.shaderGlow.getValue()) {
                glowSceneRenderer = GlowSceneRenderer.getInstance();
                glowSceneRenderer.captureBefore();
            }

            this.flashes.removeIf(particle -> currentTimeMillis - particle.born() > FLASH_DURATION);

            for (Particle flash : this.flashes) {
                float f = (float)(currentTimeMillis - flash.born()) / 220.0F;
                float f2 = 1.0F - f;
                int argb = flash.color() & 16777215 | (int)(130.0F * f2 * f2) << 24;
                float f3 = this.size.getValue() * 0.04F;
                BillboardEffects.draw(
                    immediate, positionMatrix, GLOW_TEXTURE, mc.gameRenderer.getCamera(), cameraPos, flash.pos(), f3 * (0.8F + 1.4F * f), 0.0F, argb
                );
            }

            String renderMode = this.renderMode.getValue();
            boolean flag = renderMode.equals("Texture");
            boolean flag2 = renderMode.equals("Streak");
            List<HitParticle> particle2s = new ArrayList<>();
            Iterator<HitParticle> iterator = this.particles.iterator();

            while (iterator.hasNext()) {
                HitParticle particle22 = iterator.next();
                float f4 = (float)(currentTimeMillis - particle22.spawnTime) / longValue;
                if (f4 >= 1.0F) {
                    iterator.remove();
                } else {
                    particle2s.add(particle22);
                    float f5 = 1.0F - f4;
                    float f6 = f5 * f5 * (3.0F - 2.0F * f5);
                    float f7 = (this.scaleWithAlpha.getValue() ? particle22.size * (0.4F + 0.6F * f5) : particle22.size) * 0.07F;
                    Vec3d vec = particle22.prevPos.lerp(particle22.pos, event.getTickDelta());
                    float f8 = 0.88F + 0.12F * MathHelper.sin((float)(currentTimeMillis - particle22.spawnTime) * 0.02F + particle22.seed);
                    int i2 = particle22.color & 16777215;
                    float f9 = f4 * 160.0F + (particle22.seed & 0xFF);
                    Identifier identifier = this.textureFor(particle22);
                    if (flag) {
                        BillboardEffects.draw(
                            immediate,
                            positionMatrix,
                            identifier,
                            mc.gameRenderer.getCamera(),
                            cameraPos,
                            vec,
                            f7,
                            f9,
                            i2 | (int)(255.0F * f6) << 24,
                            true
                        );
                    } else if (flag2) {
                        Vec3d vec2 = vec.subtract(particle22.vel.multiply(0.14 + 0.1 * f5));
                        BillboardEffects.streak(
                            immediate, positionMatrix, GLOW_TEXTURE, cameraPos, vec2, vec, f7 * 0.35F, i2 | (int)(190.0F * f6) << 24
                        );
                        BillboardEffects.draw(
                            immediate,
                            positionMatrix,
                            identifier,
                            mc.gameRenderer.getCamera(),
                            cameraPos,
                            vec,
                            f7 * 0.85F,
                            f9,
                            i2 | (int)(255.0F * f6) << 24,
                            true
                        );
                    } else {
                        BillboardEffects.draw(
                            immediate,
                            positionMatrix,
                            GLOW_TEXTURE,
                            mc.gameRenderer.getCamera(),
                            cameraPos,
                            vec,
                            f7 * 1.35F * f8,
                            0.0F,
                            i2 | (int)(95.0F * f6) << 24,
                            true
                        );
                        BillboardEffects.draw(
                            immediate,
                            positionMatrix,
                            identifier,
                            mc.gameRenderer.getCamera(),
                            cameraPos,
                            vec,
                            f7 * f8,
                            f9,
                            i2 | (int)(255.0F * f6) << 24,
                            true
                        );
                    }
                }
            }

            if (this.links.getValue() && particle2s.size() > 1) {
                float linkDistance = this.linkDistance.getValue();
                float f11 = linkDistance * linkDistance;
                VertexConsumer buffer = immediate.getBuffer(EntityEsp.BOX_LINE_LAYER);
                Matrix4f matrix = matrixStack.peek().getPositionMatrix();

                for (int j = 0; j < particle2s.size(); j++) {
                    HitParticle particle23 = particle2s.get(j);
                    float f12 = 1.0F - (float)(currentTimeMillis - particle23.spawnTime) / longValue;

                    for (int k = j + 1; k < particle2s.size(); k++) {
                        HitParticle particle24 = particle2s.get(k);
                        float squaredDistanceTo = (float)particle23.pos.squaredDistanceTo(particle24.pos);
                        if (!(squaredDistanceTo > f11)) {
                            float f14 = 1.0F - (float)(currentTimeMillis - particle24.spawnTime) / longValue;
                            int i3 = (int)(160.0F * Math.min(f12, f14) * (1.0F - squaredDistanceTo / f11));
                            if (i3 > 2) {
                                int i4 = ColorUtil.replAlpha(this.resolveColor(), i3);
                                EntityEsp.drawDashedLineSegment(
                                    buffer,
                                    matrix,
                                    particle23.pos.x - cameraPos.x,
                                    particle23.pos.y - cameraPos.y,
                                    particle23.pos.z - cameraPos.z,
                                    particle24.pos.x - cameraPos.x,
                                    particle24.pos.y - cameraPos.y,
                                    particle24.pos.z - cameraPos.z,
                                    i4,
                                    i4,
                                    1000000.0,
                                    0.0
                                );
                            }
                        }
                    }
                }
            }

            immediate.draw();
            if (glowSceneRenderer != null) {
                glowSceneRenderer.finish(this.resolveColor(), this.glowRadius.getValue(), this.glowStrength.getValue(), 1.4F, 1.0F);
            }
        }
    }

    @Environment(EnvType.CLIENT)
    private record Particle(Vec3d pos, long born, int color) {
    }

    @Environment(EnvType.CLIENT)
    private static class HitParticle {
        Vec3d prevPos;
        Vec3d pos;
        Vec3d vel;
        final long spawnTime;
        final int color;
        final float size;
        final int seed;
        final Identifier texture;

        HitParticle(Vec3d prevPos, Vec3d vel, int color, float size2, int seed) {
            this.prevPos = prevPos;
            this.pos = prevPos;
            this.vel = vel;
            this.spawnTime = System.currentTimeMillis();
            this.color = color;
            this.size = size2;
            this.seed = seed;
            this.texture = null;
        }
    }
}
