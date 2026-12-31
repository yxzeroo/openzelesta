package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.font.DrawnTextConsumer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.DrawContext.HoverType;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import zelesta.topka.other.screen.BackdropButtons;
import zelesta.topka.other.screen.MenuOverlay;

@Environment(EnvType.CLIENT)
@Mixin({SliderWidget.class})
public abstract class GlassSliderMixin extends ClickableWidget {
    @Unique
    private static final float KNOB_FOLLOW = 0.3F;
    @Unique
    private static final float LABEL_SCALE = 0.82F;
    @Unique
    private static final float LABEL_LIFT = 2.5F;
    @Unique
    private float zelesta$knob = Float.NaN;
    @Unique
    private boolean zelesta$labelScaled;

    protected GlassSliderMixin(int x, int y, int width, int height, Text message) {
        super(x, y, width, height, message);
    }

    @WrapOperation(
        method = {"renderWidget(Lnet/minecraft/client/gui/DrawContext;IIF)V"},
        require = 1,
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIIII)V"
        )}
    )
    private void zelesta$drawGlassSlider(
        DrawContext context, RenderPipeline renderPipeline, Identifier identifier, int i, int i2, int i3, int i4, int i5, Operation<Void> original
    ) {
        if (!BackdropButtons.enabled()) {
            original.call(context, renderPipeline, identifier, i, i2, i3, i4, i5);
        } else {
            boolean flag = i3 < this.getWidth();
            if (flag) {
                float f = i + i3 * 0.5F - this.getX();
                this.zelesta$knob = Float.isNaN(this.zelesta$knob) ? f : this.zelesta$knob + (f - this.zelesta$knob) * KNOB_FOLLOW;
                if (BackdropButtons.sliderTrack(
                    context,
                    this.getX(),
                    this.getY(),
                    this.getWidth(),
                    this.getHeight(),
                    this.getX() + this.zelesta$knob,
                    this.active,
                    this.alpha
                )) {
                    return;
                }
            }

            float f2 = !flag && !BackdropButtons.highlighted(this) ? 0.0F : 1.0F;
            BackdropButtons.panel(context, i, flag ? i2 + 1 : i2, i3, flag ? i4 - 2 : i4, f2, this.active, this.alpha);
        }
    }

    @WrapOperation(
        method = {"renderWidget(Lnet/minecraft/client/gui/DrawContext;IIF)V"},
        require = 1,
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/DrawContext;getHoverListener(Lnet/minecraft/client/gui/widget/ClickableWidget;Lnet/minecraft/client/gui/DrawContext$HoverType;)Lnet/minecraft/client/font/DrawnTextConsumer;"
        )}
    )
    private DrawnTextConsumer zelesta$scaleLabel(DrawContext context, ClickableWidget clickableWidget, HoverType hoverType, Operation<DrawnTextConsumer> original) {
        this.zelesta$labelScaled = BackdropButtons.enabled() && MenuOverlay.styled();
        if (this.zelesta$labelScaled) {
            float f = this.getX() + this.getWidth() * 0.5F;
            float f2 = this.getY() + this.getHeight() * 0.5F;
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(f, f2 - LABEL_LIFT);
            context.getMatrices().scale(0.82F, 0.82F);
            context.getMatrices().translate(-f, -f2);
        }

        return original.call(context, clickableWidget, hoverType);
    }

    @WrapOperation(
        method = {"renderWidget(Lnet/minecraft/client/gui/DrawContext;IIF)V"},
        require = 1,
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/widget/SliderWidget;drawTextWithMargin(Lnet/minecraft/client/font/DrawnTextConsumer;Lnet/minecraft/text/Text;I)V"
        )}
    )
    private void zelesta$restoreLabel(
        SliderWidget sliderWidget, DrawnTextConsumer drawnTextConsumer, Text text, int i, Operation<Void> original, @Local(argsOnly = true) DrawContext context
    ) {
        original.call(sliderWidget, drawnTextConsumer, text, i);
        if (this.zelesta$labelScaled) {
            context.getMatrices().popMatrix();
            this.zelesta$labelScaled = false;
        }
    }
}
