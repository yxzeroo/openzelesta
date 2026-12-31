package zelesta.hud.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.render.state.ItemGuiElementRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.hud.render.gpu.HudItemBlit;

@Environment(EnvType.CLIENT)
@Mixin({ItemGuiElementRenderState.class})
public class ItemGuiElementRenderStateMixin implements HudItemBlit.AlphaCarrier {
    @Unique
    private float minee$itemAlpha;

    @Inject(
        method = {"<init>(Ljava/lang/String;Lorg/joml/Matrix3x2f;Lnet/minecraft/client/render/item/KeyedItemRenderState;IILnet/minecraft/client/gui/ScreenRect;)V"},
        at = {@At("RETURN")}
    )
    private void minee$captureItemAlpha(CallbackInfo ci) {
        this.minee$itemAlpha = HudItemBlit.selection;
    }

    @Override
    public float minee$alpha() {
        return this.minee$itemAlpha;
    }
}
