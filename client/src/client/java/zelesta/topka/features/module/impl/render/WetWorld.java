package zelesta.topka.features.module.impl.render;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;
import net.minecraft.world.attribute.EnvironmentAttributeInterpolator;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventJump;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.render.GlassRipplePipeline;
import zelesta.topka.other.utils.render.shader.WetWorldPipeline;

@ModuleInfo(
    name = "Wet World",
    desc = "Wet block reflections",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class WetWorld extends Module {
    private static final int DEFAULT_WAVE_TINT = 10277862;
    private static final float DEFAULT_WAVE_TINT_AMOUNT = 0.18F;
    private static final float WAVE_BLUR_PX = 6.0F;
    private static final float WAVE_CHROMATIC = 0.6F;
    private static final int LANDING_ANIMATION_OFFSET = 3;
    private static final int TAKEOFF_ANIMATION = 0;
    private static final double WALK_STEP_DISTANCE = 0.85;
    private static final double SPRINT_STEP_DISTANCE = 1.15;
    private static final double FOOT_SIDE_OFFSET = 0.17;
    private static final double STEP_REFERENCE_SPEED = 0.22;
    private static final double LANDING_REFERENCE_SPEED = 0.5;
    private static WetWorld instance;
    private static final double CAMERA_WRAP = 1024.0;
    private static final double RIPPLE_CLOCK_WRAP = 120.0;
    private final WetWorldPipeline.FrameParams frameParams = new WetWorldPipeline.FrameParams();
    private double rippleClock;
    private long lastFrameNanos;
    private float smoothedSkyExposure = -1.0F;
    public final ModeSetting quality = new ModeSetting(this, "Quality", "High", "Low", "Medium", "Ultra");
    public final SliderSetting wetness = new SliderSetting(this, "Wetness", 1.0F, 0.2F, 3.0F, 0.05F);
    public final SliderSetting reflectionStrength = new SliderSetting(this, "Reflection Strength", 0.75F, 0.1F, 1.5F, 0.05F);
    public final SliderSetting darkening = new SliderSetting(this, "Wet Darkening", 0.3F, 0.0F, 0.8F, 0.05F);
    public final SliderSetting puddles = new SliderSetting(this, "Puddles", 0.5F, 0.0F, 1.0F, 0.05F);
    public final BooleanSetting ripples = new BooleanSetting(this, "Ripples", true);
    public final SliderSetting rippleSpeed = new SliderSetting(this, "Ripple Speed", 1.0F, 0.1F, 3.0F, 0.1F)
        .setVisible(() -> this.ripples.getValue());
    public final BooleanSetting rainOnly = new BooleanSetting(this, "Rain Only", false);
    public final BooleanSetting walkAnimation = new BooleanSetting(this, "Walk animation", true);
    public final ModeSetting walkStyle = new ModeSetting(this, "Walk style", "Ripple", "Swell", "Puddle")
        .setVisible(() -> this.walkAnimation.getValue());
    public final SliderSetting stepSize = new SliderSetting(this, "Step size", 1.6F, 0.5F, 5.0F, 0.1F)
        .setVisible(() -> this.walkAnimation.getValue());
    public final SliderSetting stepHeight = new SliderSetting(this, "Step height", 0.12F, 0.02F, 0.5F, 0.01F)
        .setVisible(() -> this.walkAnimation.getValue());
    public final BooleanSetting jumpAnimation = new BooleanSetting(this, "Jump animation", true);
    public final ModeSetting jumpStyle = new ModeSetting(this, "Jump style", "Splash", "Wave", "Burst")
        .setVisible(() -> this.jumpAnimation.getValue());
    public final SliderSetting splashSize = new SliderSetting(this, "Splash size", 3.5F, 1.0F, 10.0F, 0.25F)
        .setVisible(() -> this.jumpAnimation.getValue());
    public final SliderSetting splashHeight = new SliderSetting(this, "Splash height", 0.35F, 0.05F, 1.2F, 0.05F)
        .setVisible(() -> this.jumpAnimation.getValue());
    public final SliderSetting droplets = new SliderSetting(this, "Droplets", 14.0F, 0.0F, 24.0F, 1.0F)
        .setVisible(() -> this.jumpAnimation.getValue() || this.walkStyle.is("Puddle"));
    public final SliderSetting waveRefraction = new SliderSetting(this, "Wave refraction", 1.0F, 0.0F, 3.0F, 0.05F)
        .setVisible(this::hasMovementRipples);
    public final ModeSetting waveTint = new ModeSetting(this, "Wave tint", "Normal", "Custom").setVisible(this::hasMovementRipples);
    public final ColorSetting waveColor = new ColorSetting(this, "Wave color", -11552513).setVisible(() -> this.waveTint.is("Custom"));
    public final SliderSetting waveTintAmount = new SliderSetting(this, "Wave tint amount", 0.35F, 0.05F, 1.0F, 0.05F)
        .setVisible(() -> this.waveTint.is("Custom"));
    private final List<Particle> activeRipples = new ArrayList<>();
    private Vec3d lastPos;
    private double stepDistance;
    private boolean leftFoot;
    private boolean wasOnGround = true;
    private double lastVerticalVelocity;

    public WetWorld() {
        instance = this;
    }

    public static WetWorld getInstance() {
        return instance;
    }

    private boolean hasMovementRipples() {
        return this.walkAnimation.getValue() || this.jumpAnimation.getValue();
    }

    private boolean isRainConditionMet(float tickProgress) {
        return !this.rainOnly.getValue() || mc.world.getRainGradient(tickProgress) > 0.01F;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.resetRipples();
        this.smoothedSkyExposure = -1.0F;
        WetWorldPipeline.releaseTextures();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.smoothedSkyExposure = -1.0F;
        this.resetRipples();
    }

    private void resetRipples() {
        this.activeRipples.clear();
        this.lastPos = null;
        this.stepDistance = 0.0;
        this.wasOnGround = true;
        this.lastVerticalVelocity = 0.0;
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player != null && mc.world != null) {
            boolean wasOnGround = mc.player.isOnGround() && !mc.player.isTouchingWater() && !mc.player.isInLava();
            Vec3d entityPos = mc.player.getEntityPos();
            if (this.isRainConditionMet(1.0F)) {
                if (this.walkAnimation.getValue() && wasOnGround && this.wasOnGround && this.lastPos != null) {
                    this.trackFootsteps(entityPos);
                }

                if (this.jumpAnimation.getValue() && wasOnGround && !this.wasOnGround) {
                    float f = (float)MathHelper.clamp(-this.lastVerticalVelocity / LANDING_REFERENCE_SPEED, 0.35, 1.8);
                    this.addRipple(
                        entityPos,
                        this.splashSize.getValue() * (0.75F + 0.25F * f),
                        this.splashHeight.getValue() * f,
                        3 + this.jumpStyle.getIndex(),
                        1.7F + 0.15F * this.splashSize.getValue()
                    );
                }
            }

            this.lastVerticalVelocity = mc.player.getVelocity().y;
            this.wasOnGround = wasOnGround;
            this.lastPos = entityPos;
        }
    }

    private void trackFootsteps(Vec3d vec) {
        double d = vec.x - this.lastPos.x;
        double d2 = vec.z - this.lastPos.z;
        double d3 = Math.sqrt(d * d + d2 * d2);
        if (!(d3 < 0.01)) {
            this.stepDistance += d3;
            if (!(this.stepDistance < (mc.player.isSprinting() ? SPRINT_STEP_DISTANCE : WALK_STEP_DISTANCE))) {
                this.stepDistance = 0.0;
                this.leftFoot = !this.leftFoot;
                double d4 = this.leftFoot ? FOOT_SIDE_OFFSET : -0.17;
                Vec3d pos = new Vec3d(vec.x - d2 / d3 * d4, vec.y, vec.z + d / d3 * d4);
                float f = (float)MathHelper.clamp(d3 / STEP_REFERENCE_SPEED, 0.45, 1.4) * (mc.player.isSneaking() ? 0.5F : 1.0F);
                this.addRipple(
                    pos,
                    this.stepSize.getValue() * (0.7F + 0.3F * f),
                    this.stepHeight.getValue() * f,
                    this.walkStyle.getIndex(),
                    1.3F + 0.12F * this.stepSize.getValue()
                );
            }
        }
    }

    @EventHandler
    public void onJump(EventJump event) {
        if (mc.player != null && mc.world != null && this.jumpAnimation.getValue() && this.isRainConditionMet(1.0F)) {
            this.addRipple(mc.player.getEntityPos(), this.splashSize.getValue() * 0.45F, this.splashHeight.getValue() * 0.3F, 0, 1.3F);
        }
    }

    private void addRipple(Vec3d pos, float radius, float amplitude, int animation, float f) {
        if (this.activeRipples.size() >= 16) {
            this.activeRipples.remove(0);
        }

        this.activeRipples.add(new Particle(pos, System.currentTimeMillis(), radius, amplitude, animation, (long)(f * 1000.0F)));
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (mc.player != null && mc.world != null) {
            long currentTimeMillis = System.currentTimeMillis();
            this.activeRipples.removeIf(particle -> currentTimeMillis - particle.startMs() > particle.lifeMs());
            if (!this.activeRipples.isEmpty() && this.isRainConditionMet(event.getTickDelta())) {
                Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
                List<GlassRipplePipeline.Bubble> spot2s = new ArrayList<>(this.activeRipples.size());

                for (Particle activeRipple : this.activeRipples) {
                    float ageSeconds = (float)(currentTimeMillis - activeRipple.startMs()) / 1000.0F;
                    float f2 = (float)(currentTimeMillis - activeRipple.startMs()) / (float)activeRipple.lifeMs();
                    float fade = (float)Math.pow(1.0F - f2, 1.3) * Math.min(1.0F, ageSeconds * 20.0F);
                    spot2s.add(GlassRipplePipeline.splash(activeRipple.pos(), cameraPos, activeRipple.radius(), ageSeconds, activeRipple.amplitude(), activeRipple.animation(), fade));
                }

                boolean flag3 = this.waveTint.is("Custom");
                GlassRipplePipeline.BubbleLook data = new GlassRipplePipeline.BubbleLook(
                    this.waveRefraction.getValue(),
                    WAVE_BLUR_PX,
                    flag3 ? this.waveColor.getValue() : DEFAULT_WAVE_TINT,
                    flag3 ? this.waveTintAmount.getValue() : DEFAULT_WAVE_TINT_AMOUNT,
                    0.6F,
                    this.droplets.getValue().intValue()
                );
                GlassRipplePipeline.renderWater(spot2s, data, event.getMatrixStack().peek().getPositionMatrix(), event.getProjectionMatrix());
            }
        }
    }

    public int getQualityIndex() {
        if (this.quality.is("Low")) {
            return 0;
        } else if (this.quality.is("Medium")) {
            return 1;
        } else if (this.quality.is("High")) {
            return 2;
        } else {
            return this.quality.is("Ultra") ? 3 : 2;
        }
    }

    public void renderWetWorld(Matrix4f matrix4f, Vector4f vector4f, float tickProgress) {
        if (this.isEnabled() && mc.world != null && mc.player != null) {
            float f = MathHelper.clamp(mc.world.getRainGradient(tickProgress), 0.0F, 1.0F);
            if (!this.rainOnly.getValue() || !(f <= 0.01F)) {
                Camera camera = mc.gameRenderer.getCamera();
                if (camera.getSubmersionType() == CameraSubmersionType.NONE) {
                    float f2 = this.rainOnly.getValue() ? f : 1.0F;
                    float advanceRippleClock = this.advanceRippleClock();
                    this.frameParams.projection.set(matrix4f);
                    this.frameParams.inverseProjection.set(matrix4f).invert();
                    this.frameParams.viewRotation.rotation(camera.getRotation());
                    Vec3d cameraPos = camera.getCameraPos();
                    this.frameParams
                        .camera
                        .set(
                            (float)MathHelper.floorMod(cameraPos.x, 1024.0),
                            (float)cameraPos.y,
                            (float)MathHelper.floorMod(cameraPos.z, 1024.0),
                            this.smoothedSkyLight(camera, advanceRippleClock)
                        );
                    this.frameParams
                        .surface
                        .set(
                            this.reflectionStrength.getValue() * this.wetness.getValue() * 1.15F * f2,
                            MathHelper.clamp(this.darkening.getValue() * (0.4F + 0.6F * this.wetness.getValue()), 0.0F, 0.8F) * f2,
                            this.puddles.getValue(),
                            0.0F
                        );
                    this.frameParams.quality = WetWorldPipeline.Level.values()[this.getQualityIndex()];
                    this.frameParams.ripples = this.ripples.getValue();
                    this.updateFogUniforms(f);
                    this.updateSkyUniforms(camera, vector4f, f, tickProgress);
                    WetWorldPipeline.render(this.frameParams);
                }
            }
        }
    }

    private float advanceRippleClock() {
        long nanoTime = System.nanoTime();
        float f = this.lastFrameNanos == 0L ? 0.0F : Math.min((float)(nanoTime - this.lastFrameNanos) / 1.0E9F, 0.5F);
        this.lastFrameNanos = nanoTime;
        this.rippleClock = (this.rippleClock + f * this.rippleSpeed.getValue()) % RIPPLE_CLOCK_WRAP;
        return f;
    }

    private float smoothedSkyLight(Camera camera, float f) {
        float f2 = mc.world.getDimension().hasSkyLight() ? mc.world.getLightLevel(LightType.SKY, camera.getBlockPos()) / 15.0F : 0.0F;
        this.smoothedSkyExposure = this.smoothedSkyExposure < 0.0F ? f2 : this.smoothedSkyExposure + (f2 - this.smoothedSkyExposure) * (1.0F - (float)Math.exp(-3.0F * f));
        return this.smoothedSkyExposure;
    }

    private void updateFogUniforms(float f) {
        CustomFog customFog = CustomFog.get();
        float f2 = mc.options.getClampedViewDistance() * 16.0F;
        float f3 = f2 * 0.75F;
        if (customFog != null && customFog.paintsVanilla()) {
            float distance = customFog.distance.getValue();
            f2 = Math.min(f2, Math.max(4.0F, distance));
            f3 = Math.min(customFog.fogStart(f2, distance), f2 - 1.0F);
        }

        this.frameParams.fog.set(f3, f2, f, (float)this.rippleClock);
    }

    private void updateSkyUniforms(Camera camera, Vector4f vector4f, float f, float tickProgress) {
        EnvironmentAttributeInterpolator environmentAttributeInterpolator = camera.getEnvironmentAttributeInterpolator();
        this.frameParams.horizon.set(vector4f.x, vector4f.y, vector4f.z, 0.0F);
        if (ShaderSky.replacesVanilla()) {
            this.frameParams.zenith.set(this.frameParams.horizon).mul(0.85F);
        } else {
            int i = environmentAttributeInterpolator.get(EnvironmentAttributes.SKY_COLOR_VISUAL, tickProgress);
            this.frameParams.zenith.set((i >> 16 & 0xFF) / 255.0F, (i >> 8 & 0xFF) / 255.0F, (i & 0xFF) / 255.0F, 0.0F);
            CustomFog customFog = CustomFog.get();
            if (customFog != null && customFog.paintsVanilla() && customFog.affectSky.getValue()) {
                this.frameParams.zenith.lerp(this.frameParams.horizon, customFog.domeZenith());
            }
        }

        float value4 = environmentAttributeInterpolator.get(EnvironmentAttributes.SUN_ANGLE_VISUAL, tickProgress) * (float) (Math.PI / 180.0);
        float f2 = MathHelper.cos(value4);
        float f3 = f2 < 0.0F ? -1.0F : 1.0F;
        float f4 = MathHelper.clamp(Math.abs(f2) * 5.0F, 0.0F, 1.0F) * (1.0F - 0.85F * f) * this.smoothedSkyExposure;
        this.frameParams.sunDirection.set(-MathHelper.sin(value4) * f3, f2 * f3, 0.0F, f2 < 0.0F ? f4 * 0.45F : f4);
        if (f2 < 0.0F) {
            this.frameParams.sunColor.set(0.62F, 0.74F, 1.0F, 0.0F);
        } else {
            float delta = 1.0F - MathHelper.clamp(f2 * 2.2F, 0.0F, 1.0F);
            this.frameParams.sunColor.set(1.0F, MathHelper.lerp(delta, 0.96F, 0.66F), MathHelper.lerp(delta, 0.88F, 0.36F), 0.0F);
        }
    }

    @Environment(EnvType.CLIENT)
    private record Particle(Vec3d pos, long startMs, float radius, float amplitude, int animation, long lifeMs) {
    }
}
