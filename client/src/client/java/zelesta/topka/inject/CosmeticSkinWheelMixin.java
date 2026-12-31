package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.features.cosmetic.watch.SkinWheel;

@Environment(EnvType.CLIENT)
@Mixin({Mouse.class})
public abstract class CosmeticSkinWheelMixin {
    @Inject(method = "onMouseScroll(JDD)V", at = @At("HEAD"), cancellable = true)
    private void zelesta$skinWheelScroll(long l, double d, double d2, CallbackInfo ci) {
        if (SkinWheel.INSTANCE.onScroll(d2)) {
            ci.cancel();
        }
    }
}
