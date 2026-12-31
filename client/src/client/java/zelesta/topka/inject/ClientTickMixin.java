package zelesta.topka.inject;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Overlay;
import net.minecraft.client.gui.screen.SplashOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.engine.link.LauncherLink;
import zelesta.topka.other.boot.BootOverlay;
import zelesta.topka.other.boot.BootState;

@Environment(EnvType.CLIENT)
@Mixin({MinecraftClient.class})
public class ClientTickMixin {
    @Inject(method = "tick()V", at = @At("HEAD"), require = 1)
    private void zelesta$greet(CallbackInfo ci) {
        MinecraftClient thisValue = (MinecraftClient)(Object)this;
        if (thisValue.getOverlay() == null && BootState.canBeginIntro(thisValue)) {
            thisValue.setOverlay(BootState.beginIntro(thisValue));
        }
    }

    @ModifyVariable(method = "setOverlay(Lnet/minecraft/client/gui/screen/Overlay;)V", at = @At("HEAD"), argsOnly = true, require = 1)
    private Overlay zelesta$introInsteadOfMenu(Overlay overlay) {
        MinecraftClient thisValue = (MinecraftClient)(Object)this;
        return overlay == null && thisValue.getOverlay() instanceof SplashOverlay && BootState.canBeginIntro(thisValue)
            ? BootState.beginIntro(thisValue)
            : overlay;
    }

    @ModifyExpressionValue(
        method = {"render(Z)V", "reloadResources(ZLnet/minecraft/client/MinecraftClient$LoadingContext;)Ljava/util/concurrent/CompletableFuture;"},
        at = {@At("MIXINEXTRAS:EXPRESSION")},
        require = 2
    )
    @Definition(
        id = "splash",
        type = {SplashOverlay.class}
    )
    @Expression({"? instanceof splash"})
    private boolean zelesta$keepReloadQueuedDuringIntro(boolean flag) {
        return flag || ((MinecraftClient)(Object)this).getOverlay() instanceof BootOverlay;
    }

    @Inject(method = "scheduleStop()V", at = @At("HEAD"), cancellable = true, require = 1)
    private void zelesta$farewell(CallbackInfo ci) {
        if (BootState.holdStop((MinecraftClient)(Object)this)) {
            ci.cancel();
        }
    }

    @Inject(
        method = {"stop()V"},
        at = {@At("HEAD")}
    )
    private void zelesta$onStopEntered(CallbackInfo ci) {
        // Vendor LauncherLink stop watchdog disabled.
    }

    @Inject(
        method = "stop()V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MinecraftClient;disconnectWithProgressScreen()V", shift = Shift.AFTER)
    )
    private void zelesta$onStopDisconnected(CallbackInfo ci) {
        // Vendor LauncherLink stop watchdog disabled.
    }

    @Inject(method = "stop()V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MinecraftClient;close()V", shift = Shift.AFTER))
    private void zelesta$onStopClosed(CallbackInfo ci) {
        // Vendor LauncherLink exit/purge disabled.
    }
}
