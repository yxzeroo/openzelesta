package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.features.module.impl.render.ShulkerPreview;

@Environment(EnvType.CLIENT)
@Mixin({HandledScreen.class})
public abstract class MixinHandledScreen<T extends ScreenHandler> extends Screen {
    @Shadow
    @Nullable
    protected Slot focusedSlot;

    protected MixinHandledScreen(Text title) {
        super(title);
    }

    @Inject(
        method = {"renderMain(Lnet/minecraft/client/gui/DrawContext;IIF)V"},
        at = {@At("TAIL")}
    )
    private void zelesta$renderShulkerPreview(DrawContext context, int i, int i2, float f, CallbackInfo ci) {
        ShulkerPreview shulkerPreview = ShulkerPreview.get();
        if (shulkerPreview != null && this.client != null) {
            shulkerPreview.renderHover(context, this.focusedSlot, i, i2);
        }
    }
}
