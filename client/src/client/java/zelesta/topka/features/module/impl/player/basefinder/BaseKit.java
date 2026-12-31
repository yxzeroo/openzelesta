package zelesta.topka.features.module.impl.player.basefinder;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Blocks;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.text.Text;

@Environment(EnvType.CLIENT)
public final class BaseKit {
    public static final int NONE = -1;
    public static final int OFFHAND = 40;
    private static final Set<Item> BAD_FOODS = Set.of(
        Items.ROTTEN_FLESH,
        Items.SPIDER_EYE,
        Items.POISONOUS_POTATO,
        Items.PUFFERFISH,
        Items.CHICKEN,
        Items.CHORUS_FRUIT,
        Items.SUSPICIOUS_STEW,
        Items.GOLDEN_APPLE,
        Items.ENCHANTED_GOLDEN_APPLE
    );
    private static final Set<Item> RUBBLE_ITEMS = Set.of(
        Items.COBBLED_DEEPSLATE,
        Items.COBBLESTONE,
        Items.DEEPSLATE,
        Items.STONE,
        Items.TUFF,
        Items.DIRT,
        Items.GRAVEL,
        Items.GRANITE,
        Items.DIORITE,
        Items.ANDESITE,
        Items.CALCITE,
        Items.FLINT,
        Items.SAND,
        Items.SANDSTONE,
        Items.DRIPSTONE_BLOCK,
        Items.POINTED_DRIPSTONE,
        Items.MOSS_BLOCK,
        Items.CLAY_BALL,
        Items.ROTTEN_FLESH,
        Items.NETHERRACK,
        Items.GRASS_BLOCK,
        Items.SMOOTH_BASALT,
        Items.MAGMA_BLOCK
    );
    public static final double WORN = 0.02;
    public static final int THIN = 40;
    public int tool = -1;
    public boolean drill;
    public double toolLeft;
    public int rockets;
    public int rocketSlot = -1;
    public int totems;
    public boolean totemReady;
    public int totemSlot = -1;
    public boolean gliding;
    public double elytraLeft = -1.0;
    public int elytraUses;
    public int spareElytra = -1;
    public int spareUses;
    public int trident = -1;
    public int riptide;
    public int food;
    public int foodSlot = -1;
    public int apples;
    public int appleSlot = -1;
    public int blockSlot = -1;
    public int free;
    public int rubble;
    public int sword = -1;

    public static boolean rocket(ItemStack stack) {
        return stack.isOf(Items.FIREWORK_ROCKET);
    }

    public static boolean totem(ItemStack stack) {
        return stack.isOf(Items.TOTEM_OF_UNDYING);
    }

    public static boolean elytra(ItemStack stack) {
        return stack.isOf(Items.ELYTRA);
    }

    public String words() {
        String pickaxe = this.tool == -1 ? "no pickaxe" : (this.drill ? "drill " : "pickaxe ") + Math.round(this.toolLeft * 100.0) + "%";
        String elytra = this.gliding ? "elytra " + Math.round(this.elytraLeft * 100.0) + "%" : "no elytra on";
        return pickaxe
            + ", "
            + elytra
            + ", "
            + this.rockets
            + " fireworks, "
            + this.totems
            + " totems, "
            + (this.trident == -1 ? "no trident" : "trident with Riptide " + this.riptide)
            + ", "
            + this.food
            + " food, "
            + this.free
            + " free slots";
    }

    public void read(ClientPlayerEntity player, boolean flag) {
        PlayerInventory inventory = player.getInventory();
        this.tool = this.rocketSlot = this.totemSlot = this.spareElytra = this.trident = this.foodSlot = this.appleSlot = this.blockSlot = this.sword = -1;
        this.rockets = this.totems = this.riptide = this.food = this.apples = this.free = this.rubble = this.spareUses = 0;
        boolean flag2 = false;
        this.drill = false;
        this.toolLeft = 0.0;
        double d = 0.0;
        double d2 = 0.0;
        double left2 = 0.03;

        for (int i = 0; i < 36; i++) {
            ItemStack stack = inventory.getStack(i);
            if (stack.isEmpty()) {
                this.free++;
            } else {
                boolean flag3 = i < 9;
                if (stack.isIn(ItemTags.PICKAXES)) {
                    double toolLeft = left(stack);
                    boolean drill2 = drill(stack);
                    double d4 = (toolLeft > WORN ? 100 : 1)
                        * (drill2 ? (flag ? 40.0 : 0.5) : 1.0)
                        * miningSpeed(player, stack)
                        * (flag3 ? 1.02 : 1.0);
                    if (d4 > d) {
                        d = d4;
                        this.tool = i;
                        this.drill = drill2;
                        this.toolLeft = toolLeft;
                    }
                } else if (stack.isIn(ItemTags.SWORDS) || stack.isIn(ItemTags.AXES)) {
                    this.sword = this.sword == -1 || flag3 && this.sword >= 9 ? i : this.sword;
                } else if (rocket(stack)) {
                    this.rockets = this.rockets + stack.getCount();
                    this.rocketSlot = preferHotbarSlot(this.rocketSlot, i);
                } else if (totem(stack)) {
                    this.totems = this.totems + stack.getCount();
                    this.totemSlot = this.totemSlot == -1 ? i : this.totemSlot;
                } else if (elytra(stack)) {
                    if (left(stack) > left2) {
                        left2 = left(stack);
                        this.spareElytra = i;
                        this.spareUses = usesLeft(stack);
                    }
                } else if (stack.isOf(Items.TRIDENT)) {
                    int riptide = level(player, stack, Enchantments.RIPTIDE);
                    if (riptide > this.riptide && left(stack) > 0.03) {
                        this.riptide = riptide;
                        this.trident = i;
                    }
                } else if (stack.isOf(Items.GOLDEN_APPLE) || stack.isOf(Items.ENCHANTED_GOLDEN_APPLE)) {
                    this.apples = this.apples + stack.getCount();
                    boolean isOf = stack.isOf(Items.GOLDEN_APPLE);
                    this.appleSlot = isOf == flag2 ? preferHotbarSlot(this.appleSlot, i) : (isOf ? i : this.appleSlot);
                    flag2 |= isOf;
                } else if (food(stack)) {
                    this.food = this.food + stack.getCount();
                    FoodComponent foodComponent = stack.get(DataComponentTypes.FOOD);
                    double d5 = foodComponent.nutrition() + (flag3 ? 0.5 : 0.0);
                    if (d5 > d2) {
                        d2 = d5;
                        this.foodSlot = i;
                    }
                }

                if (rubble(stack)) {
                    this.rubble++;
                    if (stack.isOf(Items.COBBLED_DEEPSLATE)
                        || stack.isOf(Items.COBBLESTONE)
                        || stack.isOf(Items.DEEPSLATE)
                        || stack.isOf(Items.STONE)
                        || stack.isOf(Items.NETHERRACK)) {
                        this.blockSlot = preferHotbarSlot(this.blockSlot, i);
                    }
                }
            }
        }

        ItemStack stack2 = inventory.getStack(40);
        this.totemReady = totem(stack2);
        if (this.totemReady) {
            this.totems = this.totems + stack2.getCount();
        } else if (rocket(stack2)) {
            this.rockets = this.rockets + stack2.getCount();
            this.rocketSlot = 40;
        }

        ItemStack equippedStack = player.getEquippedStack(EquipmentSlot.CHEST);
        this.gliding = elytra(equippedStack);
        this.elytraLeft = this.gliding ? left(equippedStack) : -1.0;
        this.elytraUses = this.gliding ? usesLeft(equippedStack) : 0;
    }

