package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.features.module.impl.render.cars.SpecHelper;

@Environment(EnvType.CLIENT)
@Mixin({KeyboardInput.class})
public abstract class CarsThrottleMixin extends Input {
    @Inject(
        method = {"tick()V"},
        at = {@At("TAIL")}
    )
    private void zelesta$cars_mountThrottle(CallbackInfo ci) {
        if (SpecHelper.driving()) {
            if (!SpecHelper.controlsAvailable(MinecraftClient.getInstance())) {
                this.movementVector = Vec2f.ZERO;
            } else if (SpecHelper.entering()) {
                this.movementVector = new Vec2f(0.0F, 1.0F);
                this.playerInput = new PlayerInput(false, false, false, false, false, false, false);
            } else {
                float f = (this.playerInput.forward() ? 1 : 0) - (this.playerInput.backward() ? 1 : 0);
                float pedal = SpecHelper.pedal(f);
                this.movementVector = new Vec2f(0.0F, Float.isFinite(pedal) ? Math.clamp(pedal, -1.0F, 1.0F) : 0.0F);
                PlayerInput playerInput = this.playerInput;
                this.playerInput = new PlayerInput(
                    playerInput.forward(),
                    playerInput.backward(),
                    false,
                    false,
                    playerInput.jump() || SpecHelper.wantsHop(),
                    playerInput.sneak(),
                    playerInput.sprint() || f > 0.0F
                );
            }
        }
    }
}
