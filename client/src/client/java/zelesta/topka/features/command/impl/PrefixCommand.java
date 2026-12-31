package zelesta.topka.features.command.impl;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.engine.Client;
import zelesta.topka.features.command.Command;
import zelesta.topka.other.utils.math.ChatUtil;

@Environment(EnvType.CLIENT)
public class PrefixCommand extends Command {
    public PrefixCommand() {
        super("prefix", ".prefix <char>", "Change the command prefix");
    }

    @Override
    public void execute(String[] strings) {
        if (strings.length != 0 && !strings[0].isEmpty()) {
            char prefix2 = strings[0].charAt(0);
            Client.get().commandManager().setPrefix(prefix2);
            ChatUtil.addChatMessage("§7Prefix changed to: §a" + prefix2);
        } else {
            char prefix = Client.get().commandManager().getPrefix();
            ChatUtil.addChatMessage("§7Current prefix: §a" + prefix);
            ChatUtil.addChatMessage("§7Usage: " + prefix + "prefix <char>");
        }
    }

    @Override
    public List<String> getSuggestions(String text) {
        return List.of();
    }
}
