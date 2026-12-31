package zelesta.hud.module.impl.hud;

import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.potion.Potion;
import net.minecraft.potion.Potions;
import net.minecraft.registry.entry.RegistryEntry;
import zelesta.hud.hud.Anchor;
import zelesta.hud.hud.HudContext;
import zelesta.hud.hud.HudElement;
import zelesta.hud.hud.PieceSize;
import zelesta.hud.hud.ZelestaHud;
import zelesta.hud.setting.BooleanSetting;
import zelesta.hud.util.ArgbUtil;
import zelesta.topka.features.module.impl.render.Removals;

@Environment(EnvType.CLIENT)
public final class HotbarModule extends HudElement {
    private static final float SLOT_SIZE = 26.0F;
    private static final float DURABILITY_BAR_WIDTH = 18.0F;
    private static final float DURABILITY_BAR_HEIGHT = 2.0F;
    private static final float DURABILITY_BAR_MARGIN = 2.0F;
    private static final float HOTBAR_WIDTH = 266.0F;
    private static final float WIDTH_WITH_OFFHAND = 306.0F;
    private static final float STAT_BAR_HEIGHT = 10.0F;
    private static final float HEALTH_BAR_OFFSET_Y = 3.5F;
    private static final float STAT_BARS_BOTTOM = 13.5F;
    private static final float ABSORPTION_BAR_HEIGHT = 2.5F;
    private static final float XP_BAR_HEIGHT = 2.5F;
    private static final float XP_BAR_GAP = 2.5F;
    private static final float XP_BAR_OFFSET_Y = 16.0F;
    private static final float STATS_HEIGHT = 21.0F;
    private static final float SURVIVAL_HEIGHT = 55.0F;
    private static final float PADDING = 4.0F;
    private static final float HALF_BAR_WIDTH = 131.0F;
    private static final float ARMOR_ROW_HEIGHT = 11.0F;
    private static final int INT_NEG_642131969 = -642131969;
    private final BooleanSetting armorBar = this.add(new BooleanSetting("armor_bar", true));
    private static final ItemStack[] PREVIEW_STACKS = new ItemStack[]{
        new ItemStack(Items.DIAMOND_SWORD),
        new ItemStack(Items.DIAMOND_PICKAXE),
        new ItemStack(Items.SHIELD),
        new ItemStack(Items.GOLDEN_APPLE, 12),
        new ItemStack(Items.COOKED_BEEF, 64),
        new ItemStack(Items.ENDER_PEARL, 16),
        potionStack(Items.SPLASH_POTION, Potions.HEALING, 3),
        new ItemStack(Items.OBSIDIAN, 64),
        potionStack(Items.POTION, Potions.SWIFTNESS, 2)
    };
    private static final ItemStack PREVIEW_OFFHAND = new ItemStack(Items.TOTEM_OF_UNDYING);
    private float displayedHealth = 20.0F;
    private float damageTrailHealth = 20.0F;
    private float lastHealth = 20.0F;
    private long lastDamageMillis = 0L;
    private long lastFrameNanos = 0L;
    private float displayedExperience = 0.0F;
    private float displayedArmor = 0.0F;
    private static final double SLOT_SPRING_RESPONSE = 0.26;
    private static final double SLOT_SPRING_DAMPING = 0.74;
    private static final float SLOT_STRETCH_FACTOR = 0.9F;
    private static final float MAX_SLOT_STRETCH = 10.0F;

    private static ItemStack potionStack(Item item, RegistryEntry<Potion> potion, int count) {
        ItemStack stack = new ItemStack(item, count);
        stack.set(DataComponentTypes.POTION_CONTENTS, new PotionContentsComponent(potion));
        return stack;
    }

    public HotbarModule() {
        super("hotbar", false, Anchor.BOTTOM, 0.0F, -8.0F);
    }

    @Override
    public int icon() {
        return 58412;
    }

    @Override
    protected boolean drawsBackground() {
        return false;
    }

