package zelesta.topka.features.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.AttackEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.aura.ReloadTimer;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Shield Breaker",
    category = Category.COMBAT,
    desc = "Breaks enemy shields"
)
@Environment(EnvType.CLIENT)
public class ShieldBreaker extends Module {
    private final BooleanSetting onlyWhileBlocking = new BooleanSetting(this, "Only while blocking", true);
    private final BooleanSetting searchInventory = new BooleanSetting(this, "Search inventory", true);
    private final BooleanSetting swapBack = new BooleanSetting(this, "Swap back", true);
    private final SliderSetting delay = new SliderSetting(this, "Delay", 300.0F, 0.0F, 1000.0F, 25.0F);
    private final ReloadTimer reloadTimer = new ReloadTimer();
    private int previousSlot = -1;
    private int swappedInventorySlot = -1;
    private int swappedHotbarSlot = -1;

    public static ShieldBreaker get() {
        return Instance.get(ShieldBreaker.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.previousSlot = -1;
        this.swappedInventorySlot = -1;
        this.swappedHotbarSlot = -1;
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (mc.player != null && mc.world != null && mc.interactionManager != null) {
            if (this.reloadTimer.finished(this.delay.getValue().longValue())) {
                if (event.getTarget() instanceof PlayerEntity player) {
                    if (player.isAlive()) {
                        if (!this.onlyWhileBlocking.getValue() || player.isBlocking()) {
                            boolean isOf = player.getOffHandStack().isOf(Items.SHIELD);
                            boolean isOf2 = player.getMainHandStack().isOf(Items.SHIELD);
                            if (isOf || isOf2) {
                                if (!(mc.player.getMainHandStack().getItem() instanceof AxeItem)) {
                                    int axeSlot = this.getAxeSlot(9);
                                    if (axeSlot != -1) {
                                        this.breakShield(event, axeSlot, player, false);
                                    } else if (this.searchInventory.getValue()) {
                                        int slot = this.getAxeSlot(36);
                                        if (slot != -1) {
                                            this.breakShield(event, slot, player, true);
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private int getAxeSlot(int i) {
        for (int j = 0; j < i; j++) {
            if (mc.player.getInventory().getStack(j).getItem() instanceof AxeItem) {
                return j;
            }
        }

        return -1;
    }

    private void breakShield(AttackEvent event, int slot, PlayerEntity target, boolean flag) {
        this.reloadTimer.reset();
        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        if (flag) {
            int slotId = slot < 9 ? 36 + slot : slot;
            mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, slotId, selectedSlot, SlotActionType.SWAP, mc.player);
            mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(mc.player.playerScreenHandler.syncId));
            this.swappedInventorySlot = slotId;
            this.swappedHotbarSlot = selectedSlot;
        } else {
            mc.player.getInventory().setSelectedSlot(slot);
            mc.interactionManager.syncSelectedSlot();
            this.previousSlot = selectedSlot;
        }

        mc.interactionManager.attackEntity(mc.player, target);
        mc.player.swingHand(Hand.MAIN_HAND);
        event.cancel();
        if (this.swapBack.getValue()) {
            if (flag) {
                mc.interactionManager
                    .clickSlot(mc.player.playerScreenHandler.syncId, this.swappedInventorySlot, this.swappedHotbarSlot, SlotActionType.SWAP, mc.player);
                this.swappedInventorySlot = -1;
                this.swappedHotbarSlot = -1;
            } else {
                mc.player.getInventory().setSelectedSlot(this.previousSlot);
                mc.interactionManager.syncSelectedSlot();
                this.previousSlot = -1;
            }
        }
    }
}
