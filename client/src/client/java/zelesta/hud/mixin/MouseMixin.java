package zelesta.hud.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.input.MouseInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.hud.hud.ClickTracker;

@Environment(EnvType.CLIENT)
@Mixin({Mouse.class})
public abstract class MouseMixin {
    @Inject(
        method = {"onMouseButton(JLnet/minecraft/client/input/MouseInput;I)V"},
        at = {@At("HEAD")}
    )
    private void minee$countClick(long l, MouseInput mouseInput, int i, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (i == 1 && l == client.getWindow().getHandle() && client.currentScreen == null) {
            ClickTracker.mousePressed(mouseInput.button());
        }
    }
}
