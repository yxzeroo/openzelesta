package zelesta.topka.features.module.impl.utils;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.util.math.MathHelper;
import zelesta.hud.notify.Notifications;
import zelesta.hud.notify.Notifications.Kind;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.math.ChatUtil;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "FlagDetector",
    category = Category.OTHER,
    desc = "Notifies on server setbacks"
)
@Environment(EnvType.CLIENT)
public class FlagDetector extends Module {
    private final BooleanSetting chatMessage = new BooleanSetting(this, "Chat Message", true);
    private final BooleanSetting notification = new BooleanSetting(this, "Notification", true);
    private final BooleanSetting showOffset = new BooleanSetting(this, "Show Offset", true);
    private final SliderSetting maxOffset = new SliderSetting(this, "Max Offset", 8.0F, 1.0F, 64.0F, 0.5F);
    private final SliderSetting notifyCooldown = new SliderSetting(this, "Notify Cooldown", 1.0F, 0.0F, 10.0F, 0.5F);
    private long lastNotifyMillis;
    private int suppressedCount;

    public static FlagDetector get() {
        return Instance.get(FlagDetector.class);
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (!event.isSend() && event.getPacket() instanceof PlayerPositionLookS2CPacket playerPositionLookS2CPacket && playerPositionLookS2CPacket.relatives().isEmpty()) {
            mc.execute(()->{
                if (this.isEnabled() && mc.player != null) {
                    double distanceTo = mc.player.getEntityPos().distanceTo(playerPositionLookS2CPacket.change().position());
                    boolean flag = Math.abs(MathHelper.wrapDegrees(playerPositionLookS2CPacket.change().yaw() - mc.player.getYaw())) > 1.0F
                        || Math.abs(MathHelper.wrapDegrees(playerPositionLookS2CPacket.change().pitch() - mc.player.getPitch())) > 1.0F;
                    if (!(distanceTo > this.maxOffset.getValue().floatValue()) && (!(distanceTo < 0.05) || flag)) {
                        long currentTimeMillis = System.currentTimeMillis();
                        if ((float)(currentTimeMillis - this.lastNotifyMillis) < this.notifyCooldown.getValue() * 1000.0F) {
                            this.suppressedCount++;
                        } else {
                            this.reportSetback(distanceTo);
                            this.lastNotifyMillis = currentTimeMillis;
                            this.suppressedCount = 0;
                        }
                    }
                }
            });
        }
    }

    private void reportSetback(double d) {
        String text = "Setback detected";
        String text2 = this.showOffset.getValue() ? text + String.format(" (offset %.1fm)", d) : text;
        if (this.suppressedCount > 0) {
            int suppressedCount = this.suppressedCount;
            text2 = text2 + ", " + suppressedCount + " more suppressed";
        }

        if (this.chatMessage.getValue()) {
            ChatUtil.addChatMessage(text2);
        }

        if (this.notification.getValue()) {
            Notifications.show(Kind.WARNING, "FlagDetector", text2);
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.lastNotifyMillis = 0L;
        this.suppressedCount = 0;
    }
}
