package zelesta.topka.features.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.player.PlayerEntity;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.render.hats.HatRenderer;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.theme.ThemeProvider;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Hats",
    desc = "Custom 3D hats",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class Hats extends Module {
    private static final float HEIGHT_PADDING = 0.05F;
    private static Hats hats;
    public final ModeSetting mode = new ModeSetting(this, "Hat", "China", "Crown", "Horns", "Ears", "TopHat", "Witch");
    public final ModeSetting targets = new ModeSetting(this, "Targets", "Self", "Friends", "All");
    public final SliderSetting scale = new SliderSetting(this, "Scale", 1.0F, 0.5F, 2.0F, 0.05F);
    public final SliderSetting heightOffset = new SliderSetting(this, "Height", 0.0F, -0.3F, 0.6F, 0.02F);
    public final SliderSetting chinaRadius = new SliderSetting(this, "Radius", 0.62F, 0.35F, 1.1F, 0.02F)
        .setVisible(() -> this.mode.is("China"));
    public final SliderSetting chinaHeight = new SliderSetting(this, "Cone height", 0.26F, 0.1F, 0.6F, 0.02F)
        .setVisible(() -> this.mode.is("China"));
    public final SliderSetting chinaOpacity = new SliderSetting(this, "Opacity", 0.85F, 0.2F, 1.0F, 0.05F)
        .setVisible(() -> this.mode.is("China"));
    public final SliderSetting chinaSpin = new SliderSetting(this, "Spin speed", 0.5F, -3.0F, 3.0F, 0.1F)
        .setVisible(() -> this.mode.is("China"));
    public final BooleanSetting chinaRimGlow = new BooleanSetting(this, "Rim glow", false).setVisible(() -> this.mode.is("China"));
    public final BooleanSetting chinaFollowPitch = new BooleanSetting(this, "Follow pitch", false).setVisible(() -> this.mode.is("China"));
    public final ModeSetting catColor = new ModeSetting(this, "Cat Color", "Ginger", "Black", "White")
        .setVisible(() -> this.mode.is("Ears"));
    public final ModeSetting colorMode = new ModeSetting(this, "Color Mode", "Theme", "Rainbow", "Custom")
        .setVisible(() -> !this.mode.is("Ears"));
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow Speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> !this.mode.is("Ears") && this.colorMode.is("Rainbow"));
    public final ColorSetting customColor = new ColorSetting(this, "Primary Color", -10185235)
        .setVisible(() -> !this.mode.is("Ears") && this.colorMode.is("Custom"));
    public final ColorSetting secondaryColor = new ColorSetting(this, "Secondary Color", -1)
        .setVisible(() -> !this.mode.is("Ears") && this.colorMode.is("Custom"));
    public final ModeSetting texture = new ModeSetting(this, "Texture", "Solid", "Honeycomb", "Crystal", "Galaxy", "Energy")
        .setVisible(() -> !this.mode.is("Ears"));

    public Hats() {
        hats = this;
    }

    public static Hats get() {
        if (hats == null) {
            hats = Instance.get(Hats.class);
        }

        return hats;
    }

    public int getPrimaryColor() {
        return switch (this.colorMode.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Custom" -> this.customColor.getValue();
            default -> ThemeProvider.getVisualColor();
        };
    }

    public int getSecondaryColor() {
        return switch (this.colorMode.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue() + 0.5F);
            case "Custom" -> this.secondaryColor.getValue();
            default -> -1;
        };
    }

    public int getChinaSecondaryColor() {
        return switch (this.colorMode.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue() + 0.5F);
            case "Custom" -> this.secondaryColor.getValue();
            default -> ColorUtil.fade(180);
        };
    }

    public boolean isTextured() {
        return !this.texture.is("Solid");
    }

    public boolean appliesTo(PlayerEntity player) {
        if (this.isEnabled() && player.isAlive()) {
            boolean flag = player == mc.player;
            if (flag) {
                return !mc.options.getPerspective().isFirstPerson();
            } else {
                return switch (this.targets.getValue()) {
                    case "Self" -> false;
                    case "Friends" -> Client.get().friendManager().isFriend(player.getName().getString());
                    default -> true;
                };
            }
        } else {
            return false;
        }
    }

    public float topExtension() {
        float f2 = switch (this.mode.getValue()) {
            case "TopHat" -> 0.38F;
            case "Ears" -> 0.25F;
            case "China" -> this.chinaHeight.getValue();
            case "Crown" -> 0.2F;
            case "Horns" -> 0.32F;
            default -> 0.48F;
        };
        return f2 * this.scale.getValue() + this.heightOffset.getValue() + 0.05F;
    }

    public int patternCode() {
        return Chams.styleId(this.texture.getValue()) | (this.colorMode.is("Rainbow") ? 32 : 0) | 64 | Chams.speedCode(false, 1.0F) << 16;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        HatRenderer.clearSmoothed();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        HatRenderer.clearSmoothed();
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        HatRenderer.render(event, this);
    }
}
