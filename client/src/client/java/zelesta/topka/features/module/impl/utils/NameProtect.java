package zelesta.topka.features.module.impl.utils;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.player.PlayerEntity;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.StringSetting;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.TextReplaceEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Name Protect",
    category = Category.OTHER,
    desc = "Hides your nickname"
)
@Environment(EnvType.CLIENT)
public class NameProtect extends Module {
    public BooleanSetting friends = new BooleanSetting(this, "Hide friends", true);
    public BooleanSetting anarhy = new BooleanSetting(this, "Anarchy", false);
    public BooleanSetting hideOthers = new BooleanSetting(this, "Hide other players", false);
    public StringSetting customName = new StringSetting(this, "Custom name", "");
    public StringSetting othersName = new StringSetting(this, "Others name", "Player").setVisible(this.hideOthers::getValue);
    private volatile Set<String> otherPlayerNames = Set.of();

    public static String apply(String text) {
        if (text == null) {
            return text;
        }

        if (text.isEmpty()) {
            return text;
        }

        NameProtect nameProtect = Instance.get(NameProtect.class);
        if (nameProtect == null) {
            return text;
        }

        if (!nameProtect.isEnabled()) {
            return text;
        }

        TextReplaceEvent event = new TextReplaceEvent(text);
        nameProtect.onTextReplace(event);
        return event.getText();
    }

    public String selfAlias() {
        String customName = this.customName.getValue();
        return customName != null && !customName.isBlank() ? customName : "zelesta";
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player != null && mc.world != null) {
            String username = mc.getSession().getUsername();
            Set otherPlayerNames = new HashSet();

            for (PlayerEntity player : mc.world.getPlayers()) {
                if (player != mc.player) {
                    String name = player.getGameProfile().name();
                    if (name != null && !name.isBlank() && !name.equalsIgnoreCase(username)) {
                        otherPlayerNames.add(name);
                    }
                }
            }

            this.otherPlayerNames = otherPlayerNames;
        } else {
            this.otherPlayerNames = Set.of();
        }
    }

    @EventHandler
    public void onEvent(TextReplaceEvent event) {
        this.onTextReplace(event);
    }

    private void onTextReplace(TextReplaceEvent event) {
        if (this.anarhy.getValue()) {
            event.replaceRegex("(?ui)\u0410\u043d\u0430\u0440\u0445\u0438\u044f-(?:(?:1\\d{3})|(?:[1-9]\\d{0,2})|2000)", "zelesta");
        }

        String username = mc.getSession().getUsername();
        event.replaceName(username, this.selfAlias());
        if (mc.player != null) {
            String name = mc.player.getGameProfile().name();
            if (name != null && !name.equalsIgnoreCase(username)) {
                event.replaceName(name, this.selfAlias());
            }
        }

        if (this.friends.getValue()) {
            for (String var4e : Client.get().friendManager().getFriends()) {
                event.replaceName(var4e, "Friend");
            }
        }

        if (this.hideOthers.getValue()) {
            String othersName = this.othersName.getValue();

            for (String otherPlayerName : this.otherPlayerNames) {
                if (!Client.get().friendManager().isFriend(otherPlayerName)) {
                    event.replaceName(otherPlayerName, othersName != null && !othersName.isBlank() ? othersName : "Player");
                }
            }
        }
    }
}
