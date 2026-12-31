package zelesta.topka.features.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.entity.Entity;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.render.targetesp.SpiritsRenderer;
import zelesta.topka.other.manager.event_impl.AttackEvent;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.render.GlowSceneRenderer;

@ModuleInfo(
    name = "Spirits",
    desc = "Orbiting spirit FX",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class Spirits extends Module {
    private static final int TOTEM_STATUS = 35;
    public final SliderSetting count = new SliderSetting(this, "Count", 8.0F, 3.0F, 16.0F, 1.0F);
    public final ModeSetting palette = new ModeSetting(this, "Palette", "Theme", "Rainbow", "Flame", "Phantom", "Abyss", "Custom");
    public final ColorSetting color1 = new ColorSetting(this, "Color 1", -6862849).setVisible(() -> this.palette.is("Custom"));
    public final ColorSetting color2 = new ColorSetting(this, "Color 2", -13260801).setVisible(() -> this.palette.is("Custom"));
    public final ColorSetting hitColor = new ColorSetting(this, "Hit color", -50373);
    public final SliderSetting size = new SliderSetting(this, "Size", 1.0F, 0.4F, 2.0F, 0.05F);
    public final SliderSetting speed = new SliderSetting(this, "Speed", 1.0F, 0.3F, 3.0F, 0.05F);
    public final SliderSetting radius = new SliderSetting(this, "Radius", 1.15F, 0.6F, 2.5F, 0.05F);
    public final SliderSetting trailLength = new SliderSetting(this, "Trail length", 0.55F, 0.0F, 1.5F, 0.05F);
    public final SliderSetting trailWidth = new SliderSetting(this, "Trail width", 1.0F, 0.2F, 2.0F, 0.05F)
        .setVisible(() -> this.trailLength.getValue() > 0.0F);
    public final SliderSetting brightness = new SliderSetting(this, "Brightness", 1.0F, 0.2F, 2.0F, 0.05F);
    public final SliderSetting sparkDensity = new SliderSetting(this, "Sparks density", 1.0F, 0.1F, 3.0F, 0.1F);
    public final BooleanSetting shaderGlow = new BooleanSetting(this, "Shader glow", false);
    public final SliderSetting glowRadius = new SliderSetting(this, "Glow radius", 0.5F, 0.05F, 1.0F, 0.05F)
        .setVisible(() -> this.shaderGlow.getValue());
    public final SliderSetting glowStrength = new SliderSetting(this, "Glow strength", 1.8F, 0.0F, 4.0F, 0.05F)
        .setVisible(() -> this.shaderGlow.getValue());
    private final SpiritsRenderer spiritsRenderer = new SpiritsRenderer();
    private final Immediate immediate = VertexConsumerProvider.immediate(new BufferAllocator(262144));

    @Override
    public void onDisable() {
        super.onDisable();
        this.spiritsRenderer.reset();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.spiritsRenderer.reset();
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        this.spiritsRenderer.onAttack(event.getTarget());
    }

    @EventHandler
    public void onTick(EventTick event) {
        this.spiritsRenderer.onTick();
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (event.getPacket() instanceof EntityStatusS2CPacket entityStatusS2CPacket && entityStatusS2CPacket.getStatus() == TOTEM_STATUS) {
            mc.execute(() -> {
                Entity entity = mc.world == null ? null : entityStatusS2CPacket.getEntity(mc.world);
                if (entity != null) {
                    this.spiritsRenderer.onTotemPop(entity);
                }
            });
        }
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (mc.player != null && mc.world != null) {
            this.applyConfig();
            GlowSceneRenderer glowSceneRenderer = null;
            if (this.shaderGlow.getValue()) {
                glowSceneRenderer = GlowSceneRenderer.getInstance();
                glowSceneRenderer.captureBefore();
            }

            this.spiritsRenderer.render(event.getMatrixStack(), this.immediate, mc.player, 1.0F, event.getTickDelta());
            this.immediate.draw();
            if (glowSceneRenderer != null) {
                glowSceneRenderer.finish(this.spiritsRenderer.config.color1, this.glowRadius.getValue(), this.glowStrength.getValue(), 1.2F, 1.0F);
            }
        }
    }

    private void applyConfig() {
        SpiritsRenderer.Spirit config = this.spiritsRenderer.config;
        boolean flag = this.palette.is("Theme");
        config.count = Math.round(this.count.getValue());
        config.palette = this.palette.getValue();
        config.color1 = flag ? ColorUtil.getClientColor1(1) : this.color1.getValue();
        config.color2 = flag ? ColorUtil.fade(180) : this.color2.getValue();
        config.size = this.size.getValue();
        config.speed = this.speed.getValue();
        config.radius = this.radius.getValue();
        config.trailLength = this.trailLength.getValue();
        config.trailWidth = this.trailWidth.getValue();
        config.brightness = this.brightness.getValue();
        config.sparkDensity = this.sparkDensity.getValue();
        config.hitColor = this.hitColor.getValue();
        config.hitFlash = 0.0F;
    }
}
