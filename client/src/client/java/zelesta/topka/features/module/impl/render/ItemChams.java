package zelesta.topka.features.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.item.ItemStack;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.GlassHandsRenderEvent;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.theme.ThemeProvider;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.render.GlassHandsRenderer;
import zelesta.topka.other.utils.render.HandEchoRenderer;

@ModuleInfo(
    name = "Item Chams",
    desc = "Shader hand chams",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class ItemChams extends Module {
    public static final String GLASS = "Glass";
    public final ModeSetting style = new ModeSetting(this, "Style", "Solid", "Honeycomb", "Flame", "Crystal", "Galaxy", "Energy", GLASS);
    public final SliderSetting fireSpeed = new SliderSetting(this, "Fire speed", 1.0F, 0.2F, 3.0F, 0.05F).setVisible(this::isFlame);
    public final ColorSetting fireColor = new ColorSetting(this, "Fire color", -38374).setVisible(this::isFlame);
    public final ModeSetting colorMode = new ModeSetting(this, "Color Mode", "Theme", "Item", "Rainbow", "Custom")
        .setVisible(() -> !this.isFlame());
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> !this.isFlame() && this.colorMode.is("Rainbow"));
    public final ColorSetting customColor = new ColorSetting(this, "Color", -10048769)
        .setVisible(() -> !this.isFlame() && this.colorMode.is("Custom"));
    public final SliderSetting fillAlpha = new SliderSetting(this, "Fill alpha", 0.85F, 0.05F, 1.0F, 0.05F)
        .setVisible(() -> !this.isGlassStyle());
    public final SliderSetting glassBlur = new SliderSetting(this, "Blur strength", 2.5F, 0.0F, 5.0F, 0.1F).setVisible(this::isGlassStyle);
    public final SliderSetting glassQuality = new SliderSetting(this, "Quality", 3.0F, 1.0F, 5.0F, 1.0F)
        .setVisible(() -> this.isGlassStyle() && this.glassBlur.getValue() > 0.0F);
    public final SliderSetting glassTint = new SliderSetting(this, "Tint strength", 0.2F, 0.0F, 1.0F, 0.01F).setVisible(this::isGlassStyle);
    public final SliderSetting glassDistortion = new SliderSetting(this, "Distortion", 0.0F, 0.0F, 2.0F, 0.05F)
        .setVisible(this::isGlassStyle);
    public final SliderSetting glassFire = new SliderSetting(this, "Fire", 0.0F, 0.0F, 2.0F, 0.02F).setVisible(this::isGlassStyle);
    public final BooleanSetting glowOutline = new BooleanSetting(this, "Glow outline", true);
    public final SliderSetting outlineWidth = new SliderSetting(this, "Glow width", 2.0F, 1.0F, 8.0F, 0.5F)
        .setVisible(() -> this.glowOutline.getValue() && !this.isGlassStyle());
    public final SliderSetting glowStrength = new SliderSetting(this, "Glow strength", 1.15F, 0.2F, 3.0F, 0.05F)
        .setVisible(this.glowOutline::getValue);
    public final BooleanSetting glassShimmer = new BooleanSetting(this, "Shimmer", true)
        .setVisible(() -> this.isGlassStyle() && this.glowOutline.getValue());
    public final BooleanSetting hideHandTexture = new BooleanSetting(this, "Hide Hand Texture", false)
        .setVisible(() -> !this.isGlassStyle());
    public final BooleanSetting thirdPerson = new BooleanSetting(this, "Third person", true).setVisible(() -> !this.isGlassStyle());

    public static ItemChams get() {
        return Instance.get(ItemChams.class);
    }

    public boolean isFlame() {
        return this.style.is("Flame");
    }

    public boolean isGlassStyle() {
        return this.style.is(GLASS);
    }

    public boolean isGlassActive() {
        return this.isEnabled() && this.isGlassStyle();
    }

    public boolean usesPatternPipeline() {
        return this.isEnabled() && !this.isGlassStyle();
    }

    @Override
    protected void onEnable() {
        GlassHandsRenderer glassHandsRenderer = GlassHandsRenderer.getInstance();
        glassHandsRenderer.invalidate();
        glassHandsRenderer.setEnabled(this.isGlassStyle());
    }

    @Override
    protected void onDisable() {
        GlassHandsRenderer.getInstance().setEnabled(false);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        GlassHandsRenderer.getInstance().invalidate();
    }

    @EventHandler
    public void onGlassHandsRender(GlassHandsRenderEvent event) {
        if (this.isGlassStyle()) {
            GlassHandsRenderer glassHandsRenderer = GlassHandsRenderer.getInstance();
            glassHandsRenderer.setEnabled(true);
            this.applyGlassSettings(glassHandsRenderer);
            if (event.getPhase() == GlassHandsRenderEvent.Phase.PRE) {
                glassHandsRenderer.captureSceneBeforeHands();
            } else if (event.getPhase() == GlassHandsRenderEvent.Phase.POST) {
                glassHandsRenderer.captureSceneAfterHands();
                glassHandsRenderer.renderGlassEffect();
            }
        }
    }

    public void applyGlassSettings(GlassHandsRenderer glassHandsRenderer) {
        int resolveColor = this.resolveColor();
        float glassBlur = this.glassBlur.getValue();
        glassHandsRenderer.setBlurEnabled(glassBlur > 0.0F);
        glassHandsRenderer.setBlurRadius(Math.max(1.0F, glassBlur));
        glassHandsRenderer.setBlurIterations(this.glassQuality.getValue().intValue());
        glassHandsRenderer.setSaturation(0.0F);
        glassHandsRenderer.setEdgeSoftness(0.0F);
        glassHandsRenderer.setTintColor(resolveColor);
        glassHandsRenderer.setTintIntensity(this.glassTint.getValue());
        float glassDistortion = this.glassDistortion.getValue();
        glassHandsRenderer.setReflect(glassDistortion > 0.0F);
        glassHandsRenderer.setIceIntensity(glassDistortion);
        glassHandsRenderer.setFrostScale(glassDistortion > 0.0F ? 25.0F : 0.0F);
        glassHandsRenderer.setCrackIntensity(glassDistortion > 0.0F ? 0.5F : 0.0F);
        glassHandsRenderer.setSmokeAmount(0.0F);
        float glassFire = this.glassFire.getValue();
        glassHandsRenderer.setFireEnabled(glassFire > 0.0F);
        if (glassFire > 0.0F) {
            glassHandsRenderer.setFireStrength(glassFire);
            glassHandsRenderer.setFireRadius(15.0F);
            glassHandsRenderer.setFireSpeed(1.1F);
            glassHandsRenderer.setFireHeight(28.0F);
            glassHandsRenderer.setFireTrailStrength(1.16F);
            glassHandsRenderer.setFireFillMode(false);
            glassHandsRenderer.setFireColor(resolveColor & 16777215);
            glassHandsRenderer.setFireColorMix(this.colorMode.is("Item") ? 0.0F : 1.0F);
        }

        glassHandsRenderer.setOutlineEnabled(this.glowOutline.getValue());
        if (this.glowOutline.getValue()) {
            glassHandsRenderer.setOutlineGlowStrength(this.glowStrength.getValue() * 3.5F);
            glassHandsRenderer.setOutlineUseItemColor(false);
            glassHandsRenderer.setOutlineColor(0xFF000000 | resolveColor & 16777215);
            glassHandsRenderer.setShimmerEnabled(this.glassShimmer.getValue());
            glassHandsRenderer.setShimmerWidth(0.04F);
            glassHandsRenderer.setShimmerPeriodSec(5.0F);
        }
    }

    public boolean shouldHideHandsTexture() {
        return this.usesPatternPipeline() && this.hideHandTexture.getValue();
    }

    public boolean isThirdPersonTarget(Object object) {
        return this.usesPatternPipeline()
            && this.thirdPerson.getValue()
            && mc.player != null
            && !mc.options.getPerspective().isFirstPerson()
            && object instanceof PlayerEntityRenderState playerEntityRenderState
            && playerEntityRenderState.id == mc.player.getId();
    }

    public int patternColor(boolean flag) {
        int i = flag ? 255 : Math.round(this.fillAlpha.getValue() * 255.0F);
        return i << 24 | this.resolveColor() & 16777215;
    }

    public int patternCode() {
        int styleId = Chams.styleId(this.style.getValue());
        int i2 = !this.isFlame() && this.colorMode.is("Rainbow") ? 32 : 0;
        return styleId | i2 | Chams.speedCode(this.isFlame(), this.fireSpeed.getValue()) << 16;
    }

    public void drawPostEffect() {
        HandEchoRenderer.draw(
            this.resolveColor(),
            this.fillAlpha.getValue(),
            this.glowOutline.getValue(),
            this.outlineWidth.getValue(),
            this.glowStrength.getValue()
        );
    }

    public int resolveColor() {
        if (this.isFlame()) {
            return this.fireColor.getValue();
        } else {
            return switch (this.colorMode.getValue()) {
                case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
                case "Item" -> this.itemColor();
                case "Custom" -> this.customColor.getValue();
                default -> ThemeProvider.getVisualColor();
            };
        }
    }

    private int itemColor() {
        if (mc.player == null) {
            return ThemeProvider.getVisualColor();
        } else {
            ItemStack mainHandStack = mc.player.getMainHandStack();
            if (mainHandStack.isEmpty()) {
                return ThemeProvider.getVisualColor();
            } else {
                int hashCode = mainHandStack.getItem().getName().getString().hashCode();
                int i = (hashCode & 0xFF0000) >> 16;
                int i2 = (hashCode & 0xFF00) >> 8;
                int i3 = hashCode & 0xFF;
                return 0xFF000000 | Math.max(80, i) << 16 | Math.max(80, i2) << 8 | Math.max(80, i3);
            }
        }
    }
}