    private void drawSlotBackground(HudContext hudContext, float f, float f2) {
        ZelestaHud.rr(hudContext.penalizedPathLength, f, f2, 26.0F, 26.0F, 6.0F, ZelestaHud.slotFill());
    }

    private void drawSlotItem(HudContext hudContext, float f, float f2, ItemStack stack) {
        if (!stack.isEmpty()) {
            float f3 = 5.0F;
            hudContext.clip(f + 1.0F, f2 + 1.0F, 24.0F, 24.0F);

            try {
                hudContext.item(stack, f + f3, f2 + f3, 16.0F);
            } finally {
                hudContext.unclip();
            }

            if (stack.getCount() > 1) {
                String text = String.valueOf(stack.getCount());
                ZelestaHud.txt(hudContext.penalizedPathLength, hudContext, text, f + 24.0F, f2 + 21.0F, 7.5F, -1, true, 1);
            }

            if (stack.isDamageable()) {
                float f4 = 1.0F - (float)stack.getDamage() / stack.getMaxDamage();
                int i = f4 > 0.5F ? -10497185 : (f4 > 0.25F ? -1653942 : -1547697);
                float f5 = f + 4.0F;
                float f6 = f2 + 26.0F - 2.0F - 2.0F;
                ZelestaHud.rr(hudContext.penalizedPathLength, f5, f6, 18.0F, 2.0F, 1.0F, ZelestaHud.trackFill());
                ZelestaHud.rr(hudContext.penalizedPathLength, f5, f6, 18.0F * Math.clamp(f4, 0.0F, 1.0F), 2.0F, 1.0F, i);
            }
        }
    }

    private void drawHealthAndHunger(HudContext hudContext, ClientPlayerEntity player, float f, float f2, float f3, long lastDamageMillis) {
        float f4 = 4.0F;
        float f5 = HALF_BAR_WIDTH;
        float damageTrailHealth = player != null ? player.getHealth() : 20.0F;
        float f7 = player != null ? Math.max(1.0F, player.getMaxHealth()) : 20.0F;
        float f8 = player != null ? player.getAbsorptionAmount() : 0.0F;
        float f9 = 1.0F - (float)Math.exp(-f3 * 12.0F);
        this.displayedHealth = this.displayedHealth + (damageTrailHealth - this.displayedHealth) * Math.clamp(f9, 0.01F, 1.0F);
        if (damageTrailHealth < this.lastHealth) {
            this.damageTrailHealth = this.lastHealth;
            this.lastDamageMillis = lastDamageMillis;
        } else if (damageTrailHealth > this.lastHealth) {
            this.damageTrailHealth = damageTrailHealth;
        }

        this.lastHealth = damageTrailHealth;
        if (this.damageTrailHealth > damageTrailHealth && lastDamageMillis - this.lastDamageMillis > 400L) {
            float f10 = 1.0F - (float)Math.exp(-f3 * 6.0F);
            this.damageTrailHealth = this.damageTrailHealth + (damageTrailHealth - this.damageTrailHealth) * Math.clamp(f10, 0.01F, 1.0F);
            if (Math.abs(this.damageTrailHealth - damageTrailHealth) < 0.05F) {
                this.damageTrailHealth = damageTrailHealth;
            }
        }

        int i = player != null ? player.getHungerManager().getFoodLevel() : 20;
        float f11 = Math.clamp(i / 20.0F, 0.0F, 1.0F);
        float f12 = f2 + 3.5F;
        if (f8 > 0.0F) {
            float f13 = f5 * Math.clamp(f8 / f7, 0.0F, 1.0F);
            ZelestaHud.rr(hudContext.penalizedPathLength, f, f2, f13, 2.5F, 1.25F, -10496);
        }

        ZelestaHud.rr(hudContext.penalizedPathLength, f, f12, f5, 10.0F, 3.0F, ZelestaHud.trackFill());
        float f14 = f5 * Math.clamp(this.damageTrailHealth / f7, 0.0F, 1.0F);
        if (f14 > 0.0F) {
            ZelestaHud.rr(hudContext.penalizedPathLength, f, f12, f14, 10.0F, 3.0F, -2130728278);
        }

        float f15 = f5 * Math.clamp(this.displayedHealth / f7, 0.0F, 1.0F);
        if (f15 > 0.0F) {
            ZelestaHud.rr(hudContext.penalizedPathLength, f, f12, f15, 10.0F, 3.0F, -637586603);
        }

        String text = String.format(Locale.ROOT, "%.0f", damageTrailHealth);
        ZelestaHud.txt(hudContext.penalizedPathLength, hudContext, text, f + f5 / 2.0F, f12 + 5.0F, 8.0F, -1, true, 2);
        float f16 = f + f5 + f4;
        float f17 = f2 + 3.5F;
        ZelestaHud.rr(hudContext.penalizedPathLength, f16, f17, f5, 10.0F, 3.0F, ZelestaHud.trackFill());
        if (f11 > 0.0F) {
            ZelestaHud.rr(hudContext.penalizedPathLength, f16, f17, f5 * f11, 10.0F, 3.0F, -637558744);
        }

        String text2 = String.valueOf(i);
        ZelestaHud.txt(hudContext.penalizedPathLength, hudContext, text2, f16 + f5 / 2.0F, f17 + 5.0F, 8.0F, -1, true, 2);
    }

