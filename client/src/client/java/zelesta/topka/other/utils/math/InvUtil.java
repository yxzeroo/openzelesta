package zelesta.topka.other.utils.math;

import java.util.stream.IntStream;
import lombok.experimental.UtilityClass;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.SequencedPacketCreator;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import zelesta.topka.other.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
@UtilityClass
public class InvUtil implements IMinecraft {
    public static void interactItem(Hand hand) {
        mc.player.swingHand(Hand.MAIN_HAND);
        sendSequencedPacket(sequence -> new PlayerInteractItemC2SPacket(hand, sequence, mc.player.getYaw(), mc.player.getPitch()));
    }

    public static void sendSequencedPacket(SequencedPacketCreator packetCreator) {
        mc.interactionManager.sendSequencedPacket(mc.world, packetCreator);
    }

    public static int getItemInHotBar(Item item) {
        return IntStream.range(0, 9).filter(i -> mc.player.getInventory().getStack(i).getItem().equals(item)).findFirst().orElse(-1);
    }

    public static int getItemIndex(Item item) {
        if (mc.player == null) {
            return -1;
        } else {
            for (int i = 0; i < mc.player.getInventory().size(); i++) {
                if (mc.player.getInventory().getStack(i).getItem() == item) {
                    return i;
                }
            }

            return -1;
        }
    }

    public static void addTaskWithLock(Runnable action, long l) {
        if (mc.player != null) {
            setMovementKeys(false);
            new Thread(() -> {
                try {
                    Thread.sleep(30L);
                    mc.execute(() -> {
                        if (action != null) {
                            action.run();
                        }
                    });
                    Thread.sleep(l);
                    mc.execute(() -> setMovementKeys(true));
                } catch (InterruptedException exception) {
                    exception.printStackTrace();
                    mc.execute(() -> setMovementKeys(true));
                }
            }).start();
        }
    }

    private static void setMovementKeys(boolean movementKeys) {
        KeyBinding[] keyBindings = new KeyBinding[]{
            mc.options.forwardKey, mc.options.backKey, mc.options.leftKey, mc.options.rightKey, mc.options.jumpKey, mc.options.sprintKey
        };
        long handle = mc.getWindow().getHandle();

        for (KeyBinding keyBinding : keyBindings) {
            boolean pressed = movementKeys && InputUtil.isKeyPressed(mc.getWindow(), keyBinding.getDefaultKey().getCode());
            keyBinding.setPressed(pressed);
        }
    }

    public static boolean doesHotbarHaveItem(Item item) {
        if (mc.player == null) {
            return false;
        } else {
            for (int i = 0; i < 9; i++) {
                if (mc.player.getInventory().getStack(i).getItem() == item) {
                    return true;
                }
            }

            return false;
        }
    }

    public static void inventorySwapClick(Item item, boolean flag) {
        if (mc.player != null && mc.interactionManager != null) {
            int itemIndex = getItemIndex(item);
            if (itemIndex != -1) {
                int selectedSlot = mc.player.getInventory().getSelectedSlot();
                if (itemIndex < 9) {
                    if (itemIndex != selectedSlot) {
                        mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(itemIndex));
                    }

                    mc.player
                        .networkHandler
                        .sendPacket(new PlayerInteractItemC2SPacket(Hand.MAIN_HAND, 0, mc.player.getYaw(), mc.player.getPitch()));
                    if (itemIndex != selectedSlot) {
                        mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(selectedSlot));
                    }
                } else {
                    mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId, itemIndex, selectedSlot, SlotActionType.SWAP, mc.player);
                    mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(selectedSlot));
                    mc.player
                        .networkHandler
                        .sendPacket(new PlayerInteractItemC2SPacket(Hand.MAIN_HAND, 0, mc.player.getYaw(), mc.player.getPitch()));
                    mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(selectedSlot));
                    mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId, itemIndex, selectedSlot, SlotActionType.SWAP, mc.player);
                }
            }
        }
    }

    public static int find(Item item) {
        int i = -1;

        for (int j = 0; j < 36; j++) {
            ItemStack stack = mc.player.getInventory().getStack(j);
            if (!stack.isEmpty() && stack.getItem() == item) {
                i = j;
                break;
            }
        }

        if (i < 9 && i != -1) {
            i += 36;
        }

        return i;
    }

    public static int find(Item item, boolean flag) {
        return find(item, flag, false);
    }

    public static int find(Item item, boolean flag, boolean flag2) {
        int i = -1;
        if (flag2) {
            for (int j = 0; j < 36; j++) {
                ItemStack stack = mc.player.getInventory().getStack(j);
                if (!stack.isEmpty() && stack.getItem() == item && stack.hasEnchantments()) {
                    i = j;
                    break;
                }
            }
        } else {
            for (int k = 0; k < 36; k++) {
                ItemStack stack2 = mc.player.getInventory().getStack(k);
                if (!stack2.isEmpty() && stack2.getItem() == item && !stack2.hasEnchantments()) {
                    i = k;
                    break;
                }
            }

            if (i == -1 && !flag) {
                for (int l = 0; l < 36; l++) {
                    ItemStack stack3 = mc.player.getInventory().getStack(l);
                    if (!stack3.isEmpty() && stack3.getItem() == item) {
                        i = l;
                        break;
                    }
                }
            }
        }

        if (i < 9 && i != -1) {
            i += 36;
        }

        return i;
    }
}
