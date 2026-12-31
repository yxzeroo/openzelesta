package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ContainerWidget;
import net.minecraft.client.gui.widget.EntryListWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.other.screen.MenuOverlay;

@Environment(EnvType.CLIENT)
@Mixin({EntryListWidget.class})
public abstract class SmoothScrollMixin extends ContainerWidget {
    @Unique
    private static final double SCROLL_SPEED = 16.0;
    @Unique
    private static final double SETTLED = 0.01;
    @Unique
    private double zelesta$scrollTarget = Double.NaN;
    @Unique
    private double zelesta$appliedScroll;
    @Unique
    private long zelesta$lastFrameAt;

    protected SmoothScrollMixin(int i, int i2, int i3, int i4, Text text) {
        super(i, i2, i3, i4, text);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (MenuOverlay.styled() && this.visible) {
            double d = Double.isNaN(this.zelesta$scrollTarget) ? this.getScrollY() : this.zelesta$scrollTarget;
            this.zelesta$scrollTarget = MathHelper.clamp(
                d - verticalAmount * this.getDeltaYPerScroll(), 0.0, (double)this.getMaxScrollY()
            );
            this.zelesta$appliedScroll = this.getScrollY();
            this.zelesta$lastFrameAt = Util.getMeasuringTimeMs();
            return true;
        } else {
            return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
        }
    }

    @Inject(method = "renderWidget(Lnet/minecraft/client/gui/DrawContext;IIF)V", at = @At("HEAD"), require = 1)
    private void zelesta$advanceScroll(DrawContext context, int i, int i2, float f, CallbackInfo ci) {
        if (!Double.isNaN(this.zelesta$scrollTarget)) {
            if (this.getScrollY() != this.zelesta$appliedScroll) {
                this.zelesta$scrollTarget = Double.NaN;
            } else {
                long measuringTimeMs = Util.getMeasuringTimeMs();
                double d = MathHelper.clamp((measuringTimeMs - this.zelesta$lastFrameAt) / 1000.0, 0.0, 0.1);
                this.zelesta$lastFrameAt = measuringTimeMs;
                double d2 = this.getScrollY() + (this.zelesta$scrollTarget - this.getScrollY()) * (1.0 - Math.exp(-16.0 * d));
                boolean flag = Math.abs(this.zelesta$scrollTarget - d2) < SETTLED;
                this.setScrollY(flag ? this.zelesta$scrollTarget : d2);
                this.zelesta$appliedScroll = this.getScrollY();
                if (flag) {
                    this.zelesta$scrollTarget = Double.NaN;
                }
            }
        }
    }

    @WrapOperation(
        method = {"renderWidget(Lnet/minecraft/client/gui/DrawContext;IIF)V"},
        require = 1,
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/widget/EntryListWidget;renderList(Lnet/minecraft/client/gui/DrawContext;IIF)V"
        )}
    )
    private void zelesta$renderSubPixel(EntryListWidget<?> entryListWidget, DrawContext context, int i, int i2, float f, Operation<Void> original) {
        double scrollY = this.getScrollY();
        float f2 = (float)(scrollY - Math.floor(scrollY));
        if (f2 != 0.0F && MenuOverlay.styled()) {
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(0.0F, -f2);
            original.call(entryListWidget, context, i, i2, f);
            context.getMatrices().popMatrix();
        } else {
            original.call(entryListWidget, context, i, i2, f);
        }
    }
}
