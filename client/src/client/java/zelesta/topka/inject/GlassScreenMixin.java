package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.other.screen.BackdropButtons;
import zelesta.topka.other.screen.MainMenuScreen;
import zelesta.topka.other.screen.MenuFrame;
import zelesta.topka.other.screen.MenuOverlay;

@Environment(EnvType.CLIENT)
@Mixin({Screen.class})
public abstract class GlassScreenMixin {
    @Inject(method = "renderBackground(Lnet/minecraft/client/gui/DrawContext;IIF)V", at = @At("HEAD"), cancellable = true, require = 1)
    private void zelesta$menuWorldBackground(DrawContext context, int i, int i2, float f, CallbackInfo ci) {
        if (MenuOverlay.handles((Screen)(Object)this) || MenuFrame.active((Screen)(Object)this)) {
            ci.cancel();
        } else if (MinecraftClient.getInstance().world != null && MenuOverlay.styled()) {
            MenuOverlay.settingsCard((Screen)(Object)this);
            ci.cancel();
        } else if (MinecraftClient.getInstance().world == null && BackdropButtons.enabled()) {
            if (MainMenuScreen.renderSharedBackground()) {
                context.fill(0, 0, context.getScaledWindowWidth(), context.getScaledWindowHeight(), 805306368);
                ci.cancel();
            }
        }
    }
}
