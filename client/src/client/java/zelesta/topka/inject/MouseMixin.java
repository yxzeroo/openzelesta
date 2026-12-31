package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.MouseInput;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;
import zelesta.hud.gui.HudEditorScreen;
import zelesta.hud.module.HudModules;
import zelesta.topka.features.module.impl.player.FreeCam;
import zelesta.topka.other.manager.event_impl.EventKey;
import zelesta.topka.other.manager.event_impl.EventLook;
import zelesta.topka.other.manager.event_impl.MouseKeyEvent;
import zelesta.topka.other.manager.event_impl.MouseReleaseEvent;
import zelesta.topka.other.screen.HandsEditor;
import zelesta.topka.other.utils.dialog.PopupManager;

@Environment(EnvType.CLIENT)
@Mixin({Mouse.class})
public class MouseMixin {
    @Shadow
    @Final
    private MinecraftClient client;

    @Inject(method = "onMouseButton(JLnet/minecraft/client/input/MouseInput;I)V", at = @At("HEAD"), cancellable = true)
    private void onMouseButton(long l, MouseInput mouseInput, int i, CallbackInfo ci) {
        if (PopupManager.onMouseButton(mouseInput.button(), i)) {
            ci.cancel();
        } else if (l == this.client.getWindow().getHandle()
            && (i == 0 || i == 1 && !this.zelesta$hudCaptures())
            && HandsEditor.getInstance().mouseButton(this.client.mouse.getX(), this.client.mouse.getY(), mouseInput.button(), i == 1)) {
            ci.cancel();
        } else {
            if (i == 1 && (this.client.currentScreen == null || this.client.currentScreen instanceof ChatScreen)) {
                EventKey event = new EventKey(mouseInput.button());
                event.hook();
                if (this.client.currentScreen == null) {
                    HudModules.onKeyPressed(mouseInput.button());
                }
            }

            if (i == 1 && this.client.currentScreen == null || i == 1 && this.client.currentScreen instanceof ChatScreen) {
                double getX = this.client.mouse.getX();
                double getY = this.client.mouse.getY();
                double mouseX = getX * this.client.getWindow().getScaledWidth() / this.client.getWindow().getWidth();
                double mouseY = getY * this.client.getWindow().getScaledHeight() / this.client.getWindow().getHeight();
                Screen currentScreen = this.client.currentScreen;
                MouseKeyEvent event2 = new MouseKeyEvent(mouseInput.button(), i, mouseInput.modifiers(), currentScreen, mouseX, mouseY);
                event2.hook();
            }

            if (i == 0) {
                MinecraftClient client2 = MinecraftClient.getInstance();
                if (client2.currentScreen != null) {
                    double mouseX2 = client2.mouse.getX() * client2.getWindow().getScaledWidth() / client2.getWindow().getWidth();
                    double mouseY2 = client2.mouse.getY() * client2.getWindow().getScaledHeight() / client2.getWindow().getHeight();
                    new MouseReleaseEvent(mouseX2, mouseY2, mouseInput.button(), client2.currentScreen).hook();
                }
            }
        }
    }

    @Inject(method = "onMouseScroll(JDD)V", at = @At("HEAD"), cancellable = true)
    private void zelesta$mouseScroll(long l, double d, double d2, CallbackInfo ci) {
        FreeCam freeCam = FreeCam.get();
        if (freeCam != null && l == this.client.getWindow().getHandle() && freeCam.onMouseScroll(d2)) {
            ci.cancel();
        } else {
            if (l == this.client.getWindow().getHandle()
                && this.client.currentScreen instanceof ChatScreen
                && !this.zelesta$hudCaptures()
                && HandsEditor.getInstance().mouseScrolled(this.client.mouse.getX(), this.client.mouse.getY(), d2)) {
                ci.cancel();
            }
        }
    }

    @Inject(
        method = {"onCursorPos(JDD)V"},
        at = {@At("TAIL")}
    )
    private void onEditorCursorPos(long l, double d, double d2, CallbackInfo ci) {
        if (l == this.client.getWindow().getHandle()) {
            HandsEditor.getInstance().mouseMoved(d, d2);
        }
    }

    @Unique
    private boolean zelesta$hudCaptures() {
        HudEditorScreen chat = HudEditorScreen.chat();
        return chat != null
            && chat.captures(this.client.mouse.getScaledX(this.client.getWindow()), this.client.mouse.getScaledY(this.client.getWindow()));
    }

    @Inject(
        method = {"updateMouse(D)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/network/ClientPlayerEntity;changeLookDirection(DD)V"
        )},
        locals = LocalCapture.CAPTURE_FAILHARD,
        cancellable = true
    )
    private void onLook(double d, CallbackInfo ci, double yaw, double pitch) {
        MinecraftClient client2 = MinecraftClient.getInstance();
        if (client2 != null && client2.player != null) {
            EventLook event = new EventLook(yaw, pitch);
            event.hook();
            if (!event.isCancelled()) {
                client2.player.changeLookDirection(event.yaw, event.pitch);
            }

            ci.cancel();
        }
    }
}
