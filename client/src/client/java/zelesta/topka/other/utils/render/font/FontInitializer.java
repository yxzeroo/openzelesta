package zelesta.topka.other.utils.render.font;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import zelesta.engine.Client;

@Environment(EnvType.CLIENT)
public class FontInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("client/FontInitializer");
    private static boolean fontsInitialized = false;
    private static boolean initialized = false;

    public static void register() {
        if (!fontsInitialized) {
            fontsInitialized = true;
            ClientTickEvents.END_CLIENT_TICK.register(client -> {
                if (!initialized && client.getResourceManager() != null && client.getWindow() != null) {
                    try {
                        FontRenderer fontRenderer = Client.get().render2D().getFontRenderer();
                        if (fontRenderer != null && !fontRenderer.isInitialized()) {
                            fontRenderer.initialize();
                            initialized = true;
                            LOGGER.info("Fonts initialized successfully");
                        }
                    } catch (Exception exception) {
                        LOGGER.error("Failed to initialize fonts", exception);
                    }
                }
            });
        }
    }

    public static boolean isInitialized() {
        return initialized;
    }
}
