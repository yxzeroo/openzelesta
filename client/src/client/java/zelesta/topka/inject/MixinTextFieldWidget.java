package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zelesta.hud.gui.UiSounds;

@Environment(EnvType.CLIENT)
@Mixin({TextFieldWidget.class})
public class MixinTextFieldWidget {
    @Inject(
        method = {"charTyped(Lnet/minecraft/client/input/CharInput;)Z"},
        at = {@At("RETURN")}
    )
    private void zelesta$typeSound(CharInput charInput, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) {
            UiSounds.play(charInput.codepoint() == 32 ? UiSounds.Sound.CHARACTER_SPACE : UiSounds.Sound.CHARACTER);
        }
    }

    @Inject(
        method = {"keyPressed(Lnet/minecraft/client/input/KeyInput;)Z"},
        at = {@At("RETURN")}
    )
    private void zelesta$eraseSound(KeyInput keyInput, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && (keyInput.key() == 259 || keyInput.key() == 261)) {
            UiSounds.play(UiSounds.Sound.CHARACTER_ERASE);
        }
    }
}
