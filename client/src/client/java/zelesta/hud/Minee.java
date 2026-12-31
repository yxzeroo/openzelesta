package zelesta.hud;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import zelesta.hud.config.HudConfig;
import zelesta.hud.glass.HudGlass;
import zelesta.hud.hud.ClickTracker;
import zelesta.hud.hud.TargetTracker;
import zelesta.hud.module.HudModules;
import zelesta.hud.notify.Notifications;
import zelesta.hud.render.Shaders;
import zelesta.hud.render.font.Fonts;
import zelesta.topka.other.utils.render.GpuCompat;

@Environment(EnvType.CLIENT)
public class Minee {
    public static final String MOD_ID = "minee";
    public static final Logger LOGGER = LoggerFactory.getLogger("zelesta-HUD");
    private static boolean initialized;

    public static String uiTest() {
        return null;
    }

    public static String fullVersion() {
        return version();
    }

    public static String version() {
        return FabricLoader.getInstance()
            .getModContainer("zelesta")
            .map(modContainer -> modContainer.getMetadata().getVersion().getFriendlyString())
            .orElse("dev");
    }

    public static void init() {
        if (!initialized) {
            initialized = true;
            Shaders.register();
            Fonts.preload();
            HudModules.init();
            ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
                GpuCompat.logOnce();
                HudConfig.load();
                HudModules.onConfigLoaded();
            });
            ClientLifecycleEvents.CLIENT_STOPPING.register(client2 -> {
                try {
                    HudConfig.save();
                    HudConfig.flush();
                } finally {
                    HudGlass.close();
                }
            });
            ClientTickEvents.END_CLIENT_TICK.register(client3 -> {
                HudModules.onTick();
                HudConfig.tick();
            });
            HudRenderCallback.EVENT.register((context, renderTickCounter) -> {
                HudModules.onHud(context, renderTickCounter);
                HudGlass.flush();
                if (MinecraftClient.getInstance().currentScreen == null) {
                    Notifications.render(context);
                }
            });
            ScreenEvents.AFTER_INIT
                .register(
                    (client4, screen, i, i2) -> ScreenEvents.afterRender(screen)
                        .register((screen2, context2, i3, i4, f) -> Notifications.render(context2))
                );
            ClientPlayConnectionEvents.JOIN.register((clientPlayNetworkHandler, packetSender, client5) -> client5.execute(() -> ClickTracker.sessionStarted()));
            ClientPlayConnectionEvents.DISCONNECT.register((clientPlayNetworkHandler2, client6) -> client6.execute(ClickTracker::sessionEnded));
            TargetTracker.register();
            LOGGER.info("[zelesta] HUD stack initialized, {} modules", HudModules.all().size());
        }
    }
}
