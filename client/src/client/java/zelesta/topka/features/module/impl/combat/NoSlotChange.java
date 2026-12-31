package zelesta.topka.features.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.PlayerHeadItem;
import net.minecraft.network.packet.s2c.play.UpdateSelectedSlotS2CPacket;
import net.minecraft.screen.slot.SlotActionType;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;

@ModuleInfo(
    name = "No Slot Change",
    desc = "Prevents server hotbar swaps",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class NoSlotChange extends Module {
    private final MultiBooleanSetting dropProtection = new MultiBooleanSetting(
        this,
        "Drop protection",
        BooleanSetting.of("Elytra", false),
        BooleanSetting.of("Chestplate", false),
        BooleanSetting.of("Orb", false),
        BooleanSetting.of("Shards", false)
    );

    @EventHandler
    public void onEvent(EventPacket event) {
        if (event.getPacket() instanceof UpdateSelectedSlotS2CPacket) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            if (mc.currentScreen == null || mc.currentScreen instanceof InventoryScreen) {
                ItemStack cursorStack = mc.player.currentScreenHandler.getCursorStack();
                if (!cursorStack.isEmpty() && this.isDropProtected(cursorStack)) {
                    if (!this.hasItem(cursorStack.getItem())) {
                        int slotId = this.getEmptySlot();
                        if (slotId != -1) {
                            mc.interactionManager
                                .clickSlot(mc.player.currentScreenHandler.syncId, slotId, 0, SlotActionType.PICKUP, mc.player);
                        }
                    }
                }
            }
        }
    }

    private boolean isDropProtected(ItemStack stack) {
        if (this.dropProtection.getValue("Elytra") && stack.isOf(Items.ELYTRA)) {
            return true;
        } else if (this.dropProtection.getValue("Chestplate") && this.isChestplate(stack)) {
            return true;
        } else {
            return this.dropProtection.getValue("Orb") && stack.getItem() instanceof PlayerHeadItem
                ? true
                : this.dropProtection.getValue("Shards") && stack.contains(DataComponentTypes.CUSTOM_MODEL_DATA);
        }
    }

    private boolean isChestplate(ItemStack stack) {
        EquippableComponent equippableComponent = stack.get(DataComponentTypes.EQUIPPABLE);
        return equippableComponent != null && equippableComponent.slot() == EquipmentSlot.CHEST;
    }

    private boolean hasItem(Item item) {
        for (int i = 0; i < mc.player.getInventory().size(); i++) {
            if (mc.player.getInventory().getStack(i).getItem() == item) {
                return true;
            }
        }

        return false;
    }

    private int getEmptySlot() {
        for (int i = 0; i < 36; i++) {
            if (mc.player.getInventory().getStack(i).isEmpty()) {
                return i < 9 ? i + 36 : i;
            }
        }

        return -1;
    }
}
