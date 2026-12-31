package zelesta.topka.features.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import org.lwjgl.glfw.GLFW;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BindSetting;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.other.manager.event_impl.EventKey;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.math.InvUtil;
import zelesta.topka.other.utils.math.TimerUtil;
import zelesta.topka.other.utils.notification.NotificationManager;

@ModuleInfo(
    name = "Auto Swap",
    category = Category.COMBAT,
    desc = "Swaps items with a keybind."
)
@Environment(EnvType.CLIENT)
public class AutoSwap extends Module {
    private final ModeSetting mode = new ModeSetting(this, "Mode", "Double", "Triple", "Auto");
    private final ModeSetting firstItem = new ModeSetting(
            this, "First item", "Orb", "Golden apple", "Shield", "Totem", "Firework", "Any food"
        )
        .setVisible(() -> this.mode.is("Double"));
    private final ModeSetting secondItem = new ModeSetting(
            this, "Second item", "Orb 2", "Golden apple 2", "Shield 2", "Totem 2", "Firework", "Any food"
        )
        .setVisible(() -> this.mode.is("Double"));
    private final ModeSetting itemOnDamage = new ModeSetting(this, "Item on damage", "Golden apple", "Orb")
        .setVisible(() -> this.mode.is("Auto"));
    private final ModeSetting itemWhenSafe = new ModeSetting(this, "Item when safe", "Shield", "Totem", "Firework")
        .setVisible(() -> this.mode.is("Auto"));
    private final BindSetting swapKey = new BindSetting(this, "Swap key", -1);
    private final BindSetting windChargeKey = new BindSetting(this, "Wind charge key", -1);
    private final BindSetting pearlKey = new BindSetting(this, "Pearl key", -1);
    private final BooleanSetting swapNotifications = new BooleanSetting(this, "Swap notifications", true);
    private final BooleanSetting onlyEnchantedTotem = new BooleanSetting(this, "Only enchanted totem", false)
        .setVisible(() -> !this.mode.is("Triple"));
    private final BooleanSetting swapSwordWithAxe = new BooleanSetting(this, "Swap sword with axe", false)
        .setVisible(() -> this.mode.is("Double"));
    private final BooleanSetting tripleAnimation = new BooleanSetting(this, "Triple animation", true)
        .setVisible(() -> this.mode.is("Triple"));
    private boolean swapKeyPressed;
    private boolean firstItemNext;
    private final TimerUtil timerUtil = new TimerUtil();
    private final TimerUtil hurtTimer = new TimerUtil();
    private boolean outOfCombat;
    private boolean swapPending;
    private boolean swapSent;
    private int pendingSlot = -1;
    private String pendingItemName = "";
    ItemStack[] tripleSlotItems = new ItemStack[]{null, null, null};

    private boolean isSwapKeyHeld() {
        int code = this.swapKey.get();
        if (code == -1) {
            return false;
        } else {
            long handle = mc.getWindow().getHandle();
            return code >= 0 && code <= 7 ? GLFW.glfwGetMouseButton(handle, code) == 1 : InputUtil.isKeyPressed(mc.getWindow(), code);
        }
    }

    private void runAutoMode() {
        if (mc.interactionManager != null) {
            if (mc.player.hurtTime > 0) {
                this.hurtTimer.reset();
            }

            boolean reached = this.hurtTimer.isReached(1000L);
            if (reached != this.outOfCombat) {
                this.outOfCombat = reached;
                ItemStack offHandStack = mc.player.getOffHandStack();
                if (!offHandStack.isOf(Items.TOTEM_OF_UNDYING) || !offHandStack.hasGlint()) {
                    Item item = reached ? this.itemByName(this.itemWhenSafe.getValue()) : this.itemByName(this.itemOnDamage.getValue());
                    if (item != null && !offHandStack.isOf(item)) {
                        int swapSourceSlot = this.getSwapSourceSlot(item);
                        if (swapSourceSlot != -1) {
                            this.swapToOffhand(swapSourceSlot, item);
                        }
                    }
                }
            }
        }
    }

