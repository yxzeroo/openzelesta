package zelesta.topka.features.module.impl.combat;

import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.ArrowItem;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket.Action;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Bow Spam",
    desc = "Fast bow & crossbow",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class BowSpam extends Module {
    private final SliderSetting charge = new SliderSetting(this, "Charge", 5.0F, 4.0F, 20.0F, 1.0F);
    private final SliderSetting jitter = new SliderSetting(this, "Jitter", 0.0F, 0.0F, 5.0F, 1.0F);
    private final BooleanSetting packetShoot = new BooleanSetting(this, "Packet shoot", false);
    private final BooleanSetting whenHoldingRightClick = new BooleanSetting(this, "When holding right click", false);
    private final BooleanSetting spamCrossbows = new BooleanSetting(this, "Spam crossbows", true);
    private final SliderSetting crossbowDelay = new SliderSetting(this, "Crossbow delay", 10.0F, 0.0F, 20.0F, 1.0F)
        .setVisible(this.spamCrossbows::getValue);
    private final BooleanSetting searchInventory = new BooleanSetting(this, "Search inventory", true)
        .setVisible(this.spamCrossbows::getValue);
    private boolean wasHoldingBow;
    private boolean pressed;
    private int crossbowTicks;

    public static BowSpam get() {
        return Instance.get(BowSpam.class);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.wasHoldingBow = false;
        this.pressed = false;
        this.crossbowTicks = 0;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        if (mc.player != null) {
            mc.options.useKey.setPressed(false);
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null && mc.interactionManager != null) {
            if (this.spamCrossbows.getValue()) {
                int slot = this.prepareLoadedCrossbowSlot();
                if (slot != -1) {
                    if (this.crossbowTicks >= this.crossbowDelay.getValue()) {
                        int selectedSlot = mc.player.getInventory().getSelectedSlot();
                        boolean flag2 = selectedSlot != slot;
                        if (flag2) {
                            mc.player.getInventory().setSelectedSlot(slot);
                            mc.interactionManager.syncSelectedSlot();
                        }

                        mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                        if (flag2) {
                            mc.player.getInventory().setSelectedSlot(selectedSlot);
                            mc.interactionManager.syncSelectedSlot();
                        }

                        this.crossbowTicks = 0;
                    } else {
                        this.crossbowTicks++;
                    }

                    return;
                }
            }

            if (mc.player.isCreative() || this.hasArrows()) {
                if (!this.whenHoldingRightClick.getValue() || mc.options.useKey.isPressed()) {
                    boolean wasHoldingBow = mc.player.getMainHandStack().isOf(Items.BOW) || mc.player.getOffHandStack().isOf(Items.BOW);
                    if (!wasHoldingBow && this.wasHoldingBow) {
                        mc.options.useKey.setPressed(false);
                    }

                    this.wasHoldingBow = wasHoldingBow;
                    if (!wasHoldingBow) {
                        return;
                    }

                    int intValue = this.jitter.getValue().intValue();
                    int i = this.charge.getValue().intValue() + ThreadLocalRandom.current().nextInt(-intValue, intValue + 1);
                    if (this.packetShoot.getValue()) {
                        if (mc.player.isUsingItem() && mc.player.getItemUseTime() >= i) {
                            mc.player
                                .networkHandler
                                .sendPacket(new PlayerActionC2SPacket(Action.RELEASE_USE_ITEM, BlockPos.ORIGIN, Direction.DOWN));
                            mc.player
                                .networkHandler
                                .sendPacket(new PlayerInteractItemC2SPacket(Hand.MAIN_HAND, 0, mc.player.getYaw(), mc.player.getPitch()));
                            mc.player.stopUsingItem();
                        }
                    } else if (mc.player.getItemUseTime() >= i) {
                        mc.options.useKey.setPressed(false);
                        mc.interactionManager.stopUsingItem(mc.player);
                    } else {
                        mc.options.useKey.setPressed(true);
                    }

                    this.pressed = mc.options.useKey.isPressed();
                } else if (this.pressed) {
                    mc.options.useKey.setPressed(false);
                    this.pressed = false;
                }
            }
        }
    }

    private int prepareLoadedCrossbowSlot() {
        for (int i = 0; i < 9; i++) {
            if (this.isChargedCrossbow(mc.player.getInventory().getStack(i))) {
                return i;
            }
        }

        if (this.isChargedCrossbow(mc.player.getOffHandStack())) {
            return 40;
        } else if (!this.searchInventory.getValue()) {
            return -1;
        } else {
            for (int j = 9; j < 36; j++) {
                if (this.isChargedCrossbow(mc.player.getInventory().getStack(j))) {
                    int swapHotbarSlot = this.getSwapHotbarSlot();
                    if (swapHotbarSlot == -1) {
                        return -1;
                    }

                    this.moveToHotbar(j, swapHotbarSlot);
                    return swapHotbarSlot;
                }
            }

            return -1;
        }
    }

    private boolean isChargedCrossbow(ItemStack stack) {
        return stack.isOf(Items.CROSSBOW) && CrossbowItem.isCharged(stack);
    }

    private int getSwapHotbarSlot() {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isEmpty() || stack.isOf(Items.CROSSBOW) || stack.getItem() instanceof ArrowItem) {
                return i;
            }
        }

        return -1;
    }

    private void moveToHotbar(int i, int i2) {
        int syncId = mc.player.playerScreenHandler.syncId;
        mc.interactionManager.clickSlot(syncId, i < 9 ? i + 36 : i, 0, SlotActionType.PICKUP, mc.player);
        mc.interactionManager.clickSlot(syncId, i2 + 36, 0, SlotActionType.PICKUP, mc.player);
        if (!mc.player.currentScreenHandler.getCursorStack().isEmpty()) {
            mc.interactionManager.clickSlot(syncId, i < 9 ? i + 36 : i, 0, SlotActionType.PICKUP, mc.player);
        }
    }

    private boolean hasArrows() {
        for (int i = 0; i < 41; i++) {
            if (mc.player.getInventory().getStack(i).getItem() instanceof ArrowItem) {
                return true;
            }
        }

        return false;
    }
}
