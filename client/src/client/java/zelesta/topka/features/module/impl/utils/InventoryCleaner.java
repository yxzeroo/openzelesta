package zelesta.topka.features.module.impl.utils;

import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ItemListSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.events.orbit.EventHandler;

@ModuleInfo(
    name = "Inventory Cleaner",
    desc = "Drops junk items slowly",
    category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class InventoryCleaner extends Module {
    public final ItemListSetting junkItems = new ItemListSetting(this, "Junk Items");
    public final SliderSetting delay = new SliderSetting(this, "Delay", 150.0F, 50.0F, 500.0F, 10.0F);
    public final BooleanSetting dropStack = new BooleanSetting(this, "Drop Stack", false);
    public final BooleanSetting includeHotbar = new BooleanSetting(this, "Include Hotbar", true);
    private long nextActionMillis;

    public InventoryCleaner() {
        for (String text : new String[]{
            "minecraft:stone", "minecraft:cobblestone", "minecraft:granite", "minecraft:diorite", "minecraft:andesite", "minecraft:dirt"
        }) {
            this.junkItems.addId(text);
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player != null && mc.world != null && mc.interactionManager != null) {
            if (mc.currentScreen == null || mc.player.currentScreenHandler == mc.player.playerScreenHandler) {
                long currentTimeMillis = System.currentTimeMillis();
                if (currentTimeMillis >= this.nextActionMillis) {
                    Set<Item> resolveItems = this.junkItems.resolveItems();
                    if (!resolveItems.isEmpty()) {
                        for (int i = 0; i < mc.player.playerScreenHandler.slots.size(); i++) {
                            Slot slot = mc.player.playerScreenHandler.slots.get(i);
                            if (i >= 9 && i != 45 && (this.includeHotbar.getValue() || i < 36 || i > 44)) {
                                ItemStack stack = slot.getStack();
                                if (!stack.isEmpty() && resolveItems.contains(stack.getItem())) {
                                    mc.interactionManager
                                        .clickSlot(
                                            mc.player.playerScreenHandler.syncId,
                                            i,
                                            this.dropStack.getValue() ? 1 : 0,
                                            SlotActionType.THROW,
                                            mc.player
                                        );
                                    this.nextActionMillis = currentTimeMillis + this.delay.getValue().longValue();
                                    return;
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
