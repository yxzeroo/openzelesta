package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.render.state.TextGuiElementRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.other.screen.MenuFrame;
import zelesta.topka.other.screen.MenuText;

@Environment(EnvType.CLIENT)
@Mixin({GuiRenderState.class})
public abstract class MenuTextMixin {
    @Inject(
        method = {"addText(Lnet/minecraft/client/gui/render/state/TextGuiElementRenderState;)V"},
        at = {@At("HEAD")},
        cancellable = true,
        require = 1
    )
    private void zelesta$menuText(TextGuiElementRenderState textGuiElementRenderState, CallbackInfo ci) {
        if (MenuFrame.menuText() && MenuText.draw((GuiRenderState)(Object)this, textGuiElementRenderState)) {
            ci.cancel();
        }
    }
}
