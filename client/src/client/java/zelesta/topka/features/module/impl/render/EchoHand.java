package zelesta.topka.features.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.MathHelper;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.theme.ThemeProvider;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.render.HandEchoRenderer;

@ModuleInfo(
    name = "Echo Hand",
    desc = "Fire outline on hands",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class EchoHand extends Module {
    public final ModeSetting colorMode = new ModeSetting(this, "Color Mode", "Theme", "Rainbow", "Custom");
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.colorMode.is("Rainbow"));
    public final ColorSetting customColor = new ColorSetting(this, "Color", -424649473).setVisible(() -> this.colorMode.is("Custom"));
    public final SliderSetting strength = new SliderSetting(this, "Strength", 2.3F, 1.55F, 3.0F, 0.05F);
    public final SliderSetting duration = new SliderSetting(this, "Duration", 0.95F, 0.65F, 1.25F, 0.01F);
    public final SliderSetting blur = new SliderSetting(this, "Blur", 9.0F, 6.0F, 12.0F, 0.5F);
    public final SliderSetting speed = new SliderSetting(this, "Speed", 2.25F, 1.5F, 3.0F, 0.05F);
    public final SliderSetting scale = new SliderSetting(this, "Scale", 9.1F, 6.2F, 12.0F, 0.1F);
    public final SliderSetting swirl = new SliderSetting(this, "Swirl", 2.25F, 1.5F, 3.0F, 0.05F);
    public final SliderSetting density = new SliderSetting(this, "Density", 1.9F, 1.35F, 2.5F, 0.05F);
    public final SliderSetting outline = new SliderSetting(this, "Fire outline", 1.5F, 1.0F, 2.0F, 0.05F);
    public final SliderSetting outlineWidth = new SliderSetting(this, "Fire width", 6.1F, 4.2F, 8.0F, 0.1F);
    public final SliderSetting wind = new SliderSetting(this, "Wind", 2.25F, 1.5F, 3.0F, 0.05F);
    private float lastYaw;
    private float lastPitch;
    private long lastFrameNanos;
    private float windX;
    private float windY;

    public static EchoHand get() {
        return Instance.get(EchoHand.class);
    }

    public void drawPostEffect() {
        this.updateWind();
        HandEchoRenderer.drawEcho(
            this.getColor(),
            this.strength.getValue(),
            this.duration.getValue(),
            this.blur.getValue(),
            this.speed.getValue(),
            this.scale.getValue(),
            this.swirl.getValue(),
            this.density.getValue(),
            this.windX,
            this.windY,
            this.outline.getValue(),
            this.outlineWidth.getValue()
        );
    }

    private void updateWind() {
        Camera camera = MinecraftClient.getInstance().gameRenderer.getCamera();
        long nanoTime = System.nanoTime();
        float f = (float)(nanoTime - this.lastFrameNanos) / 1.0E9F;
        float yaw = camera.getYaw();
        float pitch = camera.getPitch();
        float f2 = 0.0F;
        float f3 = 0.0F;
        if (f > 0.0F && f < 0.25F) {
            f2 = Math.clamp(-MathHelper.wrapDegrees(yaw - this.lastYaw) / f / 90.0F, -4.0F, 4.0F) * this.wind.getValue();
            f3 = Math.clamp((pitch - this.lastPitch) / f / 90.0F, -4.0F, 4.0F) * this.wind.getValue();
        }

        float f4 = 1.0F - (float)Math.exp(-Math.max(f, 0.0F) * 9.0F);
        this.windX = this.windX + (f2 - this.windX) * f4;
        this.windY = this.windY + (f3 - this.windY) * f4;
        this.lastYaw = yaw;
        this.lastPitch = pitch;
        this.lastFrameNanos = nanoTime;
    }

    private int getColor() {
        return switch (this.colorMode.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue()) | 0xFF000000;
            case "Custom" -> this.customColor.getValue();
            default -> ThemeProvider.getVisualColor() | 0xFF000000;
        };
    }
}
