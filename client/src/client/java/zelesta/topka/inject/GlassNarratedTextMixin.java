package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.NarratedMultilineTextWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.other.screen.BackdropButtons;

@Environment(EnvType.CLIENT)
@Mixin({NarratedMultilineTextWidget.class})
public abstract class GlassNarratedTextMixin extends ClickableWidget {
    protected GlassNarratedTextMixin(int x, int y, int width, int height, Text message) {
        super(x, y, width, height, message);
    }

    @Inject(method = "renderWidget(Lnet/minecraft/client/gui/DrawContext;IIF)V", at = @At("HEAD"), require = 1)
    private void zelesta$drawGlassBox(DrawContext context, int i, int i2, float f, CallbackInfo ci) {
        if (BackdropButtons.enabled()) {
            BackdropButtons.panel(
                context,
                this.getX(),
                this.getY(),
                this.getWidth(),
                this.getHeight(),
                BackdropButtons.highlighted(this) ? 1.0F : 0.0F,
                true,
                this.alpha
            );
        }
    }

    @WrapWithCondition(
        method = {"renderWidget(Lnet/minecraft/client/gui/DrawContext;IIF)V"},
        require = 1,
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V"
        )}
    )
    private boolean zelesta$skipVanillaFill(DrawContext context, int i, int i2, int i3, int i4, int i5) {
        return !BackdropButtons.enabled();
    }

    @WrapWithCondition(
        method = {"renderWidget(Lnet/minecraft/client/gui/DrawContext;IIF)V"},
        require = 1,
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/DrawContext;drawStrokedRectangle(IIIII)V"
        )}
    )
    private boolean zelesta$skipVanillaBorder(DrawContext context, int i, int i2, int i3, int i4, int i5) {
        return !BackdropButtons.enabled();
    }
}
