package zelesta.topka.features.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.util.math.MathHelper;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventDisplay;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Animations",
    desc = "UI transition animations",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class Animations extends Module {
    public BooleanSetting tab = new BooleanSetting(this, "TAB", true);
    public BooleanSetting inventory = new BooleanSetting(this, "Inventory opening", true);
    public BooleanSetting perspective = new BooleanSetting(this, "Perspective change", true);
    public BooleanSetting hotbar = new BooleanSetting(this, "Hotbar raise", true);
    public BooleanSetting slot = new BooleanSetting(this, "Hotbar slot", true);
    public BooleanSetting messages = new BooleanSetting(this, "Chat messages", true);
    public BooleanSetting items = new BooleanSetting(this, "Items", true);
    public BooleanSetting smoothEase = new BooleanSetting(this, "Smooth easing", true);
    public SliderSetting tabSpeed = new SliderSetting(this, "TAB speed", 0.15F, 0.05F, 15.0F, 0.05F).setVisible(() -> this.tab.getValue());
    public SliderSetting inventorySpeed = new SliderSetting(this, "Inventory speed", 0.15F, 0.05F, 15.0F, 0.05F)
        .setVisible(() -> this.inventory.getValue());
    public SliderSetting perspectiveSpeed = new SliderSetting(this, "Perspective speed", 0.12F, 0.05F, 15.0F, 0.05F)
        .setVisible(() -> this.perspective.getValue());
    public SliderSetting hotbarSpeed = new SliderSetting(this, "Hotbar speed", 0.18F, 0.05F, 15.0F, 0.05F)
        .setVisible(() -> this.hotbar.getValue());
    public SliderSetting slotSpeed = new SliderSetting(this, "Slot speed", 0.08F, 0.02F, 15.0F, 0.01F)
        .setVisible(() -> this.slot.getValue());
    public SliderSetting messagesSpeed = new SliderSetting(this, "Messages speed", 1.0F, 0.1F, 15.0F, 0.05F)
        .setVisible(() -> this.messages.getValue());
    public SliderSetting itemSpeed = new SliderSetting(this, "Item speed", 0.2F, 0.02F, 15.0F, 0.01F)
        .setVisible(() -> this.items.getValue());
    private final Transition transition = new Transition();
    private final Transition hotbarTransition = new Transition();
    private final Transition inventoryTransition = new Transition();
    private final Transition perspectiveTransition = new Transition();
    private float slot2 = -1.0F;
    private long lastFrameNanos = -1L;

    public static Animations get() {
        return Instance.get(Animations.class);
    }

    public float tab() {
        return this.ease(this.transition.get());
    }

    public float chat() {
        return this.ease(this.hotbarTransition.get());
    }

    public float inventory() {
        return this.ease(this.inventoryTransition.get());
    }

    public float perspective() {
        return this.ease(this.perspectiveTransition.get());
    }

    public float slot() {
        return this.slot2;
    }

    public float messagesDuration() {
        return 9.0F / this.messagesSpeed.getValue();
    }

    public float itemSpeed() {
        return this.itemSpeed.getValue();
    }

    private float ease(float f) {
        if (!this.smoothEase.getValue()) {
            return f;
        } else if (f <= 0.0F) {
            return 0.0F;
        } else {
            return f >= 1.0F ? 1.0F : f * f * (3.0F - 2.0F * f);
        }
    }

    private void updateTransitions(float f) {
        this.transition.smoothValue(mc.options.playerListKey.isPressed(), this.tabSpeed.getValue(), f);
        this.inventoryTransition.smoothValue(mc.currentScreen instanceof HandledScreen, this.inventorySpeed.getValue(), f);
        this.hotbarTransition.smoothValue(mc.currentScreen instanceof ChatScreen, this.hotbarSpeed.getValue(), f);
        this.perspectiveTransition.smoothValue(!mc.options.getPerspective().isFirstPerson(), this.perspectiveSpeed.getValue(), f);
    }

    @EventHandler
    public void onDisplay(EventDisplay event) {
        long nanoTime = System.nanoTime();
        if (this.lastFrameNanos == -1L) {
            this.lastFrameNanos = nanoTime;
        }

        float f = (float)(nanoTime - this.lastFrameNanos) / 1.0E9F;
        if (f > 0.2F) {
            f = 0.2F;
        }

        this.lastFrameNanos = nanoTime;
        this.updateTransitions(Math.max(0.0F, f));
        if (mc.player != null) {
            int selectedSlot = mc.player.getInventory().getSelectedSlot();
            if (this.slot2 < 0.0F) {
                this.slot2 = selectedSlot;
            }

            this.slot2 = MathHelper.lerp(MathHelper.clamp(this.slotSpeed.getValue(), 0.0F, 1.0F), this.slot2, (float)selectedSlot);
        }
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.lastFrameNanos = -1L;
        if (mc.options != null && !mc.options.getPerspective().isFirstPerson()) {
            this.perspectiveTransition.set(1.0F, true);
        }
    }

    @Override
    public void onDisable() {
        this.slot2 = -1.0F;
        this.transition.reset();
        this.hotbarTransition.reset();
        this.inventoryTransition.reset();
        this.perspectiveTransition.reset();
        super.onDisable();
    }

    @Environment(EnvType.CLIENT)
    private static class Transition {
        private boolean started;
        private float progress;

        public float get() {
            return this.progress;
        }

        public void set(float progress, boolean started) {
            this.progress = progress;
            this.started = started;
        }

        public void reset() {
            this.progress = 0.0F;
            this.started = false;
        }

        public void smoothValue(boolean flag2, float f, float f2) {
            if (flag2 && !this.started) {
                this.started = true;
            }

            float value2 = 1.0F - (float)Math.exp(-f * f2 * 60.0F);
            float f3 = flag2 ? 1.0F : 0.0F;
            this.progress = this.progress + (f3 - this.progress) * MathHelper.clamp(value2, 0.0F, 1.0F);
        }
    }
}
