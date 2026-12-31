package zelesta.topka.features.module.impl.render;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.entity.equipment.EquipmentModel.LayerType;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.render.ArmorGlassRenderer;
import zelesta.topka.other.utils.render.ModelCapture;
import zelesta.topka.other.utils.render.ShaderEspBlur;
import zelesta.topka.other.utils.render.ShaderEspRenderer;

@ModuleInfo(
    name = "Liquid Armor",
    desc = "Glass armor shader",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class LiquidArmor extends Module {
    private static LiquidArmor instance;
    public final ModeSetting style = new ModeSetting(this, "Style", "Zelesta", "BK Glass");
    public final SliderSetting glassOpacity = new SliderSetting(this, "Glass opacity", 38.0F, 0.0F, 100.0F, 1.0F)
        .setVisible(this::glassStyle);
    public final SliderSetting refraction = new SliderSetting(this, "Refraction", 6.0F, 0.0F, 20.0F, 0.5F).setVisible(this::glassStyle);
    public final SliderSetting shine = new SliderSetting(this, "Shine", 1.2F, 0.0F, 3.0F, 0.05F).setVisible(this::glassStyle);
    public final SliderSetting edges = new SliderSetting(this, "Edges", 1.0F, 0.0F, 3.0F, 0.05F).setVisible(this::glassStyle);
    public final SliderSetting speed = new SliderSetting(this, "Speed", 0.6F, 0.0F, 3.0F, 0.05F).setVisible(this::glassStyle);
    public final BooleanSetting players = new BooleanSetting(this, "Players", true);
    public final BooleanSetting hostiles = new BooleanSetting(this, "Hostiles", true);
    public final BooleanSetting creatures = new BooleanSetting(this, "Creatures", false);
    public final BooleanSetting netheriteOnly = new BooleanSetting(this, "Netherite only", false);
    public final BooleanSetting localPlayer = new BooleanSetting(this, "Local player", true);
    public final SliderSetting range = new SliderSetting(this, "Range", 128.0F, 8.0F, 256.0F, 1.0F);
    public final ColorSetting tint = new ColorSetting(this, "Tint", -3028993);
    public final BooleanSetting glow = new BooleanSetting(this, "Glow", false);
    public final SliderSetting glowStrength = new SliderSetting(this, "Glow strength", 0.8F, 0.0F, 3.0F, 0.05F)
        .setVisible(() -> this.isZelestaStyle() && this.glow.getValue());
    public final BooleanSetting outline = new BooleanSetting(this, "Outline", false);
    public final SliderSetting outlineWidth = new SliderSetting(this, "Outline width", 2.0F, 1.0F, 5.0F, 1.0F)
        .setVisible(() -> this.isZelestaStyle() && this.outline.getValue());
    private final Set<LivingEntityRenderState> affectedStates = Collections.newSetFromMap(new WeakHashMap<>());

    public LiquidArmor() {
        instance = this;
    }

    public static LiquidArmor getInstance() {
        return instance;
    }

    private boolean isZelestaStyle() {
        return this.style.is("Zelesta");
    }

    public boolean glassStyle() {
        return this.style.is("BK Glass");
    }

    public void trackWearer(LivingEntity entity, LivingEntityRenderState livingEntityRenderState) {
        Chams chams = Chams.getInstance();
        if (!this.isEnabled()
            || mc.world == null
            || mc.player == null
            || entity.getEntityWorld() != mc.world
            || !(entity.squaredDistanceTo(mc.player) <= this.range.getValue() * this.range.getValue())
            || !this.shouldAffect(entity)
            || chams != null && chams.isEnabled() && chams.onArmor.getValue() && Chams.isEspTarget(entity)) {
            this.affectedStates.remove(livingEntityRenderState);
        } else {
            this.affectedStates.add(livingEntityRenderState);
        }
    }

    private boolean shouldAffect(LivingEntity entity) {
        if (entity == mc.player) {
            return this.localPlayer.getValue();
        } else {
            return entity instanceof PlayerEntity
                ? this.players.getValue()
                : entity instanceof Monster ? this.hostiles.getValue() : this.creatures.getValue();
        }
    }

    public boolean applies(Object object, ItemStack stack, LayerType layerType) {
        if (!this.isEnabled() || !this.affectedStates.contains(object)) {
            return false;
        } else {
            return layerType != LayerType.HUMANOID && layerType != LayerType.HUMANOID_LEGGINGS && layerType != LayerType.WINGS
                ? false
                : !this.netheriteOnly.getValue() || Registries.ITEM.getId(stack.getItem()).getPath().contains("netherite");
        }
    }

    public int glassColor() {
        int i = Math.round(this.glassOpacity.getValue() / 100.0F * 255.0F);
        return i << 24 | this.tint.getValue() & 16777215;
    }

    public int glassMaterial() {
        return ArmorGlassRenderer.packMaterial(
            this.refraction.getValue(), this.shine.getValue(), this.edges.getValue(), this.speed.getValue()
        );
    }

    @Override
    protected void onDisable() {
        super.onDisable();
        this.affectedStates.clear();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.affectedStates.clear();
    }

    public void onRender3D() {
        Framebuffer armorFramebuffer = ModelCapture.armorFramebuffer();
        Framebuffer framebuffer = mc.getFramebuffer();
        if (armorFramebuffer != null && framebuffer != null) {
            ShaderEspRenderer shaderEspRenderer = ShaderEspRenderer.getInstance();
            ShaderEspBlur.Settings params = shaderEspRenderer.params;
            params.color = this.tint.getValue() | 0xFF000000;
            params.friendEnabled = false;
            params.opacity = 1.0F;
            params.saturation = 1.0F;
            params.glowEnabled = this.glow.getValue();
            params.glowRadius = 0.5F;
            params.glowStrength = this.glowStrength.getValue();
            params.glowFalloff = 1.2F;
            params.fillEnabled = true;
            params.fillOpacity = 1.0F;
            params.innerGlow = 0.0F;
            params.outlineEnabled = this.outline.getValue();
            params.outlineMode = 0;
            params.outlineWidth = this.outlineWidth.getValue().intValue();
            params.outlineStrength = 1.4F;
            params.outlineWhite = 0.35F;
            params.pulseEnabled = false;
            params.shimmerEnabled = false;
            params.patternView = armorFramebuffer.getColorAttachmentView();
            params.maskFromAlpha = true;
            shaderEspRenderer.renderFromFbo(armorFramebuffer, framebuffer.textureWidth, framebuffer.textureHeight);
        }
    }
}
