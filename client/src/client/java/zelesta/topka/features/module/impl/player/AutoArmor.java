package zelesta.topka.features.module.impl.player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.AttributeModifiersComponent.Entry;
import net.minecraft.component.type.BundleContentsComponent;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.BundleItemSelectedC2SPacket;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.slot.SlotActionType;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.aura.ReloadTimer;
import zelesta.topka.other.utils.math.ServerUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.ArmorUtil;

@ModuleInfo(
    name = "Auto Armor",
    desc = "Auto equips best armor",
    category = Category.PLAYER
)
@Environment(EnvType.CLIENT)
public class AutoArmor extends Module {
    public final BooleanSetting notWhileMoving = new BooleanSetting(this, "Not while moving", true);
    public final BooleanSetting onlyPvp = new BooleanSetting(this, "Only in PvP", false);
    public final ModeSetting enchantPriority = new ModeSetting(
        this, "Enchant priority", "None", "Blast protection", "Protection", "Projectile protection"
    );
    public final SliderSetting minDurability = new SliderSetting(this, "Min durability", 0.0F, 0.0F, 100.0F, 5.0F);
    public final BooleanSetting noBinding = new BooleanSetting(this, "No binding", true);
    public final BooleanSetting autoElytra = new BooleanSetting(this, "Auto elytra", true);
    public final SliderSetting delay = new SliderSetting(this, "Delay (ms)", 100.0F, 0.0F, 1000.0F, 10.0F);
    public final BooleanSetting randomOrder = new BooleanSetting(this, "Random order", false);
    private static final float LOW_DURABILITY = 41.0F;
    private static final float BROKEN_REPLACEMENT_MARGIN = 20.0F;
    private static final double STILL_SPEED_SQUARED = 1.0E-4;
    private static final EquipmentSlot[] EQUIPMENT_SLOTS = new EquipmentSlot[]{
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private final ReloadTimer reloadTimer = new ReloadTimer();
    private final List<Integer> slotOrder = new ArrayList<>(List.of(0, 1, 2, 3));

    public static AutoArmor get() {
        return Instance.get(AutoArmor.class);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.reloadTimer.reset();
    }

    @Override
    public void onDisable() {
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player != null && mc.world != null && mc.interactionManager != null) {
            if (mc.player.isAlive()) {
                if (!this.onlyPvp.getValue() || ServerUtil.isPvp()) {
                    boolean flag = false;

                    for (EquipmentSlot slot : EQUIPMENT_SLOTS) {
                        if (this.isNearlyBroken(mc.player.getEquippedStack(slot))) {
                            flag = true;
                            break;
                        }
                    }

                    if (!flag) {
                        if (!this.reloadTimer.finished(this.delay.getValue().floatValue())) {
                            return;
                        }

                        if (this.notWhileMoving.getValue() && mc.player.getVelocity().horizontalLengthSquared() > 1.0E-4) {
                            return;
                        }
                    }

                    boolean flag2 = false;
                    if (this.randomOrder.getValue()) {
                        Collections.shuffle(this.slotOrder);
                    } else {
                        this.slotOrder.sort(null);
                    }

                    for (int i : this.slotOrder) {
                        if (!this.autoElytra.getValue()
                            || i != 1
                            || !mc.player.isGliding() && !mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)) {
                            if (this.equipBestArmor(i)) {
                                this.reloadTimer.reset();
                                return;
                            }
                        } else {
                            flag2 = true;
                        }
                    }

                    if (flag2) {
                        this.tickElytraSwap();
                    }
                }
            }
        }
    }

    private void tickElytraSwap() {
        if (mc.player.isGliding()) {
            if (!mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA) && this.elytraSlot() != -1) {
                ArmorUtil.equipChest(Items.ELYTRA);
            }
        } else {
            if (mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)
                && mc.player.isOnGround()
                && mc.player.getVelocity().horizontalLengthSquared() < 1.0E-4) {
                int betterChestplateSlot = this.betterChestplateSlot();
                if (betterChestplateSlot != -1) {
                    ArmorUtil.swapIntoArmorHandler(betterChestplateSlot < 9 ? betterChestplateSlot + 36 : betterChestplateSlot, 6);
                }
            }
        }
    }

    private int elytraSlot() {
        for (int i = 0; i < 36; i++) {
            if (mc.player.getInventory().getStack(i).isOf(Items.ELYTRA)) {
                return i;
            }
        }

        return -1;
    }

    private int betterChestplateSlot() {
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (this.isWearableIn(stack, EquipmentSlot.CHEST)) {
                float armorScore = this.armorScore(stack);
                if (armorScore > this.armorScore(mc.player.getEquippedStack(EquipmentSlot.CHEST))) {
                    return i;
                }
            }
        }

        return -1;
    }

    private boolean equipBestArmor(int i) {
        EquipmentSlot slot = EQUIPMENT_SLOTS[i];
        ItemStack equippedStack = mc.player.getEquippedStack(slot);
        boolean isNearlyBroken = this.isNearlyBroken(equippedStack);
        float f = isNearlyBroken ? this.remainingDurability(equippedStack) + BROKEN_REPLACEMENT_MARGIN : this.armorScore(equippedStack);
        int i2 = -1;
        int selectedItemIndex = -1;

        for (int j = 0; j < 36; j++) {
            ItemStack stack = mc.player.getInventory().getStack(j);
            if (this.isWearableIn(stack, slot)) {
                float f2 = isNearlyBroken ? this.remainingDurability(stack) : this.armorScore(stack);
                if (f2 > f) {
                    f = f2;
                    i2 = j;
                    selectedItemIndex = -1;
                }
            }

            BundleContentsComponent bundleContentsComponent = stack.get(DataComponentTypes.BUNDLE_CONTENTS);
            if (bundleContentsComponent != null) {
                for (int k = 0; k < bundleContentsComponent.size(); k++) {
                    ItemStack stack2 = bundleContentsComponent.get(k);
                    if (this.isWearableIn(stack2, slot)) {
                        float f3 = isNearlyBroken ? this.remainingDurability(stack2) : this.armorScore(stack2);
                        if (f3 > f) {
                            f = f3;
                            i2 = j;
                            selectedItemIndex = k;
                        }
                    }
                }
            }
        }

        if (i2 == -1) {
            return false;
        } else {
            int slotId = i2 < 9 ? i2 + 36 : i2;
            if (selectedItemIndex != -1) {
                int slotId2 = -1;

                for (int l = 9; l < 45; l++) {
                    if (mc.player.playerScreenHandler.getSlot(l).getStack().isEmpty()) {
                        slotId2 = l;
                        break;
                    }
                }

                if (slotId2 == -1) {
                    return false;
                }

                mc.player.networkHandler.sendPacket(new BundleItemSelectedC2SPacket(slotId, selectedItemIndex));
                mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, slotId, 1, SlotActionType.PICKUP, mc.player);
                mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, slotId2, 0, SlotActionType.PICKUP, mc.player);
                slotId = slotId2;
            }

            return ArmorUtil.swapIntoArmorHandler(slotId, 5 + i);
        }
    }

    private boolean isWearableIn(ItemStack stack, EquipmentSlot equipmentSlot) {
        if (stack != null && !stack.isEmpty()) {
            EquippableComponent equippableComponent = stack.get(DataComponentTypes.EQUIPPABLE);
            if (equippableComponent == null || equippableComponent.slot() != equipmentSlot) {
                return false;
            } else if (equipmentSlot == EquipmentSlot.CHEST && stack.isOf(Items.ELYTRA)) {
                return false;
            } else {
                if (stack.getMaxDamage() > 0) {
                    float f = (float)(stack.getMaxDamage() - stack.getDamage()) / stack.getMaxDamage() * 100.0F;
                    if (f < this.minDurability.getValue()) {
                        return false;
                    }
                }

                return !this.noBinding.getValue() || this.hasEnchantmentLevel(stack, Enchantments.BINDING_CURSE) <= 0;
            }
        } else {
            return false;
        }
    }

    private int hasEnchantmentLevel(ItemStack stack, RegistryKey<Enchantment> registryKey) {
        Registry<Enchantment> orThrow = mc.world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
        Optional<RegistryEntry.Reference<Enchantment>> entry = orThrow.getEntry(registryKey.getValue());
        return entry.<Integer>map(enchantment -> EnchantmentHelper.getLevel(enchantment, stack)).orElse(0);
    }

    private boolean isNearlyBroken(ItemStack stack) {
        return !stack.isEmpty() && stack.getMaxDamage() > 0 && stack.getMaxDamage() - stack.getDamage() < LOW_DURABILITY;
    }

    private float remainingDurability(ItemStack stack) {
        return stack.isEmpty() ? 0.0F : stack.getMaxDamage() - stack.getDamage();
    }

    private float armorScore(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0.0F;
        } else {
            float f = 0.0F;
            Registry<Enchantment> orThrow = mc.world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
            Optional<? extends RegistryEntry<Enchantment>> entry = orThrow.getEntry(Enchantments.PROTECTION.getValue());
            if (entry.isPresent()) {
                f += EnchantmentHelper.getLevel((RegistryEntry<Enchantment>)entry.get(), stack);
            }

            if (this.enchantPriority.is("Blast protection")) {
                f += 100.0F * this.hasEnchantmentLevel(stack, Enchantments.BLAST_PROTECTION);
            } else if (this.enchantPriority.is("Projectile protection")) {
                f += 100.0F * this.hasEnchantmentLevel(stack, Enchantments.PROJECTILE_PROTECTION);
            }

            AttributeModifiersComponent attributeModifiersComponent = stack.get(DataComponentTypes.ATTRIBUTE_MODIFIERS);
            if (attributeModifiersComponent != null) {
                for (Entry modifier : attributeModifiersComponent.modifiers()) {
                    if (modifier.attribute() == EntityAttributes.ARMOR || modifier.attribute() == EntityAttributes.ARMOR_TOUGHNESS) {
                        f = (float)(f + modifier.modifier().value());
                    }
                }
            }

            return f;
        }
    }
}
