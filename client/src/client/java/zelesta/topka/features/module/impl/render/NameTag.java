package zelesta.topka.features.module.impl.render;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.scoreboard.ReadableScoreboardScore;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.number.StyledNumberFormat;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import net.minecraft.util.Atlases;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.joml.Vector4d;
import zelesta.engine.Client;
import zelesta.hud.render.Theme;
import zelesta.hud.util.ArgbUtil;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.utils.NameProtect;
import zelesta.topka.other.manager.event_impl.AttackEvent;
import zelesta.topka.other.manager.event_impl.EventDisplay;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.presence.PlayerPresence;
import zelesta.topka.other.screen.clickgui.GuiGlass;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.logo.Logos;
import zelesta.topka.other.utils.math.ServerUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.other.ProjectionUtil;
import zelesta.topka.other.utils.player.TeamUtil;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.Render2D;
import zelesta.topka.other.utils.render.RenderUtil;
import zelesta.topka.other.utils.render.ViewportScale;
import zelesta.topka.other.utils.render.font.ClientFont;
import zelesta.topka.other.utils.render.font.Fonts;

@ModuleInfo(
    name = "Name Tag",
    category = Category.RENDER,
    desc = "Detailed entity tags"
)
@Environment(EnvType.CLIENT)
public class NameTag extends Module {
    private static final Random RANDOM = Random.create();
    private static final float OUTLINE_WIDTH = 0.6F;
    public BooleanSetting player = new BooleanSetting(this, "Display players", true);
    public BooleanSetting zelestaBadges = new BooleanSetting(this, "Zelesta badges", true).setVisible(() -> this.player.getValue());
    public BooleanSetting anonymous = new BooleanSetting(this, "Anonymous", false).setVisible(() -> this.zelestaBadges.getValue());
    public BooleanSetting ignoreNaked = new BooleanSetting(this, "Ignore unarmored players", false)
        .setVisible(() -> this.player.getValue());
    public BooleanSetting handItems = new BooleanSetting(this, "Held items", false).setVisible(() -> this.player.getValue());
    public BooleanSetting showHealth = new BooleanSetting(this, "Health", true).setVisible(() -> this.player.getValue());
    public ModeSetting hpMode = new ModeSetting(this, "HP style", "Number", "Bar", "Both").setVisible(() -> this.showHealth.getValue());
    public BooleanSetting showArmor = new BooleanSetting(this, "Armor", true).setVisible(() -> this.player.getValue());
    public BooleanSetting showEnchants = new BooleanSetting(this, "Enchants", true)
        .setVisible(() -> this.showArmor.getValue() || this.handItems.getValue());
    public BooleanSetting showEffects = new BooleanSetting(this, "Effects", true).setVisible(() -> this.player.getValue());
    public BooleanSetting showDistance = new BooleanSetting(this, "Distance", false).setVisible(() -> this.player.getValue());
    public BooleanSetting showPing = new BooleanSetting(this, "Ping", false).setVisible(() -> this.player.getValue());
    public BooleanSetting selfTag = new BooleanSetting(this, "Self tag", true).setVisible(() -> this.player.getValue());
    public BooleanSetting mobs = new BooleanSetting(this, "Display mobs", true);
    public BooleanSetting items = new BooleanSetting(this, "Display items", true);
    public BooleanSetting shulkerContents = new BooleanSetting(this, "Shulker contents", false).setVisible(() -> this.items.getValue());
    public SliderSetting scale = new SliderSetting(this, "Scale", 1.0F, 0.5F, 2.0F, 0.05F);
    public ColorSetting friendColor = new ColorSetting(this, "Friend color", -13577896);
    public ModeSetting teammates = new ModeSetting(this, "Teammates", "Normal", "Team color", "Hide")
        .setVisible(() -> this.player.getValue());
    public ColorSetting teammateColor = new ColorSetting(this, "Teammate color", -13395457)
        .setVisible(() -> this.teammates.is("Team color"));
    public BooleanSetting fill = new BooleanSetting(this, "Fill", true);
    public BooleanSetting predictHealth = new BooleanSetting(this, "Predict health", true).setVisible(() -> this.showHealth.getValue());
    private final List<Entity> entities = new ArrayList<>();
    private final HealthTracker healthTracker = new HealthTracker();
    private final WeakHashMap<PlayerEntity, Float> weakHashMap = new WeakHashMap<>();
    private final WeakHashMap<ItemStack, Optional<Sprite>> spriteCache = new WeakHashMap<>();
    private int ticksSinceCacheClear;
    private static final int MAX_LAYER_AREAS = 64;
    private final float[] occupiedRects = new float[256];
    private int layerAreaCount;
    private boolean hasDrawnLayer;
    private static final Pattern NUMBER_PATTERN = Pattern.compile("\\d+(?:\\.\\d+)?");
    private static final Pattern FORMATTING_PATTERN = Pattern.compile("§#[0-9A-Fa-f]{6}|§.");
    private static final int INT_NEG_10742 = -10742;

