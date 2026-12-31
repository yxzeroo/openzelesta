package zelesta.topka.features.module.impl.render;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap.Type;
import org.joml.Matrix4f;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.render.BillboardEffects;
import zelesta.topka.other.utils.render.GlassRipplePipeline;

@ModuleInfo(
    name = "Raindrops",
    desc = "Volumetric rain FX",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class Raindrops extends Module {
    public final SliderSetting maxDrops = new SliderSetting(this, "Max drops", 100.0F, 10.0F, 500.0F, 5.0F);
    public final SliderSetting spawnRate = new SliderSetting(this, "Spawn rate", 10.0F, 1.0F, 60.0F, 1.0F);
    public final SliderSetting range = new SliderSetting(this, "Range", 48.0F, 8.0F, 160.0F, 1.0F);
    public final ModeSetting preset = new ModeSetting(this, "Preset", "Rain", "Drizzle", "Rain", "Downpour", "Storm");
    public final SliderSetting altitude = new SliderSetting(this, "Altitude", 24.0F, 6.0F, 60.0F, 1.0F);
    public final SliderSetting dropSize = new SliderSetting(this, "Drop size", 1.0F, 0.3F, 2.5F, 0.1F);
    public final SliderSetting fallSpeed = new SliderSetting(this, "Fall speed", 1.0F, 0.3F, 2.5F, 0.1F);
    public final SliderSetting wind = new SliderSetting(this, "Wind", 1.0F, 0.0F, 3.0F, 0.1F);
    public final SliderSetting opacity = new SliderSetting(this, "Opacity", 1.0F, 0.1F, 2.0F, 0.05F);
    public final BooleanSetting splashes = new BooleanSetting(this, "Splashes", true);
    public final BooleanSetting splashDroplets = new BooleanSetting(this, "Splash droplets", true).setVisible(this.splashes::getValue);
    public final BooleanSetting glassSplash = new BooleanSetting(this, "Glass splash", true).setVisible(this.splashes::getValue);
    public final BooleanSetting groundMist = new BooleanSetting(this, "Ground mist", true);
    public final BooleanSetting lightning = new BooleanSetting(this, "Lightning", false);
    public final BooleanSetting skyCheck = new BooleanSetting(this, "Sky check", true);
    public final BooleanSetting rainOnly = new BooleanSetting(this, "Rain only", false);
    public final ModeSetting colorMode = new ModeSetting(this, "Color", "Theme", "Rainbow", "Realistic", "Custom");
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.colorMode.is("Rainbow"));
    public final ColorSetting customColor = new ColorSetting(this, "Custom color", -8406785).setVisible(() -> this.colorMode.is("Custom"));
    private static final Identifier DROP_TEXTURE = Identifier.of("client", "textures/particles/circle.png");
    private static final Identifier GLOW_TEXTURE = Identifier.of("client", "textures/particles/glow.png");
    private static final int INT_NEG_5719864 = -5719864;
    private static final long SPLASH_LIFETIME_MS = 380L;
    private static final float SPLASH_RADIUS = 0.3F;
    private static final float SPLASH_STRENGTH = 0.7F;
    private static final long FLASH_LIFETIME_MS = 320L;
    private static final int DROP_TRAIL_SEGMENTS = 5;
    private static final int MAX_DROPLETS = 600;
    private final List<Particle> drops = new ArrayList<>();
    private final List<GlassSplash> glassSplashes = new ArrayList<>();
    private final List<Droplet> droplets = new ArrayList<>();
    private final List<MistPuff> mistPuffs = new ArrayList<>();
    private final List<LightningFlash> lightningFlashes = new ArrayList<>();
    private final BufferAllocator bufferAllocator = new BufferAllocator(65536);
    private long lastSpawnTime;
    private long lastFrameTime;
    private float animationSeconds;
    private float flashIntensity;
    private float lightningCooldown = 9.0F;

    public static Raindrops get() {
        return Instance.get(Raindrops.class);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.lastFrameTime = System.currentTimeMillis();
        this.lastSpawnTime = this.lastFrameTime;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.reset();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.reset();
    }

    private void reset() {
        this.drops.clear();
        this.glassSplashes.clear();
        this.droplets.clear();
        this.mistPuffs.clear();
        this.lightningFlashes.clear();
        this.flashIntensity = 0.0F;
    }

    private float densityMultiplier() {
        switch (this.preset.getValue()) {
            case "Drizzle":
                return 0.45F;
            case "Storm":
                return 2.8F;
            case "Downpour":
                return 1.9F;
        }

        return 1.0F;
    }

    private float windMultiplier() {
        switch (this.preset.getValue()) {
            case "Drizzle":
                return 0.5F;
            case "Storm":
                return 2.4F;
            case "Downpour":
                return 1.35F;
        }

        return 1.0F;
    }

    private float fallSpeedMultiplier() {
        switch (this.preset.getValue()) {
            case "Drizzle":
                return 0.55F;
            case "Storm":
                return 1.5F;
            case "Downpour":
                return 1.25F;
        }

        return 1.0F;
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (mc.player != null && mc.world != null) {
            long currentTimeMillis = System.currentTimeMillis();
            float f = MathHelper.clamp((float)(currentTimeMillis - this.lastFrameTime) / 1000.0F, 0.0F, 0.1F);
            this.lastFrameTime = currentTimeMillis;
            this.animationSeconds += f;
            boolean flag = mc.world.getRainGradient(event.getTickDelta()) > 0.01F;
            if (!this.rainOnly.getValue() || flag) {
                this.spawnDrops(currentTimeMillis);
            } else if (!this.drops.isEmpty() || !this.droplets.isEmpty() || !this.mistPuffs.isEmpty()) {
                this.drops.clear();
                this.droplets.clear();
                this.mistPuffs.clear();
            }

            this.updateLightning(currentTimeMillis, f);
            this.updateMist(currentTimeMillis, f);
            float f2 = this.opacity.getValue() * MathHelper.clamp(1.0F + this.flashIntensity * 0.95F, 0.0F, 1.75F);
            Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
            Matrix4f positionMatrix = event.getMatrixStack().peek().getPositionMatrix();
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            this.drawMist(immediate, positionMatrix, cameraPos, currentTimeMillis);
            this.updateDrops(immediate, positionMatrix, cameraPos, currentTimeMillis, f, this.animationSeconds, f2);
            this.updateDroplets(immediate, positionMatrix, cameraPos, currentTimeMillis, f);
            this.drawLightningFlashes(immediate, positionMatrix, cameraPos, currentTimeMillis);
            immediate.draw();
            this.drawGlassSplashes(event, cameraPos, currentTimeMillis);
        } else {
            this.reset();
        }
    }

    private void spawnDrops(long lastSpawnTime) {
        float f = this.spawnRate.getValue() * this.densityMultiplier();
        float f2 = 1000.0F / Math.max(1.0F, f);
        float altitude = this.altitude.getValue();

        while ((float)(lastSpawnTime - this.lastSpawnTime) >= f2 && this.drops.size() < this.maxDrops.getValue().intValue()) {
            double x = mc.player.getX() + (Math.random() - 0.5) * 2.0 * this.range.getValue().floatValue();
            double z = mc.player.getZ() + (Math.random() - 0.5) * 2.0 * this.range.getValue().floatValue();
            double y = mc.player.getY() + altitude * (0.75 + Math.random() * 0.25);
            this.lastSpawnTime += (long)f2;
            if (!this.skyCheck.getValue() || mc.world.isSkyVisible(BlockPos.ofFloored(x, y, z))) {
                float f4 = (0.08F + (float)Math.random() * 0.1F) * this.dropSize.getValue();
                float mass = (0.6F + (float)Math.random() * 0.8F) * this.fallSpeedMultiplier();
                float f6 = (30.0F + f4 * 200.0F) * this.fallSpeed.getValue() * mass;
                this.drops
                    .add(
                        new Particle(
                            new Vec3d(x, y, z),
                            f6,
                            f4,
                            mass,
                            (float)Math.random() * 62.8F,
                            0.6F + (float)Math.random() * 0.4F,
                            this.dropColor(this.drops.size() * 24)
                        )
                    );
            }
        }

        if (lastSpawnTime - this.lastSpawnTime > 5000L) {
            this.lastSpawnTime = lastSpawnTime;
        }
    }

    private void updateLightning(long l, float f) {
        if (this.lightning.getValue()) {
            this.flashIntensity = Math.max(0.0F, this.flashIntensity - f * 3.4F);
            this.lightningCooldown -= f;
            if (this.lightningCooldown <= 0.0F) {
                this.flashIntensity = 0.65F + (float)Math.random() * 0.6F;
                this.lightningCooldown = 6.0F + (float)Math.random() * 10.0F;
                this.lightningFlashes
                    .add(
                        new LightningFlash(
                            new Vec3d(
                                mc.player.getX() + (Math.random() - 0.5) * this.range.getValue().floatValue(),
                                mc.player.getY() + this.altitude.getValue().floatValue() + 8.0 + Math.random() * 10.0,
                                mc.player.getZ() + (Math.random() - 0.5) * this.range.getValue().floatValue()
                            ),
                            8.0F + (float)Math.random() * 8.0F
                        )
                    );
            }
        } else {
            this.flashIntensity = 0.0F;
        }

        this.lightningFlashes.removeIf(particle -> l - particle.born > FLASH_LIFETIME_MS);
    }

    private void updateMist(long l, float f) {
        if (!this.groundMist.getValue()) {
            this.mistPuffs.clear();
        } else {
            float f2 = this.wind.getValue() * this.windMultiplier();
            Iterator<MistPuff> iterator = this.mistPuffs.iterator();

            while (iterator.hasNext()) {
                MistPuff particle = iterator.next();
                if (l - particle.born > particle.life) {
                    iterator.remove();
                } else {
                    particle.pos = particle.pos.add(particle.vx * f, 0.0, particle.vz * f);
                }
            }

            int i = MathHelper.clamp((int)(8.0F * this.densityMultiplier()), 4, 40);

            while (this.mistPuffs.size() < i) {
                double d = Math.random() * Math.PI * 2.0;
                double d2 = Math.sqrt(Math.random()) * this.range.getValue().floatValue() * 0.85;
                double value = mc.player.getX() + Math.cos(d) * d2;
                double value2 = mc.player.getZ() + Math.sin(d) * d2;
                int topY = mc.world.getTopY(Type.MOTION_BLOCKING, MathHelper.floor(value), MathHelper.floor(value2));
                this.mistPuffs
                    .add(
                        new MistPuff(
                            new Vec3d(value, topY + 0.05 + Math.random() * 0.9, value2),
                            (float)(Math.random() - 0.5) * 0.7F * f2,
                            (float)(Math.random() - 0.5) * 0.7F * f2,
                            2.2F + (float)Math.random() * 3.4F,
                            (long)(2400.0 + Math.random() * 3100.0)
                        )
                    );
            }
        }
    }

    private void drawMist(Immediate immediate, Matrix4f matrix4f, Vec3d vec, long l) {
        if (!this.mistPuffs.isEmpty()) {
            for (MistPuff mistPuff : this.mistPuffs) {
                float f = (float)(l - mistPuff.born) / (float)mistPuff.life;
                int i = (int)(MathHelper.sin(f * (float) Math.PI) * 0.055F * this.opacity.getValue() * 255.0F);
                if (i > 1) {
                    int dropColor = this.dropColor((int)((mistPuff.pos.x + mistPuff.pos.z) * 4.0) & 0xFF);
                    BillboardEffects.draw(
                        immediate,
                        matrix4f,
                        DROP_TEXTURE,
                        mc.gameRenderer.getCamera(),
                        vec,
                        mistPuff.pos,
                        mistPuff.size,
                        0.0F,
                        ColorUtil.replAlpha(dropColor, i)
                    );
                }
            }
        }
    }

    private void updateDrops(Immediate immediate, Matrix4f matrix4f, Vec3d vec, long l, float f, float f2, float f3) {
        float f4 = this.wind.getValue() * this.windMultiplier();
        Iterator<Particle> iterator = this.drops.iterator();

        while (iterator.hasNext()) {
            Particle particle = iterator.next();
            double d = 0.65 + 0.35 * Math.sin(f2 * 0.55 + particle.phase * 0.15) + 0.18 * Math.sin(f2 * 1.7 + particle.phase);
            double d2 = f4 * 3.1 * d;
            double d3 = f4 * 1.7 * Math.sin(f2 * 0.31 + particle.phase * 0.05) * d;
            particle.vx = particle.vx + (float)((d2 - particle.vx) * Math.min(1.0, f * 3.2));
            particle.vz = particle.vz + (float)((d3 - particle.vz) * Math.min(1.0, f * 3.2));
            Vec3d pos = particle.pos.add(particle.vx * f, -particle.vy * f, particle.vz * f);
            BlockPos pos2 = BlockPos.ofFloored(pos.x, pos.y, pos.z);
            if (!mc.world.isChunkLoaded(pos2)) {
                particle.pos = pos;
            } else if (!mc.world.isOutOfHeightLimit(pos2) && !mc.world.getBlockState(pos2).isReplaceable()) {
                if (this.splashes.getValue()) {
                    this.spawnSplash(new Vec3d(pos.x, pos.y + 0.02, pos.z), particle);
                }

                iterator.remove();
            } else if (pos.y < mc.player.getY() - 40.0) {
                iterator.remove();
            } else {
                particle.pos = pos;
                int argb = ColorUtil.replAlpha(particle.color, MathHelper.clamp((int)(185.0F * f3 * particle.brightness), 0, 230));
                Vec3d vec2 = new Vec3d(particle.vx, -particle.vy, particle.vz);
                Vec3d vec3 = vec2.lengthSquared() > 1.0E-4 ? vec2.normalize().multiply(-(0.1 + particle.size * 0.6)) : Vec3d.ZERO;

                for (int j = 0; j < DROP_TRAIL_SEGMENTS; j++) {
                    float f5 = particle.size * (1.0F - j / 5.0F);
                    Vec3d vec4 = particle.pos.add(vec3.multiply(j));
                    BillboardEffects.draw(immediate, matrix4f, DROP_TEXTURE, mc.gameRenderer.getCamera(), vec, vec4, f5, 0.0F, argb);
                }
            }
        }
    }

    private void spawnSplash(Vec3d pos, Particle particle) {
        if (this.glassSplash.getValue()) {
            if (this.glassSplashes.size() >= 16) {
                this.glassSplashes.remove(0);
            }

            this.glassSplashes.add(new GlassSplash(pos));
        }

        if (this.splashDroplets.getValue() && this.droplets.size() < MAX_DROPLETS) {
            int i = 3 + (Math.random() < 0.5 ? 1 : 0);

            for (int j = 0; j < i; j++) {
                double d = Math.random() * Math.PI * 2.0;
                double d2 = (1.1 + Math.random() * 1.5) * particle.mass;
                this.droplets
                    .add(
                        new Droplet(
                            pos.add(0.0, 0.02, 0.0),
                            new Vec3d(
                                Math.cos(d) * d2 * 0.45 + particle.vx * 0.08,
                                1.9 + Math.random() * 2.2,
                                Math.sin(d) * d2 * 0.45 + particle.vz * 0.08
                            ),
                            (long)(280.0 + Math.random() * 220.0)
                        )
                    );
            }
        }
    }

    private void updateDroplets(Immediate immediate, Matrix4f matrix4f, Vec3d vec, long l, float f) {
        Iterator<Droplet> iterator = this.droplets.iterator();

        while (iterator.hasNext()) {
            Droplet particle = iterator.next();
            float f2 = (float)(l - particle.born) / (float)particle.life;
            if (f2 >= 1.0F) {
                iterator.remove();
            } else {
                particle.pos = particle.pos.add(particle.vel.x * f, particle.vel.y * f, particle.vel.z * f);
                particle.vel = particle.vel.add(0.0, -12.1 * f, 0.0);
                int dropColor = this.dropColor((int)((particle.pos.x + particle.pos.z) * 4.0) & 0xFF);
                BillboardEffects.draw(
                    immediate,
                    matrix4f,
                    DROP_TEXTURE,
                    mc.gameRenderer.getCamera(),
                    vec,
                    particle.pos,
                    0.05F * this.dropSize.getValue() + 0.02F,
                    0.0F,
                    ColorUtil.replAlpha(dropColor, (int)((1.0F - f2) * 140.0F * this.opacity.getValue()))
                );
            }
        }
    }

    private void drawGlassSplashes(EventRender3D event, Vec3d vec, long l) {
        this.glassSplashes.removeIf(particle -> l - particle.born > SPLASH_LIFETIME_MS);
        if (!this.glassSplashes.isEmpty()) {
            List<GlassRipplePipeline.Ripple> spots = new ArrayList<>(this.glassSplashes.size());

            for (GlassSplash glassSplash : this.glassSplashes) {
                long l2 = l - glassSplash.born;
                spots.add(GlassRipplePipeline.groundRipple(glassSplash.pos, vec, 0.3F, (float)l2 / 380.0F, (float)l2 / 1000.0F));
            }

            GlassRipplePipeline.Look data = new GlassRipplePipeline.Look(0, 0.7F, 0.0F, this.dropColor(0), 0.0F);
            GlassRipplePipeline.renderWorld(spots, data, event.getMatrixStack().peek().getPositionMatrix(), event.getProjectionMatrix());
        }
    }

    private void drawLightningFlashes(Immediate immediate, Matrix4f matrix4f, Vec3d vec, long l) {
        if (!this.lightningFlashes.isEmpty()) {
            for (LightningFlash lightningFlash : this.lightningFlashes) {
                float f = (float)(l - lightningFlash.born) / 320.0F;
                int i = (int)((1.0F - f) * this.flashIntensity * 130.0F);
                if (i > 1) {
                    BillboardEffects.draw(
                        immediate,
                        matrix4f,
                        GLOW_TEXTURE,
                        mc.gameRenderer.getCamera(),
                        vec,
                        lightningFlash.pos,
                        lightningFlash.size * (1.0F - f * 0.4F),
                        0.0F,
                        ColorUtil.replAlpha(-3614465, i)
                    );
                }
            }
        }
    }

    private int dropColor(int i) {
        return switch (this.colorMode.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Realistic" -> -5719864;
            case "Custom" -> this.customColor.getValue();
            default -> ColorUtil.getClientColor1(i);
        };
    }

    @Environment(EnvType.CLIENT)
    private static final class Particle {
        Vec3d pos;
        float vx;
        float vz;
        final float vy;
        final float size;
        final float mass;
        final float phase;
        final float brightness;
        final int color;

        Particle(Vec3d pos, float vy, float size2, float mass, float phase, float brightness, int color) {
            this.pos = pos;
            this.vy = vy;
            this.size = size2;
            this.mass = mass;
            this.phase = phase;
            this.brightness = brightness;
            this.color = color;
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class MistPuff {
        Vec3d pos;
        final float vx;
        final float vz;
        final float size;
        final long born;
        final long life;

        MistPuff(Vec3d pos, float vx, float vz, float size2, long life) {
            this.pos = pos;
            this.vx = vx;
            this.vz = vz;
            this.size = size2;
            this.born = System.currentTimeMillis();
            this.life = life;
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class GlassSplash {
        final Vec3d pos;
        final long born;

        GlassSplash(Vec3d pos) {
            this.pos = pos;
            this.born = System.currentTimeMillis();
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class Droplet {
        Vec3d pos;
        Vec3d vel;
        final long born;
        final long life;

        Droplet(Vec3d pos, Vec3d vel, long life) {
            this.pos = pos;
            this.vel = vel;
            this.born = System.currentTimeMillis();
            this.life = life;
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class LightningFlash {
        final Vec3d pos;
        final float size;
        final long born;

        LightningFlash(Vec3d pos, float size2) {
            this.pos = pos;
            this.size = size2;
            this.born = System.currentTimeMillis();
        }
    }
}
