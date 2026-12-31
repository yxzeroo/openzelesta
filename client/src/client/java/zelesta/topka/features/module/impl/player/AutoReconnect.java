package zelesta.topka.features.module.impl.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Auto Reconnect",
    desc = "Rejoins after disconnect",
    category = Category.PLAYER
)
@Environment(EnvType.CLIENT)
public class AutoReconnect extends Module {
    private final SliderSetting delay = new SliderSetting(this, "Delay", 5.0F, 1.0F, 60.0F, 1.0F);
    private final SliderSetting attempts = new SliderSetting(this, "Attempts", 10.0F, 1.0F, 50.0F, 1.0F);
    private final BooleanSetting showCountdown = new BooleanSetting(this, "Show countdown", true);
    private ServerInfo serverInfo;
    private long reconnectAtMillis;
    private int attemptCount;

    public static AutoReconnect get() {
        return Instance.get(AutoReconnect.class);
    }

    public static void tickGlobal() {
        if (Client.get() != null && Client.get().moduleManager() != null) {
            AutoReconnect autoReconnect = get();
            if (autoReconnect != null && autoReconnect.isEnabled()) {
                autoReconnect.tickReconnect();
            }
        }
    }

    public AutoReconnect() {
        ScreenEvents.AFTER_INIT
            .register(
                (client, screen, i, i2) -> {
                    if (screen instanceof DisconnectedScreen) {
                        ScreenEvents.afterRender(screen)
                            .register((screen2, context, i3, i4, f) -> this.drawCountdown(context, screen2.width));
                    }
                }
            );
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.resetState();
        MinecraftClient client = MinecraftClient.getInstance();
        ServerInfo currentServerEntry = client.getCurrentServerEntry();
        if (currentServerEntry != null && currentServerEntry.address != null) {
            this.serverInfo = currentServerEntry;
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.resetState();
    }

    @EventHandler
    public void onTick(EventTick event) {
        this.tickReconnect();
    }

    private void tickReconnect() {
        MinecraftClient client = MinecraftClient.getInstance();
        ServerInfo currentServerEntry = client.getCurrentServerEntry();
        if (currentServerEntry == null) {
            if (client.currentScreen instanceof DisconnectedScreen && this.serverInfo != null) {
                if (this.attemptCount < Math.round(this.attempts.getValue())) {
                    long currentTimeMillis = System.currentTimeMillis();
                    if (this.reconnectAtMillis == 0L) {
                        this.reconnectAtMillis = currentTimeMillis + (long)(this.delay.getValue() * 1000.0F);
                    } else if (currentTimeMillis >= this.reconnectAtMillis) {
                        this.reconnectAtMillis = 0L;
                        this.attemptCount++;
                        ServerInfo serverInfo = this.serverInfo;
                        this.serverInfo = null;
                        ConnectScreen.connect(
                            new MultiplayerScreen(new TitleScreen()), client, ServerAddress.parse(serverInfo.address), serverInfo, false, null
                        );
                        this.serverInfo = serverInfo;
                    }
                }
            } else {
                this.reconnectAtMillis = 0L;
            }
        } else {
            if (this.serverInfo == null || !currentServerEntry.address.equalsIgnoreCase(this.serverInfo.address)) {
                this.attemptCount = 0;
            }

            this.serverInfo = currentServerEntry;
            this.reconnectAtMillis = 0L;
        }
    }

    private void drawCountdown(DrawContext context, int i) {
        if (this.isEnabled() && this.showCountdown.getValue() && this.reconnectAtMillis != 0L) {
            long seconds = Math.max(0L, (this.reconnectAtMillis - System.currentTimeMillis() + 999L) / 1000L);
            context.drawCenteredTextWithShadow(mc.textRenderer, "Reconnecting in " + seconds + "s", i / 2, 16, -1);
        }
    }

    private void resetState() {
        this.reconnectAtMillis = 0L;
        this.attemptCount = 0;
    }
}
