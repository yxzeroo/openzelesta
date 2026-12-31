package zelesta.topka.inject;

import it.unimi.dsi.fastutil.floats.FloatUnaryOperator;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.other.utils.player.GameTimer;

@Environment(EnvType.CLIENT)
@Mixin(
    targets = {"net/minecraft/client/render/RenderTickCounter$Dynamic"}
)
public class RenderTickCounterDynamicMixin implements GameTimer {
    @Unique
    private float speed = 1.0F;

    @Inject(
        method = {"<init>(FJLit/unimi/dsi/fastutil/floats/FloatUnaryOperator;)V"},
        at = {@At("RETURN")}
    )
    private void zelesta$initSpeed(float f, long l, FloatUnaryOperator floatUnaryOperator, CallbackInfo ci) {
        this.speed = 1.0F;
    }

    @Override
    public float getSpeed() {
        return this.speed <= 0.05F ? 1.0F : this.speed;
    }

    @Override
    public void setSpeed(float speed) {
        this.speed = speed <= 0.05F ? 1.0F : speed;
    }

    @Redirect(
        method = {"beginRenderTick(J)I"},
        at = @At(
            value = "INVOKE",
            target = "Lit/unimi/dsi/fastutil/floats/FloatUnaryOperator;apply(F)F"
        )
    )
    private float applySpeedToDelta(FloatUnaryOperator floatUnaryOperator, float f) {
        float f2 = this.speed <= 0.05F ? 1.0F : this.speed;
        return floatUnaryOperator.apply(f) / f2;
    }
}
