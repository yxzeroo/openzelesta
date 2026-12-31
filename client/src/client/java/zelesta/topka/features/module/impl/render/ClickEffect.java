package zelesta.topka.features.module.impl.render;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.Framebuffer;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.combat.AutoTrap;
import zelesta.topka.features.module.impl.combat.AutoWeb;
import zelesta.topka.other.manager.event_impl.AttackEvent;
import zelesta.topka.other.manager.event_impl.EventDisplay;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.InteractBlockEvent;
import zelesta.topka.other.manager.event_impl.MouseKeyEvent;
import zelesta.topka.other.manager.event_impl.UsingItemEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.TargetPlaceUtil;
import zelesta.topka.other.utils.render.GlassLook;
import zelesta.topka.other.utils.render.GlassRipplePipeline;
import zelesta.topka.other.utils.render.RenderUtil;

@ModuleInfo(
    name = "ClickEffect",
    desc = "Screen click pulse",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class ClickEffect extends Module {
    public final ModeSetting effect = new ModeSetting(this, "Effect", "Pulse", "Blur Circle");
    public final SliderSetting size = new SliderSetting(this, "Size", 256.0F, 64.0F, 1024.0F, 8.0F);
    public final SliderSetting duration = new SliderSetting(this, "Duration", 500.0F, 100.0F, 2500.0F, 10.0F);
    public final SliderSetting strength = new SliderSetting(this, "Strength", 45.0F, 5.0F, 100.0F, 5.0F)
        .setVisible(() -> this.effect.is("Pulse"));
    public final SliderSetting ringWidth = new SliderSetting(this, "Ring width", 28.0F, 6.0F, 120.0F, 1.0F)
        .setVisible(() -> this.effect.is("Blur Circle"));
    public final GlassLook glass = new GlassLook(
        this, () -> this.effect.is("Blur Circle"), "Ring animation", GlassRipplePipeline.RING_ANIMATIONS
    );
    public final ModeSetting mode = new ModeSetting(this, "Color", "Theme", "Rainbow", "Custom")
        .setVisible(() -> this.effect.is("Pulse") || this.glass.style.is("Tint Glass"));
    public final ColorSetting customColor = new ColorSetting(this, "Custom color", -6862849).setVisible(() -> this.mode.is("Custom"));
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.mode.is("Rainbow"));
    public final BooleanSetting showAutoTrap = new BooleanSetting(this, "Show AutoTrap", false);
    public final BooleanSetting showAutoWeb = new BooleanSetting(this, "Show AutoWeb", false);
    private long pulseStartTime = -1L;

    public static ClickEffect get() {
        return Instance.get(ClickEffect.class);
    }

    @EventHandler
    public void onPress(MouseKeyEvent event) {
        if (event.getButton() == 0 && event.getAction() == 1) {
            this.pulseStartTime = System.currentTimeMillis();
        }
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        this.pulseStartTime = System.currentTimeMillis();
    }

    @EventHandler
    public void onInteractBlock(InteractBlockEvent event) {
        Module currentPlacer = TargetPlaceUtil.currentPlacer();
        boolean flag = currentPlacer == AutoTrap.get() && !this.showAutoTrap.getValue();
        boolean flag2 = currentPlacer == AutoWeb.get() && !this.showAutoWeb.getValue();
        if (!flag && !flag2) {
            this.pulseStartTime = System.currentTimeMillis();
        }
    }

    @EventHandler
    public void onUseItem(UsingItemEvent event) {
        if (event.getType() == -1) {
            this.pulseStartTime = System.currentTimeMillis();
        }
    }

    @EventHandler
    public void onDisplay(EventDisplay event) {
        if (this.effect.is("Pulse") && this.pulseStartTime >= 0L && mc.player != null) {
            long l = System.currentTimeMillis() - this.pulseStartTime;
            float duration = this.duration.getValue();
            if ((float)l >= duration) {
                this.pulseStartTime = -1L;
            } else {
                float f2 = (float)l / duration;
                float f3 = this.size.getValue() * f2;
                float f4 = (1.0F - f2) * (this.strength.getValue() / 100.0F);
                if (!(f4 <= 0.01F)) {
                    float f5 = mc.getWindow().getScaledWidth() / 2.0F - f3 / 2.0F;
                    float f6 = mc.getWindow().getScaledHeight() / 2.0F - f3 / 2.0F;
                    RenderUtil.Shapes.rect(f5, f6, f3, f3, this.getColor() & 16777215 | (int)(f4 * 255.0F) << 24, f3 / 2.0F);
                }
            }
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (this.effect.is("Blur Circle") && this.pulseStartTime >= 0L && mc.player != null) {
            long l = System.currentTimeMillis() - this.pulseStartTime;
            float duration = this.duration.getValue();
            if ((float)l >= duration) {
                this.pulseStartTime = -1L;
            } else {
                Framebuffer framebuffer = mc.getFramebuffer();
                float scaleFactor = mc.getWindow().getScaleFactor();
                List<GlassRipplePipeline.Ripple> spots = GlassRipplePipeline.screenRings(
                    framebuffer.textureWidth * 0.5F,
                    framebuffer.textureHeight * 0.5F,
                    this.size.getValue() * 0.5F * scaleFactor,
                    this.ringWidth.getValue() * scaleFactor,
                    (float)l / duration,
                    this.glass.animation.getIndex()
                );
                GlassRipplePipeline.renderScreen(spots, this.glass.look(this.getColor()));
            }
        }
    }

    private int getColor() {
        return switch (this.mode.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Custom" -> this.customColor.getValue();
            default -> ColorUtil.getClientColor1(1);
        };
    }
}
