package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.StyleSpriteSource.Font;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zelesta.topka.other.screen.VanillaScreens;

@Environment(EnvType.CLIENT)
@Mixin({ClickableWidget.class})
public abstract class ClickableWidgetMixin {
    @Unique
    private static final StyleSpriteSource ZELESTA_BOLD = new Font(Identifier.of("zelesta", "sf_bold"));

    @Inject(method = "getMessage()Lnet/minecraft/text/Text;", at = @At("RETURN"), cancellable = true, require = 1)
    private void zelesta$boldFont(CallbackInfoReturnable<Text> cir) {
        if (!VanillaScreens.active()) {
            cir.setReturnValue(cir.getReturnValue().copy().styled(style -> style.withFont(ZELESTA_BOLD)));
        }
    }
}
