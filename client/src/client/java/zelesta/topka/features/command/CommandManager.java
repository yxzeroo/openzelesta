package zelesta.topka.features.command;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.command.impl.BindCommand;
import zelesta.topka.features.command.impl.BpsCommand;
import zelesta.topka.features.command.impl.ConfigCommand;
import zelesta.topka.features.command.impl.FriendCommand;
import zelesta.topka.features.command.impl.GpsCommand;
import zelesta.topka.features.command.impl.KotCommand;
import zelesta.topka.features.command.impl.NeuroCommand;
import zelesta.topka.features.command.impl.PrefixCommand;
import zelesta.topka.features.command.impl.SaugCommand;
import zelesta.topka.features.command.impl.SayCommand;
import zelesta.topka.features.command.impl.SpecCommand;
import zelesta.topka.features.command.impl.VClipCommand;
import zelesta.topka.features.command.impl.VoidTpCommand;
import zelesta.topka.features.command.impl.WayCommand;
import zelesta.topka.other.utils.math.ChatUtil;

@Environment(EnvType.CLIENT)
public class CommandManager {
    private char prefix = '.';
    private boolean commandsEnabled = true;
    private final Map<String, Command> commands = new LinkedHashMap<>();

    public void init() {
        this.register(new ConfigCommand());
        this.register(new FriendCommand());
        this.register(new PrefixCommand());
        this.register(new BindCommand());
        this.register(new GpsCommand());
        this.register(new WayCommand());
        this.register(new SpecCommand());
        this.register(new VoidTpCommand());
        this.register(new VClipCommand());
        this.register(new SayCommand());
        this.register(new BpsCommand());
        this.register(new SaugCommand());
        this.register(new KotCommand());
        this.register(new NeuroCommand());
    }

    public void register(Command command) {
        this.commands.put(command.getName().toLowerCase(), command);
    }

    public char getPrefix() {
        return this.prefix;
    }

    public void setPrefix(char prefix) {
        this.prefix = prefix;
    }

    public boolean isCommandsEnabled() {
        return this.commandsEnabled;
    }

    public void setCommandsEnabled(boolean commandsEnabled) {
        this.commandsEnabled = commandsEnabled;
    }

    public boolean handleMessage(String text) {
        if (this.commandsEnabled && !text.isEmpty() && text.charAt(0) == this.prefix) {
            String[] strings = text.substring(1).trim().split("\\s+");
            if (strings.length != 0 && !strings[0].isEmpty()) {
                String toLowerCase = strings[0].toLowerCase();
                Command command = this.commands.get(toLowerCase);
                if (command == null) {
                    ChatUtil.addChatMessage("§cUnknown command: §r" + toLowerCase);
                    this.showAll();
                    return true;
                } else {
                    command.execute(Arrays.copyOfRange(strings, 1, strings.length));
                    return true;
                }
            } else {
                this.showAll();
                return true;
            }
        } else {
            return false;
        }
    }

    public List<String> getSuggestions(String text) {
        if (this.commandsEnabled && !text.isEmpty() && text.charAt(0) == this.prefix) {
            String text2 = text.substring(1);
            if (!text2.contains(" ")) {
                return this.commands
                    .entrySet()
                    .stream()
                    .filter(entry -> entry.getKey().startsWith(text2.toLowerCase()))
                    .map(entry2 -> this.prefix + entry2.getKey())
                    .collect(Collectors.toList());
            } else {
                String[] strings = text2.split(" ", 2);
                String toLowerCase = strings[0].toLowerCase();
                String text3 = strings.length > 1 ? strings[1] : "";
                Command command = this.commands.get(toLowerCase);
                return command == null ? Collections.emptyList() : command.getSuggestions(text3).stream().map(text4 -> {
                    char prefix = this.prefix;
                    return prefix + toLowerCase + " " + text4;
                }).collect(Collectors.toList());
            }
        } else {
            return Collections.emptyList();
        }
    }

    private void showAll() {
        String commands = this.commands.keySet().stream().map(name -> "§a" + this.prefix + name).collect(Collectors.joining("§7, "));
        ChatUtil.addChatMessage("§7Commands: " + commands);
    }
}
