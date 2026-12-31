package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.other.screen.BackdropButtons;

@Environment(EnvType.CLIENT)
@Pseudo
@Mixin(
    targets = {"net/caffeinemc/mods/sodium/client/gui/widgets/PageListWidget"},
    remap = false
)
public abstract class SodiumPageListMixin {
    @Inject(
        method = {"renderBackgroundGradient(Lnet/minecraft/client/gui/DrawContext;IIII)V"},
        at = {@At("HEAD")},
        cancellable = true,
        remap = false,
        require = 0
    )
    private static void zelesta$glassPageList(DrawContext context, int i, int i2, int i3, int i4, CallbackInfo ci) {
        if (BackdropButtons.enabled()) {
            BackdropButtons.panel(context, i, i2, i3 - i, i4 - i2, 0.0F, true);
            ci.cancel();
        }
    }
}
