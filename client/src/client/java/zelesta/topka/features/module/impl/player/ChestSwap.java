package zelesta.topka.features.module.impl.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.ArmorUtil;

@ModuleInfo(
    name = "Chest Swap",
    desc = "Swaps elytra and chestplate",
    category = Category.PLAYER
)
@Environment(EnvType.CLIENT)
public class ChestSwap extends Module {
    private final ModeSetting mode = new ModeSetting(this, "Mode", "Swap", "Elytra", "Chestplate");

    public static ChestSwap get() {
        return Instance.get(ChestSwap.class);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.swapChestItem();
        this.setEnabled(false);
    }

    private void swapChestItem() {
        if (mc.player != null && mc.world != null && mc.interactionManager != null) {
            ItemStack equippedStack = mc.player.getEquippedStack(EquipmentSlot.CHEST);
            if (this.mode.is("Elytra")) {
                if (!equippedStack.isOf(Items.ELYTRA)) {
                    ArmorUtil.equipChest(Items.ELYTRA);
                }
            } else if (!this.mode.is("Chestplate")) {
                if (equippedStack.isOf(Items.ELYTRA)) {
                    int bestChestplateSlot = this.findBestChestplateSlot();
                    if (bestChestplateSlot != -1) {
                        ArmorUtil.swapIntoArmorHandler(bestChestplateSlot < 9 ? bestChestplateSlot + 36 : bestChestplateSlot, 6);
                    }
                } else {
                    ArmorUtil.equipChest(Items.ELYTRA);
                }
            } else {
                if (equippedStack.isOf(Items.ELYTRA) || equippedStack.isEmpty() || !this.isChestplate(equippedStack)) {
                    int bestChestplateSlot2 = this.findBestChestplateSlot();
                    if (bestChestplateSlot2 != -1) {
                        ArmorUtil.swapIntoArmorHandler(bestChestplateSlot2 < 9 ? bestChestplateSlot2 + 36 : bestChestplateSlot2, 6);
                    }
                }
            }
        }
    }

    private boolean isChestplate(ItemStack stack) {
        EquippableComponent equippableComponent = stack.get(DataComponentTypes.EQUIPPABLE);
        return equippableComponent != null && equippableComponent.slot() == EquipmentSlot.CHEST && !stack.isOf(Items.ELYTRA);
    }

    private int findBestChestplateSlot() {
        int i = -1;
        float f = 0.0F;

        for (int j = 0; j < 36; j++) {
            ItemStack stack = mc.player.getInventory().getStack(j);
            if (this.isChestplate(stack)) {
                float f2 = stack.getMaxDamage() - stack.getDamage();
                if (f2 > f) {
                    f = f2;
                    i = j;
                }
            }
        }

        return i;
    }
}
