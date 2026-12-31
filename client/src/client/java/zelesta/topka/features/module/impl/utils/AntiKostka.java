package zelesta.topka.features.module.impl.utils;

import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BindSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.inject.HandledScreenAccessor;
import zelesta.topka.other.manager.event_impl.EventKey;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.math.ChatUtil;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Anti Kostka",
    desc = "Restores inventory layout",
    category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class AntiKostka extends Module {
    private final BindSetting saveBind = new BindSetting(this, "Save bind", 73);
    private final BindSetting restoreBind = new BindSetting(this, "Restore bind", 79);
    private final ModeSetting auto = new ModeSetting(this, "Auto", "Off", "On Open", "Continuous");
    private static final int MAX_CLICKS_PER_TICK = 40;
    private static final int MAX_RESTORE_TICKS = 100;
    private static final int CHECK_INTERVAL_TICKS = 20;
    private static final int OFFHAND_SLOT = 40;
    private static final int RESTORE_COOLDOWN_TICKS = 40;
    private final Map<Integer, ItemStack> savedLayout = new HashMap<>();
    private boolean restoring;
    private int restoreTicks;
    private int checkTicks;
    private int cooldownTicks;
    private boolean wasInventoryOpen;

    public static AntiKostka get() {
        return Instance.get(AntiKostka.class);
    }

    public static void handleContainerKey(int i) {
        AntiKostka antiKostka = get();
        if (antiKostka != null && antiKostka.isEnabled() && mc.player != null && mc.world != null && i != -1) {
            if (i == antiKostka.saveBind.get()) {
                antiKostka.saveHoveredOrAll();
            } else if (i == antiKostka.restoreBind.get()) {
                if (antiKostka.restoring) {
                    antiKostka.stopRestore(true);
                } else {
                    ChatUtil.addChatMessage("Restoring layout...");
                    antiKostka.startRestore();
                }
            }
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.stopRestore(false);
        this.wasInventoryOpen = false;
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.stopRestore(false);
        this.wasInventoryOpen = false;
        this.cooldownTicks = 0;
    }

    @EventHandler
    public void onKey(EventKey event) {
        if (mc.player != null && mc.world != null) {
            int i = event.getKey();
            if (i != -1) {
                if (i == this.saveBind.get()) {
                    this.saveHoveredOrAll();
                } else if (i == this.restoreBind.get()) {
                    if (this.restoring) {
                        this.stopRestore(true);
                    } else {
                        ChatUtil.addChatMessage("Restoring layout...");
                        this.startRestore();
                    }
                }
            }
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player != null && mc.world != null && mc.interactionManager != null) {
            if (this.cooldownTicks > 0) {
                this.cooldownTicks--;
            }

            if (this.cooldownTicks == 0 && !this.restoring && !this.savedLayout.isEmpty()) {
                if (this.auto.is("On Open")) {
                    boolean wasInventoryOpen = mc.currentScreen instanceof InventoryScreen;
                    if (wasInventoryOpen && !this.wasInventoryOpen && this.hasMismatch()) {
                        ChatUtil.addChatMessage("Layout mismatch detected, restoring...");
                        this.startRestore();
                    }

                    this.wasInventoryOpen = wasInventoryOpen;
                } else if (this.auto.is("Continuous") && ++this.checkTicks >= CHECK_INTERVAL_TICKS) {
                    this.checkTicks = 0;
                    if (this.hasMismatch()) {
                        this.startRestore();
                    }
                }
            } else if (this.auto.is("On Open")) {
                this.wasInventoryOpen = mc.currentScreen instanceof InventoryScreen;
            }

            if (this.restoring) {
                this.restoreStep();
            }
        }
    }

    private void saveHoveredOrAll() {
        if (mc.currentScreen instanceof HandledScreen handledScreen) {
            Slot focusedSlot = ((HandledScreenAccessor)handledScreen).getFocusedSlot();
            if (focusedSlot != null) {
                int inventoryIndex = this.inventoryIndex(focusedSlot);
                if (inventoryIndex != -1) {
                    this.saveSlot(inventoryIndex, focusedSlot.getStack());
                    ChatUtil.addChatMessage("Slot #" + inventoryIndex + " saved!");
                } else {
                    ChatUtil.addChatMessage("This slot cannot be saved.");
                }

                return;
            }
        }

        this.saveInventory();
        ChatUtil.addChatMessage("Full inventory layout saved!");
    }

    private void saveSlot(int i, ItemStack stack) {
        if (stack.isEmpty()) {
            this.savedLayout.remove(i);
        } else {
            this.savedLayout.put(i, stack.copy());
        }
    }

    private void saveInventory() {
        this.savedLayout.clear();

        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!stack.isEmpty()) {
                this.savedLayout.put(i, stack.copy());
            }
        }

        ItemStack offHandStack = mc.player.getOffHandStack();
        if (!offHandStack.isEmpty()) {
            this.savedLayout.put(40, offHandStack.copy());
        }
    }

    private void startRestore() {
        if (!this.savedLayout.isEmpty()) {
            this.restoring = true;
            this.restoreTicks = 0;
        }
    }

    private void stopRestore(boolean flag3) {
        if (this.restoring && flag3) {
            ChatUtil.addChatMessage("Restore stopped.");
        }

        this.restoring = false;
    }

    private void restoreStep() {
        ScreenHandler currentScreenHandler = mc.player.currentScreenHandler;
        if (currentScreenHandler == null) {
            this.restoring = false;
        } else {
            for (int i = 0; i < 40 && this.restoring; i++) {
                ItemStack cursorStack = currentScreenHandler.getCursorStack();
                boolean flag3 = false;
                if (cursorStack.isEmpty()) {
                    for (Entry<Integer, ItemStack> entry : this.savedLayout.entrySet()) {
                        int index = this.toScreenSlot(entry.getKey(), currentScreenHandler);
                        if (index != -1 && !this.stacksMatch(currentScreenHandler.getSlot(index).getStack(), entry.getValue())) {
                            int slotId = this.sourceSlotFor(currentScreenHandler, entry.getValue());
                            if (slotId != -1) {
                                this.clickSlot(currentScreenHandler, slotId);
                                flag3 = true;
                                break;
                            }
                        }
                    }

                    if (!flag3) {
                        this.restoring = false;
                        this.cooldownTicks = 40;
                        ChatUtil.addChatMessage("Layout restored!");
                        return;
                    }
                } else {
                    int i3 = -1;

                    for (Entry<Integer, ItemStack> entry2 : this.savedLayout.entrySet()) {
                        if (this.stacksMatch(cursorStack, entry2.getValue())) {
                            int screenSlot = this.toScreenSlot(entry2.getKey(), currentScreenHandler);
                            if (screenSlot != -1 && !this.stacksMatch(currentScreenHandler.getSlot(screenSlot).getStack(), entry2.getValue())) {
                                i3 = entry2.getKey();
                                break;
                            }
                        }
                    }

                    if (i3 != -1) {
                        this.clickSlot(currentScreenHandler, this.toScreenSlot(i3, currentScreenHandler));
                        flag3 = true;
                    } else {
                        int slotForCursorStack = this.slotForCursorStack(currentScreenHandler);
                        if (slotForCursorStack != -1) {
                            this.clickSlot(currentScreenHandler, slotForCursorStack);
                            flag3 = true;
                        } else {
                            mc.interactionManager.clickSlot(currentScreenHandler.syncId, -999, 0, SlotActionType.PICKUP, mc.player);
                            this.restoring = false;
                        }
                    }
                }

                if (!flag3) {
                    break;
                }
            }

            if (++this.restoreTicks > MAX_RESTORE_TICKS) {
                this.restoring = false;
                this.cooldownTicks = 40;
            }
        }
    }

    private boolean hasMismatch() {
        if (this.savedLayout.isEmpty()) {
            return false;
        } else {
            ScreenHandler currentScreenHandler = mc.player.currentScreenHandler;

            for (Entry<Integer, ItemStack> entry : this.savedLayout.entrySet()) {
                int index = this.toScreenSlot(entry.getKey(), currentScreenHandler);
                if (index != -1 && !this.stacksMatch(currentScreenHandler.getSlot(index).getStack(), entry.getValue())) {
                    return true;
                }
            }

            return false;
        }
    }

    private boolean stacksMatch(ItemStack left, ItemStack right) {
        if (left.isEmpty() || right.isEmpty()) {
            return left.isEmpty() == right.isEmpty();
        } else if (!ItemStack.areItemsEqual(left, right)) {
            return false;
        } else if (left.isDamageable() && right.isDamageable()) {
            ItemStack stack = left.copy();
            ItemStack otherStack = right.copy();
            stack.setDamage(0);
            otherStack.setDamage(0);
            return ItemStack.areItemsAndComponentsEqual(stack, otherStack);
        } else {
            return ItemStack.areItemsAndComponentsEqual(left, right);
        }
    }

    private int toScreenSlot(int i, ScreenHandler screenHandler) {
        if (screenHandler instanceof PlayerScreenHandler) {
            if (i >= 0 && i <= 8) {
                return 36 + i;
            }

            if (i >= 9 && i <= 35) {
                return i;
            }

            if (i == 40) {
                return 45;
            }
        }

        int i2 = screenHandler.slots.size();
        if (i2 >= 36) {
            int i3 = i2 - 36;
            if (i >= 0 && i <= 8) {
                return i3 + 27 + i;
            }

            if (i >= 9 && i <= 35) {
                return i3 + (i - 9);
            }
        }

        return -1;
    }

    private int inventoryIndex(Slot slot) {
        if (!(slot.inventory instanceof PlayerInventory)) {
            return -1;
        } else {
            int index = slot.getIndex();
            if (index >= 0 && index <= 35) {
                return index;
            } else {
                return index == 40 ? 40 : -1;
            }
        }
    }

    private int sourceSlotFor(ScreenHandler screenHandler, ItemStack stack) {
        for (int i = 0; i < screenHandler.slots.size(); i++) {
            Slot slot = screenHandler.getSlot(i);
            if (slot.inventory instanceof PlayerInventory && slot.hasStack()) {
                int inventoryIndex = this.inventoryIndex(slot);
                int index = slot.getIndex();
                if ((index < 36 || index > 39) && this.stacksMatch(slot.getStack(), stack)) {
                    if (inventoryIndex == -1) {
                        return i;
                    }

                    ItemStack right = this.savedLayout.get(inventoryIndex);
                    if (right == null || !this.stacksMatch(slot.getStack(), right)) {
                        return i;
                    }
                }
            }
        }

        return -1;
    }

    private int slotForCursorStack(ScreenHandler screenHandler) {
        for (int i = 0; i < screenHandler.slots.size(); i++) {
            Slot slot = screenHandler.getSlot(i);
            if (slot.inventory instanceof PlayerInventory) {
                int index = slot.getIndex();
                if (index < 36 || index > 39) {
                    int inventoryIndex = this.inventoryIndex(slot);
                    if (!slot.hasStack() && (inventoryIndex == -1 || !this.savedLayout.containsKey(inventoryIndex))) {
                        return i;
                    }
                }
            }
        }

        for (int j = 0; j < screenHandler.slots.size(); j++) {
            Slot slot2 = screenHandler.getSlot(j);
            if (slot2.inventory instanceof PlayerInventory) {
                int index2 = slot2.getIndex();
                if (index2 < 36 || index2 > 39) {
                    int inventoryIndex2 = this.inventoryIndex(slot2);
                    if (inventoryIndex2 != -1) {
                        ItemStack stack = this.savedLayout.get(inventoryIndex2);
                        if (stack == null || !this.stacksMatch(slot2.getStack(), stack)) {
                            return j;
                        }
                    }
                }
            }
        }

        return -1;
    }

    private void clickSlot(ScreenHandler screenHandler, int slotId) {
        mc.interactionManager.clickSlot(screenHandler.syncId, slotId, 0, SlotActionType.PICKUP, mc.player);
    }
}
