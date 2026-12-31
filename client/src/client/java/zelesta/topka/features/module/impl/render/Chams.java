package zelesta.topka.features.module.impl.render;

import com.google.common.collect.ObjectArrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.render.ModelCapture;
import zelesta.topka.other.utils.render.ShaderEspBlur;
import zelesta.topka.other.utils.render.ShaderEspRenderer;

@ModuleInfo(
    name = "Chams",
    category = Category.RENDER,
    desc = "Glowing shader chams"
)
@Environment(EnvType.CLIENT)
public class Chams extends Module {
    private static Chams instance;
    public BooleanSetting localPlayer = new BooleanSetting(this, "Local player", true);
    public BooleanSetting players = new BooleanSetting(this, "Players", true);
    public BooleanSetting ignoreNaked = new BooleanSetting(this, "Ignore unarmored players", false)
        .setVisible(() -> this.players.getValue());
    public BooleanSetting hostiles = new BooleanSetting(this, "Hostiles", true);
    public BooleanSetting creatures = new BooleanSetting(this, "Creatures", true);
    public BooleanSetting droppedItems = new BooleanSetting(this, "Dropped items", false);
    public BooleanSetting ignoreFriends = new BooleanSetting(this, "Ignore friends", false);
    public BooleanSetting throughWalls = new BooleanSetting(this, "Through walls", true);
    public SliderSetting range = new SliderSetting(this, "Range", 128.0F, 8.0F, 256.0F, 1.0F);
    public static final String SOLID = "Solid";
    public static final String[] PATTERN_STYLES = new String[]{
        "Honeycomb", "Glyph", "Flame", "Crystal", "Galaxy", "Hologram", "Energy", "Circuit", "Liquid"
    };
    public ModeSetting style = new ModeSetting(
        this, "Style", ObjectArrays.concat(ObjectArrays.concat(SOLID, PATTERN_STYLES), "Outline")
    );
    public ModeSetting typeColor = new ModeSetting(this, "Color Mode", "Theme", "Rainbow", "Custom").setVisible(() -> !this.isFlame());
    public SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> !this.isFlame() && this.typeColor.is("Rainbow"));
    public ColorSetting tintColor = new ColorSetting(this, "Color", -52395)
        .setVisible(() -> !this.isFlame() && this.typeColor.is("Custom"));
    public SliderSetting fireSpeed = new SliderSetting(this, "Fire speed", 1.0F, 0.2F, 3.0F, 0.05F).setVisible(this::isFlame);
    public ColorSetting fireColor = new ColorSetting(this, "Fire color", -38374).setVisible(this::isFlame);
    public BooleanSetting onArmor = new BooleanSetting(this, "On armor", true).setVisible(() -> this.isPatternStyle());
    public SliderSetting saturation = new SliderSetting(this, "Saturation", 1.15F, 0.0F, 2.0F, 0.05F);
    public SliderSetting opacity = new SliderSetting(this, "Opacity", 1.0F, 0.05F, 1.0F, 0.01F);
    public BooleanSetting friendColor = new BooleanSetting(this, "Friend color", true);
    public ColorSetting friendTint = new ColorSetting(this, "Friend color", -11141291).setVisible(() -> this.friendColor.getValue());
    public BooleanSetting glow = new BooleanSetting(this, "Glow", true);
    public SliderSetting glowRadius = new SliderSetting(this, "Glow radius", 0.55F, 0.0F, 1.0F, 0.01F)
        .setVisible(() -> this.glow.getValue());
    public SliderSetting glowStrength = new SliderSetting(this, "Glow strength", 1.6F, 0.0F, 4.0F, 0.05F)
        .setVisible(() -> this.glow.getValue());
    public SliderSetting glowFalloff = new SliderSetting(this, "Glow decay", 1.1F, 0.2F, 4.0F, 0.05F)
        .setVisible(() -> this.glow.getValue());
    public BooleanSetting fill = new BooleanSetting(this, "Fill", true);
    public SliderSetting fillOpacity = new SliderSetting(this, "Fill density", 0.45F, 0.0F, 1.5F, 0.01F)
        .setVisible(() -> this.fill.getValue());
    public SliderSetting innerGlow = new SliderSetting(this, "Inner glow", 0.6F, 0.0F, 2.0F, 0.05F).setVisible(() -> this.fill.getValue());
    public BooleanSetting outline = new BooleanSetting(this, "Outline", true);
    public ModeSetting outlineMode = new ModeSetting(this, "Outline type", "Outside", "Inside", "Both").setVisible(this::isOutlineActive);
    public SliderSetting outlineWidth = new SliderSetting(this, "Outline width", 2.0F, 1.0F, 5.0F, 1.0F).setVisible(this::isOutlineActive);
    public SliderSetting outlineStrength = new SliderSetting(this, "Outline brightness", 1.8F, 0.0F, 3.0F, 0.05F)
        .setVisible(this::isOutlineActive);
    public SliderSetting outlineWhite = new SliderSetting(this, "Outline whiteness", 0.45F, 0.0F, 1.0F, 0.01F)
        .setVisible(this::isOutlineActive);
    public BooleanSetting pulse = new BooleanSetting(this, "Pulse", false);
    public SliderSetting pulseSpeed = new SliderSetting(this, "Pulse speed", 1.0F, 0.1F, 5.0F, 0.1F)
        .setVisible(() -> this.pulse.getValue());
    public SliderSetting pulseAmount = new SliderSetting(this, "Pulse strength", 0.3F, 0.0F, 1.0F, 0.05F)
        .setVisible(() -> this.pulse.getValue());
    public BooleanSetting shimmer = new BooleanSetting(this, "Shimmer", false);
    public SliderSetting shimmerWidth = new SliderSetting(this, "Shimmer Width", 0.04F, 0.01F, 0.15F, 0.01F)
        .setVisible(() -> this.shimmer.getValue());
    public SliderSetting shimmerPeriod = new SliderSetting(this, "Shimmer Period", 5.0F, 1.0F, 15.0F, 0.5F)
        .setVisible(() -> this.shimmer.getValue());
    public SliderSetting shimmerBrightness = new SliderSetting(this, "Shimmer brightness", 0.8F, 0.0F, 2.0F, 0.05F)
        .setVisible(() -> this.shimmer.getValue());
    private static volatile Set<Entity> allTargets = Set.of();
    public Framebuffer customFboReference;

    public Chams() {
        instance = this;
    }

    public static Chams getInstance() {
        return instance;
    }

    public static boolean isEspTarget(Entity entity) {
        return allTargets.contains(entity);
    }

    public static Set<Entity> getAllTargets() {
        return allTargets;
    }

    public static boolean drawsOutlines() {
        return instance != null && instance.isEnabled() && !allTargets.isEmpty();
    }

    public int patternCode(boolean flag) {
        return this.getStyleId() | (flag && !this.isFlame() ? 32 : 0) | speedCode(this.isFlame(), this.fireSpeed.getValue()) << 16;
    }

    public static int speedCode(boolean flag, float f) {
        return flag ? Math.round(f * 100.0F) : 100;
    }

    public boolean isFlame() {
        return this.style.is("Flame");
    }

    public boolean usesRainbowPattern() {
        return !this.isFlame() && this.typeColor.is("Rainbow");
    }

    private int getStyleId() {
        return styleId(this.style.getValue());
    }

    public static int styleId(String text) {
        switch (text) {
            case "Liquid":
                return 17;
            case "Circuit":
                return 14;
            case "Crystal":
                return 5;
            case "Hologram":
                return 7;
            case "Flame":
                return 3;
            case "Glyph":
                return 2;
            case SOLID:
                return 10;
            case "Honeycomb":
                return 1;
            case "Energy":
                return 13;
            case "Galaxy":
                return 6;
        }

        return 0;
    }

    public boolean isPatternStyle() {
        return !this.style.is(SOLID) && this.getStyleId() != 0;
    }

    public boolean isOutlineActive() {
        return this.outline.getValue() || this.style.is("Outline");
    }

    public int getColor() {
        if (this.isFlame()) {
            return this.fireColor.getValue();
        } else {
            return switch (this.typeColor.getValue()) {
                case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
                case "Custom" -> this.tintColor.getValue();
                default -> ColorUtil.getClientColor1(1);
            };
        }
    }

    @Override
    protected void onEnable() {
        ShaderEspRenderer.getInstance().invalidate();
    }

    @Override
    protected void onDisable() {
        allTargets = Set.of();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        allTargets = Set.of();
        if (this.isEnabled()) {
            ShaderEspRenderer.getInstance().invalidate();
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.world != null && mc.player != null) {
            Set<Entity> allTargets2 = Collections.newSetFromMap(new IdentityHashMap());

            for (Entity entity : mc.world.getEntities()) {
                if (this.shouldRender(entity)) {
                    allTargets2.add(entity);
                }
            }

            allTargets = allTargets2;
        } else {
            allTargets = Set.of();
        }
    }

    public void onRender3D() {
        if (mc.world != null && mc.player != null) {
            if (!allTargets.isEmpty()) {
                Framebuffer framebuffer = mc.getFramebuffer();
                if (framebuffer != null) {
                    Framebuffer customFboReference = this.customFboReference;
                    if (customFboReference != null && customFboReference.getColorAttachmentView() != null) {
                        ShaderEspRenderer shaderEspRenderer = ShaderEspRenderer.getInstance();
                        this.applySettings(shaderEspRenderer.params);
                        shaderEspRenderer.params.softenMask = true;
                        shaderEspRenderer.renderFromFbo(customFboReference, framebuffer.textureWidth, framebuffer.textureHeight);
                    }
                }
            }
        }
    }

    private void applySettings(ShaderEspBlur.Settings helper) {
        helper.color = this.getColor();
        helper.friendEnabled = this.friendColor.getValue();
        helper.friendColor = this.friendTint.getValue();
        helper.opacity = this.opacity.getValue();
        helper.saturation = this.saturation.getValue();
        helper.glowEnabled = this.glow.getValue();
        helper.glowRadius = this.glowRadius.getValue();
        helper.glowStrength = this.glowStrength.getValue();
        helper.glowFalloff = this.glowFalloff.getValue();
        helper.fillEnabled = this.fill.getValue();
        helper.fillOpacity = this.fillOpacity.getValue();
        helper.innerGlow = this.innerGlow.getValue();
        helper.outlineEnabled = this.outline.getValue();
        helper.outlineMode = this.outlineMode.getIndex();
        helper.outlineWidth = this.outlineWidth.getValue().intValue();
        helper.outlineStrength = this.outlineStrength.getValue();
        helper.outlineWhite = this.outlineWhite.getValue();
        helper.pulseEnabled = this.pulse.getValue();
        helper.pulseSpeed = this.pulseSpeed.getValue();
        helper.pulseAmount = this.pulseAmount.getValue();
        if (this.style.is("Outline")) {
            helper.fillEnabled = false;
            helper.outlineEnabled = true;
        }

        if (this.isPatternStyle()) {
            helper.patternView = ModelCapture.view();
            helper.fillEnabled = true;
        }

        helper.shimmerEnabled = this.shimmer.getValue();
        helper.shimmerWidth = this.shimmerWidth.getValue();
        helper.shimmerPeriodSec = this.shimmerPeriod.getValue();
        helper.shimmerBrightness = this.shimmerBrightness.getValue();
    }

    private boolean shouldRender(Entity entity) {
        if (entity == mc.player) {
            return this.localPlayer.getValue() && !mc.options.getPerspective().isFirstPerson();
        } else if (entity.squaredDistanceTo(mc.player) > this.range.getValue() * this.range.getValue()) {
            return false;
        } else if (entity instanceof ItemEntity) {
            return this.droppedItems.getValue();
        } else if (entity instanceof LivingEntity entity2 && entity2.isAlive() && !entity2.isInvisible()) {
            if (entity2 instanceof PlayerEntity player) {
                if (player.getCustomName() != null && player.getCustomName().getString().startsWith("Ghost_")) {
                    return false;
                }

                if (!this.players.getValue()) {
                    return false;
                }

                if (this.ignoreNaked.getValue() && !hasArmor(player)) {
                    return false;
                }

                if (this.ignoreFriends.getValue() && Client.get().friendManager().isFriend(player.getName().getString())) {
                    return false;
                }
            } else if (entity2 instanceof Monster) {
                if (!this.hostiles.getValue()) {
                    return false;
                }
            } else if (!this.creatures.getValue()) {
                return false;
            }

            return this.throughWalls.getValue() || !this.isOccluded(entity2);
        } else {
            return false;
        }
    }

    private boolean isOccluded(LivingEntity entity) {
        Vec3d eyePos = mc.player.getEyePos();
        Box boundingBox = entity.getBoundingBox();
        Vec3d center = boundingBox.getCenter();
        Vec3d[] vecs = new Vec3d[]{center, entity.getEyePos(), new Vec3d(center.x, boundingBox.minY + (boundingBox.maxY - boundingBox.minY) * 0.15, center.z)};

        for (Vec3d end : vecs) {
            HitResult hitResult = mc.world.raycast(new RaycastContext(eyePos, end, ShapeType.COLLIDER, FluidHandling.NONE, mc.player));
            if (hitResult.getType() == Type.MISS) {
                return false;
            }
        }

        return true;
    }

    private static boolean hasArmor(PlayerEntity player) {
        return !player.getEquippedStack(EquipmentSlot.HEAD).isEmpty()
            || !player.getEquippedStack(EquipmentSlot.CHEST).isEmpty()
            || !player.getEquippedStack(EquipmentSlot.LEGS).isEmpty()
            || !player.getEquippedStack(EquipmentSlot.FEET).isEmpty();
    }
}
