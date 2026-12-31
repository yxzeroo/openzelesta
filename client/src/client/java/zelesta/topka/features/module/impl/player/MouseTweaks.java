package zelesta.topka.features.module.impl.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import org.lwjgl.glfw.GLFW;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.inject.HandledScreenAccessor;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Mouse Tweaks",
    desc = "Shift-drag and quick grab",
    category = Category.PLAYER
)
@Environment(EnvType.CLIENT)
public class MouseTweaks extends Module {
    public final BooleanSetting hotbarOnly = new BooleanSetting(this, "Hotbar only", false);
    public final BooleanSetting shiftDrag = new BooleanSetting(this, "Shift drag", true);
    public final SliderSetting dragDelay = new SliderSetting(this, "Drag delay", 50.0F, 0.0F, 300.0F, 10.0F)
        .setVisible(this.shiftDrag::getValue);
    private boolean quickMoving;
    private Slot slot;
    private boolean dragging;
    private long nextDragTime;

    public static MouseTweaks get() {
        return Instance.get(MouseTweaks.class);
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (this.shiftDrag.getValue()
            && mc.player != null
            && mc.interactionManager != null
            && mc.currentScreen instanceof HandledScreen handledScreen) {
            long handle = mc.getWindow().getHandle();
            boolean flag3 = GLFW.glfwGetKey(handle, 340) == 1 || GLFW.glfwGetKey(handle, 344) == 1;
            boolean flag4 = GLFW.glfwGetMouseButton(handle, 0) == 1;
            Slot focusedSlot = ((HandledScreenAccessor)handledScreen).getFocusedSlot();
            if (!flag3 || !flag4) {
                this.dragging = false;
                this.slot = null;
            } else if (!this.dragging) {
                this.dragging = true;
                this.slot = focusedSlot;
            } else if (focusedSlot != null && focusedSlot != this.slot && focusedSlot.hasStack()) {
                long currentTimeMillis = System.currentTimeMillis();
                if (currentTimeMillis >= this.nextDragTime) {
                    this.slot = focusedSlot;
                    this.nextDragTime = currentTimeMillis + this.dragDelay.getValue().longValue();
                    this.quickMoving = true;

                    try {
                        mc.interactionManager.clickSlot(handledScreen.getScreenHandler().syncId, focusedSlot.id, 0, SlotActionType.QUICK_MOVE, mc.player);
                    } finally {
                        this.quickMoving = false;
                    }
                }
            }
        } else {
            this.dragging = false;
            this.slot = null;
        }
    }

    public static void onSlotClick(int index, int i, SlotActionType slotActionType) {
        MouseTweaks mouseTweaks = get();
        if (mouseTweaks != null && mouseTweaks.isEnabled() && !mouseTweaks.quickMoving) {
            if (slotActionType == SlotActionType.PICKUP && i == 0) {
                if (mc.player != null && mc.world != null && mc.interactionManager != null) {
                    ScreenHandler currentScreenHandler = mc.player.currentScreenHandler;
                    if (index >= 0 && index < currentScreenHandler.slots.size()) {
                        long handle = mc.getWindow().getHandle();
                        boolean flag3 = GLFW.glfwGetKey(handle, 340) == 1 || GLFW.glfwGetKey(handle, 344) == 1;
                        boolean flag4 = GLFW.glfwGetKey(handle, 341) == 1 || GLFW.glfwGetKey(handle, 345) == 1;
                        if (flag3 && flag4) {
                            ItemStack stack = currentScreenHandler.getSlot(index).getStack();
                            if (!stack.isEmpty()) {
                                mouseTweaks.quickMoveMatching(stack.getItem());
                            }
                        }
                    }
                }
            }
        }
    }

    private void quickMoveMatching(Item item) {
        ScreenHandler currentScreenHandler = mc.player.currentScreenHandler;
        PlayerInventory inventory = mc.player.getInventory();
        int i = this.hotbarOnly.getValue() ? 9 : 36;
        this.quickMoving = true;

        try {
            for (int j = 0; j < currentScreenHandler.slots.size(); j++) {
                Slot slot = currentScreenHandler.slots.get(j);
                if (slot.inventory == inventory && slot.index < i && slot.hasStack() && slot.getStack().getItem() == item) {
                    mc.interactionManager.clickSlot(currentScreenHandler.syncId, slot.id, 0, SlotActionType.QUICK_MOVE, mc.player);
                }
            }
        } finally {
            this.quickMoving = false;
        }
    }
}
