package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import zelesta.topka.other.screen.BackdropButtons;

@Environment(EnvType.CLIENT)
@Mixin({TextFieldWidget.class})
public abstract class GlassTextFieldMixin extends ClickableWidget {
    protected GlassTextFieldMixin(int x, int y, int width, int height, Text message) {
        super(x, y, width, height, message);
    }

    @WrapOperation(
        method = {"renderWidget(Lnet/minecraft/client/gui/DrawContext;IIF)V"},
        require = 1,
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIII)V"
        )}
    )
    private void zelesta$drawGlassField(
        DrawContext context, RenderPipeline renderPipeline, Identifier identifier, int i, int i2, int i3, int i4, Operation<Void> original
    ) {
        if (!BackdropButtons.enabled()) {
            original.call(context, renderPipeline, identifier, i, i2, i3, i4);
        } else {
            BackdropButtons.panel(context, i, i2, i3, i4, this.isFocused() ? 1.0F : 0.0F, this.active, this.alpha);
        }
    }
}
