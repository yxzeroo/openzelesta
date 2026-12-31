package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.world.CreateWorldScreen;
import net.minecraft.client.gui.widget.TabNavigationWidget;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import zelesta.topka.other.screen.MenuOverlay;

@Environment(EnvType.CLIENT)
@Mixin({TabNavigationWidget.class, CreateWorldScreen.class})
public abstract class MenuSeparatorMixin {
    @WrapOperation(
        method = {"render(Lnet/minecraft/client/gui/DrawContext;IIF)V"},
        require = 1,
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/DrawContext;drawTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIFFIIII)V"
        )}
    )
    private void zelesta$hideMenuSeparator(
        DrawContext context,
        RenderPipeline renderPipeline,
        Identifier identifier,
        int i,
        int i2,
        float f,
        float f2,
        int i3,
        int i4,
        int i5,
        int i6,
        Operation<Void> original
    ) {
        if (!MenuOverlay.styled()) {
            original.call(context, renderPipeline, identifier, i, i2, f, f2, i3, i4, i5, i6);
        }
    }
}
