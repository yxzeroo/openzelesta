package zelesta.topka.features.module.impl.player;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.ClickEvent.RunCommand;
import net.minecraft.text.ClickEvent.SuggestCommand;
import net.minecraft.text.Text;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;

@ModuleInfo(
    name = "Auto Accept",
    category = Category.PLAYER,
    desc = "Accepts TP and clan requests"
)
@Environment(EnvType.CLIENT)
public class AutoAccept extends Module {
    public final MultiBooleanSetting type = new MultiBooleanSetting(
        this, "Accept", new BooleanSetting("TP request", true), new BooleanSetting("Clan request", true)
    );
    public final ModeSetting mode = new ModeSetting(this, "Accept TP from", "Friends", "All")
        .setVisible(() -> this.type.get("TP request").getValue());
    public final BooleanSetting onlyFriends = new BooleanSetting(this, "Accept clan requests only from friends", true)
        .setVisible(() -> this.type.get("Clan request").getValue());
    private boolean acceptPending;
    private boolean awaitingClanButton = false;
    private long clanRequestMillis = 0L;
    private final String[] teleportPhrases = new String[]{
        "has requested teleport", "просит телепортироваться", "хочет телепортироваться к вам", "просит к вам телепортироваться"
    };
    private final String[] clanPhrases = new String[]{"приглашает вас в клан", "приглашает Вас в клан", "invited you to clan"};

    @Override
    protected void onDisable() {
        this.resetState();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.resetState();
    }

    private void resetState() {
        this.acceptPending = false;
        this.awaitingClanButton = false;
        this.clanRequestMillis = 0L;
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (!event.isSend()) {
            if (event.getPacket() instanceof GameMessageS2CPacket gameMessageS2CPacket) {
                Text content = gameMessageS2CPacket.content();
                mc.execute(() -> {
                    if (this.isEnabled() && mc.player != null && mc.world != null) {
                        this.onChatMessage(content);
                    }
                });
            }
        }
    }

    private void onChatMessage(Text text) {
        String string = text.getString();
        if (this.awaitingClanButton) {
            if (System.currentTimeMillis() - this.clanRequestMillis > 5000L) {
                this.awaitingClanButton = false;
            } else {
                String command = this.clickCommand(text, "Вступить");
                if (command == null) {
                    command = this.clickCommand(text, "Accept");
                }

                if (command == null) {
                    command = this.clickCommand(text, "Join");
                }

                if (command != null) {
                    this.runCommand(command);
                    this.awaitingClanButton = false;
                    return;
                }
            }
        }

        if (this.type.getValue("TP request") && this.isTeleportMessage(string)) {
            if (this.mode.is("All")) {
                this.acceptPending = true;
            } else {
                String text2 = string.toLowerCase(Locale.ROOT);

                for (String friend : Client.get().friendManager().getFriends()) {
                    if (text2.contains(friend.toLowerCase(Locale.ROOT))) {
                        this.acceptPending = true;
                        break;
                    }
                }
            }
        }

        if (this.type.getValue("Clan request") && this.isClanMessage(string)) {
            String text3 = this.nameBefore(string, "приглашает");
            if (text3 == null) {
                text3 = this.nameBefore(string, "invited you to clan");
            }

            if (this.onlyFriends.getValue() && (text3 == null || !this.isAllowedSender(text3))) {
                return;
            }

            String string3 = this.clickCommand(text, "Вступить");
            if (string3 == null) {
                string3 = this.clickCommand(text, "Accept");
            }

            if (string3 == null) {
                string3 = this.clickCommand(text, "Join");
            }

            if (string3 != null) {
                this.runCommand(string3);
            } else {
                this.awaitingClanButton = true;
                this.clanRequestMillis = System.currentTimeMillis();
            }
        }
    }

    @EventHandler
    public void onTick(EventUpdate event) {
        if (this.acceptPending && mc.player != null) {
            mc.player.networkHandler.sendChatCommand("tpaccept");
            this.acceptPending = false;
        }
    }

    private String clickCommand(Text text, String text2) {
        if (text == null) {
            return null;
        } else {
            if (text.getStyle() != null && text.getStyle().getClickEvent() != null) {
                ClickEvent clickEvent = text.getStyle().getClickEvent();
                if (text.getString().contains(text2)) {
                    if (clickEvent instanceof RunCommand runCommand) {
                        return runCommand.command();
                    }

                    if (clickEvent instanceof SuggestCommand suggestCommand) {
                        return suggestCommand.command();
                    }
                }
            }

            List<Text> siblings = text.getSiblings();
            if (siblings != null) {
                for (Text sibling : siblings) {
                    String string = this.clickCommand(sibling, text2);
                    if (string != null) {
                        return string;
                    }
                }
            }

            return null;
        }
    }

    private void runCommand(String command) {
        if (mc.player != null && mc.player.networkHandler != null) {
            if (command.startsWith("/")) {
                mc.player.networkHandler.sendChatCommand(command.substring(1));
            } else {
                mc.player.networkHandler.sendChatCommand(command);
            }
        }
    }

    private boolean isAllowedSender(String text) {
        return !this.onlyFriends.getValue() ? true : Client.get().friendManager().isFriend(text);
    }

    private String nameBefore(String text, String text2) {
        String text3 = text.replaceAll("§.", "");
        int i = text3.indexOf(text2);
        if (i <= 0) {
            return null;
        } else {
            String text4 = text3.substring(0, i).trim();
            int i2 = text4.lastIndexOf(32);
            return i2 >= 0 ? text4.substring(i2 + 1).trim() : text4.trim();
        }
    }

    private boolean isTeleportMessage(String text) {
        String toLowerCase = text.toLowerCase();
        return Arrays.stream(this.teleportPhrases).anyMatch(text2 -> toLowerCase.contains(text2.toLowerCase()));
    }

    private boolean isClanMessage(String text) {
        String toLowerCase = text.toLowerCase();
        return Arrays.stream(this.clanPhrases).anyMatch(text2 -> toLowerCase.contains(text2.toLowerCase()));
    }
}
