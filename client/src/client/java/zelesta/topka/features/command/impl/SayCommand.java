package zelesta.topka.features.command.impl;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.engine.Client;
import zelesta.topka.features.command.Command;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.math.ChatUtil;

@Environment(EnvType.CLIENT)
public class SayCommand extends Command implements IMinecraft {
    public SayCommand() {
        super("say", ".say <message>", "Sends the message to the chat with the command prefix, without executing it as a command");
    }

    @Override
    public void execute(String[] strings) {
        if (strings.length == 0) {
            ChatUtil.addChatMessage("§7Usage: §f.say <message>");
        } else if (mc.player != null && mc.world != null) {
            char prefix = Client.get().commandManager().getPrefix();
            mc.player.networkHandler.sendChatMessage(prefix + String.join(" ", strings));
        } else {
            ChatUtil.addChatMessage("§cYou must be in a world");
        }
    }
}
