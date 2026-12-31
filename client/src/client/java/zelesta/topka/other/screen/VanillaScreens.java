package zelesta.topka.other.screen;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.GameOptionsScreen;

@Environment(EnvType.CLIENT)
public final class VanillaScreens {
    private static final String NET_MINECRAFT_ = "net.minecraft.";
    private static final String SODIUM_PACKAGE = "net.caffeinemc.mods.sodium.";

    private VanillaScreens() {
    }

    public static boolean active() {
        Screen currentScreen = MinecraftClient.getInstance().currentScreen;
        return currentScreen == null || vanillaOrSodium(currentScreen);
    }

    static boolean vanillaOrSodium(Screen screen) {
        String name = screen.getClass().getName();
        return screen instanceof GameOptionsScreen || name.startsWith(NET_MINECRAFT_) || name.startsWith(SODIUM_PACKAGE);
    }
}
