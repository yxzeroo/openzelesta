package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import zelesta.topka.other.screen.BackdropButtons;
import zelesta.topka.other.screen.SodiumOptionsScreen;

@Environment(EnvType.CLIENT)
@Mixin({MinecraftClient.class})
public abstract class SodiumScreenRedirect {
    @Unique
    private static final String SODIUM_VIDEO_SCREEN = "net.caffeinemc.mods.sodium.client.gui.VideoSettingsScreen";
    @Shadow
    public Screen currentScreen;

    @ModifyVariable(method = "setScreen(Lnet/minecraft/client/gui/screen/Screen;)V", at = @At("HEAD"), argsOnly = true, require = 1)
    private Screen zelesta$ownSodiumScreen(Screen screen) {
        return screen != null
                && BackdropButtons.enabled()
                && SODIUM_VIDEO_SCREEN.equals(screen.getClass().getName())
            ? new SodiumOptionsScreen(this.currentScreen)
            : screen;
    }
}
