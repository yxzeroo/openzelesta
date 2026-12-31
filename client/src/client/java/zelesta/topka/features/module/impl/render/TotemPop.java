package zelesta.topka.features.module.impl.render;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.entity.Entity;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.theme.ThemeProvider;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.render.BillboardEffects;
import zelesta.topka.other.utils.render.GlowSceneRenderer;

@ModuleInfo(
    name = "Totem Pop",
    desc = "Totem pop effects",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class TotemPop extends Module {
    public final ModeSetting effect = new ModeSetting(this, "Effect", "Both", "Particles", "Ghost");
    public final ModeSetting texture = new ModeSetting(this, "Texture", "Star", "Glow", "Heart", "Snowflake", "Circle")
        .setVisible(this::hasParticleEffect);
    public final SliderSetting amount = new SliderSetting(this, "Amount", 22.0F, 6.0F, 50.0F, 1.0F).setVisible(this::hasParticleEffect);
    public final SliderSetting particleSize = new SliderSetting(this, "Size", 0.2F, 0.05F, 0.6F, 0.01F).setVisible(this::hasParticleEffect);
    public final SliderSetting particleLife = new SliderSetting(this, "Lifetime", 1100.0F, 300.0F, 2500.0F, 50.0F).setVisible(this::hasParticleEffect);
    public final BooleanSetting shaderGlow = new BooleanSetting(this, "Shader glow", false).setVisible(this::hasParticleEffect);
    public final SliderSetting glowRadius = new SliderSetting(this, "Glow radius", 0.55F, 0.05F, 1.0F, 0.05F)
        .setVisible(() -> this.hasParticleEffect() && this.shaderGlow.getValue());
    public final SliderSetting glowStrength = new SliderSetting(this, "Glow strength", 2.0F, 0.0F, 4.0F, 0.05F)
        .setVisible(() -> this.hasParticleEffect() && this.shaderGlow.getValue());
    public final ModeSetting style = new ModeSetting(this, "Style", "Ghost", "Angel").setVisible(this::hasGhostEffect);
    public final SliderSetting rise = new SliderSetting(this, "Rise height", 2.0F, 0.5F, 4.0F, 0.1F).setVisible(this::hasGhostEffect);
    public final SliderSetting duration = new SliderSetting(this, "Duration", 2.0F, 1.0F, 4.0F, 0.1F).setVisible(this::hasGhostEffect);
    public final ModeSetting colorMode = new ModeSetting(this, "Color", "Theme", "Rainbow", "Custom");
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.colorMode.is("Rainbow"));
    public final ColorSetting customColor = new ColorSetting(this, "Custom color", -6862849).setVisible(() -> this.colorMode.is("Custom"));
    private static final Identifier STAR_TEXTURE = Identifier.of("client", "textures/particles/star.png");
    private static final Identifier GLOW_TEXTURE = Identifier.of("client", "textures/particles/glow.png");
    private static final Identifier HEART_TEXTURE = Identifier.of("client", "textures/particles/heart.png");
    private static final Identifier SNOWFLAKE_TEXTURE = Identifier.of("client", "textures/particles/snowflake.png");
    private static final Identifier CIRCLE_TEXTURE = Identifier.of("client", "textures/particles/circle.png");
    private static final float PARTICLE_SPREAD = 0.24F;
    private static final int MAX_PARTICLES = 240;
    private final TotemGhosts totemGhosts = new TotemGhosts();
    private final List<Particle> particles = new ArrayList<>();
    private final BufferAllocator bufferAllocator = new BufferAllocator(16384);
    private final Random random = new Random();
    private long lastFrameNanos = System.nanoTime();

    public static TotemPop get() {
        return Instance.get(TotemPop.class);
    }

    private boolean hasParticleEffect() {
        return !this.effect.is("Ghost");
    }

    private boolean hasGhostEffect() {
        return !this.effect.is("Particles");
    }

    private int particleColor() {
        return switch (this.colorMode.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Custom" -> this.customColor.getValue();
            default -> ThemeProvider.getVisualColor();
        };
    }

    private Identifier particleTexture() {
        return switch (this.texture.getValue()) {
            case "Glow" -> GLOW_TEXTURE;
            case "Heart" -> HEART_TEXTURE;
            case "Snowflake" -> SNOWFLAKE_TEXTURE;
            case "Circle" -> CIRCLE_TEXTURE;
            default -> STAR_TEXTURE;
        };
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.particles.clear();
        this.totemGhosts.clear();
        this.lastFrameNanos = System.nanoTime();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.particles.clear();
        this.totemGhosts.clear();
        GlowSceneRenderer.getInstance().invalidate();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.particles.clear();
        this.totemGhosts.clear();
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (!event.isSend() && mc.world != null) {
            if (event.getPacket() instanceof EntityStatusS2CPacket entityStatusS2CPacket) {
                if (entityStatusS2CPacket.getStatus() == 35) {
                    Entity entity = entityStatusS2CPacket.getEntity(mc.world);
                    if (entity != null) {
                        this.spawnParticles(entity.getBoundingBox().getCenter());
                        this.spawnGhost(entity);
                    }
                }
            }
        }
    }

    public void spawnGhost(Entity entity) {
        if (this.isEnabled() && this.hasGhostEffect()) {
            this.totemGhosts.spawn(entity);
        }
    }

    private void spawnParticles(Vec3d pos) {
        if (this.hasParticleEffect()) {
            int intValue = this.amount.getValue().intValue();

            while (this.particles.size() + intValue > MAX_PARTICLES && !this.particles.isEmpty()) {
                this.particles.remove(0);
            }

            long currentTimeMillis = System.currentTimeMillis();

            for (int i = 0; i < intValue; i++) {
                this.particles
                    .add(
                        new Particle(
                            pos,
                            (this.random.nextDouble() - 0.5) * 0.24F,
                            this.random.nextDouble() * 0.24F,
                            (this.random.nextDouble() - 0.5) * 0.24F,
                            currentTimeMillis
                        )
                    );
            }
        }
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (mc.player != null && mc.world != null) {
            long nanoTime = System.nanoTime();
            float f = Math.min((float)(nanoTime - this.lastFrameNanos) / 1.0E9F, 0.05F);
            this.lastFrameNanos = nanoTime;
            int particleColor = this.particleColor();
            boolean hasParticleEffect = this.hasParticleEffect();
            if (hasParticleEffect) {
                this.updateParticles(f);
                this.renderParticles(event, particleColor);
            } else {
                this.particles.clear();
            }

            if (this.hasGhostEffect()) {
                this.totemGhosts.render(event, this.style.is("Angel"), this.rise.getValue(), this.duration.getValue(), particleColor);
            } else {
                this.totemGhosts.clear();
            }
        } else {
            this.particles.clear();
            this.totemGhosts.clear();
        }
    }

    private void updateParticles(float f) {
        long currentTimeMillis = System.currentTimeMillis();
        long longValue = this.particleLife.getValue().longValue();
        double d = Math.pow(0.96, f * 60.0);
        double d2 = 0.0015 * f * 60.0;
        double d3 = f * 20.0;
        Iterator<Particle> iterator = this.particles.iterator();

        while (iterator.hasNext()) {
            Particle particle = iterator.next();
            if (currentTimeMillis - particle.born >= longValue) {
                iterator.remove();
            } else {
                particle.vx *= d;
                particle.vy = particle.vy * d - d2;
                particle.vz *= d;
                particle.pos = particle.pos.add(particle.vx * d3, particle.vy * d3, particle.vz * d3);
            }
        }
    }

    private void renderParticles(EventRender3D event, int i) {
        if (!this.particles.isEmpty()) {
            long currentTimeMillis = System.currentTimeMillis();
            long longValue = this.particleLife.getValue().longValue();
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            Matrix4f positionMatrix = event.getMatrixStack().peek().getPositionMatrix();
            Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
            GlowSceneRenderer glowSceneRenderer = null;
            if (this.shaderGlow.getValue()) {
                glowSceneRenderer = GlowSceneRenderer.getInstance();
                glowSceneRenderer.captureBefore();
            }

            Identifier identifier = this.particleTexture();

            for (Particle particle : this.particles) {
                float f = (float)(currentTimeMillis - particle.born) / (float)longValue;
                float f2 = (1.0F - f) * 0.9F;
                if (!(f2 <= 0.02F)) {
                    float f3 = this.particleSize.getValue() * (0.65F + f * 0.5F);
                    int argb = i & 16777215 | (int)(f2 * 255.0F) << 24;
                    BillboardEffects.draw(immediate, positionMatrix, identifier, mc.gameRenderer.getCamera(), cameraPos, particle.pos, f3, f * 180.0F, argb);
                }
            }

            immediate.draw();
            if (glowSceneRenderer != null) {
                glowSceneRenderer.finishSolid(i, this.glowRadius.getValue(), this.glowStrength.getValue(), 1.1F, 1.0F);
            }
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class Particle {
        Vec3d pos;
        double vx;
        double vy;
        double vz;
        final long born;

        Particle(Vec3d pos, double vx, double vy, double vz, long born) {
            this.pos = pos;
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
            this.born = born;
        }
    }
}
