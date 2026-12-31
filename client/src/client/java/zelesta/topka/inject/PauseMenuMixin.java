package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.other.screen.BackdropButtons;
import zelesta.topka.other.screen.PauseMenu;

@Environment(EnvType.CLIENT)
@Mixin({GameMenuScreen.class})
public abstract class PauseMenuMixin extends Screen {
    @Unique
    private PauseMenu zelesta$pauseMenu;

    @Shadow
    public abstract boolean shouldShowMenu();

    protected PauseMenuMixin(Text title) {
        super(title);
    }

    @Inject(method = "init()V", at = @At("TAIL"), require = 1)
    private void zelesta$layoutPauseMenu(CallbackInfo ci) {
        this.zelesta$pauseMenu = BackdropButtons.enabled() && this.shouldShowMenu() ? PauseMenu.of(this) : null;
    }

    @Inject(method = "render(Lnet/minecraft/client/gui/DrawContext;IIF)V", at = @At("HEAD"), cancellable = true, require = 1)
    private void zelesta$renderPauseMenu(DrawContext context, int i, int i2, float f, CallbackInfo ci) {
        if (this.zelesta$pauseMenu != null) {
            this.zelesta$pauseMenu.render(this, context, i, i2);
            ci.cancel();
        }
    }

    @Inject(method = "renderBackground(Lnet/minecraft/client/gui/DrawContext;IIF)V", at = @At("HEAD"), cancellable = true, require = 1)
    private void zelesta$skipPauseBackground(DrawContext context, int i, int i2, float f, CallbackInfo ci) {
        if (this.zelesta$pauseMenu != null) {
            ci.cancel();
        }
    }
}
