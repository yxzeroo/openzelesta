package zelesta.topka.features.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImage.Format;
import net.minecraft.client.texture.NativeImageBackedTexture;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventDisplay;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Hit Color",
    desc = "Custom hurt flash color",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class HitColor extends Module {
    private static final int TEXTURE_SIZE = 16;
    private static final int HURT_OVERLAY_ROWS = 8;
    private static NativeImageBackedTexture onOverlayCreated;
    private static NativeImage originalOverlayImage;
    private static NativeImageBackedTexture overlayTexture;
    private static boolean originalSaved;
    private final ModeSetting color = new ModeSetting(this, "Color", "Theme", "Rainbow", "Custom");
    private final ColorSetting customColor = new ColorSetting(this, "Custom color", -45747).setVisible(() -> this.color.is("Custom"));
    private final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.color.is("Rainbow"));
    private final ModeSetting style = new ModeSetting(this, "Style", "Solid", "Pulse", "Fade");
    private final SliderSetting intensity = new SliderSetting(this, "Intensity", 0.8F, 0.05F, 1.0F, 0.05F);
    private final SliderSetting pulseSpeed = new SliderSetting(this, "Pulse speed", 6.0F, 1.0F, 15.0F, 0.5F)
        .setVisible(() -> this.style.is("Pulse"));

    public static HitColor get() {
        return Instance.get(HitColor.class);
    }

    public static void onOverlayCreated(NativeImageBackedTexture nativeImageBackedTexture) {
        onOverlayCreated = nativeImageBackedTexture;
        originalSaved = false;
    }

    @EventHandler
    public void onRender(EventDisplay event) {
        if (mc.player != null && mc.world != null) {
            this.applyTint(onOverlayCreated);
        }
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.applyTint(onOverlayCreated);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.restoreOriginal();
    }

    private void applyTint(NativeImageBackedTexture nativeImageBackedTexture) {
        if (nativeImageBackedTexture != null) {
            NativeImage image = nativeImageBackedTexture.getImage();
            if (image != null) {
                if (!originalSaved || overlayTexture != nativeImageBackedTexture) {
                    this.backupOriginal(image, nativeImageBackedTexture);
                }

                int color = this.resolveColor();
                long currentTimeMillis = System.currentTimeMillis();

                for (int j = 0; j < HURT_OVERLAY_ROWS; j++) {
                    float f = this.style.is("Fade") ? 1.0F - j / 7.0F * 0.7F : 1.0F;
                    float f2 = f * this.intensity.getValue() * this.pulseFactor(currentTimeMillis);

                    for (int k = 0; k < 16; k++) {
                        image.setColorArgb(k, j, ColorUtil.replAlpha(color, f2));
                    }
                }

                nativeImageBackedTexture.upload();
            }
        }
    }

    private void restoreOriginal() {
        NativeImageBackedTexture onOverlayCreated2 = onOverlayCreated;
        if (onOverlayCreated2 != null && originalSaved && overlayTexture == onOverlayCreated2) {
            NativeImage image = onOverlayCreated2.getImage();
            if (image != null) {
                for (int i = 0; i < 16; i++) {
                    for (int j = 0; j < 16; j++) {
                        image.setColorArgb(j, i, originalOverlayImage.getColorArgb(j, i));
                    }
                }

                onOverlayCreated2.upload();
                originalSaved = false;
            }
        } else {
            originalSaved = false;
        }
    }

    private void backupOriginal(NativeImage nativeImage, NativeImageBackedTexture nativeImageBackedTexture) {
        originalOverlayImage = new NativeImage(Format.RGBA, 16, 16, false);

        for (int i = 0; i < 16; i++) {
            for (int j = 0; j < 16; j++) {
                originalOverlayImage.setColorArgb(j, i, nativeImage.getColorArgb(j, i));
            }
        }

        overlayTexture = nativeImageBackedTexture;
        originalSaved = true;
    }

    private int resolveColor() {
        return switch (this.color.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Custom" -> this.customColor.getValue();
            default -> ColorUtil.getClientColor1(1);
        };
    }

    private float pulseFactor(long l) {
        if (!this.style.is("Pulse")) {
            return 1.0F;
        } else {
            float f = 1000.0F / this.pulseSpeed.getValue();
            float f2 = (float)(l % (long)f) / f * 2.0F;
            return 0.35F + 0.65F * (0.5F + 0.5F * (float)Math.sin(f2 * Math.PI));
        }
    }
}
