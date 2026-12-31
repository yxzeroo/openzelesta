package zelesta.engine;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodHandles.Lookup;
import lombok.Getter;
import lombok.experimental.Accessors;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.network.AllowedAddressResolver;
import org.slf4j.LoggerFactory;
import zelesta.engine.link.LauncherLink;
import zelesta.hud.Minee;
import zelesta.topka.features.command.CommandManager;
import zelesta.topka.features.cosmetic.CosmeticManager;
import zelesta.topka.features.module.api.ModuleManager;
import zelesta.topka.features.module.impl.render.emotes.EmotePropFeatureRenderer;
import zelesta.topka.other.boot.WelcomeVoice;
import zelesta.topka.other.config.ConfigManager;
import zelesta.topka.other.config.ConfigMigrator;
import zelesta.topka.other.friend.FriendManager;
import zelesta.topka.other.inventorypreset.InventoryPresetManager;
import zelesta.topka.other.lang.Lang;
import zelesta.topka.other.manager.GuiManager;
import zelesta.topka.other.manager.events.orbit.EventBus;
import zelesta.topka.other.manager.rotation.ComponentManager;
import zelesta.topka.other.presence.FreezeWatchdog;
import zelesta.topka.other.presence.PlayerPresence;
import zelesta.topka.other.proxy.ProxyManager;
import zelesta.topka.other.screen.ClickGuiScreen;
import zelesta.topka.other.theme.CustomThemeManager;
import zelesta.topka.other.utils.logo.Logos;
import zelesta.topka.other.utils.render.Render2D;
import zelesta.topka.other.utils.render.font.FontInitializer;

@Environment(EnvType.CLIENT)
@Accessors(fluent = true)
public class Client implements ClientModInitializer {
    public static Client get;
    @Getter
    private static final EventBus eventHandler = EventBus.threadSafe();
    @Getter
    private ModuleManager moduleManager;
    @Getter
    private Render2D render2D;
    @Getter
    private ClickGuiScreen clickGuiScreen;
    @Getter
    private ComponentManager componentManager;
    @Getter
    private CommandManager commandManager;
    @Getter
    private ConfigManager configManager;
    @Getter
    private FriendManager friendManager;
    @Getter
    private InventoryPresetManager inventoryPresetManager;
    @Getter
    private ProxyManager proxyManager;
    public static String build = "5.0";
    @Getter
    private GuiManager guiManager;
    @Getter
    private boolean unloaded;

    public static Client get() {
        return get;
    }

    public void start() {
        eventHandler.registerLambdaFactory("", (method, classValue) -> (Lookup)method.invoke(null, classValue, MethodHandles.lookup()));
        FontInitializer.register();
    }

    private static void warmUpServerBlockList() {
        try {
            if (AllowedAddressResolver.DEFAULT == null) {
                LoggerFactory.getLogger("zelesta").warn("AllowedAddressResolver.DEFAULT is null");
            }
        } catch (Throwable throwable) {
            LoggerFactory.getLogger("zelesta").warn("Server block list warm-up failed", throwable);
        }
    }

    @Override
    public void onInitializeClient() {
        if (!PreLaunch.isVerified()) {
            throw new IllegalStateException("Verified native session required");
        } else {
            System.out.print("Starting");
            get = this;
            FreezeWatchdog.start();
            warmUpServerBlockList();
            // Vendor LauncherLink ticket check and PlayerPresence telemetry are disabled (classes kept).
            ConfigMigrator.prepare();
            Lang.init();
            this.start();
            this.configManager = new ConfigManager();
            this.configManager.setup();
            this.friendManager = new FriendManager();
            this.friendManager.init();
            this.inventoryPresetManager = new InventoryPresetManager();
            this.inventoryPresetManager.init();
            this.proxyManager = new ProxyManager();
            this.proxyManager.init();
            this.moduleManager = new ModuleManager();
            this.moduleManager.init();
            this.componentManager = new ComponentManager();
            this.componentManager.init();
            CosmeticManager.init();
            EmotePropFeatureRenderer.register();
            this.commandManager = new CommandManager();
            this.commandManager.init();
            this.guiManager = new GuiManager();
            this.guiManager.init();
            this.configManager.init();
            this.render2D = new Render2D();
            this.clickGuiScreen = new ClickGuiScreen();
            Logos.loadAsync();
            if (ClickGuiScreen.selectedTheme == null) {
                ClickGuiScreen.selectedTheme = this.guiManager.getCurrentTheme();
                ClickGuiScreen.preSelectedTheme = this.guiManager.getCurrentTheme();
            }

            CustomThemeManager.init();
            Minee.init();
            ClientLifecycleEvents.CLIENT_STOPPING.register(client -> this.unload());
            ClientTickEvents.END_CLIENT_TICK.register(client2 -> {
                WelcomeVoice.tick(client2);
                if (this.configManager != null) {
                    this.configManager.tick();
                }
            });
            Runtime.getRuntime().addShutdownHook(new Thread(this::unload));
        }
    }

    public synchronized void unload() {
        if (!this.unloaded) {
            if (this.configManager != null) {
                this.configManager.autoSave();
            }

            CustomThemeManager.save();
            this.unloaded = true;
        }
    }
}
