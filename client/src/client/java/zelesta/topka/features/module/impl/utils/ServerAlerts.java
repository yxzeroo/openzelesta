package zelesta.topka.features.module.impl.utils;

import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import zelesta.hud.notify.Notifications;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;

@ModuleInfo(
    name = "Server Alerts",
    desc = "Combat-tag and claim alerts",
    category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public final class ServerAlerts extends Module {
    private static final Pattern COMBAT_TAG_PATTERN = Pattern.compile(
        "\\b(?:in combat|combat[ -]tagged|combat tag|tagged for combat|out of combat)\\b", 2
    );
    private static final Pattern CLAIM_PATTERN = Pattern.compile(
        "\\b(?:entered (?:a |the )?(?:claim|region)|left (?:a |the )?(?:claim|region)|(?:cannot|can't|may not) build|(?:land|area|region) is protected|claim alert)\\b",
        2
    );
    private final BooleanSetting donutsmpOnly = new BooleanSetting(this, "DonutSMP only", false);
    private final BooleanSetting combatTagMonitor = new BooleanSetting(this, "Combat Tag Monitor", true);
    private final BooleanSetting claimAlerts = new BooleanSetting(this, "Claim Alerts", true);
    private String lastAlertText;
    private long lastAlertMillis;

    @Override
    protected void onDisable() {
        this.lastAlertText = null;
        this.lastAlertMillis = 0L;
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (!event.isSend() && event.getPacket() instanceof GameMessageS2CPacket gameMessageS2CPacket) {
            String lastAlertText = gameMessageS2CPacket.content().getString().strip();
            ClientWorld world = mc.world;
            if (world != null && !lastAlertText.isBlank()) {
                mc.execute(() -> {
                    if (this.isEnabled() && mc.world == world && (!this.donutsmpOnly.getValue() || FindReporter.onDonut())) {
                        this.checkMessage(lastAlertText);
                    }
                });
            }
        }
    }

    private void checkMessage(String lastAlertText) {
        long currentTimeMillis = System.currentTimeMillis();
        if (!lastAlertText.equals(this.lastAlertText) || currentTimeMillis - this.lastAlertMillis >= 8000L) {
            if (this.combatTagMonitor.getValue() && COMBAT_TAG_PATTERN.matcher(lastAlertText).find()) {
                Notifications.show(Notifications.Kind.WARNING, "Combat status", lastAlertText);
            } else {
                if (!this.claimAlerts.getValue() || !CLAIM_PATTERN.matcher(lastAlertText).find()) {
                    return;
                }

                Notifications.show(Notifications.Kind.INFO, "Claim status", lastAlertText);
            }

            this.lastAlertMillis = currentTimeMillis;
            this.lastAlertText = lastAlertText;
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.lastAlertText = null;
        this.lastAlertMillis = 0L;
    }
}
