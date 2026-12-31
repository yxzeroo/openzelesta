package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.other.screen.BackdropButtons;

@Environment(EnvType.CLIENT)
@Mixin({PressableWidget.class})
public abstract class GlassButtonMixin extends ClickableWidget {
    @Unique
    private float zelesta$highlight;

    protected GlassButtonMixin(int x, int y, int width, int height, Text message) {
        super(x, y, width, height, message);
    }

    @Inject(method = "drawButton(Lnet/minecraft/client/gui/DrawContext;)V", at = @At("HEAD"), cancellable = true, require = 1)
    private void zelesta$drawGlassButton(DrawContext context, CallbackInfo ci) {
        if (BackdropButtons.enabled()) {
            this.zelesta$highlight = this.zelesta$highlight
                + ((BackdropButtons.highlighted(this) && this.active ? 1.0F : 0.0F) - this.zelesta$highlight) * 0.25F;
            BackdropButtons.panel(
                context, this.getX(), this.getY(), this.getWidth(), this.getHeight(), this.zelesta$highlight, this.active, this.alpha
            );
            ci.cancel();
        }
    }
}
