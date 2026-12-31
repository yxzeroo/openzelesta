package zelesta.topka.features.module.impl.utils;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.ingame.AnvilScreen;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BindSetting;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.other.manager.event_impl.EventKey;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Inventory Tweaks",
    desc = "Extra inventory hotkeys",
    category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class InventoryTweaks extends Module {
    private final BindSetting armorSwap = new BindSetting(this, "Armor swap", -1);
    private final BindSetting dropAll = new BindSetting(this, "Drop all", -1);
    private final BooleanSetting excludeHotbar = new BooleanSetting(this, "Exclude hotbar", true);
    private final BindSetting containerDrop = new BindSetting(this, "Container drop", -1);
    private final BindSetting containerTake = new BindSetting(this, "Container take", -1);
    private final BindSetting containerSort = new BindSetting(this, "Container sort", -1);
    private static final EquipmentSlot[] EQUIPMENT_SLOTS = new EquipmentSlot[]{
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private final Deque<int[]> pendingSwaps = new ArrayDeque<>();
    private int sortSyncId = -1;

    public static InventoryTweaks get() {
        return Instance.get(InventoryTweaks.class);
    }

    public static void handleContainerKey(int i) {
        InventoryTweaks inventoryTweaks = get();
        if (inventoryTweaks != null && inventoryTweaks.isEnabled() && mc.player != null && mc.interactionManager != null) {
            if (!(mc.currentScreen instanceof CreativeInventoryScreen) && !(mc.currentScreen instanceof AnvilScreen)) {
                if (inventoryTweaks.containerDrop.getValue() != -1 && i == inventoryTweaks.containerDrop.getValue()) {
                    inventoryTweaks.dropAllFromContainer();
                } else if (inventoryTweaks.containerTake.getValue() != -1 && i == inventoryTweaks.containerTake.getValue()) {
                    inventoryTweaks.takeAllFromContainer();
                } else if (inventoryTweaks.containerSort.getValue() != -1 && i == inventoryTweaks.containerSort.getValue()) {
                    inventoryTweaks.sortContainer();
                }
            }
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.pendingSwaps.clear();
        this.sortSyncId = -1;
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.pendingSwaps.clear();
        this.sortSyncId = -1;
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (!this.pendingSwaps.isEmpty()) {
            if (mc.player != null && mc.interactionManager != null && this.isContainerOpen() && mc.player.currentScreenHandler.syncId == this.sortSyncId) {
                int[] ints = this.pendingSwaps.poll();
                if (ints != null) {
                    this.swapSlots(mc.player.currentScreenHandler, ints[0], ints[1]);
                }
            } else {
                this.pendingSwaps.clear();
                this.sortSyncId = -1;
            }
        }
    }

    @EventHandler
    public void onKey(EventKey event) {
        if (mc.player != null && mc.interactionManager != null) {
            if (this.armorSwap.getValue() != -1 && event.getKey() == this.armorSwap.getValue()) {
                this.unequipArmor();
            } else if (this.dropAll.getValue() != -1 && event.getKey() == this.dropAll.getValue()) {
                this.dropInventory();
            } else if (this.containerDrop.getValue() != -1 && event.getKey() == this.containerDrop.getValue()) {
                this.dropAllFromContainer();
            } else if (this.containerTake.getValue() != -1 && event.getKey() == this.containerTake.getValue()) {
                this.takeAllFromContainer();
            } else if (this.containerSort.getValue() != -1 && event.getKey() == this.containerSort.getValue()) {
                this.sortContainer();
            }
        }
    }

    private boolean isContainerOpen() {
        return mc.player.currentScreenHandler != mc.player.playerScreenHandler;
    }

    private List<Integer> getContainerSlots(ScreenHandler screenHandler) {
        List<Integer> list = new ArrayList<>();
        int i = Math.max(0, screenHandler.slots.size() - 36);

        for (int j = 0; j < i; j++) {
            list.add(j);
        }

        return list;
    }

    private void dropAllFromContainer() {
        if (this.isContainerOpen()) {
            ScreenHandler currentScreenHandler = mc.player.currentScreenHandler;

            for (int index : this.getContainerSlots(currentScreenHandler)) {
                if (currentScreenHandler.getSlot(index).hasStack()) {
                    mc.interactionManager.clickSlot(currentScreenHandler.syncId, index, 1, SlotActionType.THROW, mc.player);
                }
            }
        }
    }

    private void takeAllFromContainer() {
        if (this.isContainerOpen()) {
            ScreenHandler currentScreenHandler = mc.player.currentScreenHandler;

            for (int index : this.getContainerSlots(currentScreenHandler)) {
                if (currentScreenHandler.getSlot(index).hasStack()) {
                    mc.interactionManager.clickSlot(currentScreenHandler.syncId, index, 0, SlotActionType.QUICK_MOVE, mc.player);
                }
            }
        }
    }

    private void sortContainer() {
        if (this.isContainerOpen()) {
            ScreenHandler currentScreenHandler = mc.player.currentScreenHandler;
            List<Integer> containerSlots = this.getContainerSlots(currentScreenHandler);
            List<String> texts = new ArrayList<>(containerSlots.size());

            for (int index : containerSlots) {
                ItemStack stack = currentScreenHandler.getSlot(index).getStack();
                texts.add(stack.isEmpty() ? null : stack.getName().getString());
            }

            this.pendingSwaps.clear();
            this.sortSyncId = currentScreenHandler.syncId;

            for (int i = 0; i < containerSlots.size(); i++) {
                int i2 = i;

                for (int j = i + 1; j < containerSlots.size(); j++) {
                    if (compareNames(texts.get(j), texts.get(i2)) < 0) {
                        i2 = j;
                    }
                }

                if (i2 != i) {
                    this.pendingSwaps.add(new int[]{containerSlots.get(i), containerSlots.get(i2)});
                    String text = texts.get(i);
                    texts.set(i, texts.get(i2));
                    texts.set(i2, text);
                }
            }
        }
    }

    private static int compareNames(String text, String text2) {
        if (text == null && text2 == null) {
            return 0;
        } else if (text == null) {
            return 1;
        } else {
            return text2 == null ? -1 : text.compareToIgnoreCase(text2);
        }
    }

    private void swapSlots(ScreenHandler screenHandler, int slotId, int slotId2) {
        int syncId = screenHandler.syncId;
        mc.interactionManager.clickSlot(syncId, slotId, 0, SlotActionType.PICKUP, mc.player);
        mc.interactionManager.clickSlot(syncId, slotId2, 0, SlotActionType.PICKUP, mc.player);
        mc.interactionManager.clickSlot(syncId, slotId, 0, SlotActionType.PICKUP, mc.player);
    }

    private void unequipArmor() {
        if (!this.isContainerOpen()) {
            int syncId = mc.player.playerScreenHandler.syncId;

            for (int i = 0; i < EQUIPMENT_SLOTS.length; i++) {
                ItemStack equippedStack = mc.player.getEquippedStack(EQUIPMENT_SLOTS[i]);
                if (!equippedStack.isEmpty()) {
                    int slotId = this.firstEmptySlot();
                    if (slotId == -1) {
                        return;
                    }

                    int slotId2 = 5 + i;
                    mc.interactionManager.clickSlot(syncId, slotId2, 0, SlotActionType.PICKUP, mc.player);
                    mc.interactionManager.clickSlot(syncId, slotId, 0, SlotActionType.PICKUP, mc.player);
                    if (!mc.player.currentScreenHandler.getCursorStack().isEmpty()) {
                        mc.interactionManager.clickSlot(syncId, slotId2, 0, SlotActionType.PICKUP, mc.player);
                    }
                }
            }
        }
    }

    private void dropInventory() {
        int syncId = mc.player.playerScreenHandler.syncId;
        int i = this.excludeHotbar.getValue() ? 9 : 0;

        for (int j = i; j < 36; j++) {
            ItemStack stack = mc.player.getInventory().getStack(j);
            if (!stack.isEmpty()) {
                mc.interactionManager.clickSlot(syncId, j < 9 ? j + 36 : j, 1, SlotActionType.THROW, mc.player);
            }
        }
    }

    private int firstEmptySlot() {
        for (int i = 9; i < 36; i++) {
            if (mc.player.getInventory().getStack(i).isEmpty()) {
                return i;
            }
        }

        for (int j = 0; j < 9; j++) {
            if (mc.player.getInventory().getStack(j).isEmpty()) {
                return j + 36;
            }
        }

        return -1;
    }
}
