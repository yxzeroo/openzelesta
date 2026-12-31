package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.client.option.GameOptions;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec2f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.other.manager.event_impl.EventMoveInput;
import zelesta.topka.other.manager.event_impl.InputEvent;

@Environment(EnvType.CLIENT)
@Mixin({KeyboardInput.class})
public abstract class KeyboardInputMixin extends Input {
    @Shadow
    @Final
    private GameOptions settings;

    @ModifyExpressionValue(method = "tick()V", at = @At(value = "NEW", target = "(ZZZZZZZ)Lnet/minecraft/util/PlayerInput;"))
    private PlayerInput tickHook(PlayerInput playerInput) {
        InputEvent event = new InputEvent(playerInput);
        event.hook();
        return event.getInput();
    }

    @Unique
    private float abobaGetMovementMultiplier(boolean flag, boolean flag2) {
        if (flag == flag2) {
            return 0.0F;
        } else {
            return flag ? 1.0F : -1.0F;
        }
    }

    @Inject(
        method = {"tick()V"},
        at = {@At(
            value = "FIELD",
            target = "Lnet/minecraft/client/input/KeyboardInput;playerInput:Lnet/minecraft/util/PlayerInput;",
            ordinal = 0,
            shift = Shift.AFTER
        )},
        cancellable = true
    )
    public void injectInputEvent(CallbackInfo ci) {
        EventMoveInput event = new EventMoveInput(
            this.playerInput,
            this.abobaGetMovementMultiplier(this.playerInput.forward(), this.playerInput.backward()),
            this.abobaGetMovementMultiplier(this.playerInput.left(), this.playerInput.right())
        );
        event.hook();
        if (!event.isCancelled()) {
            float forward = event.getForward();
            float strafe = event.getStrafe();
            this.movementVector = new Vec2f(strafe, forward).normalize();
            this.playerInput = new PlayerInput(
                forward > 0.0F,
                forward < 0.0F,
                strafe > 0.0F,
                strafe < 0.0F,
                event.getInput().jump(),
                event.getInput().sneak(),
                event.getInput().sprint()
            );
            ci.cancel();
        }
    }
}
