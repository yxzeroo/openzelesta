package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Keyboard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.input.KeyInput;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.engine.Client;
import zelesta.hud.module.HudModules;
import zelesta.topka.features.module.impl.display.ClickGui;
import zelesta.topka.features.module.impl.utils.AntiKostka;
import zelesta.topka.features.module.impl.utils.InventoryTweaks;
import zelesta.topka.other.manager.event_impl.EventKey;

@Environment(EnvType.CLIENT)
@Mixin({Keyboard.class})
public class KeyboardMixin {
    @Shadow
    @Final
    private MinecraftClient client;

    @Inject(method = "onKey(JILnet/minecraft/client/input/KeyInput;)V", at = @At("HEAD"), cancellable = true)
    private void onKey(long l, int i, KeyInput keyInput, CallbackInfo ci) {
        Screen currentScreen = this.client.currentScreen;
        int key = keyInput.key();
        if (key != -1 && key != 0) {
            if (key < 0 || key > 7) {
                if (i == 1) {
                    if (currentScreen != null) {
                        if (currentScreen instanceof HandledScreen) {
                            InventoryTweaks.handleContainerKey(key);
                            AntiKostka.handleContainerKey(key);
                        }
                    } else {
                        ClickGui clickGui = Client.get() != null && Client.get().moduleManager() != null
                            ? Client.get().moduleManager().get(ClickGui.class)
                            : null;
                        int i2 = clickGui != null ? clickGui.getKey() : 344;
                        if (key == i2 || key == 344) {
                            if (Client.get != null) {
                                this.client.setScreen(Client.get.clickGuiScreen());
                            }

                            ci.cancel();
                            return;
                        }

                        EventKey event = new EventKey(key);
                        event.hook();
                        HudModules.onKeyPressed(key);
                    }
                }
            }
        }
    }
}
