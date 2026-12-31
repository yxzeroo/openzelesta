package zelesta.topka.features.command.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.InputUtil.Key;
import net.minecraft.client.util.InputUtil.Type;
import zelesta.engine.Client;
import zelesta.topka.features.command.Command;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.other.utils.math.ChatUtil;
import zelesta.topka.other.utils.math.KeyName;

@Environment(EnvType.CLIENT)
public class BindCommand extends Command {
    private static final List<String> KEY_SUGGESTIONS = new ArrayList<>();

    public BindCommand() {
        super("bind", ".bind <module> <key|none>", "Bind a module to a key");
    }

    @Override
    public void execute(String[] strings) {
        if (strings.length == 0) {
            this.printUsage();
        } else if (strings[0].equalsIgnoreCase("list")) {
            List<Module> modules = Client.get().moduleManager().values().stream().filter(module -> module.getKey() > 0).collect(Collectors.toList());
            if (modules.isEmpty()) {
                ChatUtil.addChatMessage("§7No modules are bound");
            } else {
                String text = modules.stream().map(module2 -> "§a" + module2.getName() + "§7[" + keyDisplayName(module2.getKey()) + "§7]").collect(Collectors.joining("§7, "));
                ChatUtil.addChatMessage("§7Binds §8[" + modules.size() + "§8]§r: " + text);
            }
        } else {
            Module module3 = Client.get().moduleManager().getModule(strings[0]);
            if (module3 == null) {
                ChatUtil.addChatMessage("§cModule §f" + strings[0] + "§c not found");
            } else if (strings.length < 2) {
                if (module3.getKey() > 0) {
                    ChatUtil.addChatMessage("§7" + module3.getName() + " bound to §a" + keyDisplayName(module3.getKey()));
                } else {
                    ChatUtil.addChatMessage("§7" + module3.getName() + " is not bound");
                }
            } else {
                String toLowerCase = strings[1].toLowerCase();
                if (!toLowerCase.equals("none") && !toLowerCase.equals("reset") && !toLowerCase.equals("-")) {
                    int code = parseKeyCode(toLowerCase);
                    if (code <= 0) {
                        ChatUtil.addChatMessage("§cUnknown key: §f" + strings[1]);
                    } else {
                        module3.setKey(code);
                        ChatUtil.addChatMessage("§a" + module3.getName() + "§r bound to §a" + keyDisplayName(code));
                    }
                } else {
                    module3.setKey(-1);
                    ChatUtil.addChatMessage("§7Bind §f" + module3.getName() + " §7reset");
                }
            }
        }
    }

    private static int parseKeyCode(String text) {
        int keyCode = KeyName.keyCode(text);
        if (keyCode != -1) {
            return keyCode;
        } else {
            try {
                Key fromTranslationKey = InputUtil.fromTranslationKey("key.keyboard." + text);
                return fromTranslationKey.getCode();
            } catch (Exception exception) {
                return -1;
            }
        }
    }

    private static String keyDisplayName(int code) {
        String keyName = KeyName.keyName(code);
        if (keyName != null && !keyName.equalsIgnoreCase("NONE")) {
            return keyName;
        } else {
            try {
                return Type.KEYSYM.createFromCode(code).getLocalizedText().getString();
            } catch (Exception exception) {
                return "?";
            }
        }
    }

    @Override
    public List<String> getSuggestions(String text) {
        String[] strings = text.split(" ", 2);
        if (strings.length <= 1) {
            String toLowerCase = strings[0].toLowerCase();
            List<String> texts = new ArrayList<>();
            if ("list".startsWith(toLowerCase)) {
                texts.add("list");
            }

            Client.get()
                .moduleManager()
                .values()
                .stream()
                .map(Module::getName)
                .filter(text2 -> text2.toLowerCase().startsWith(toLowerCase))
                .forEach(texts::add);
            return texts;
        } else {
            String text3 = strings[0];
            String toLowerCase2 = strings[1].toLowerCase();
            return KEY_SUGGESTIONS.stream().filter(text4 -> text4.startsWith(toLowerCase2)).map(text5 -> text3 + " " + text5).collect(Collectors.toList());
        }
    }

    private void printUsage() {
        ChatUtil.addChatMessage("§7.bind §f<module> <key>§8 | §7.bind §f<module> none§8 | §7.bind list");
    }

    static {
        KEY_SUGGESTIONS.add("none");
        KEY_SUGGESTIONS.add("mouse3");
        KEY_SUGGESTIONS.add("mouse4");
        KEY_SUGGESTIONS.add("mouse5");
        KEY_SUGGESTIONS.add("button4");
        KEY_SUGGESTIONS.add("button5");

        for (char c = 'a'; c <= 'z'; c++) {
            KEY_SUGGESTIONS.add(String.valueOf(c));
        }

        for (char c2 = '0'; c2 <= '9'; c2++) {
            KEY_SUGGESTIONS.add(String.valueOf(c2));
        }

        KEY_SUGGESTIONS.add("space");
        KEY_SUGGESTIONS.add("left.shift");
        KEY_SUGGESTIONS.add("right.shift");
        KEY_SUGGESTIONS.add("left.control");
        KEY_SUGGESTIONS.add("left.alt");

        for (int i = 1; i <= 12; i++) {
            KEY_SUGGESTIONS.add("f" + i);
        }
    }
}
