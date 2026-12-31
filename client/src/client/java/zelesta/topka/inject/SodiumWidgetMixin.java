package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.other.screen.BackdropButtons;

@Environment(EnvType.CLIENT)
@Pseudo
@Mixin(
    targets = {"net/caffeinemc/mods/sodium/client/gui/widgets/AbstractWidget"},
    remap = false
)
public abstract class SodiumWidgetMixin {
    @Unique
    private static final int MIN_GLASS_SIZE = 12;
    @Shadow(
        remap = false
    )
    protected boolean hovered;

    @Inject(
        method = {"drawRect(Lnet/minecraft/client/gui/DrawContext;IIIII)V"},
        at = {@At("HEAD")},
        cancellable = true,
        remap = false,
        require = 0
    )
    private void zelesta$drawGlassRect(DrawContext context, int i, int i2, int i3, int i4, int i5, CallbackInfo ci) {
        if (i3 - i >= 12 && i4 - i2 >= 12 && BackdropButtons.enabled()) {
            BackdropButtons.panel(context, i, i2, i3 - i, i4 - i2, this.hovered ? 1.0F : 0.0F, true);
            ci.cancel();
        }
    }
}
