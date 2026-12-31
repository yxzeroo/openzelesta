package zelesta.topka.features.command.impl;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.engine.Client;
import zelesta.topka.features.command.Command;
import zelesta.topka.other.utils.math.ChatUtil;

@Environment(EnvType.CLIENT)
public class FriendCommand extends Command {
    private static final List<String> SUBCOMMANDS = List.of("add", "remove", "list");

    public FriendCommand() {
        super("friend", ".friend <add|remove|list> [name]", "Friend list");
    }

    @Override
    public void execute(String[] strings) {
        if (strings.length == 0) {
            this.printUsage();
        } else {
            switch (strings[0].toLowerCase()) {
                case "remove" -> {
                    if (strings.length < 2) {
                        ChatUtil.addChatMessage("Usage: .friend remove <nick>");
                        return;
                    }

                    String text = strings[1];
                    boolean remove = Client.get().friendManager().remove(text);
                    if (remove) {
                        ChatUtil.addChatMessage("§c" + text + "§r removed from friends");
                    } else {
                        ChatUtil.addChatMessage("§7" + text + " is not a friend");
                    }

                    return;
                }
                case "add" -> {
                    if (strings.length < 2) {
                        ChatUtil.addChatMessage("Usage: .friend add <nick>");
                        return;
                    }

                    String text2 = strings[1];
                    boolean flag2 = Client.get().friendManager().add(text2);
                    if (flag2) {
                        ChatUtil.addChatMessage("§a" + text2 + "§r added to friends");
                    } else {
                        ChatUtil.addChatMessage("§7" + text2 + " is already a friend");
                    }

                    return;
                }
                case "list" -> {
                    Set<String> friends = Client.get().friendManager().getFriends();
                    if (friends.isEmpty()) {
                        ChatUtil.addChatMessage("§7Friend list is empty");
                    } else {
                        String text3 = friends.stream().collect(Collectors.joining("§7, §a"));
                        ChatUtil.addChatMessage("§7Friends §8[" + friends.size() + "§8]§r: §a" + text3);
                    }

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
        ChatUtil.addChatMessage("§7.friend add/remove §f<nick> §8| §7.friend list");
    }
}