    public static NameTag get() {
        return Instance.get(NameTag.class);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.entities.clear();
        this.healthTracker.clear();
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (event.getTarget() instanceof LivingEntity entity) {
            this.healthTracker.onOwnAttack(entity);
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (!event.isSend()) {
            this.healthTracker.onPacket(event.getPacket());
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        this.entities.clear();
        if (mc.world != null) {
            this.healthTracker.tick(mc.world.getPlayers());
            if (++this.ticksSinceCacheClear >= 100) {
                this.ticksSinceCacheClear = 0;
                this.spriteCache.clear();
            }

            for (Entity entity : mc.world.getEntities()) {
                if (entity instanceof PlayerEntity player) {
                    if (this.player.getValue()
                        && (player.getCustomName() == null || !player.getCustomName().getString().startsWith("Ghost_"))
                        && (!this.ignoreNaked.getValue() || hasArmor(player))
                        && (player != mc.player || this.selfTag.getValue())
                        && (!this.teammates.is("Hide") || !this.isTeammate(player))) {
                        this.entities.add(entity);
                    }
                } else if (entity instanceof LivingEntity) {
                    if (this.mobs.getValue()) {
                        this.entities.add(entity);
                    }
                } else if (entity instanceof ItemEntity && this.items.getValue()) {
                    this.entities.add(entity);
                }
            }
        }
    }

    @EventHandler(
        priority = 500
    )
    public void onRender(EventDisplay event) {
        float partialTicks = event.getPartialTicks();
        if (mc.world != null && mc.player != null && !this.entities.isEmpty()) {
            float scale = this.scale.getValue();
            this.hasDrawnLayer = false;
            this.layerAreaCount = 0;
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            this.entities.sort(Comparator.comparingDouble(entity -> -entity.squaredDistanceTo(cameraPos)));

            for (Entity entity2 : this.entities) {
                Vector4d vector4D = ProjectionUtil.getVector4D(entity2, partialTicks);
                float distanceTo = (float)mc.gameRenderer.getCamera().getCameraPos().distanceTo(entity2.getBoundingBox().getCenter());
                if (!ProjectionUtil.cantSee(vector4D) && !(distanceTo < 1.0F)) {
                    this.drawNameTag(entity2, vector4D, distanceTo, scale);
                }
            }

            if (this.hasDrawnLayer) {
                Client.get().render2D().flushAll();
            }
        }
    }

    private boolean isTeammate(PlayerEntity player) {
        return mc.player != null && player != mc.player && TeamUtil.isTeammate(mc.player, player);
    }

    private void separateIfOverlapping(float f, float f2, float f3, float f4, boolean flag2) {
        boolean flag3 = flag2 || !this.hasDrawnLayer || this.layerAreaCount == MAX_LAYER_AREAS;

        for (int i = 0; i < this.layerAreaCount && !flag3; i++) {
            int i2 = i * 4;
            flag3 = f < this.occupiedRects[i2 + 2]
                && this.occupiedRects[i2] < f3
                && f2 < this.occupiedRects[i2 + 3]
                && this.occupiedRects[i2 + 1] < f4;
        }

        if (flag3) {
            Client.get().render2D().separateLayers();
            this.layerAreaCount = 0;
        }

        this.hasDrawnLayer = true;
        int i3 = this.layerAreaCount++ * 4;
        this.occupiedRects[i3] = f;
        this.occupiedRects[i3 + 1] = f2;
        this.occupiedRects[i3 + 2] = f3;
        this.occupiedRects[i3 + 3] = f4;
    }

    private void drawNameTag(Entity entity, Vector4d vector4d, float f, float f2) {
        float f3 = 3.0F * f2;
        float f4 = 6.0F * f2;
        float f5 = 16.0F * f2;
        float f6 = 2.0F * f2;
        float f7 = 8.0F * f2;
        float f8 = 6.0F * f2;
        float f9 = 4.5F * f2;
        float f10 = 4.0F * f2;
        float f11 = 4.5F * f2;
        float f12 = 7.0F * f2;
        float f13 = 0.8F * f2;
        float f14 = f9 + 0.5F * f2;
        ClientFont sf_bold = Fonts.sf_bold;
        ClientFont sf_medium = Fonts.sf_medium;
        boolean isFriend = false;
        boolean flag3 = false;
        float f15 = 0.0F;
        float f16 = 0.0F;
        float f17 = 0.0F;
        float f18 = 0.0F;
        float f19 = 0.0F;
        String formatHealth2 = null;
        String text2 = null;
        int healthColor2 = 0;
        String text3 = null;
        int pingColor = 0;
        String text4 = null;
        List<ItemStack> stacks = List.of();
        List<List<Line>> lines = List.of();
        List<StatusEffectInstance> statusEffectInstances = List.of();
        ItemStack empty = ItemStack.EMPTY;
        String displayName;
        if (entity instanceof PlayerEntity entity2) {
            isFriend = Client.get().friendManager().isFriend(entity2.getName().getString());
            displayName = this.displayName(entity2);
            flag3 = !isFriend && this.teammates.is("Team color") && this.isTeammate(entity2);
            if (isFriend || flag3) {
                displayName = FORMATTING_PATTERN.matcher(displayName).replaceAll("");
            }

            if (this.showHealth.getValue()) {
                float[] displayedHealth = this.displayedHealth(entity2);
                f15 = displayedHealth[0];
                f16 = displayedHealth[1];
                f17 = displayedHealth[2];
            }

            int i3 = this.showPing.getValue() ? this.latencyOf(entity2) : 0;
            if (i3 > 0) {
                text3 = i3 + "ms";
                pingColor = this.pingColor(i3);
            }

            if (this.showDistance.getValue() && entity2 != mc.player) {
                text4 = String.format("%.1fm", mc.player.distanceTo(entity2));
            }

            stacks = this.equipmentOf(entity2);
            lines = new ArrayList();

            for (ItemStack stack : stacks) {
                lines.add(this.enchantmentLines(stack));
            }

            if (this.showEffects.getValue()) {
                statusEffectInstances = new ArrayList<>(entity2.getStatusEffects());
            }
        } else if (entity instanceof LivingEntity entity3) {
            displayName = entity3.getType().getName().getString();
            if (this.showHealth.getValue()) {
                float[] displayedHealth2 = this.displayedHealth(entity3);
                f15 = displayedHealth2[0];
                f16 = displayedHealth2[1];
                f17 = displayedHealth2[2];
            }
        } else {
            if (!(entity instanceof ItemEntity itemEntity)) {
                return;
            }

            ItemStack stack2 = itemEntity.getStack();
            empty = stack2;
            displayName = toColoredString(stack2.getFormattedName()) + "§7 x§f" + stack2.getCount();
        }

        if (f17 > 0.0F) {
            float f20 = Math.max(f17, f15 + f16);
            f18 = MathHelper.clamp(f15 / f20, 0.0F, 1.0F);
            f19 = MathHelper.clamp(f16 / f20, 0.0F, 1.0F - f18);
            formatHealth2 = formatHealth(f15);
            healthColor2 = healthColor(f15 / f17);
            if (f16 > 0.05F) {
                text2 = "+" + formatHealth(f16);
            }
        }

        boolean flag4 = formatHealth2 != null && !this.hpMode.getValue().equals("Bar");
        boolean flag5 = formatHealth2 != null && !this.hpMode.getValue().equals("Number");
        float f21 = 3.0F * f2;
        float f22 = flag4 ? sf_bold.getWidth(formatHealth2, f8) : 0.0F;
        float f23 = flag4 && text2 != null ? sf_bold.getWidth(text2, f8) : 0.0F;
        float f24 = flag4 ? f22 + f21 * 2.0F + (text2 != null ? f23 + 2.0F * f2 : 0.0F) : 0.0F;
        float f25 = 0.0F;
        if (flag4) {
            f25 += f24 + f3;
        }

        if (text3 != null) {
            f25 += sf_medium.getWidth(text3, f8) + f3;
        }

        if (text4 != null) {
            f25 += sf_medium.getWidth(text4, f8) + f3;
        }

        if (f25 > 0.0F) {
            f25 -= f3;
        }

        int i4 = 0;
        boolean flag6 = false;

        for (int j = 0; j < stacks.size(); j++) {
            ItemStack stack3 = stacks.get(j);
            if (!stack3.isEmpty()) {
                flag6 = true;
            }

            i4 = Math.max(i4, ((List)lines.get(j)).size());
        }

        boolean flag7 = false;

        for (ItemStack stack4 : stacks) {
            if (stack4.isDamageable() && stack4.isDamaged()) {
                flag7 = true;
            }
        }

        boolean flag8 = this.zelestaBadges.getValue()
            && entity instanceof PlayerEntity player
            && (player == mc.player ? !this.anonymous.getValue() : PlayerPresence.isOnline(player.getUuid()));
        float f26 = 2.0F * ViewportScale.get();
        int i5 = Math.max(1, Math.round(11.0F * f2 * f26));
        float f27 = i5 / f26;
        float f28 = flag8 ? f27 + f3 : 0.0F;
        float width = sf_bold.getWidth(displayName, f7);
        float f29 = f28 + width + (f25 > 0.0F ? f3 * 2.0F + f13 + f25 : 0.0F);
        float f30 = f7 + f11 * 2.0F + (flag5 ? f6 + 1.5F * f2 : 0.0F);
        float f31 = f29 + f12 * 2.0F;
        float centerX = (float)ProjectionUtil.centerX(vector4d);
        float f33 = (float)vector4d.y - 2.0F * f2 - this.hatHeight(entity, vector4d);
        float f34 = centerX - f31 / 2.0F;
        float f35 = f33 - f30;
        float f36 = flag6 && i4 > 0 ? i4 * f14 + f3 : 0.0F;
        float f37 = flag6 ? f36 + f5 + (flag7 ? f6 + 0.3F * f2 : 0.0F) : 0.0F;
        float f38 = f35 - f3 - f37;
        float f39 = centerX - ((f5 + f3) * stacks.size() - f3) / 2.0F;
        float f40 = f38 + f36;
        float f41 = flag6 ? f38 - f3 : f35 - f3;
        float f42 = f41 - f10 - 0.5F * f2 - f5;
        float f43 = centerX - ((f5 + f3) * statusEffectInstances.size() - f3) / 2.0F;
        boolean flag9 = this.shulkerContents.getValue() && empty.contains(DataComponentTypes.CONTAINER);
        float f44 = (f5 + f3) * Math.max(stacks.size(), statusEffectInstances.size());
        float f45 = Math.max(f31, f44) / 2.0F + f5;
        this.separateIfOverlapping(
            centerX - f45, Math.min(f35, Math.min(f38, f42)) - 2.0F * f2, centerX + f45, f35 + f30 + 2.0F * f2, flag9
        );

        for (int k = 0; k < stacks.size(); k++) {
            ItemStack stack5 = stacks.get(k);
            float f46 = f39 + k * (f5 + f3);
            if (!stack5.isEmpty()) {
                Sprite sprite = this.itemSprite(stack5);
                if (sprite != null) {
                    Render2D.drawSprite(sprite, f46, f40, f5, f5, ColorUtil.getColor(255), true);
                }

                if (stack5.isDamageable() && stack5.isDamaged()) {
                    float f47 = 1.0F - (float)stack5.getDamage() / stack5.getMaxDamage();
                    float f48 = f40 + f5 + 0.3F * f2;
                    float f49 = f46 + 2.0F * f2;
                    float f50 = f5 - 4.0F * f2;
                    RenderUtil.Shapes.rect(f49, f48, f50, f6, panelColor(), f6 / 2.0F);
                    RenderUtil.Shapes.rect(f49, f48, Math.max(f6, f50 * f47), f6, healthColor(f47), f6 / 2.0F);
                }
            }
        }

        SpriteAtlasTexture spriteAtlasTexture = mc.getAtlasManager() != null ? mc.getAtlasManager().getAtlasTexture(Atlases.GUI) : null;

        for (StatusEffectInstance statusEffectInstance : statusEffectInstances) {
            Identifier effectTexture = InGameHud.getEffectTexture(statusEffectInstance.getEffectType());
            if (spriteAtlasTexture != null) {
                Sprite sprite2 = spriteAtlasTexture.getSprite(effectTexture);
                if (sprite2 != null) {
                    Render2D.drawSprite(sprite2, f43, f42, f5, f5, ColorUtil.getColor(255), true);
                }
            }

            f43 += f5 + f3;
        }

        boolean glass = GuiGlass.isGlass();
        if (this.fill.getValue()) {
            drawPanel(f34, f35, f31, f30, f4, f2);
        }

        float f51 = f35 + f11;
        if (flag8) {
            float f52 = Math.round((f34 + f12) * f26) / f26;
            float f53 = Math.round((f51 + (f7 - f27) / 2.0F) * f26) / f26;
            Draw2D.texture(Logos.nametagLogo(i5), f52, f53, f27, f27, 1.0F, 0.0F, -1, true);
        }

        float f54 = f34 + f12 + f28;
        int i6 = isFriend ? this.friendColor.getValue() : (flag3 ? this.teammateColor.getValue() : GuiGlass.textBright(1.0F, glass));
        sf_bold.draw(displayName, f54, f51, f7, i6);
        if (flag5) {
            float f55 = f34 + f12;
            float f56 = f31 - f12 * 2.0F;
            float f57 = f35 + f30 - f11 * 0.75F - f6;
            RenderUtil.Shapes.rect(f55, f57, f56, f6, slotColor(), f6 / 2.0F);
            if (f18 > 0.0F) {
                RenderUtil.Shapes.rect(f55, f57, Math.max(f6, f56 * f18), f6, healthColor2, f6 / 2.0F);
            }

            if (f19 > 0.0F) {
                RenderUtil.Shapes.rect(f55 + f56 * f18, f57, Math.max(f6, f56 * f19), f6, -10742, f6 / 2.0F);
            }
        }

        if (f25 > 0.0F) {
            float f58 = f54 + width + f3;
            RenderUtil.Shapes.rect(f58, f51 + f2, f13, f7 - 2.0F * f2, GuiGlass.textSecondary(0.35F, glass), f13 / 2.0F);
            f58 += f13 + f3;
            float f59 = f51 + (f7 - f8) / 2.0F;
            if (flag4) {
                float f60 = f8 + 2.4F * f2;
                float f61 = f51 + (f7 - f60) / 2.0F;
                RenderUtil.Shapes.rect(f58, f61, f24, f60, ColorUtil.replAlpha(healthColor2, 0.16F), f60 / 2.0F);
                sf_bold.draw(formatHealth2, f58 + f21, f59, f8, healthColor2);
                if (text2 != null) {
                    sf_bold.draw(text2, f58 + f21 + f22 + 2.0F * f2, f59, f8, -10742);
                }

                f58 += f24 + f3;
            }

            if (text3 != null) {
                sf_medium.draw(text3, f58, f59, f8, pingColor);
                f58 += sf_medium.getWidth(text3, f8) + f3;
            }

            if (text4 != null) {
                sf_medium.draw(text4, f58, f59, f8, GuiGlass.textSecondary(1.0F, glass));
            }
        }

        if (flag6 && i4 > 0) {
            for (int l = 0; l < stacks.size(); l++) {
                List<Line> lines2 = (List)lines.get(l);
                if (!lines2.isEmpty()) {
                    float f62 = f39 + l * (f5 + f3);
                    float f63 = f38 + (i4 - lines2.size()) * f14;

                    for (Line line : lines2) {
                        float width2 = sf_medium.getWidth(line.text(), f9);
                        float f64 = f62 + f5 / 2.0F - width2 / 2.0F;
                        float f65 = f9 + 0.6F * f2;
                        RenderUtil.Shapes.rect(
                            f64 - 1.5F * f2, f63 - 0.3F * f2, width2 + 3.0F * f2, f65, panelColor(), f65 / 2.0F
                        );
                        sf_medium.draw(line.text(), f64, f63, f9, line.color());
                        f63 += f14;
                    }
                }
            }
        }

        for (int m = 0; m < stacks.size(); m++) {
            ItemStack stack6 = stacks.get(m);
            if (!stack6.isEmpty() && stack6.getCount() > 1) {
                String text6 = String.valueOf(stack6.getCount());
                float width3 = sf_medium.getWidth(text6, f9 * 0.9F);
                sf_medium.draw(
                    text6,
                    f39 + m * (f5 + f3) + f5 - width3,
                    f40 + f5 - f9 * 0.9F,
                    f9 * 0.9F,
                    ColorUtil.getColor(255)
                );
            }
        }

        float f66 = centerX - ((f5 + f3) * statusEffectInstances.size() - f3) / 2.0F;

        for (StatusEffectInstance statusEffectInstance2 : statusEffectInstances) {
            int amplifier = statusEffectInstance2.getAmplifier();
            String text7 = amplifier > 0 ? this.romanNumeral(amplifier + 1) : "";
            if (!text7.isEmpty()) {
                sf_bold.draw(text7, f66 + 0.5F * f2, f42 + 0.5F * f2, f10 + f2, ColorUtil.getColor(255));
            }

            String formatDuration = this.formatDuration(statusEffectInstance2);
            float width4 = sf_medium.getWidth(formatDuration, f10);
            sf_medium.draw(formatDuration, f66 + f5 / 2.0F - width4 / 2.0F, f42 + f5 + 0.5F * f2, f10, ColorUtil.getColor(235, 0.85F));
            f66 += f5 + f3;
        }

        if (flag9) {
            this.drawContainerPreview(empty, centerX, f35 + f30, f2);
            Client.get().render2D().flushAll();
            this.layerAreaCount = 0;
        }
    }

    private float hatHeight(Entity entity, Vector4d vector4d) {
        Hats hats = Hats.get();
        if (entity instanceof PlayerEntity player && hats.appliesTo(player)) {
            float f = (float)(vector4d.w - vector4d.y) / entity.getHeight();
            return hats.topExtension() * f;
        } else {
            return 0.0F;
        }
    }

    private void drawContainerPreview(ItemStack stack, float f, float f2, float f3) {
        ContainerComponent containerComponent = stack.get(DataComponentTypes.CONTAINER);
        if (containerComponent != null) {
            List<ItemStack> stacks = containerComponent.stream().toList();
            boolean flag2 = false;

            for (ItemStack stack2 : stacks) {
                if (!stack2.isEmpty()) {
                    flag2 = true;
                    break;
                }
            }

            if (flag2) {
                float f4 = 2.0F * f3;
                float f5 = 11.0F * f3;
                int b = 9;
                int i = (stacks.size() + b - 1) / b;
                float f6 = b * f5 + (b - 1) * f4 + 6.0F * f3;
                float f7 = i * f5 + (i - 1) * f4 + 6.0F * f3;
                float f8 = f - f6 / 2.0F;
                float f9 = f2 + 3.0F * f3;
                if (this.fill.getValue()) {
                    drawPanel(f8, f9, f6, f7, 6.0F * f3, f3);
                }

                for (int j = 0; j < stacks.size(); j++) {
                    ItemStack stack3 = stacks.get(j);
                    if (!stack3.isEmpty()) {
                        Sprite sprite = this.itemSprite(stack3);
                        if (sprite != null) {
                            int i2 = j % b;
                            int i3 = j / b;
                            Render2D.drawSprite(
                                sprite,
                                f8 + 3.0F * f3 + i2 * (f5 + f4),
                                f9 + 3.0F * f3 + i3 * (f5 + f4),
                                f5,
                                f5,
                                ColorUtil.getColor(255),
                                true
                            );
                        }
                    }
                }
            }
        }
    }

    private Sprite itemSprite(ItemStack stack) {
        return stack != null && !stack.isEmpty() && mc.world != null ? this.spriteCache.computeIfAbsent(stack, stack2 -> {
            try {
                ItemRenderState renderState = new ItemRenderState();
                mc.getItemModelManager().clearAndUpdate(renderState, stack2, ItemDisplayContext.GUI, mc.world, null, 0);
                return Optional.ofNullable(renderState.getParticleSprite(RANDOM));
            } catch (Exception exception) {
                return Optional.empty();
            }
        }).orElse(null) : null;
    }

    private List<ItemStack> equipmentOf(PlayerEntity player) {
        List<ItemStack> stacks = new ArrayList<>();
        if (this.showArmor.getValue()) {
            stacks.add(player.getEquippedStack(EquipmentSlot.HEAD));
            stacks.add(player.getEquippedStack(EquipmentSlot.CHEST));
            stacks.add(player.getEquippedStack(EquipmentSlot.LEGS));
            stacks.add(player.getEquippedStack(EquipmentSlot.FEET));
        }

        if (this.handItems.getValue()) {
            stacks.add(player.getMainHandStack());
            stacks.add(player.getOffHandStack());
        }

        return stacks;
    }

    private List<Line> enchantmentLines(ItemStack stack) {
        if (this.showEnchants.getValue() && stack != null && !stack.isEmpty()) {
            ItemEnchantmentsComponent enchantments = stack.getEnchantments();
            if (enchantments.isEmpty()) {
                return List.of();
            } else {
                List<Line> lines = new ArrayList<>();

                for (RegistryEntry<Enchantment> enchantment : enchantments.getEnchantments()) {
                    if (lines.size() >= 3) {
                        break;
                    }

                    int level = enchantments.getLevel(enchantment);
                    String enchantmentName = this.enchantmentName(enchantment);
                    String string = this.abbreviateEnchantment(enchantmentName);
                    String text2 = level > 1 ? string + " " + this.romanNumeral(level) : string;
                    int color = enchantmentName.contains("curse")
                        ? ColorUtil.getColor(255, 70, 70)
                        : (this.isSingleLevelEnchantment(enchantmentName) ? ColorUtil.getColor(255, 215, 0) : ColorUtil.getColor(255));
                    lines.add(new Line(text2, color));
                }

                return lines;
            }
        } else {
            return List.of();
        }
    }

    private String enchantmentName(RegistryEntry<Enchantment> registryEntry) {
        String idAsString = registryEntry.getIdAsString();
        int i = idAsString.indexOf(58);
        return i >= 0 ? idAsString.substring(i + 1) : idAsString;
    }

    private boolean isSingleLevelEnchantment(String text) {
        return text.equals("mending")
            || text.equals("silk_touch")
            || text.equals("infinity")
            || text.equals("flame")
            || text.equals("channeling")
            || text.equals("multishot");
    }

    private String abbreviateEnchantment(String text) {
        switch (text) {
            case "aqua_affinity":
                return "AA";
            case "channeling":
                return "Chan";
            case "fire_protection":
                return "FProt";
            case "protection":
                return "Prot";
            case "sharpness":
                return "Sharp";
            case "bane_of_arthropods":
                return "BoA";
            case "quick_charge":
                return "QC";
            case "multishot":
                return "Multi";
            case "sweeping_edge":
            case "sweeping":
                return "Sweep";
            case "curse_of_vanishing":
                return "CoV";
            case "thorns":
                return "Thorns";
            case "fire_aspect":
                return "FA";
            case "curse_of_binding":
                return "CoB";
            case "fortune":
                return "Fort";
            case "piercing":
                return "Pierce";
            case "impaling":
                return "Imp";
            case "feather_falling":
                return "FF";
            case "flame":
                return "Flame";
            case "power":
                return "Pow";
            case "punch":
                return "Punch";
            case "smite":
                return "Smite";
            case "infinity":
                return "Inf";
            case "looting":
                return "Loot";
            case "loyalty":
                return "Loyal";
            case "silk_touch":
                return "Silk";
            case "projectile_protection":
                return "PProt";
            case "respiration":
                return "Resp";
            case "mending":
                return "Mend";
            case "efficiency":
                return "Eff";
            case "knockback":
                return "KB";
            case "swift_sneak":
                return "Sneak";
            case "riptide":
                return "Rip";
            case "blast_protection":
                return "BProt";
            case "unbreaking":
                return "Unbr";
            case "depth_strider":
                return "DS";
            case "frost_walker":
                return "FW";
            case "soul_speed":
                return "SS";
        }

        return text.length() > 6 ? text.substring(0, 6) : text;
    }

    private String romanNumeral(int i) {
        return switch (i) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            case 6 -> "VI";
            default -> String.valueOf(i);
        };
    }

    private String formatDuration(StatusEffectInstance statusEffectInstance) {
        if (statusEffectInstance.isInfinite()) {
            return "**:**";
        } else {
            int i = statusEffectInstance.getDuration() / 20;
            return String.format("%d:%02d", i / 60, i % 60);
        }
    }

    private int pingColor(int i) {
        return i < 80 ? Theme.positive : (i < 150 ? Theme.warning : Theme.danger);
    }

    private String displayName(PlayerEntity player) {
        NameProtect nameProtect = Client.get().moduleManager().get(NameProtect.class);
        boolean flag2 = nameProtect.isEnabled() && nameProtect.friends.getValue() && Client.get().friendManager().isFriend(player.getNameForScoreboard());
        String text = flag2 ? "Friend" : toColoredString(player.getDisplayName()).replace("⚡", "");
        return NameProtect.apply(text);
    }

    private int latencyOf(PlayerEntity player) {
        if (mc.getNetworkHandler() == null) {
            return 0;
        } else {
            PlayerListEntry playerListEntry = mc.getNetworkHandler().getPlayerListEntry(player.getUuid());
            return playerListEntry == null ? 0 : playerListEntry.getLatency();
        }
    }

    public static boolean hasArmor(PlayerEntity player) {
        return !player.getEquippedStack(EquipmentSlot.HEAD).isEmpty()
            || !player.getEquippedStack(EquipmentSlot.CHEST).isEmpty()
            || !player.getEquippedStack(EquipmentSlot.LEGS).isEmpty()
            || !player.getEquippedStack(EquipmentSlot.FEET).isEmpty();
    }

    public float[] displayedHealth(LivingEntity entity) {
        float max = Math.max(1.0F, entity.getMaxHealth());
        if (ServerUtil.isCopyTime()) {
            return new float[]{entity.getHealth(), 0.0F, max};
        } else {
            if (entity instanceof PlayerEntity scoreHolder && scoreHolder != mc.player) {
                Float floatValue = this.scoreboardHealth(scoreHolder);
                if (floatValue != null) {
                    float f = this.weakHashMap.merge(scoreHolder, Math.max(floatValue, max), Math::max);
                    return new float[]{Math.max(floatValue, 0.0F), entity.getAbsorptionAmount(), f};
                }

                float[] floats = this.predictHealth.getValue() ? this.healthTracker.get(scoreHolder) : null;
                if (floats != null) {
                    return new float[]{floats[0], floats[1], max};
                }
            }

            return new float[]{MathHelper.clamp(entity.getHealth(), 0.0F, max), entity.getAbsorptionAmount(), max};
        }
    }

    private Float scoreboardHealth(PlayerEntity scoreHolder) {
        ScoreboardObjective objective = mc.world == null ? null : mc.world.getScoreboard().getObjectiveForSlot(ScoreboardDisplaySlot.BELOW_NAME);
        if (objective == null) {
            return null;
        } else {
            ReadableScoreboardScore score = mc.world.getScoreboard().getScore(scoreHolder, objective);
            if (score == null) {
                return null;
            } else {
                MutableText formattedScore = ReadableScoreboardScore.getFormattedScore(score, objective.getNumberFormatOr(StyledNumberFormat.EMPTY));
                Matcher matcher = NUMBER_PATTERN.matcher(formattedScore.getString());
                return matcher.find() ? Float.parseFloat(matcher.group()) : null;
            }
        }
    }

    private static int healthColor(float value) {
        value = MathHelper.clamp(value, 0.0F, 1.0F);
        return value < 0.5F
            ? ArgbUtil.lerp(Theme.danger, Theme.warning, value * 2.0F)
            : ArgbUtil.lerp(Theme.warning, Theme.positive, (value - 0.5F) * 2.0F);
    }

    private static int panelColor() {
        return ColorUtil.getColor(8, 8, 10, 0.55F);
    }

    private static int slotColor() {
        return 452984831;
    }

    private static String formatHealth(float f) {
        float f2 = Math.round(f * 2.0F) / 2.0F;
        return f2 == (int)f2 ? String.valueOf((int)f2) : String.format("%.1f", f2);
    }

    private static void drawPanel(float f, float f2, float f3, float f4, float f5, float f6) {
        int client = ColorUtil.client();
        int color3;
        int color4;
        if (GuiGlass.isBlack()) {
            color3 = ColorUtil.getColor(0, 0, 0, 0.86F);
            color4 = ColorUtil.getColor(28, 28, 32, 1.0F);
        } else if (GuiGlass.isMirageGlass()) {
            color3 = ColorUtil.getColor(10, 12, 18, 0.5F);
            color4 = ColorUtil.replAlpha(client, 0.38F);
        } else if (GuiGlass.isTintGlass()) {
            color3 = ColorUtil.overCol(ColorUtil.getColor(8, 8, 10, 0.62F), ColorUtil.replAlpha(client, 0.62F), 0.22F);
            color4 = ColorUtil.replAlpha(client, 0.55F);
        } else {
            color3 = ColorUtil.getColor(16, 16, 19, 0.7F);
            color4 = ColorUtil.getColor(255, 0.09F);
        }

        Draw2D.rect(f, f2, f3, f4, color3, f5);
        if (GuiGlass.isGlass()) {
            int color = ColorUtil.getColor(255, 0.05F);
            int color2 = ColorUtil.getColor(0, 0.0F);
            Draw2D.gradientRect(f, f2, f3, f4, new int[]{color, color, color2, color2}, f5);
        }

        if (!GuiGlass.isGlass() || GuiGlass.hasGlassOutline()) {
            Draw2D.outline(f, f2, f3, f4, 0.6F * f6, color4, f5);
        }
    }

    private static String toColoredString(Text text) {
        StringBuilder builder = new StringBuilder();
        text.visit((style, text2) -> {
            TextColor color = style.getColor();
            if (color != null) {
                builder.append("§#").append(String.format("%06X", color.getRgb()));
            }

            builder.append(text2);
            return Optional.empty();
        }, Style.EMPTY);
        return builder.toString();
    }

    @Environment(EnvType.CLIENT)
    private record Line(String text, int color) {
    }
}
