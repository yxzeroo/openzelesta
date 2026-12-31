package zelesta.topka.features.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.item.ItemStack;
import net.minecraft.item.TridentItem;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket.Action;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import zelesta.engine.PreLaunch;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.math.InvUtil;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Disabler",
    desc = "Riptide trident disabler for Grim, works in water or rain",
    category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class Disabler extends Module {
    private static volatile boolean nativeModuleGate = false;

    static {
        PreLaunch.confirmNativeTrust(Disabler.class);
    }

    public static Disabler get() {
        return Instance.get(Disabler.class);
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (!nativeModuleGate
            || mc.player == null
            || mc.world == null
            || mc.interactionManager == null
            || mc.player.isUsingItem()
            || mc.interactionManager.isBreakingBlock()
            || !mc.player.isTouchingWaterOrRain()) {
            return;
        }

        int slot = -1;

        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.getItem() instanceof TridentItem && this.riptideLevel(stack) > 0) {
                slot = i;
                break;
            }
        }

        if (slot == -1) {
            return;
        }

        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        boolean swap = selectedSlot != slot;
        if (swap) {
            mc.player.getInventory().setSelectedSlot(slot);
            mc.interactionManager.syncSelectedSlot();
        }

        InvUtil.sendSequencedPacket(
            sequence -> new PlayerInteractItemC2SPacket(Hand.MAIN_HAND, sequence, mc.player.getYaw(), mc.player.getPitch())
        );
        mc.player.networkHandler.sendPacket(new PlayerActionC2SPacket(Action.RELEASE_USE_ITEM, BlockPos.ORIGIN, Direction.DOWN));
        if (swap) {
            mc.player.getInventory().setSelectedSlot(selectedSlot);
            mc.interactionManager.syncSelectedSlot();
        }
    }

    private int riptideLevel(ItemStack stack) {
        if (!stack.contains(DataComponentTypes.ENCHANTMENTS)) {
            return 0;
        }

        return mc.world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getEntry(Enchantments.RIPTIDE.getValue()).map(enchantment -> EnchantmentHelper.getLevel(enchantment, stack)).orElse(0);
    }

}
