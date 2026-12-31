package zelesta.topka.features.module.impl.player;

import java.util.ArrayDeque;
import java.util.Locale;
import java.util.Queue;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.util.math.BlockPos;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.math.ChatUtil;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Death Coords",
    category = Category.PLAYER,
    desc = "Saves and shares death coords"
)
@Environment(EnvType.CLIENT)
public class DeathCoords extends Module {
    private final BooleanSetting selfChat = new BooleanSetting(this, "Self chat", true);
    private final BooleanSetting autoGps = new BooleanSetting(this, "Auto GPS", false);
    private final BooleanSetting sendFriends = new BooleanSetting(this, "Send friends", false);
    private final SliderSetting friendDelay = new SliderSetting(this, "Friend delay", 7.0F, 3.0F, 15.0F, 1.0F)
        .setVisible(this.sendFriends::getValue);
    private final Queue<String> pendingRecipients = new ArrayDeque<>();
    private String chatText = "";
    private String friendText = "";
    private boolean wasDead;
    private long nextSendTime;

    public static DeathCoords get() {
        return Instance.get(DeathCoords.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.reset();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.reset();
    }

    private void reset() {
        this.pendingRecipients.clear();
        this.chatText = "";
        this.friendText = "";
        this.wasDead = false;
        this.nextSendTime = 0L;
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player != null && mc.world != null) {
            if (mc.player.isAlive()) {
                this.wasDead = false;
            } else if (!this.wasDead) {
                this.wasDead = true;
                this.recordDeath(mc.player.getBlockPos());
            }

            this.sendQueuedMessages();
        } else {
            this.reset();
        }
    }

    private void recordDeath(BlockPos pos) {
        this.chatText = "Died at §f" + ("X: §a" + pos.getX() + " §fY: §a" + pos.getY() + " §fZ: §a" + pos.getZ());
        this.friendText = "Died at X: " + pos.getX() + " Y: " + pos.getY() + " Z: " + pos.getZ();
        if (this.selfChat.getValue()) {
            ChatUtil.addChatMessage(this.chatText);
        }

        if (this.autoGps.getValue() && Client.get().commandManager() != null) {
            Client.get().commandManager().handleMessage(".gps set " + pos.getX() + " " + pos.getZ());
        }

        this.pendingRecipients.clear();
        if (this.sendFriends.getValue()) {
            for (String friend : Client.get().friendManager().getFriends()) {
                if (this.isOnline(friend)) {
                    this.pendingRecipients.offer(friend);
                }
            }

            this.nextSendTime = System.currentTimeMillis() + (long)(this.friendDelay.getValue() * 1000.0F);
        }
    }

    private void sendQueuedMessages() {
        if (this.sendFriends.getValue()
            && !this.pendingRecipients.isEmpty()
            && !this.friendText.isBlank()
            && mc.player != null
            && mc.player.networkHandler != null) {
            long currentTimeMillis = System.currentTimeMillis();
            if (currentTimeMillis >= this.nextSendTime) {
                while (!this.pendingRecipients.isEmpty()) {
                    String text3 = this.pendingRecipients.poll();
                    if (this.isOnline(text3)) {
                        mc.player.networkHandler.sendChatCommand("msg " + text3 + " " + this.friendText);
                        this.nextSendTime = currentTimeMillis + (long)(this.friendDelay.getValue() * 1000.0F);
                        break;
                    }
                }
            }
        }
    }

    private boolean isOnline(String text3) {
        if (text3 != null && !text3.isBlank() && mc.player != null) {
            String text4 = text3.toLowerCase(Locale.ROOT);

            for (PlayerListEntry playerListEntry : mc.player.networkHandler.getPlayerList()) {
                if (playerListEntry.getProfile().name().toLowerCase(Locale.ROOT).equals(text4)) {
                    return true;
                }
            }

            return false;
        } else {
            return false;
        }
    }
}
