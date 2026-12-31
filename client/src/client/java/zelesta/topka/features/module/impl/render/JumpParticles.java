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
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventJump;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.theme.ThemeProvider;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.render.BillboardEffects;

@ModuleInfo(
    name = "Jump Particles",
    desc = "Particles on jump",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class JumpParticles extends Module {
    public final ModeSetting texture = new ModeSetting(
        this, "Texture", "Star", "Glow", "Heart", "Dollar", "Snowflake", "Sparkle", "Circle", "Client", "Pumpkin", "Random"
    );
    public final ModeSetting physics = new ModeSetting(this, "Physics", "Bounce", "Fly");
    public final ModeSetting colorMode = new ModeSetting(this, "Color", "Theme", "Rainbow", "Custom");
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.colorMode.is("Rainbow"));
    public final ColorSetting color = new ColorSetting(this, "Particle color", -6862849).setVisible(() -> this.colorMode.is("Custom"));
    public final SliderSetting amount = new SliderSetting(this, "Amount", 20.0F, 1.0F, 30.0F, 1.0F);
    public final SliderSetting speed = new SliderSetting(this, "Speed", 3.0F, 1.0F, 10.0F, 0.5F);
    public final SliderSetting lifetime = new SliderSetting(this, "Lifetime", 3.0F, 0.5F, 5.0F, 0.25F);
    public final SliderSetting size = new SliderSetting(this, "Size", 1.0F, 0.2F, 3.0F, 0.05F);
    private static final Identifier STAR_TEXTURE = Identifier.of("client", "textures/particles/star.png");
    private static final Identifier GLOW_TEXTURE = Identifier.of("client", "textures/particles/glow.png");
    private static final Identifier HEART_TEXTURE = Identifier.of("client", "textures/particles/heart.png");
    private static final Identifier DOLLAR_TEXTURE = Identifier.of("client", "textures/particles/dollar.png");
    private static final Identifier SNOWFLAKE_TEXTURE = Identifier.of("client", "textures/particles/snowflake.png");
    private static final Identifier SPARKLE_TEXTURE = Identifier.of("client", "textures/particles/sparkle.png");
    private static final Identifier CIRCLE_TEXTURE = Identifier.of("client", "textures/particles/circle.png");
    private static final Identifier CLIENT_TEXTURE = Identifier.of("client", "textures/particles/client.png");
    private static final Identifier PUMPKIN_TEXTURE = Identifier.of("client", "textures/particles/pumpkin.png");
    private static final Identifier[] PARTICLE_TEXTURES = new Identifier[]{
        STAR_TEXTURE, GLOW_TEXTURE, HEART_TEXTURE, DOLLAR_TEXTURE, SNOWFLAKE_TEXTURE, SPARKLE_TEXTURE, CIRCLE_TEXTURE, CLIENT_TEXTURE, PUMPKIN_TEXTURE
    };
    private static final int MAX_PARTICLES = 500;
    private final List<Particle> particles = new ArrayList<>();
    private final BufferAllocator bufferAllocator = new BufferAllocator(32768);
    private final Random random = new Random();
    private long lastFrameNanos = System.nanoTime();

    public static JumpParticles get() {
        return Instance.get(JumpParticles.class);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.particles.clear();
        this.lastFrameNanos = System.nanoTime();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.particles.clear();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.particles.clear();
    }

    @EventHandler
    public void onJump(EventJump event) {
        if (mc.player != null && mc.world != null) {
            this.spawnBurst();
        }
    }

    private Identifier pickTexture() {
        return switch (this.texture.getValue()) {
            case "Random" -> PARTICLE_TEXTURES[this.random.nextInt(PARTICLE_TEXTURES.length)];
            case "Sparkle" -> SPARKLE_TEXTURE;
            case "Glow" -> GLOW_TEXTURE;
            case "Heart" -> HEART_TEXTURE;
            case "Pumpkin" -> PUMPKIN_TEXTURE;
            case "Snowflake" -> SNOWFLAKE_TEXTURE;
            case "Circle" -> CIRCLE_TEXTURE;
            case "Client" -> CLIENT_TEXTURE;
            case "Dollar" -> DOLLAR_TEXTURE;
            default -> STAR_TEXTURE;
        };
    }

    private void spawnBurst() {
        Vec3d vec = mc.player.getEntityPos().add(0.0, 0.08, 0.0);
        int intValue = this.amount.getValue().intValue();

        while (this.particles.size() + intValue > MAX_PARTICLES && !this.particles.isEmpty()) {
            this.particles.remove(0);
        }

        long life = (long)(this.lifetime.getValue() * 1000.0F);
        float f = 0.22F * this.size.getValue();

        for (int i = 0; i < intValue; i++) {
            double d = this.random.nextDouble() * Math.PI * 2.0;
            double d2 = (0.018 + this.random.nextDouble() * 0.035) * this.speed.getValue().floatValue();
            Vec3d pos = vec.add(
                (this.random.nextDouble() - 0.5) * 0.5, this.random.nextDouble() * 0.18, (this.random.nextDouble() - 0.5) * 0.5
            );
            this.particles
                .add(
                    new Particle(
                        pos,
                        Math.cos(d) * d2,
                        0.035 + this.random.nextDouble() * 0.055,
                        Math.sin(d) * d2,
                        System.currentTimeMillis(),
                        life,
                        f * (0.8F + this.random.nextFloat() * 0.4F),
                        vec.y,
                        this.pickTexture()
                    )
                );
        }
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (mc.player != null && mc.world != null) {
            long nanoTime = System.nanoTime();
            float f = Math.min((float)(nanoTime - this.lastFrameNanos) / 1.0E9F, 0.05F);
            this.lastFrameNanos = nanoTime;
            boolean flag = this.physics.is("Bounce");
            long currentTimeMillis = System.currentTimeMillis();
            double d = Math.pow(0.985, f * 60.0);
            double d2 = f * 20.0;
            Iterator<Particle> iterator = this.particles.iterator();

            while (iterator.hasNext()) {
                Particle particle = iterator.next();
                if (currentTimeMillis - particle.born >= particle.life) {
                    iterator.remove();
                } else {
                    if (flag) {
                        particle.vy -= 0.18 * f;
                    } else {
                        particle.vx *= d;
                        particle.vy *= d;
                        particle.vz *= d;
                    }

                    double x = particle.pos.x + particle.vx * d2;
                    double y = particle.pos.y + particle.vy * d2;
                    double z = particle.pos.z + particle.vz * d2;
                    if (flag && y < particle.floorY) {
                        particle.pos = new Vec3d(x, particle.floorY, z);
                        particle.vx *= 0.72;
                        particle.vy = Math.abs(particle.vy) * 0.55;
                        particle.vz *= 0.72;
                    } else {
                        particle.pos = new Vec3d(x, y, z);
                    }
                }
            }

            if (!this.particles.isEmpty()) {
                int color = this.color.getValue();
                int i3 = switch (this.colorMode.getValue()) {
                    case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
                    case "Custom" -> color;
                    default -> ThemeProvider.getVisualColor();
                };
                Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
                Matrix4f positionMatrix = event.getMatrixStack().peek().getPositionMatrix();
                Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);

                for (Particle particle2 : this.particles) {
                    float f2 = Math.min(1.0F, (float)(currentTimeMillis - particle2.born) / (float)particle2.life);
                    float f3 = 1.0F - f2;
                    if (!(f3 <= 0.02F)) {
                        int argb = i3 & 16777215 | (int)(f3 * 255.0F) << 24;
                        BillboardEffects.draw(
                            immediate, positionMatrix, particle2.texture, mc.gameRenderer.getCamera(), cameraPos, particle2.pos, particle2.size, f2 * 180.0F, argb
                        );
                    }
                }

                immediate.draw();
            }
        } else {
            this.particles.clear();
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class Particle {
        Vec3d pos;
        double vx;
        double vy;
        double vz;
        final long born;
        final long life;
        final float size;
        final double floorY;
        final Identifier texture;

        Particle(Vec3d pos, double vx, double vy, double vz, long born, long life, float size2, double floorY, Identifier texture) {
            this.pos = pos;
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
            this.born = born;
            this.life = life;
            this.size = size2;
            this.floorY = floorY;
            this.texture = texture;
        }
    }
}
