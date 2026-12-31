package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Environment(EnvType.CLIENT)
@Mixin({HandledScreen.class})
public interface HandledScreenAccessor {
    @Accessor("x")
    int getScreenX();

    @Accessor("y")
    int getScreenY();

    @Accessor("backgroundWidth")
    int getBackgroundWidth();

    @Accessor("backgroundHeight")
    int getBackgroundHeight();

    @Accessor("focusedSlot")
    Slot getFocusedSlot();

    @Accessor("handler")
    ScreenHandler getHandler();

    @Invoker("onMouseClick")
    void invokeOnMouseClick(Slot slot, int i, int i2, SlotActionType slotActionType);
}
