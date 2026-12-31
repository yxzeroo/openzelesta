package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Drawable;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.Selectable;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.engine.Client;
import zelesta.topka.other.proxy.Proxy;
import zelesta.topka.other.screen.InventoryPresetScreen;
import zelesta.topka.other.screen.ProxyManagerScreen;

@Environment(EnvType.CLIENT)
@Mixin({Screen.class})
public abstract class ScreenScaleMixin {
    @Unique
    private static final int PRESET_BUTTON_SIZE = 18;

    @Shadow
    protected abstract <T extends Element & Drawable & Selectable> T addDrawableChild(T value);

    @Inject(
        method = {"init()V"},
        at = {@At("TAIL")}
    )
    private void zelesta$initProxyButton(CallbackInfo ci) {
        if ((Object)this instanceof MultiplayerScreen multiplayerScreen) {
            this.addDrawableChild(
                ButtonWidget.builder(
                        Text.literal(zelesta$proxyLabel()), buttonWidget -> MinecraftClient.getInstance().setScreen(new ProxyManagerScreen(multiplayerScreen))
                    )
                    .dimensions(5, 5, 130, 20)
                    .build()
            );
        }
    }

    @Inject(
        method = {"init()V"},
        at = {@At("TAIL")}
    )
    private void zelesta$initPresetButton(CallbackInfo ci) {
        if ((Object)this instanceof InventoryScreen) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client != null) {
                HandledScreenAccessor thisValue = (HandledScreenAccessor)this;
                this.addDrawableChild(
                    ButtonWidget.builder(Text.empty(), buttonWidget -> client.setScreen(new InventoryPresetScreen((Screen)(Object)this)))
                        .dimensions(thisValue.getScreenX() + 151, thisValue.getScreenY() - 20, 18, 18)
                        .build()
                );
            }
        }
    }

    @Unique
    private static String zelesta$proxyLabel() {
        if (Client.get() == null) {
            return "Proxy: none";
        } else {
            Proxy active = Client.get().proxyManager().getActive();
            if (active == null) {
                return "Proxy: none";
            } else {
                String label = active.label();
                return "Proxy: " + (label.length() > 16 ? label.substring(0, 15) + "…" : label);
            }
        }
    }
}