    private Item itemByName(String text2) {
        return switch (text2) {
            case "Shield" -> Items.SHIELD;
            case "Golden apple" -> Items.GOLDEN_APPLE;
            case "Firework" -> Items.FIREWORK_ROCKET;
            case "Orb" -> Items.PLAYER_HEAD;
            case "Totem" -> Items.TOTEM_OF_UNDYING;
            default -> null;
        };
    }

    private int getSwapSourceSlot(Item item) {
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isOf(item) && (item != Items.TOTEM_OF_UNDYING || !this.onlyEnchantedTotem.getValue() || stack.hasGlint())) {
                return i < 9 ? i + 36 : i;
            }
        }

        return -1;
    }

    private void swapToOffhand(int slotId, Item item) {
        int syncId = mc.player.playerScreenHandler.syncId;
        mc.interactionManager.clickSlot(syncId, slotId, 0, SlotActionType.PICKUP, mc.player);
        mc.interactionManager.clickSlot(syncId, 45, 0, SlotActionType.PICKUP, mc.player);
        if (!mc.player.currentScreenHandler.getCursorStack().isEmpty()) {
            mc.interactionManager.clickSlot(syncId, slotId, 0, SlotActionType.PICKUP, mc.player);
        }

        if (this.swapNotifications.getValue()) {
            NotificationManager.send("Swapped to " + item.getName().getString(), NotificationManager.Type.INFO, new ItemStack(item), 2000L);
        }
    }

    @EventHandler
    public void update(EventTick event) {
        if (!mc.player.isAlive()) {
            this.setMovementEnabled(true);
        }

        if (this.mode.getValue().equals("Triple") && mc.currentScreen instanceof SwapWheelScreen swapWheelScreen) {
            if (!this.isSwapKeyHeld() && !swapWheelScreen.isSelectionAnimating()) {
                int hoveredSlot = swapWheelScreen.getHoveredSlot();
                if (this.tripleAnimation.getValue()) {
                    if (hoveredSlot < 0) {
                        swapWheelScreen.startCloseAnimation(null);
                        return;
                    }

                    swapWheelScreen.startSelectionAnimation(hoveredSlot, () -> this.executeTripleSwap(hoveredSlot));
                } else {
                    mc.setScreen(null);
                    if (hoveredSlot >= 0) {
                        this.executeTripleSwap(hoveredSlot);
                    }
                }
            }
        } else {
            ScreenHandler currentScreenHandler = mc.player.currentScreenHandler;
            if (this.mode.getValue().equals("Auto")) {
                this.runAutoMode();
            } else if (this.swapPending) {
                if (!this.swapSent && this.pendingSlot != -1 && !mc.player.isSprinting()) {
                    int i = this.pendingSlot >= 36 ? this.pendingSlot - 36 : this.pendingSlot;
                    ItemStack stack = mc.player.getInventory().getStack(i).copy();
                    mc.interactionManager
                        .clickSlot(currentScreenHandler.syncId, this.pendingSlot < 9 ? this.pendingSlot + 36 : this.pendingSlot, 40, SlotActionType.SWAP, mc.player);
                    mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(currentScreenHandler.syncId));
                    this.setMovementEnabled(true);
                    if (this.swapNotifications.getValue()) {
                        String text2 = !this.pendingItemName.isEmpty() ? this.pendingItemName : (stack.isEmpty() ? "item" : stack.getName().getString());
                        if (!stack.isEmpty()) {
                            NotificationManager.send("Swapped to " + text2, NotificationManager.Type.INFO, stack.copy(), 2000L);
                        } else {
                            NotificationManager.send("Swapped to " + text2, NotificationManager.Type.INFO, 2000L);
                        }
                    }

                    this.swapSent = true;
                }

                if (this.swapSent || this.timerUtil.hasTimeElapsed(500L)) {
                    this.swapPending = false;
                    this.swapSent = false;
                    this.pendingSlot = -1;
                    this.pendingItemName = "";
                }
            } else {
                if (this.mode.getValue().equals("Double")) {
                    if (this.swapKeyPressed && this.firstItemNext) {
                        if (this.firstItem.getValue().equals("Orb")) {
                            this.selectSwapItem(Items.PLAYER_HEAD, "Orb", false);
                        } else if (this.firstItem.getValue().equals("Totem")) {
                            this.selectSwapItem(Items.TOTEM_OF_UNDYING, "Totem", this.onlyEnchantedTotem.getValue());
                        } else if (this.firstItem.getValue().equals("Golden apple")) {
                            this.selectSwapItem(Items.GOLDEN_APPLE, "Golden apple", false);
                        } else if (this.firstItem.getValue().equals("Shield")) {
                            this.selectSwapItem(Items.SHIELD, "Shield", false);
                        } else if (this.firstItem.getValue().equals("Firework")) {
                            this.selectSwapItem(Items.FIREWORK_ROCKET, "Firework", false);
                        } else if (this.firstItem.getValue().equals("Any food")) {
                            this.swapToFood("Food");
                        }

                        this.firstItemNext = false;
                    }

                    if (this.swapKeyPressed) {
                        if (this.secondItem.getValue().equals("Orb 2")) {
                            this.selectSwapItem(Items.PLAYER_HEAD, "Orb", false);
                        } else if (this.secondItem.getValue().equals("Golden apple 2")) {
                            this.selectSwapItem(Items.GOLDEN_APPLE, "Golden apple", false);
                        } else if (this.secondItem.getValue().equals("Totem 2")) {
                            this.selectSwapItem(Items.TOTEM_OF_UNDYING, "Totem", this.onlyEnchantedTotem.getValue());
                        } else if (this.secondItem.getValue().equals("Shield 2")) {
                            this.selectSwapItem(Items.SHIELD, "Shield", false);
                        } else if (this.secondItem.getValue().equals("Firework")) {
                            this.selectSwapItem(Items.FIREWORK_ROCKET, "Firework", false);
                        } else if (this.secondItem.getValue().equals("Any food")) {
                            this.swapToFood("Food");
                        }

                        this.firstItemNext = true;
                        if (this.swapSwordWithAxe.getValue()) {
                            this.swapSwordWithAxe();
                        }
                    }
                }
            }
        }
    }

    @EventHandler
    public void input(EventKey event) {
        if (mc.currentScreen == null) {
            if (this.windChargeKey.getValue() != -1 && event.getKey() == this.windChargeKey.getValue()) {
                this.swapToItem(Items.WIND_CHARGE);
            } else if (this.pearlKey.getValue() != -1 && event.getKey() == this.pearlKey.getValue()) {
                this.swapToItem(Items.ENDER_PEARL);
            } else if (this.swapKey.get() != -1) {
                if (event.getKey() == this.swapKey.get()) {
                    if (this.mode.getValue().equals("Double")) {
                        this.swapKeyPressed = true;
                    } else if (this.mode.getValue().equals("Triple")) {
                        mc.execute(() -> mc.setScreen(new SwapWheelScreen(this)));
                    }
                }
            }
        }
    }

    private void swapToItem(Item item) {
        if (mc.player != null && mc.interactionManager != null) {
            int pendingSlot = InvUtil.find(item);
            if (pendingSlot != -1) {
                this.startSwap(pendingSlot, item.getName().getString());
            }
        }
    }

    void executeTripleSwap(int i) {
        if (mc.player != null) {
            ItemStack stack = this.tripleSlotItems[i];
            if (stack != null && !stack.isEmpty()) {
                int matchingStackSlot = this.getMatchingStackSlot(stack);
                if (matchingStackSlot != -1) {
                    this.startSwap(matchingStackSlot, stack.getName().getString());
                    this.swapKeyPressed = false;
                }
            }
        }
    }

    boolean isTripleAnimationsEnabled() {
        return this.tripleAnimation.getValue();
    }

    private int getMatchingStackSlot(ItemStack otherStack) {
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (ItemStack.areItemsAndComponentsEqual(stack, otherStack)) {
                return i < 9 ? i + 36 : i;
            }
        }

        for (int j = 0; j < 36; j++) {
            ItemStack stack2 = mc.player.getInventory().getStack(j);
            if (!stack2.isEmpty() && stack2.getItem() == otherStack.getItem()) {
                return j < 9 ? j + 36 : j;
            }
        }

        return -1;
    }

    private void selectSwapItem(Item item, String pendingItemName, boolean flag6) {
        int pendingSlot = item == Items.TOTEM_OF_UNDYING ? this.getTotemSlot(flag6) : InvUtil.find(item);
        if (pendingSlot != -1) {
            this.startSwap(pendingSlot, pendingItemName);
        }

        this.swapKeyPressed = false;
    }

    private void swapToFood(String pendingItemName) {
        int bestFoodSlot = this.getBestFoodSlot();
        if (bestFoodSlot != -1) {
            this.startSwap(bestFoodSlot, pendingItemName);
        }

        this.swapKeyPressed = false;
    }

    private void startSwap(int pendingSlot, String pendingItemName) {
        this.setMovementEnabled(false);
        AttackAura.stoptick = 3;
        this.swapPending = true;
        this.swapSent = false;
        this.pendingSlot = pendingSlot;
        this.pendingItemName = pendingItemName;
        this.timerUtil.reset();
    }

    private void swapSwordWithAxe() {
        if (mc.player != null && mc.interactionManager != null) {
            int taggedSlot = this.getTaggedSlot(ItemTags.SWORDS);
            int taggedSlot2 = this.getTaggedSlot(ItemTags.AXES);
            if (taggedSlot != -1 && taggedSlot2 != -1) {
                int syncId = mc.player.playerScreenHandler.syncId;
                mc.interactionManager.clickSlot(syncId, taggedSlot < 9 ? taggedSlot + 36 : taggedSlot, 0, SlotActionType.PICKUP, mc.player);
                mc.interactionManager.clickSlot(syncId, taggedSlot2 < 9 ? taggedSlot2 + 36 : taggedSlot2, 0, SlotActionType.PICKUP, mc.player);
                if (!mc.player.currentScreenHandler.getCursorStack().isEmpty()) {
                    mc.interactionManager.clickSlot(syncId, taggedSlot < 9 ? taggedSlot + 36 : taggedSlot, 0, SlotActionType.PICKUP, mc.player);
                }
            }
        }
    }

    private int getTaggedSlot(TagKey<Item> tag) {
        for (int i = 0; i < 36; i++) {
            if (mc.player.getInventory().getStack(i).isIn(tag)) {
                return i;
            }
        }

        return -1;
    }

    private int getBestFoodSlot() {
        int i = -1;
        float f = -1.0F;

        for (int j = 0; j < 36; j++) {
            ItemStack stack = mc.player.getInventory().getStack(j);
            FoodComponent foodComponent = stack.get(DataComponentTypes.FOOD);
            if (foodComponent != null) {
                float f2 = foodComponent.nutrition() + foodComponent.saturation();
                if (f2 > f) {
                    f = f2;
                    i = j < 9 ? j + 36 : j;
                }
            }
        }

        return i;
    }

    private int getTotemSlot(boolean flag6) {
        if (mc.player == null) {
            return -1;
        } else {
            for (int i = 0; i < 36; i++) {
                ItemStack stack = mc.player.getInventory().getStack(i);
                if (stack.getItem() == Items.TOTEM_OF_UNDYING && stack.hasGlint()) {
                    return i < 9 ? i + 36 : i;
                }
            }

            if (!flag6) {
                for (int j = 0; j < 36; j++) {
                    ItemStack stack2 = mc.player.getInventory().getStack(j);
                    if (stack2.getItem() == Items.TOTEM_OF_UNDYING) {
                        return j < 9 ? j + 36 : j;
                    }
                }
            }

            return -1;
        }
    }

    @Override
    public void onDisable() {
        if (mc.currentScreen instanceof SwapWheelScreen || mc.currentScreen instanceof SwapItemScreen) {
            mc.execute(() -> mc.setScreen(null));
        }

        super.onDisable();
    }

    private void setMovementEnabled(boolean movementEnabled) {
        KeyBinding[] keyBindings = new KeyBinding[]{
            mc.options.forwardKey, mc.options.backKey, mc.options.leftKey, mc.options.rightKey, mc.options.jumpKey
        };

        for (KeyBinding keyBinding : keyBindings) {
            boolean pressed = movementEnabled && InputUtil.isKeyPressed(mc.getWindow(), keyBinding.getDefaultKey().getCode());
            keyBinding.setPressed(pressed);
        }
    }
}
