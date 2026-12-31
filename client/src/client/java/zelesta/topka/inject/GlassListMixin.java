package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ContainerWidget;
import net.minecraft.client.gui.widget.EntryListWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.other.screen.BackdropButtons;

@Environment(EnvType.CLIENT)
@Mixin({EntryListWidget.class})
public abstract class GlassListMixin extends ContainerWidget {
    protected GlassListMixin(int i, int i2, int i3, int i4, Text text) {
        super(i, i2, i3, i4, text);
    }

    @Inject(method = "drawMenuListBackground(Lnet/minecraft/client/gui/DrawContext;)V", at = @At("HEAD"), cancellable = true, require = 1)
    private void zelesta$drawGlassList(DrawContext context, CallbackInfo ci) {
        if (BackdropButtons.enabled()) {
            BackdropButtons.panel(context, this.getX() + 4, this.getY() + 2, this.getWidth() - 8, this.getHeight() - 4, 0.0F, true);
            ci.cancel();
        }
    }

    @Inject(
        method = {"drawHeaderAndFooterSeparators(Lnet/minecraft/client/gui/DrawContext;)V"},
        at = {@At("HEAD")},
        cancellable = true,
        require = 1
    )
    private void zelesta$hideSeparators(DrawContext context, CallbackInfo ci) {
        if (BackdropButtons.enabled()) {
            ci.cancel();
        }
    }
}
