package zelesta.topka.features.module.impl.player.basefinder;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.SlotActionType;

@Environment(EnvType.CLIENT)
public final class BaseInventory {
    private static final int CHEST_HANDLER_SLOT = 6;
    private static final int OFFHAND_SLOT = 40;

    private BaseInventory() {
    }

    public static int handlerSlot(int i) {
        if (i < 9) {
            return 36 + i;
        } else {
            return i == 40 ? 45 : i;
        }
    }

    public static boolean ready(MinecraftClient client, ClientPlayerEntity player) {
        return client.interactionManager != null
            && client.currentScreen == null
            && player.currentScreenHandler == player.playerScreenHandler
            && player.playerScreenHandler.getCursorStack().isEmpty();
    }

    public static void select(ClientPlayerEntity player, int slot) {
        if (slot >= 0 && slot < 9 && player.getInventory().getSelectedSlot() != slot) {
            player.getInventory().setSelectedSlot(slot);
        }
    }

    public static boolean toHotbar(MinecraftClient client, ClientPlayerEntity player, int i, int button) {
        if (ready(client, player) && i >= 9 && i < 36) {
            client.interactionManager.clickSlot(player.playerScreenHandler.syncId, handlerSlot(i), button, SlotActionType.SWAP, player);
            return true;
        } else {
            return false;
        }
    }

    public static boolean toOffhand(MinecraftClient client, ClientPlayerEntity player, int i) {
        if (!ready(client, player)) {
            return false;
        } else {
            client.interactionManager.clickSlot(player.playerScreenHandler.syncId, handlerSlot(i), 40, SlotActionType.SWAP, player);
            return true;
        }
    }

    public static boolean wear(MinecraftClient client, ClientPlayerEntity player, int button, int button2) {
        if (!ready(client, player) || button < 0) {
            return false;
        } else if (button >= 9) {
            return toHotbar(client, player, button, button2);
        } else {
            client.interactionManager.clickSlot(player.playerScreenHandler.syncId, CHEST_HANDLER_SLOT, button, SlotActionType.SWAP, player);
            return true;
        }
    }

    public static boolean drop(MinecraftClient client, ClientPlayerEntity player, int i) {
        if (!ready(client, player)) {
            return false;
        } else {
            ItemStack stack = player.getInventory().getStack(i);
            if (stack.isEmpty()) {
                return false;
            } else {
                client.interactionManager.clickSlot(player.playerScreenHandler.syncId, handlerSlot(i), 1, SlotActionType.THROW, player);
                return true;
            }
        }
    }
}
