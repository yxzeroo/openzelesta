package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.other.screen.MenuFrame;
import zelesta.topka.other.screen.MenuOverlay;
import zelesta.topka.other.screen.ViewFade;

@Environment(EnvType.CLIENT)
@Mixin({Screen.class})
public abstract class MenuFrameScreenMixin {
    @Shadow
    private boolean screenInitialized;
    @Unique
    private boolean zelesta$framedRender;
    @Unique
    private boolean zelesta$firstInit;

    @ModifyVariable(method = {"init(II)V", "resize(II)V"}, at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 2)
    private int zelesta$frameWidth(int i) {
        return MenuFrame.width((Screen)(Object)this, i);
    }

    @ModifyVariable(method = {"init(II)V", "resize(II)V"}, at = @At("HEAD"), argsOnly = true, ordinal = 1, require = 2)
    private int zelesta$frameHeight(int i) {
        return MenuFrame.height((Screen)(Object)this, i);
    }

    @Inject(method = "init(II)V", at = @At("HEAD"), require = 1)
    private void zelesta$markFirstInit(int i, int i2, CallbackInfo ci) {
        this.zelesta$firstInit = !this.screenInitialized;
    }

    @Inject(method = "init(II)V", at = @At("TAIL"), require = 1)
    private void zelesta$animateOpen(int i, int i2, CallbackInfo ci) {
        if (this.zelesta$firstInit && MenuOverlay.styled()) {
            Screen thisValue = (Screen)(Object)this;
            ViewFade.fadeIn(thisValue.children());
            MenuFrame.opened(thisValue);
        }
    }

    @Inject(method = "renderWithTooltip(Lnet/minecraft/client/gui/DrawContext;IIF)V", at = @At("HEAD"), require = 1)
    private void zelesta$beginFrame(DrawContext context, int i, int i2, float f, CallbackInfo ci) {
        ViewFade.update();
        this.zelesta$framedRender = MenuFrame.active((Screen)(Object)this);
        if (this.zelesta$framedRender) {
            MenuFrame.begin((Screen)(Object)this, context, f);
        }
    }

    @ModifyVariable(
        method = {"renderWithTooltip(Lnet/minecraft/client/gui/DrawContext;IIF)V"},
        at = @At("HEAD"),
        argsOnly = true,
        ordinal = 0,
        require = 1
    )
    private int zelesta$frameMouseX(int i) {
        return MenuFrame.active((Screen)(Object)this) ? (int)MenuFrame.localX(i) : i;
    }

    @ModifyVariable(
        method = {"renderWithTooltip(Lnet/minecraft/client/gui/DrawContext;IIF)V"},
        at = @At("HEAD"),
        argsOnly = true,
        ordinal = 1,
        require = 1
    )
    private int zelesta$frameMouseY(int i) {
        return MenuFrame.active((Screen)(Object)this) ? (int)MenuFrame.localY(i) : i;
    }

    @Inject(method = "renderWithTooltip(Lnet/minecraft/client/gui/DrawContext;IIF)V", at = @At("TAIL"), require = 1)
    private void zelesta$endFrame(DrawContext context, int i, int i2, float f, CallbackInfo ci) {
        if (this.zelesta$framedRender) {
            MenuFrame.end(context);
        }
    }
}
