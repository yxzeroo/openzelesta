package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.texture.NativeImageBackedTexture;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.features.module.impl.render.HitColor;

@Environment(EnvType.CLIENT)
@Mixin({OverlayTexture.class})
public class OverlayTextureMixin {
    @Shadow
    @Final
    private NativeImageBackedTexture texture;

    @Inject(
        method = {"<init>()V"},
        at = {@At("TAIL")}
    )
    private void onInit(CallbackInfo ci) {
        HitColor.onOverlayCreated(this.texture);
    }
}
