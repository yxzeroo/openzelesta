package zelesta.topka.other.utils.player;

import lombok.experimental.UtilityClass;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;
import zelesta.topka.other.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
@UtilityClass
public class ArmorUtil implements IMinecraft {
    public static final int HEAD_HANDLER_SLOT = 5;
    public static final int CHEST_HANDLER_SLOT = 6;
    public static final int LEGS_HANDLER_SLOT = 7;
    public static final int FEET_HANDLER_SLOT = 8;

    public static boolean isChestEquippedWith(Item item) {
        return mc.player != null && mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(item);
    }

    public static boolean equipChest(Item item) {
        if (mc.player != null && mc.interactionManager != null) {
            if (mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(item)) {
                return true;
            } else {
                int button = hotbarSlotOf(item);
                if (button != -1) {
                    swapWithChestSlot(button);
                    return true;
                } else {
                    int slotId = inventorySlotOf(item);
                    if (slotId == -1) {
                        return false;
                    } else {
                        int emptyHotbarSlot = findEmptyHotbarSlot();
                        if (emptyHotbarSlot == -1) {
                            return false;
                        } else {
                            mc.interactionManager
                                .clickSlot(mc.player.playerScreenHandler.syncId, slotId, emptyHotbarSlot, SlotActionType.SWAP, mc.player);
                            swapWithChestSlot(emptyHotbarSlot);
                            return true;
                        }
                    }
                }
            }
        } else {
            return false;
        }
    }

    public static boolean releaseChest(Item item) {
        if (mc.player != null && mc.interactionManager != null) {
            if (!mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(item)) {
                return true;
            } else {
                int emptyHotbarSlot = hotbarChestplateSlot();
                if (emptyHotbarSlot == -1) {
                    int slotId = inventoryChestplateSlot();
                    if (slotId != -1) {
                        int syncId = mc.player.playerScreenHandler.syncId;
                        mc.interactionManager.clickSlot(syncId, slotId, 0, SlotActionType.PICKUP, mc.player);
                        mc.interactionManager.clickSlot(syncId, 6, 0, SlotActionType.PICKUP, mc.player);
                        mc.interactionManager.clickSlot(syncId, slotId, 0, SlotActionType.PICKUP, mc.player);
                        return true;
                    }

                    emptyHotbarSlot = findEmptyHotbarSlot();
                }

                if (emptyHotbarSlot == -1) {
                    return false;
                } else {
                    swapWithChestSlot(emptyHotbarSlot);
                    return true;
                }
            }
        } else {
            return false;
        }
    }

    private static int inventoryChestplateSlot() {
        for (int i = 9; i < 36; i++) {
            if (isChestplate(mc.player.getInventory().getStack(i))) {
                return i;
            }
        }

        return -1;
    }

    public static boolean swapIntoArmorHandler(int slotId, int slotId2) {
        if (mc.player == null || mc.interactionManager == null) {
            return false;
        } else if (slotId >= 36 && slotId <= 44) {
            swapSlot(slotId2, slotId - 36);
            return true;
        } else {
            int emptyHotbarSlot = findEmptyHotbarSlot();
            if (emptyHotbarSlot == -1) {
                return false;
            } else {
                mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, slotId, emptyHotbarSlot, SlotActionType.SWAP, mc.player);
                swapSlot(slotId2, emptyHotbarSlot);
                return true;
            }
        }
    }

    public static int findEmptyHotbarSlot() {
        if (mc.player == null) {
            return -1;
        } else {
            for (int i = 0; i < 9; i++) {
                if (mc.player.getInventory().getStack(i).isEmpty()) {
                    return i;
                }
            }

            return -1;
        }
    }

    private static void swapWithChestSlot(int button) {
        swapSlot(6, button);
    }

    private static void swapSlot(int slotId, int button) {
        mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, slotId, button, SlotActionType.SWAP, mc.player);
    }

    private static int hotbarSlotOf(Item item) {
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).isOf(item)) {
                return i;
            }
        }

        return -1;
    }

    private static int inventorySlotOf(Item item) {
        for (int i = 9; i < 36; i++) {
            if (mc.player.getInventory().getStack(i).isOf(item)) {
                return i;
            }
        }

        return -1;
    }

    private static int hotbarChestplateSlot() {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (isChestplate(stack)) {
                return i;
            }
        }

        return -1;
    }

    private static boolean isChestplate(ItemStack stack) {
        if (stack != null && !stack.isEmpty() && !stack.isOf(Items.ELYTRA)) {
            EquippableComponent equippableComponent = stack.get(DataComponentTypes.EQUIPPABLE);
            return equippableComponent != null && equippableComponent.slot() == EquipmentSlot.CHEST;
        } else {
            return false;
        }
    }
}
