package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.features.module.impl.player.MouseTweaks;

@Environment(EnvType.CLIENT)
@Mixin({HandledScreen.class})
public class MouseTweaksMixin {
    @Inject(
        method = {"onMouseClick(Lnet/minecraft/screen/slot/Slot;IILnet/minecraft/screen/slot/SlotActionType;)V"},
        at = {@At("HEAD")}
    )
    private void zelesta$onSlotClick(Slot slot, int index, int i2, SlotActionType slotActionType, CallbackInfo ci) {
        MouseTweaks.onSlotClick(index, i2, slotActionType);
    }
}
