package zelesta.hud.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.tooltip.TooltipBackgroundRenderer;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.hud.module.HudModules;
import zelesta.hud.module.impl.visual.GlassTooltips;

@Environment(EnvType.CLIENT)
@Mixin({TooltipBackgroundRenderer.class})
public abstract class TooltipRendererMixin {
    @Inject(
        method = {"render(Lnet/minecraft/client/gui/DrawContext;IIIILnet/minecraft/util/Identifier;)V"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private static void minee$glassTooltip(
        DrawContext context, int i, int i2, int i3, int i4, @Nullable Identifier identifier, CallbackInfo ci
    ) {
        GlassTooltips glassTooltips = HudModules.glassTooltips();
        if (glassTooltips != null && glassTooltips.isEnabled() && identifier == null) {
            glassTooltips.renderBackground(context, i, i2, i3, i4, 0);
            ci.cancel();
        }
    }
}
