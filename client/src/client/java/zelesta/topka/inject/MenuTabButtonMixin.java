package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.TabButtonWidget;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.other.screen.BackdropButtons;
import zelesta.topka.other.screen.MenuOverlay;

@Environment(EnvType.CLIENT)
@Mixin({TabButtonWidget.class})
public abstract class MenuTabButtonMixin {
    @Unique
    private static final float HIGHLIGHT_FOLLOW = 0.25F;
    @Unique
    private float zelesta$highlight;

    @Shadow
    public abstract boolean isCurrentTab();

    @WrapOperation(
        method = {"renderWidget(Lnet/minecraft/client/gui/DrawContext;IIF)V"},
        require = 1,
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIII)V"
        )}
    )
    private void zelesta$menuTab(
        DrawContext context, RenderPipeline renderPipeline, Identifier identifier, int i, int i2, int i3, int i4, Operation<Void> original
    ) {
        if (!MenuOverlay.styled()) {
            original.call(context, renderPipeline, identifier, i, i2, i3, i4);
        } else {
            TabButtonWidget thisValue = (TabButtonWidget)(Object)this;
            this.zelesta$highlight = this.zelesta$highlight
                + ((this.isCurrentTab() ? 1.0F : (thisValue.isHovered() ? 0.5F : 0.0F)) - this.zelesta$highlight) * HIGHLIGHT_FOLLOW;
            BackdropButtons.panel(context, i + 2, i2 + 2, i3 - 4, i4 - 4, this.zelesta$highlight, true);
        }
    }

    @Inject(
        method = {"renderBackgroundTexture(Lnet/minecraft/client/gui/DrawContext;IIII)V"},
        at = {@At("HEAD")},
        cancellable = true,
        require = 1
    )
    private void zelesta$hideTabBackground(DrawContext context, int i, int i2, int i3, int i4, CallbackInfo ci) {
        if (MenuOverlay.styled()) {
            ci.cancel();
        }
    }
}
