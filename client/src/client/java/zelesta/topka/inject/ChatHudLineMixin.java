package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.ChatHud.Backend;
import net.minecraft.client.gui.hud.ChatHudLine.Visible;
import net.minecraft.text.OrderedText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import zelesta.engine.Client;
import zelesta.topka.features.module.impl.render.Animations;

@Environment(EnvType.CLIENT)
@Mixin(
    targets = {"net/minecraft/client/gui/hud/ChatHud$1"}
)
public abstract class ChatHudLineMixin {
    @WrapOperation(
        method = {"accept(Lnet/minecraft/client/gui/hud/ChatHudLine$Visible;IF)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/hud/ChatHud$Backend;text(IFLnet/minecraft/text/OrderedText;)Z"
        )},
        require = 0
    )
    private boolean zelesta$animateMessage(
        Backend backend, int i, float f, OrderedText orderedText, Operation<Boolean> original, @Local(argsOnly = true,ordinal = 0) Visible visible
    ) {
        Animations animations = Client.get() != null ? Client.get().moduleManager().get(Animations.class) : null;
        MinecraftClient client = MinecraftClient.getInstance();
        if (animations != null && animations.isEnabled() && animations.messages.getValue() && client.world != null) {
            float f2 = client.inGameHud.getTicks() + client.getRenderTickCounter().getTickProgress(false);
            float f3 = Math.min(1.0F, Math.max(0.0F, (f2 - visible.addedTime()) / animations.messagesDuration()));
            float f4 = 1.0F - (float)Math.pow(2.0, -10.0F * f3);
            int i2 = Math.round((1.0F - f4) * 8.0F);
            return original.call(backend, i - i2, f * f4, orderedText);
        } else {
            return original.call(backend, i, f, orderedText);
        }
    }
}