    private void drawExperienceBar(HudContext hudContext, ClientPlayerEntity player, float f, float f2, float f3) {
        float f4 = player != null ? player.experienceProgress : 0.65F;
        float f5 = 1.0F - (float)Math.exp(-f3 * 14.0F);
        this.displayedExperience = this.displayedExperience + (f4 - this.displayedExperience) * Math.clamp(f5, 0.01F, 1.0F);
        float f6 = f2 + 16.0F;
        ZelestaHud.rr(hudContext.penalizedPathLength, f, f6, HOTBAR_WIDTH, 2.5F, 1.25F, ZelestaHud.trackFill());
        float f7 = HOTBAR_WIDTH * Math.clamp(this.displayedExperience, 0.0F, 1.0F);
        if (f7 > 0.0F) {
            ZelestaHud.rr(hudContext.penalizedPathLength, f, f6, f7, 2.5F, 1.25F, -12394377);
        }
    }

    @Override
    protected PieceSize measure(HudContext hudContext) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        boolean flag = player == null || !player.isCreative() && !player.isSpectator();
        return new PieceSize(HOTBAR_WIDTH, flag ? SURVIVAL_HEIGHT + (this.armorBar.isOn() ? 11.0F : 0.0F) : 34.0F);
    }

    @Override
    protected void render(HudContext hudContext, float f, float f2) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        boolean flag = player == null || !player.isCreative() && !player.isSpectator();
        boolean flag2 = flag && this.armorBar.isOn();
        float f3 = flag2 ? 11.0F : 0.0F;
        float f4 = flag ? f3 + 21.0F : 0.0F;
        boolean glass = ZelestaHud.isGlass();
        boolean liquidGlass = ZelestaHud.isLiquidGlass();
        boolean flag3 = hudContext != null && hudContext.preview && player == null;
        long currentTimeMillis = System.currentTimeMillis();
        long nanoTime = System.nanoTime();
        float f5 = this.lastFrameNanos > 0L ? Math.clamp((float)(nanoTime - this.lastFrameNanos) / 1.0E9F, 0.001F, 0.1F) : 0.016F;
        this.lastFrameNanos = nanoTime;
        ItemStack stack = player != null ? player.getOffHandStack() : ItemStack.EMPTY;
        boolean flag4 = !stack.isEmpty() || flag3;
        float f6 = Math.clamp(hudContext.animate("hb:offhand", flag4 ? 1.0F : 0.0F, 0.34, 0.9), 0.0F, 1.0F);
        float f7 = 0.0F;
        if (flag2) {
            this.drawArmorBar(hudContext, player, f7, f5);
        }

        if (flag) {
            this.drawHealthAndHunger(hudContext, player, f7, f3, f5, currentTimeMillis);
            if (!Removals.hides("Experience bar")) {
                this.drawExperienceBar(hudContext, player, f7, f3, f5);
            }
        }

        if (f6 > 0.005F) {
            float f8 = -40.0F * f6;
            float getAlpha = hudContext.getAlpha;
            hudContext.getAlpha = getAlpha * f6;
            if (glass) {
                ZelestaHud.drawHudGlass(hudContext, f8, f4, 34.0F, 34.0F, 8.0F);
            }

            if (!liquidGlass) {
                int i = ArgbUtil.fade(ZelestaHud.tileFill(), f6);
                ZelestaHud.rr(hudContext.penalizedPathLength, f8, f4, 34.0F, 34.0F, 8.0F, i);
            }

            this.drawSlotBackground(hudContext, f8 + 4.0F, f4 + 4.0F);
            this.drawSlotItem(hudContext, f8 + 4.0F, f4 + 4.0F, flag3 ? PREVIEW_OFFHAND : stack);
            hudContext.getAlpha = getAlpha;
        }

        if (glass) {
            ZelestaHud.drawHudGlass(hudContext, f7, f4, HOTBAR_WIDTH, 34.0F, 8.0F);
        }

        if (!liquidGlass) {
            ZelestaHud.rr(hudContext.penalizedPathLength, f7, f4, HOTBAR_WIDTH, 34.0F, 8.0F, ZelestaHud.tileFill());
        }

        int i2 = player != null ? player.getInventory().getSelectedSlot() : 0;
        float f9 = hudContext.animate("hb:slot", i2, 0.26, 0.74);
        float velocity = (float)hudContext.spring("hb:slot", i2, 0.26, 0.74).velocity();

        for (int j = 0; j < 9; j++) {
            this.drawSlotBackground(hudContext, f7 + 4.0F + j * 29.0F, f4 + 4.0F);
        }

        float f10 = Math.min(Math.abs(velocity) * SLOT_STRETCH_FACTOR, 10.0F);
        float f11 = 26.0F + f10;
        float f12 = 26.0F - f10 * 0.22F;
        float f13 = f7 + 4.0F + f9 * 29.0F - f10 / 2.0F;
        float f14 = f4 + 4.0F + (26.0F - f12) / 2.0F;
        int i3 = ZelestaHud.A();
        int i4 = i3 & 16777215 | (liquidGlass ? 587202560 : 939524096);
        ZelestaHud.rr(hudContext.penalizedPathLength, f13, f14, f11, f12, 6.0F, i4);
        ZelestaHud.border(hudContext.penalizedPathLength, f13 + 0.75F, f14 + 0.75F, f11 - 1.5F, f12 - 1.5F, 6.0F, 1.5F, i3);

        for (int k = 0; k < 9; k++) {
            ItemStack stack2 = player != null ? player.getInventory().getStack(k) : (flag3 ? PREVIEW_STACKS[k] : ItemStack.EMPTY);
            this.drawSlotItem(hudContext, f7 + 4.0F + k * 29.0F, f4 + 4.0F, stack2);
        }
    }

    private void drawArmorBar(HudContext hudContext, ClientPlayerEntity player, float f, float f2) {
        int i = player != null ? player.getArmor() : 14;
        float f3 = 1.0F - (float)Math.exp(-f2 * 12.0F);
        this.displayedArmor = this.displayedArmor + (i - this.displayedArmor) * Math.clamp(f3, 0.01F, 1.0F);
        ZelestaHud.rr(hudContext.penalizedPathLength, f, 0.0F, HALF_BAR_WIDTH, 10.0F, 3.0F, ZelestaHud.trackFill());
        float f4 = HALF_BAR_WIDTH * Math.clamp(this.displayedArmor / 20.0F, 0.0F, 1.0F);
        if (f4 > 0.0F) {
            ZelestaHud.rr(hudContext.penalizedPathLength, f, 0.0F, f4, 10.0F, 3.0F, -642131969);
        }

        ZelestaHud.txt(hudContext.penalizedPathLength, hudContext, String.valueOf(i), f + 65.5F, 5.0F, 8.0F, -1, true, 2);
    }
}
