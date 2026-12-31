package zelesta.topka.features.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.manager.rotation.RotationComponent;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Auto EXP",
    desc = "Auto-repairs armor XP",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class AutoEXP extends Module {
    public final SliderSetting durabilityThreshold = new SliderSetting(this, "Durability %", 80.0F, 10.0F, 100.0F, 1.0F);
    public final SliderSetting delay = new SliderSetting(this, "Delay ticks", 1.0F, 0.0F, 5.0F, 1.0F);
    public final BooleanSetting onlyGround = new BooleanSetting(this, "Only on ground", false);
    public final BooleanSetting silentRotate = new BooleanSetting(this, "Rotate", true);
    private int cooldownTicks;

    public static AutoEXP get() {
        return Instance.get(AutoEXP.class);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.cooldownTicks = 0;
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null && mc.interactionManager != null) {
            if (!this.onlyGround.getValue() || mc.player.isOnGround()) {
                if (this.cooldownTicks > 0) {
                    this.cooldownTicks--;
                } else if (this.hasWornArmor()) {
                    int slotId = this.getBottleSlot();
                    if (slotId != -1) {
                        if (slotId >= 9 && slotId < 36) {
                            int selectedSlot = mc.player.getInventory().getSelectedSlot();
                            int syncId = mc.player.playerScreenHandler.syncId;
                            mc.interactionManager.clickSlot(syncId, slotId, selectedSlot, SlotActionType.SWAP, mc.player);
                            slotId = selectedSlot;
                        }

                        if (this.silentRotate.getValue()) {
                            RotationComponent.update(new Rotation(mc.player.getYaw(), 90.0F), 360.0F, 360.0F, 5, 4);
                        }

                        this.throwBottle(slotId);
                        this.cooldownTicks = this.delay.getValue().intValue();
                    }
                }
            }
        }
    }

    private boolean hasWornArmor() {
        EquipmentSlot[] equipmentSlots = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

        for (EquipmentSlot slot : equipmentSlots) {
            ItemStack equippedStack = mc.player.getEquippedStack(slot);
            if (equippedStack != null && !equippedStack.isEmpty() && equippedStack.isDamageable()) {
                float f = (1.0F - (float)equippedStack.getDamage() / equippedStack.getMaxDamage()) * 100.0F;
                if (f < this.durabilityThreshold.getValue()) {
                    return true;
                }
            }
        }

        return false;
    }

    private int getBottleSlot() {
        if (mc.player.getOffHandStack().isOf(Items.EXPERIENCE_BOTTLE)) {
            return 40;
        } else {
            for (int i = 0; i < 9; i++) {
                if (mc.player.getInventory().getStack(i).isOf(Items.EXPERIENCE_BOTTLE)) {
                    return i;
                }
            }

            for (int j = 9; j < 36; j++) {
                if (mc.player.getInventory().getStack(j).isOf(Items.EXPERIENCE_BOTTLE)) {
                    return j;
                }
            }

            return -1;
        }
    }

    private void throwBottle(int slot) {
        Hand hand = slot == 40 ? Hand.OFF_HAND : Hand.MAIN_HAND;
        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        boolean flag = hand == Hand.MAIN_HAND && selectedSlot != slot;
        if (flag) {
            mc.player.getInventory().setSelectedSlot(slot);
            mc.interactionManager.syncSelectedSlot();
        }

        mc.interactionManager.interactItem(mc.player, hand);
        if (flag) {
            mc.player.getInventory().setSelectedSlot(selectedSlot);
            mc.interactionManager.syncSelectedSlot();
        }
    }
}
