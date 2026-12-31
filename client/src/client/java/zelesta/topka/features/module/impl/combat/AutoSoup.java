package zelesta.topka.features.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket.Action;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.math.InvUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.other.TimerUtil;

@ModuleInfo(
    name = "Auto Soup",
    desc = "Auto mushroom stew",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class AutoSoup extends Module {
    private static final int OFFHAND_SLOT_ID = 45;
    private final SliderSetting health = new SliderSetting(this, "Health", 19.0F, 1.0F, 20.0F, 0.5F);
    private final SliderSetting delay = new SliderSetting(this, "Delay", 1200.0F, 200.0F, 4000.0F, 50.0F);
    private final TimerUtil timerUtil = new TimerUtil();
    private int selectedSlot = -1;

    public static AutoSoup get() {
        return Instance.get(AutoSoup.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.restoreSelectedSlot();
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null && mc.player.isAlive()) {
            if (!(mc.player.getHealth() + mc.player.getAbsorptionAmount() > this.health.getValue())) {
                if (this.timerUtil.isReached(this.delay.getValue().longValue())) {
                    int soupSlot = this.getSoupSlot();
                    if (soupSlot != -1) {
                        if (soupSlot == 45) {
                            mc.interactionManager.interactItem(mc.player, Hand.OFF_HAND);
                            mc.player.swingHand(Hand.OFF_HAND);
                            this.timerUtil.reset();
                        } else if (soupSlot >= 36) {
                            this.eatFromHotbar(soupSlot - 36);
                        } else {
                            this.moveSoupToOffhand(soupSlot);
                        }
                    }
                }
            }
        }
    }

    private int getSoupSlot() {
        if (mc.player.getOffHandStack().isOf(Items.MUSHROOM_STEW)) {
            return 45;
        } else {
            for (int i = 0; i < 36; i++) {
                ItemStack stack = mc.player.getInventory().getStack(i);
                if (stack.isOf(Items.MUSHROOM_STEW)) {
                    return i < 9 ? i + 36 : i;
                }
            }

            return -1;
        }
    }

    private void eatFromHotbar(int selectedSlot) {
        if (this.selectedSlot == -1) {
            this.selectedSlot = mc.player.getInventory().getSelectedSlot();
        }

        mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(selectedSlot));
        InvUtil.sendSequencedPacket(
            sequence -> new PlayerInteractItemC2SPacket(Hand.MAIN_HAND, sequence, mc.player.getYaw(), mc.player.getPitch())
        );
        mc.player.networkHandler.sendPacket(new PlayerActionC2SPacket(Action.DROP_ITEM, BlockPos.ORIGIN, Direction.DOWN));
        mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(this.selectedSlot));
        mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(mc.player.playerScreenHandler.syncId));
        this.selectedSlot = -1;
        this.timerUtil.reset();
    }

    private void moveSoupToOffhand(int slotId) {
        int syncId = mc.player.playerScreenHandler.syncId;
        mc.interactionManager.clickSlot(syncId, slotId, 0, SlotActionType.PICKUP, mc.player);
        mc.interactionManager.clickSlot(syncId, 45, 0, SlotActionType.PICKUP, mc.player);
        if (!mc.player.currentScreenHandler.getCursorStack().isEmpty()) {
            mc.interactionManager.clickSlot(syncId, slotId, 0, SlotActionType.PICKUP, mc.player);
        }

        this.timerUtil.reset();
    }

    private void restoreSelectedSlot() {
        if (this.selectedSlot != -1 && mc.player != null) {
            mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(this.selectedSlot));
            this.selectedSlot = -1;
        }
    }
}
