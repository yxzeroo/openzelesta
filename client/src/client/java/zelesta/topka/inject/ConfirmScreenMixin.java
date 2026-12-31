package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.ConfirmScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.other.screen.MenuOverlay;

@Environment(EnvType.CLIENT)
@Mixin({ConfirmScreen.class})
public abstract class ConfirmScreenMixin {
    @Inject(method = "refreshWidgetPositions()V", at = @At("TAIL"), require = 1)
    private void zelesta$placeDialogButtons(CallbackInfo ci) {
        MenuOverlay.layoutDialogButtons((ConfirmScreen)(Object)this);
    }
}
