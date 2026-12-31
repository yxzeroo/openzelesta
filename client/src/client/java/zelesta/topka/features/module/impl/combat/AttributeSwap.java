package zelesta.topka.features.module.impl.combat;

import java.util.Optional;
import java.util.function.Predicate;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.MaceItem;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.EntityTypeTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.util.Identifier;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.AttackEvent;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Attribute Swap",
    desc = "Swaps to best weapon",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class AttributeSwap extends Module {
    private static final TagKey<Item> SPEARS = TagKey.of(RegistryKeys.ITEM, Identifier.of("minecraft", "spears"));
    private static final Identifier LUNGE = Identifier.of("minecraft", "lunge");
    private static final Identifier WIND_BURST = Identifier.of("minecraft", "wind_burst");
    private final ModeSetting mode = new ModeSetting(this, "Mode", "Simple", "Smart");
    private final SliderSetting targetSlot = new SliderSetting(this, "Target slot", 1.0F, 1.0F, 9.0F, 1.0F)
        .setVisible(() -> this.mode.is("Simple"));
    private final BooleanSetting swapBack = new BooleanSetting(this, "Swap back", true);
    private final SliderSetting swapBackDelay = new SliderSetting(this, "Swap back delay", 2.0F, 0.0F, 20.0F, 1.0F)
        .setVisible(this.swapBack::getValue);
    private final BooleanSetting shieldBreaker = new BooleanSetting(this, "Shield breaker", true).setVisible(() -> this.mode.is("Smart"));
    private final BooleanSetting durabilitySaver = new BooleanSetting(this, "Durability saver", true)
        .setVisible(() -> this.mode.is("Smart"));
    private final BooleanSetting swordSwapping = new BooleanSetting(this, "Sword swapping", true).setVisible(() -> this.mode.is("Smart"));
    private final BooleanSetting maceSwapping = new BooleanSetting(this, "Mace swapping", true).setVisible(() -> this.mode.is("Smart"));
    private final BooleanSetting spearSwapping = new BooleanSetting(this, "Spear swapping", true).setVisible(() -> this.mode.is("Smart"));
    private final BooleanSetting fireAspect = new BooleanSetting(this, "Fire aspect", true)
        .setVisible(() -> this.mode.is("Smart") && this.swordSwapping.getValue());
    private final BooleanSetting looting = new BooleanSetting(this, "Looting", true)
        .setVisible(() -> this.mode.is("Smart") && this.swordSwapping.getValue());
    private final BooleanSetting sharpness = new BooleanSetting(this, "Sharpness", true)
        .setVisible(() -> this.mode.is("Smart") && this.swordSwapping.getValue());
    private final BooleanSetting smite = new BooleanSetting(this, "Smite", true)
        .setVisible(() -> this.mode.is("Smart") && this.swordSwapping.getValue());
    private final BooleanSetting baneOfArthropods = new BooleanSetting(this, "Bane of arthropods", true)
        .setVisible(() -> this.mode.is("Smart") && this.swordSwapping.getValue());
    private final BooleanSetting sweepingEdge = new BooleanSetting(this, "Sweeping edge", true)
        .setVisible(() -> this.mode.is("Smart") && this.swordSwapping.getValue());
    private final BooleanSetting regularMace = new BooleanSetting(this, "Regular mace", true)
        .setVisible(() -> this.mode.is("Smart") && this.maceSwapping.getValue());
    private final BooleanSetting density = new BooleanSetting(this, "Density", true)
        .setVisible(() -> this.mode.is("Smart") && this.maceSwapping.getValue());
    private final BooleanSetting breach = new BooleanSetting(this, "Breach", true)
        .setVisible(() -> this.mode.is("Smart") && this.maceSwapping.getValue());
    private final BooleanSetting windBurst = new BooleanSetting(this, "Wind burst", true)
        .setVisible(() -> this.mode.is("Smart") && this.maceSwapping.getValue());
    private final BooleanSetting impaling = new BooleanSetting(this, "Impaling", true).setVisible(() -> this.mode.is("Smart"));
    private final BooleanSetting lunge = new BooleanSetting(this, "Lunge", true)
        .setVisible(() -> this.mode.is("Smart") && this.spearSwapping.getValue());
    private int swapBackTicks;
    private boolean awaitingSwapBack;
    private int previousSlot = -1;

    public static AttributeSwap get() {
        return Instance.get(AttributeSwap.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.swapBackTicks = 0;
        this.awaitingSwapBack = false;
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (mc.player != null && mc.world != null) {
            if (!this.awaitingSwapBack) {
                if (event.getTarget() instanceof LivingEntity entity) {
                    this.swapTo(this.getSmartSlot(entity));
                }
            }
        }
    }

    public void onSwing() {
        if (this.isEnabled() && !this.awaitingSwapBack && this.mode.is("Simple") && mc.player != null) {
            int slot = (int)this.targetSlot.getValue().floatValue() - 1;
            if (mc.player.getInventory().getStack(slot).contains(DataComponentTypes.PIERCING_WEAPON)) {
                this.swapTo(slot);
            }
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (this.awaitingSwapBack) {
            if (this.swapBackTicks-- <= 0) {
                if (mc.player != null && this.previousSlot != -1) {
                    mc.player.getInventory().setSelectedSlot(this.previousSlot);
                    mc.interactionManager.syncSelectedSlot();
                }

                this.awaitingSwapBack = false;
                this.previousSlot = -1;
            }
        }
    }

    private void swapTo(int slot) {
        if (slot >= 0 && slot <= 8) {
            if (slot != mc.player.getInventory().getSelectedSlot()) {
                int selectedSlot = mc.player.getInventory().getSelectedSlot();
                mc.player.getInventory().setSelectedSlot(slot);
                mc.interactionManager.syncSelectedSlot();
                if (this.swapBack.getValue()) {
                    this.previousSlot = selectedSlot;
                    this.awaitingSwapBack = true;
                    this.swapBackTicks = (int)this.swapBackDelay.getValue().floatValue();
                }
            }
        }
    }

    private int getSmartSlot(LivingEntity entity) {
        if (this.mode.is("Simple")) {
            return (int)this.targetSlot.getValue().floatValue() - 1;
        } else {
            ItemStack mainHandStack = mc.player.getMainHandStack();
            if (this.shieldBreaker.getValue() && entity.isBlocking() && !(mainHandStack.getItem() instanceof AxeItem)) {
                int hotbarSlot = this.getHotbarSlot(stack -> stack.getItem() instanceof AxeItem);
                if (hotbarSlot != -1) {
                    return hotbarSlot;
                }
            }

            boolean flag2 = mc.player.fallDistance > 1.5;
            boolean flag3 = entity instanceof PlayerEntity;
            boolean onFire = entity.isOnFire();
            boolean isIn = entity.getType().isIn(EntityTypeTags.SENSITIVE_TO_SMITE);
            boolean isIn2 = entity.getType().isIn(EntityTypeTags.SENSITIVE_TO_BANE_OF_ARTHROPODS);
            boolean isIn3 = entity.getType().isIn(EntityTypeTags.AQUATIC);
            boolean hasStatusEffect = entity.hasStatusEffect(StatusEffects.FIRE_RESISTANCE);
            double armor = entity.getArmor();
            float health = entity.getHealth();
            int i2 = -1;
            double d = this.scoreItem(mainHandStack, flag2, flag3, onFire, hasStatusEffect, isIn, isIn2, isIn3, armor, health);

            for (int j = 0; j < 9; j++) {
                if (j != mc.player.getInventory().getSelectedSlot()) {
                    ItemStack stack2 = mc.player.getInventory().getStack(j);
                    if (!stack2.isEmpty() || !this.durabilitySaver.getValue()) {
                        double d2 = this.scoreItem(stack2, flag2, flag3, onFire, hasStatusEffect, isIn, isIn2, isIn3, armor, health);
                        if (d2 > d) {
                            d = d2;
                            i2 = j;
                        }
                    }
                }
            }

            return i2;
        }
    }

    private int getHotbarSlot(Predicate<ItemStack> predicate) {
        for (int i = 0; i < 9; i++) {
            if (predicate.test(mc.player.getInventory().getStack(i))) {
                return i;
            }
        }

        return -1;
    }

    private double scoreItem(
        ItemStack stack,
        boolean flag2,
        boolean flag3,
        boolean flag4,
        boolean flag5,
        boolean flag6,
        boolean flag7,
        boolean flag8,
        double d,
        float f
    ) {
        double d2 = 0.0;
        if (this.durabilitySaver.getValue() && stack.isDamageable()) {
            int level = this.getLevel(stack, Enchantments.UNBREAKING);
            if (level > 0) {
                d2 += level * 0.05;
            }
        }

        if (stack.isEmpty()) {
            return d2;
        } else {
            if (this.swordSwapping.getValue()) {
                d2 += this.scoreSwordEnchants(stack, flag3, flag4, flag5, flag6, flag7, f);
            }

            if (this.maceSwapping.getValue()) {
                d2 += this.scoreMaceEnchants(stack, flag2, d);
            }

            if (this.impaling.getValue()) {
                d2 += this.scoreImpaling(stack, flag8);
            }

            if (this.spearSwapping.getValue()) {
                d2 += this.scoreSpear(stack);
            }

            return d2;
        }
    }

    private double scoreSwordEnchants(ItemStack stack, boolean flag2, boolean flag3, boolean flag4, boolean flag5, boolean flag6, float f) {
        double d = 0.0;
        if (this.fireAspect.getValue() && !flag3 && !flag4) {
            d += this.getLevel(stack, Enchantments.FIRE_ASPECT) > 0 ? 30.0 : 0.0;
        }

        if (this.looting.getValue() && !flag2) {
            int level = this.getLevel(stack, Enchantments.LOOTING);
            if (level > 0) {
                d += level * (!(f < 20.0F) && !flag3 ? 5 : 10);
            }
        }

        if (this.sharpness.getValue()) {
            int level2 = this.getLevel(stack, Enchantments.SHARPNESS);
            if (level2 > 0) {
                d += (1.0 + 0.5 * (level2 - 1)) * 3.0 * (flag3 ? 1.5 : 1.0);
            }
        }

        if (this.smite.getValue() && flag5) {
            int level3 = this.getLevel(stack, Enchantments.SMITE);
            if (level3 > 0) {
                d += level3 * 5 * (flag3 ? 1.5 : 1.0);
            }
        }

        if (this.baneOfArthropods.getValue() && flag6) {
            int level4 = this.getLevel(stack, Enchantments.BANE_OF_ARTHROPODS);
            if (level4 > 0) {
                d += level4 * 5 * (flag3 ? 1.5 : 1.0);
            }
        }

        if (this.sweepingEdge.getValue()) {
            d += this.getLevel(stack, Enchantments.SWEEPING_EDGE) * 3;
        }

        return d;
    }

    private double scoreMaceEnchants(ItemStack stack, boolean flag2, double d) {
        double d2 = 0.0;
        if (this.breach.getValue() && d > 0.0) {
            int level = this.getLevel(stack, Enchantments.BREACH);
            if (level > 0) {
                d2 += level * d * 0.3;
            }
        }

        if (this.density.getValue() && flag2) {
            int level2 = this.getLevel(stack, Enchantments.DENSITY);
            if (level2 > 0) {
                d2 += 50.0 + level2 * mc.player.fallDistance * 2.0;
            }
        }

        if (this.windBurst.getValue() && flag2 && this.hasEnchantment(stack, WIND_BURST)) {
            d2 += 20.0;
        }

        if (this.regularMace.getValue() && flag2 && stack.getItem() instanceof MaceItem) {
            d2 += 40.0;
        }

        return d2;
    }

    private double scoreImpaling(ItemStack stack, boolean flag2) {
        return !flag2 ? 0.0 : this.getLevel(stack, Enchantments.IMPALING) * 5;
    }

    private double scoreSpear(ItemStack stack) {
        if (!stack.isIn(SPEARS)) {
            return 0.0;
        } else {
            double d = 2.0;
            if (this.lunge.getValue() && this.hasEnchantment(stack, LUNGE)) {
                d += 6.0;
            }

            return d;
        }
    }

    private int getLevel(ItemStack stack, RegistryKey<Enchantment> registryKey) {
        Registry<Enchantment> orThrow = mc.world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
        Optional<RegistryEntry.Reference<Enchantment>> entry = orThrow.getEntry(registryKey.getValue());
        return entry.<Integer>map(enchantment -> EnchantmentHelper.getLevel(enchantment, stack)).orElse(0);
    }

    private boolean hasEnchantment(ItemStack stack, Identifier id) {
        Registry<Enchantment> orThrow = mc.world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
        Optional<RegistryEntry.Reference<Enchantment>> entry = orThrow.getEntry(id);
        if (entry.isEmpty()) {
            return false;
        } else {
            RegistryEntry<Enchantment> enchantment = (RegistryEntry)entry.get();
            return EnchantmentHelper.getLevel(enchantment, stack) > 0;
        }
    }
}
