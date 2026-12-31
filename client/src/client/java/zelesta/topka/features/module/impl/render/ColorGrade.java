package zelesta.topka.features.module.impl.render;

import java.awt.Color;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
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
import zelesta.topka.other.utils.render.RenderUtil;

@ModuleInfo(
    name = "Color Grade",
    desc = "World color grading (does not affect hands)",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class ColorGrade extends Module {
    public ModeSetting colorMode = new ModeSetting(this, "Color", "Theme", "Rainbow", "Custom");
    public SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.colorMode.is("Rainbow"));
    public ColorSetting tintColor = new ColorSetting(this, "Color", new Color(80, 130, 255).getRGB())
        .setVisible(() -> this.colorMode.is("Custom"));
    public SliderSetting intensity = new SliderSetting(this, "Tint strength", 0.25F, 0.02F, 0.7F, 0.01F);
    public SliderSetting brightness = new SliderSetting(this, "Brightness", 0.0F, -0.4F, 0.4F, 0.01F);
    public BooleanSetting vignetteOn = new BooleanSetting(this, "Vignette", false);
    public SliderSetting vignetteStr = new SliderSetting(this, "Vignette strength", 0.45F, 0.1F, 0.85F, 0.05F)
        .setVisible(() -> this.vignetteOn.getValue());
    private static final int[][] TINT_PRESETS = new int[][]{{255, 110, 40}, {25, 60, 190}, {45, 165, 65}, {135, 25, 215}, {215, 150, 75}};

    @EventHandler(
        priority = 500
    )
    public void onRender3D(EventRender3D event) {
        if (mc.player != null && mc.world != null) {
            float f = mc.getWindow().getFramebufferWidth() / 2.0F;
            float f2 = mc.getWindow().getFramebufferHeight() / 2.0F;
            int i2 = switch (this.colorMode.getValue()) {
                case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
                case "Custom" -> this.tintColor.getValue();
                default -> ThemeProvider.getVisualColor();
            };
            int i3 = i2 >> 16 & 0xFF;
            int i4 = i2 >> 8 & 0xFF;
            int i5 = i2 & 0xFF;
            int clampChannel2 = clampChannel(this.intensity.getValue() * 255.0F);
            RenderUtil.Shapes.rect(0.0F, 0.0F, f, f2, ColorUtil.getColor(i3, i4, i5, clampChannel2));
            float brightness = this.brightness.getValue();
            if (brightness < -0.005F) {
                RenderUtil.Shapes.rect(0.0F, 0.0F, f, f2, ColorUtil.getColor(0, 0, 0, clampChannel(-brightness * 255.0F)));
            } else if (brightness > 0.005F) {
                RenderUtil.Shapes.rect(0.0F, 0.0F, f, f2, ColorUtil.getColor(255, 255, 255, clampChannel(brightness * 255.0F)));
            }

            if (this.vignetteOn.getValue()) {
                this.drawVignette(f, f2, this.vignetteStr.getValue());
            }
        }
    }

    private void drawVignette(float f, float f2, float f3) {
        int clampChannel2 = clampChannel(f3 * 255.0F);
        int color = ColorUtil.getColor(0, 0, 0, clampChannel2);
        int color2 = ColorUtil.getColor(0, 0, 0, 0);
        float f4 = f * 0.52F;
        float f5 = f2 * 0.52F;
        RenderUtil.Shapes.gradientRect(0.0F, 0.0F, f, f5, new int[]{color, color, color2, color2}, 0.0F);
        RenderUtil.Shapes.gradientRect(0.0F, f2 - f5, f, f5, new int[]{color2, color2, color, color}, 0.0F);
        RenderUtil.Shapes.gradientRect(0.0F, 0.0F, f4, f2, new int[]{color, color2, color2, color}, 0.0F);
        RenderUtil.Shapes.gradientRect(f - f4, 0.0F, f4, f2, new int[]{color2, color, color, color2}, 0.0F);
    }

    private static int clampChannel(float f) {
        return (int)Math.max(0.0F, Math.min(255.0F, f));
    }
}
