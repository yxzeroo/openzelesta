package zelesta.topka.features.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BindSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.other.manager.event_impl.EventKey;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.math.InvUtil;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "ClickPearl",
    desc = "Quick keybind pearl",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class ClickPearl extends Module {
    public final BindSetting throwBind = new BindSetting(this, "Throw key", -1);
    public final ModeSetting mode = new ModeSetting(this, "Mode", "HvH", "Legit");

    public static ClickPearl get() {
        return Instance.get(ClickPearl.class);
    }

    @EventHandler
    public void onKey(EventKey event) {
        if (mc.player != null && mc.world != null && mc.currentScreen == null) {
            if (this.throwBind.get() > 0 && event.getKey() == this.throwBind.get()) {
                this.throwPearl();
            }
        }
    }

    public void throwPearl() {
        if (mc.player != null && mc.world != null) {
            if (this.mode.is("Legit")) {
                this.throwPearlLegit();
            } else {
                InvUtil.inventorySwapClick(Items.ENDER_PEARL, true);
            }
        }
    }

    private void throwPearlLegit() {
        int itemInHotBar = InvUtil.getItemInHotBar(Items.ENDER_PEARL);
        if (itemInHotBar == -1) {
            int itemIndex = InvUtil.getItemIndex(Items.ENDER_PEARL);
            if (itemIndex != -1) {
                int selectedSlot = mc.player.getInventory().getSelectedSlot();
                int slotId = itemIndex < 9 ? itemIndex + 36 : itemIndex;
                mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, slotId, selectedSlot, SlotActionType.SWAP, mc.player);
                mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                mc.player.swingHand(Hand.MAIN_HAND);
                mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, slotId, selectedSlot, SlotActionType.SWAP, mc.player);
                mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(mc.player.playerScreenHandler.syncId));
            }
        } else {
            int selectedSlot2 = mc.player.getInventory().getSelectedSlot();
            boolean flag = selectedSlot2 != itemInHotBar;
            if (flag) {
                mc.player.getInventory().setSelectedSlot(itemInHotBar);
                mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(itemInHotBar));
            }

            mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
            mc.player.swingHand(Hand.MAIN_HAND);
            if (flag) {
                mc.player.getInventory().setSelectedSlot(selectedSlot2);
                mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(selectedSlot2));
            }
        }
    }
}
