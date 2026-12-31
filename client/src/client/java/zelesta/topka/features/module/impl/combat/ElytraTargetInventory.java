package zelesta.topka.features.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;
import zelesta.topka.other.manager.event_impl.EventMoveInput;
import zelesta.topka.other.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
final class ElytraTargetInventory implements IMinecraft {
    private ElytraTargetInventory() {
    }

    static boolean ready() {
        return mc.player != null
            && mc.world != null
            && mc.interactionManager != null
            && mc.currentScreen == null
            && !mc.player.isTouchingWater()
            && !mc.player.isInLava()
            && !mc.player.hasVehicle()
            && !mc.player.getAbilities().flying
            && !mc.player.isSpectator();
    }

    static boolean consumingItem() {
        if (!mc.player.isUsingItem()) {
            return false;
        } else {
            ItemStack activeItem = mc.player.getActiveItem();
            return activeItem.contains(DataComponentTypes.FOOD) || activeItem.contains(DataComponentTypes.POTION_CONTENTS);
        }
    }

    static boolean hasElytra() {
        return isUsableElytra(mc.player.getEquippedStack(EquipmentSlot.CHEST));
    }

    static int getElytraSlot() {
        for (int i = 0; i < 36; i++) {
            if (isUsableElytra(mc.player.getInventory().getStack(i))) {
                return i;
            }
        }

        return -1;
    }

    private static boolean isUsableElytra(ItemStack stack) {
        return stack.isOf(Items.ELYTRA) && LivingEntity.canGlideWith(stack, EquipmentSlot.CHEST);
    }

    static boolean hasRockets() {
        return mc.player.getOffHandStack().isOf(Items.FIREWORK_ROCKET) || getItemSlot(Items.FIREWORK_ROCKET) >= 0;
    }

    static boolean useRocket(boolean flag) {
        return useRocket(flag, false);
    }

    static boolean useRocket(boolean flag, boolean flag2) {
        if (mc.player.isGliding() && hasElytra() && canClickInventory()) {
            if (flag && mc.player.getOffHandStack().isOf(Items.FIREWORK_ROCKET)) {
                return mc.interactionManager.interactItem(mc.player, Hand.OFF_HAND).isAccepted();
            }

            if (mc.player.getMainHandStack().isOf(Items.FIREWORK_ROCKET)) {
                return mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND).isAccepted();
            }

            int item = getItemSlot(Items.FIREWORK_ROCKET);
            if (item < 0) {
                return mc.player.getOffHandStack().isOf(Items.FIREWORK_ROCKET)
                    && mc.interactionManager.interactItem(mc.player, Hand.OFF_HAND).isAccepted();
            }

            PlayerInventory inventory = mc.player.getInventory();
            int selectedSlot = inventory.getSelectedSlot();
            if (!flag && item < 9) {
                inventory.setSelectedSlot(item);

                try {
                    return mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND).isAccepted();
                } finally {
                    inventory.setSelectedSlot(selectedSlot);
                    mc.interactionManager.syncSelectedSlot();
                }
            } else {
                int slotId = item < 9 ? item + 36 : item;
                int button = flag ? 40 : selectedSlot;
                if (flag && flag2) {
                    clickSlot(slotId, 0, SlotActionType.PICKUP);
                    clickSlot(45, 0, SlotActionType.PICKUP);
                    clickSlot(slotId, 0, SlotActionType.PICKUP);
                } else {
                    clickSlot(slotId, button, SlotActionType.SWAP);
                }

                try {
                    return mc.interactionManager.interactItem(mc.player, flag ? Hand.OFF_HAND : Hand.MAIN_HAND).isAccepted();
                } finally {
                    clickSlot(slotId, button, SlotActionType.SWAP);
                }
            }
        } else {
            return false;
        }
    }

    static int getItemSlot(Item item) {
        for (int i = 0; i < 36; i++) {
            if (mc.player.getInventory().getStack(i).isOf(item)) {
                return i;
            }
        }

        return -1;
    }

    static boolean equipMace() {
        if (mc.player.getMainHandStack().isOf(Items.MACE)) {
            return true;
        } else {
            int item = getItemSlot(Items.MACE);
            if (item >= 0 && canClickInventory()) {
                if (item < 9) {
                    mc.player.getInventory().setSelectedSlot(item);
                } else {
                    clickSlot(item, mc.player.getInventory().getSelectedSlot(), SlotActionType.SWAP);
                }

                return mc.player.getMainHandStack().isOf(Items.MACE);
            } else {
                return false;
            }
        }
    }

    static int glideRetryTicks(int i) {
        return Math.max(mc.player.getAbilities().allowFlying ? 8 : 2, i);
    }

    static boolean swapChest(int button) {
        if (!canClickInventory()) {
            return false;
        } else {
            int slotId = 6;
            if (button < 9) {
                clickSlot(slotId, button, SlotActionType.SWAP);
            } else {
                clickSlot(button, 0, SlotActionType.PICKUP);
                clickSlot(slotId, 0, SlotActionType.PICKUP);
                clickSlot(button, 0, SlotActionType.PICKUP);
            }

            return true;
        }
    }

    static boolean canClickInventory() {
        return mc.player != null
            && mc.interactionManager != null
            && mc.player.currentScreenHandler == mc.player.playerScreenHandler
            && mc.player.playerScreenHandler.getCursorStack().isEmpty();
    }

    private static void clickSlot(int slotId, int button, SlotActionType actionType) {
        mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, slotId, button, actionType, mc.player);
    }

    static void jump(EventMoveInput event) {
        PlayerInput input = event.getInput();
        event.setInput(new PlayerInput(input.forward(), input.backward(), input.left(), input.right(), true, input.sneak(), input.sprint()));
        event.setJumpManaged(true);
    }
}