    private static int usesLeft(ItemStack stack) {
        return stack.isDamageable() ? stack.getMaxDamage() - stack.getDamage() - 1 : 9999;
    }

    public boolean change() {
        return this.spareElytra != -1 && (!this.gliding || this.elytraUses < 40 && this.spareUses >= 40);
    }

    public boolean flies() {
        return this.gliding && this.elytraUses >= 40 || this.spareElytra != -1 && this.spareUses >= 40;
    }

    private static int preferHotbarSlot(int i, int i2) {
        return i == -1 || i >= 9 && i2 < 9 ? i2 : i;
    }

    public static boolean food(ItemStack stack) {
        return stack.contains(DataComponentTypes.FOOD) && stack.contains(DataComponentTypes.CONSUMABLE) && !BAD_FOODS.contains(stack.getItem());
    }

    public static boolean rubble(ItemStack stack) {
        return RUBBLE_ITEMS.contains(stack.getItem());
    }

    public static double left(ItemStack stack) {
        return stack.isDamageable() && stack.getMaxDamage() > 0
            ? (double)(stack.getMaxDamage() - stack.getDamage()) / stack.getMaxDamage()
            : 1.0;
    }

    public static boolean drill(ItemStack stack) {
        if (!stack.isIn(ItemTags.PICKAXES)) {
            return false;
        } else {
            String text = stack.getName().getString().toLowerCase(Locale.ROOT);
            if (!text.contains("drill") && !text.contains("shard pickaxe")) {
                LoreComponent loreComponent = stack.get(DataComponentTypes.LORE);
                if (loreComponent != null) {
                    for (Text line : loreComponent.lines()) {
                        String text2 = line.getString().toLowerCase(Locale.ROOT);
                        if (text2.contains("3x3") || text2.contains("3×3") || text2.contains("3 x 3") || text2.contains("drill")) {
                            return true;
                        }
                    }
                }

                return false;
            } else {
                return true;
            }
        }
    }

    public static int level(ClientPlayerEntity player, ItemStack stack, RegistryKey<Enchantment> key) {
        RegistryEntry<Enchantment> enchantment = player.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOptional(key).orElse(null);
        return enchantment == null ? 0 : EnchantmentHelper.getLevel(enchantment, stack);
    }

    private static double miningSpeed(ClientPlayerEntity player, ItemStack stack) {
        double miningSpeedMultiplier = stack.getMiningSpeedMultiplier(Blocks.DEEPSLATE.getDefaultState());
        int i = level(player, stack, Enchantments.EFFICIENCY);
        return miningSpeedMultiplier > 1.0 && i > 0 ? miningSpeedMultiplier + i * i + 1.0 : miningSpeedMultiplier;
    }

    public double digTicks(ClientPlayerEntity player) {
        if (this.tool == -1) {
            return 120.0;
        } else {
            double d = miningSpeed(player, player.getInventory().getStack(this.tool));
            StatusEffectInstance statusEffect = player.getStatusEffect(StatusEffects.HASTE);
            if (statusEffect != null) {
                d *= 1.0 + 0.2 * (statusEffect.getAmplifier() + 1);
            }

            return Math.ceil(90.0 / Math.max(0.5, d)) + 6.0;
        }
    }

    public int hotbarRoom(ClientPlayerEntity player) {
        PlayerInventory inventory = player.getInventory();

        for (int i = 0; i < 9; i++) {
            if (inventory.getStack(i).isEmpty()) {
                return i;
            }
        }

        for (int j = 8; j >= 0; j--) {
            if (rubble(inventory.getStack(j))) {
                return j;
            }
        }

        List<Integer> list = List.of(this.tool, this.rocketSlot, this.foodSlot, this.appleSlot, this.trident, this.sword);

        for (int k = 8; k >= 0; k--) {
            if (!list.contains(k)) {
                return k;
            }
        }

        return 8;
    }
}
