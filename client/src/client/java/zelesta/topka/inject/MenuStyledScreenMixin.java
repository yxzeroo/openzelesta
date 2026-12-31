package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ProgressScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.other.screen.MenuOverlay;

@Environment(EnvType.CLIENT)
@Mixin({Screen.class, LevelLoadingScreen.class, ProgressScreen.class, ConnectScreen.class})
public abstract class MenuStyledScreenMixin {
    @Inject(method = "render(Lnet/minecraft/client/gui/DrawContext;IIF)V", at = @At("HEAD"), cancellable = true, require = 1)
    private void zelesta$menuStyledRender(DrawContext context, int i, int i2, float f, CallbackInfo ci) {
        if (MenuOverlay.render((Screen)(Object)this, context, i, i2, f)) {
            ci.cancel();
        }
    }
}
