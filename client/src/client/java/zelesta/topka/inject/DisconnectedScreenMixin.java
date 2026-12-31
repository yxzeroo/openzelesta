package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.network.DisconnectionInfo;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin({DisconnectedScreen.class})
public abstract class DisconnectedScreenMixin extends Screen {
    @Unique
    private static final Logger ZELESTA_LOGGER = LoggerFactory.getLogger("zelesta");
    @Shadow
    @Final
    private DisconnectionInfo info;
    @Unique
    private boolean zelesta$logged;

    protected DisconnectedScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = "init()V", at = @At("HEAD"), require = 1)
    private void zelesta$logReason(CallbackInfo ci) {
        if (!this.zelesta$logged) {
            this.zelesta$logged = true;
            ZELESTA_LOGGER.info("[zelesta] disconnected: {} - {}", this.title.getString(), this.info.reason().getString());
        }
    }
}
