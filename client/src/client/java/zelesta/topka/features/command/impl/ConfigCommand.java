package zelesta.topka.features.command.impl;

import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.engine.Client;
import zelesta.topka.features.command.Command;
import zelesta.topka.other.utils.math.ChatUtil;
import zelesta.topka.other.utils.notification.NotificationManager;

@Environment(EnvType.CLIENT)
public class ConfigCommand extends Command {
    private static final List<String> SUBCOMMANDS = List.of("save", "load", "list", "dir");

    public ConfigCommand() {
        super("cfg", ".cfg <save|load|list|dir> [name]", "Configs");
    }

    @Override
    public void execute(String[] strings) {
        if (strings.length == 0) {
            this.printUsage();
        } else {
            switch (strings[0].toLowerCase()) {
                case "dir" -> {
                    String toString = Client.get().configManager().getConfigDir().toAbsolutePath().toString();

                    try {
                        new ProcessBuilder("explorer.exe", toString).start();
                    } catch (IOException exception) {
                        ChatUtil.addChatMessage("§cFailed to open folder: " + toString);
                    }

                    return;
                }
                case "list" -> {
                    List<String> listConfigs = Client.get().configManager().listConfigs();
                    if (listConfigs.isEmpty()) {
                        ChatUtil.addChatMessage("§7No saved configs");
                    } else {
                        ChatUtil.addChatMessage("§7Configs §8[" + listConfigs.size() + "§8]§r: " + String.join("§7, §r", listConfigs));
                    }

                    return;
                }
                case "load" -> {
                    if (strings.length < 2) {
                        ChatUtil.addChatMessage("Usage: .cfg load <name>");
                        return;
                    }

                    boolean flag = Client.get().configManager().load(strings[1]);
                    if (flag) {
                        ChatUtil.addChatMessage("Config §a" + strings[1] + "§r loaded");
                        NotificationManager.send("Loaded config " + strings[1], NotificationManager.Type.CONFIG, strings[1]);
                    } else {
                        ChatUtil.addChatMessage("§cConfig §r" + strings[1] + "§c not found");
                    }

                    return;
                }
                case "save" -> {
                    if (strings.length < 2) {
                        ChatUtil.addChatMessage("Usage: .cfg save <name>");
                        return;
                    }

                    Client.get().configManager().save(strings[1]);
                    ChatUtil.addChatMessage("Config §a" + strings[1] + "§r saved");
                    return;
                }
            }

            this.printUsage();
        }
    }

    @Override
    public List<String> getSuggestions(String text) {
        return SUBCOMMANDS.stream().filter(text2 -> text2.startsWith(text.toLowerCase())).collect(Collectors.toList());
    }

    private void printUsage() {
        ChatUtil.addChatMessage("§7.cfg save/load §f<name> §8| §7.cfg list §8| §7.cfg dir");
    }
}
