package zelesta.topka.features.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.Camera;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.theme.ThemeProvider;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.render.FogPostPipeline;

@ModuleInfo(
    name = "Custom Fog",
    desc = "Custom world fog",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class CustomFog extends Module {
    public final ModeSetting style = new ModeSetting(this, "Style", "Haze", "Blur", "Liquid").alias("Solid", "Haze");
    public final SliderSetting startDistance = new SliderSetting(this, "Start distance", 10.0F, 0.0F, 100.0F, 1.0F);
    public final SliderSetting distance = new SliderSetting(this, "Distance", 75.0F, 5.0F, 300.0F, 1.0F);
    public final SliderSetting blurStrength = new SliderSetting(this, "Blur strength", 8.0F, 1.0F, 20.0F, 1.0F).setVisible(this::post);
    public final SliderSetting tint = new SliderSetting(this, "Tint", 0.2F, 0.0F, 1.0F, 0.05F).setVisible(this::post);
    public final SliderSetting refraction = new SliderSetting(this, "Refraction", 1.0F, 0.0F, 3.0F, 0.05F).setVisible(this::liquid);
    public final SliderSetting liquidScale = new SliderSetting(this, "Liquid scale", 1.0F, 0.3F, 3.0F, 0.05F).setVisible(this::liquid);
    public final SliderSetting liquidFlow = new SliderSetting(this, "Liquid flow", 1.0F, 0.0F, 4.0F, 0.1F).setVisible(this::liquid);
    public final SliderSetting shine = new SliderSetting(this, "Shine", 0.6F, 0.0F, 2.0F, 0.05F).setVisible(this::liquid);
    public final BooleanSetting affectSky = new BooleanSetting(this, "Affect Sky", true);
    public final SliderSetting skyFog = new SliderSetting(this, "Sky fog", 0.5F, 0.0F, 1.0F, 0.05F).setVisible(this.affectSky::getValue);
    public final BooleanSetting followDaylight = new BooleanSetting(this, "Follow daylight", false);
    public final ModeSetting colorMode = new ModeSetting(this, "Color", "Theme", "Rainbow", "Custom");
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.colorMode.is("Rainbow"));
    public final ColorSetting fogColor = new ColorSetting(this, "Fog color", -8351489).setVisible(() -> this.colorMode.is("Custom"));
    public final ColorSetting fogColor2 = new ColorSetting(this, "Fog color 2", -4664065)
        .setVisible(() -> this.colorMode.is("Custom") && this.liquid());
    private static final long START_TIME_MS = System.currentTimeMillis();
    private final FogPostPipeline fogPostPipeline = new FogPostPipeline();
    private final float[] uniformValues = new float[44];
    private final Matrix4f cameraRotation = new Matrix4f();
    private final Vector4f lastFogColor = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
    private float daylight = 1.0F;

    public static CustomFog get() {
        return Instance.get(CustomFog.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.fogPostPipeline.reset();
    }

    public boolean haze() {
        return this.style.is("Haze");
    }

    public boolean liquid() {
        return this.style.is("Liquid");
    }

    public boolean post() {
        return !this.haze();
    }

    public boolean paintsVanilla() {
        return this.isEnabled() && this.haze();
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (this.post() && mc.world != null && mc.getFramebuffer() != null) {
            Camera camera = mc.gameRenderer.getCamera();
            if (camera.getSubmersionType() == CameraSubmersionType.NONE) {
                Framebuffer framebuffer = mc.getFramebuffer();
                Matrix4f projectionMatrix = event.getProjectionMatrix();
                this.cameraRotation.rotation(camera.getRotation()).get(this.uniformValues);
                float f = this.followDaylight.getValue() ? this.daylightFactor() : 1.0F;
                float f2 = Math.max(192.0F, (mc.options.getViewDistance().getValue() + 1) * 16.0F);
                float f3 = Math.min(this.startDistance.getValue(), this.distance.getValue() - 1.0F);
                this.uniformValues[16] = framebuffer.textureWidth;
                this.uniformValues[17] = framebuffer.textureHeight;
                this.uniformValues[18] = (float)((System.currentTimeMillis() - START_TIME_MS) % 3600000L) / 1000.0F;
                this.uniformValues[19] = this.liquid() ? 1.0F : 0.0F;
                this.uniformValues[20] = 1.0F / projectionMatrix.m00();
                this.uniformValues[21] = 1.0F / projectionMatrix.m11();
                this.uniformValues[22] = projectionMatrix.m22();
                this.uniformValues[23] = projectionMatrix.m32();
                this.uniformValues[24] = Math.max(0.0F, f3);
                this.uniformValues[25] = Math.max(f3 + 1.0F, this.distance.getValue());
                this.uniformValues[26] = 0.0F;
                this.uniformValues[27] = f2;
                this.uniformValues[28] = this.affectSky.getValue() ? this.skyFog.getValue() : 0.0F;
                this.uniformValues[29] = this.tint.getValue();
                this.uniformValues[30] = this.refraction.getValue();
                this.uniformValues[31] = this.shine.getValue();
                this.putColor(32, this.getResolvedFogColor(), f);
                this.uniformValues[35] = this.liquidFlow.getValue();
                this.putColor(36, this.getFogColor(), f);
                this.uniformValues[39] = this.liquidScale.getValue();
                this.uniformValues[40] = 0.35F;
                this.uniformValues[41] = 0.55F;
                this.fogPostPipeline.apply(framebuffer, this.uniformValues, this.blurStrength.getValue());
            }
        }
    }

    private float daylightFactor() {
        double d = mc.world.getTimeOfDay() % 24000L / 24000.0 * Math.PI * 2.0;
        return (float)Math.clamp(0.55 + 0.45 * Math.sin(d), 0.12, 1.0);
    }

    private void putColor(int i, int i2, float f) {
        this.uniformValues[i] = (i2 >> 16 & 0xFF) / 255.0F * f;
        this.uniformValues[i + 1] = (i2 >> 8 & 0xFF) / 255.0F * f;
        this.uniformValues[i + 2] = (i2 & 0xFF) / 255.0F * f;
    }

    public int getResolvedFogColor() {
        return switch (this.colorMode.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Custom" -> this.fogColor.getValue();
            default -> ThemeProvider.getVisualColor();
        };
    }

    private int getFogColor() {
        return switch (this.colorMode.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue(), 1500L);
            case "Custom" -> this.fogColor2.getValue();
            default -> ColorUtil.interpolateColor(ThemeProvider.getVisualColor(), -1, 0.45F);
        };
    }

    public boolean overridesColor() {
        return this.paintsVanilla();
    }

    public Vector4f lastFogColor() {
        return this.lastFogColor;
    }

    public Vector4f applyToVanilla(Vector4f vector4f) {
        int resolvedFogColor = this.getResolvedFogColor();
        float f = 0.299F * vector4f.x + 0.587F * vector4f.y + 0.114F * vector4f.z;
        this.daylight = Math.max(0.08F, Math.min(1.0F, f / 0.6F));
        float f2 = this.followDaylight.getValue() ? this.daylight : 1.0F;
        this.lastFogColor
            .set((resolvedFogColor >> 16 & 0xFF) / 255.0F * f2, (resolvedFogColor >> 8 & 0xFF) / 255.0F * f2, (resolvedFogColor & 0xFF) / 255.0F * f2, vector4f.w);
        return new Vector4f(this.lastFogColor);
    }

    public float fogStart(float f, float f2) {
        return Math.min(this.startDistance.getValue(), f2 - 1.0F) * (f / f2);
    }

    public float skyEnd(float f) {
        return f * (float)Math.pow(4.0, 1.0 - 2.0 * this.skyFog.getValue().floatValue());
    }

    public float domeZenith() {
        return 0.55F + 0.4F * this.skyFog.getValue();
    }
}
