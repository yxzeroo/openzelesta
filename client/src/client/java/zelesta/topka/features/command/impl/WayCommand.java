package zelesta.topka.features.command.impl;

import java.util.List;
import java.util.stream.Stream;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.command.Command;
import zelesta.topka.features.module.impl.render.waypoints.WaypointStore;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.math.ChatUtil;

@Environment(EnvType.CLIENT)
public class WayCommand extends Command implements IMinecraft {
    public WayCommand() {
        super("way", ".way <add|color|delete|clear|list>", "Waypoints: markers at coordinates");
        WaypointStore.load();
    }

    @Override
    public void execute(String[] strings) {
        if (strings.length == 0) {
            this.printUsage();
        } else {
            switch (strings[0].toLowerCase()) {
                case "add" -> {
                    if (strings.length < 2) {
                        ChatUtil.addChatMessage("§7Usage: §f.way add <name> [x y z]");
                        return;
                    }

                    String name = strings[1];
                    Vec3d entityPos;
                    if (strings.length >= 5) {
                        try {
                            entityPos = new Vec3d(Double.parseDouble(strings[2]), Double.parseDouble(strings[3]), Double.parseDouble(strings[4]));
                        } catch (NumberFormatException exception) {
                            ChatUtil.addChatMessage("§cError: invalid coordinates");
                            return;
                        }
                    } else {
                        if (mc.player == null) {
                            ChatUtil.addChatMessage("§cYou are not in a world, specify coordinates: §f.way add <name> <x> <y> <z>");
                            return;
                        }

                        entityPos = mc.player.getEntityPos();
                    }

                    String text2 = mc.getCurrentServerEntry() == null ? "" : mc.getCurrentServerEntry().address;
                    String text3 = mc.world == null ? "" : mc.world.getRegistryKey().getValue().toString();
                    boolean flag = WaypointStore.put(name, entityPos, ColorUtil.getClientColor1(1), text2, text3);
                    ChatUtil.addChatMessage((flag ? "§aWaypoint updated: §f" : "§aWaypoint added: §f") + name + " §7(" + (int)entityPos.x + ", " + (int)entityPos.y + ", " + (int)entityPos.z + ")");
                    return;
                }
                case "list" -> {
                    if (WaypointStore.isEmpty()) {
                        ChatUtil.addChatMessage("§7No waypoints");
                        return;
                    }

                    ChatUtil.addChatMessage("§7Waypoints (§f" + WaypointStore.size() + "§7):");

                    for (WaypointStore.StoredWaypoint entry : WaypointStore.all()) {
                        ChatUtil.addChatMessage("§8• §f" + entry.name() + " §7— §f" + (int)entry.pos().x + ", " + (int)entry.pos().y + ", " + (int)entry.pos().z + (entry.server().isEmpty() ? "" : " §7(§f" + entry.server() + "§7)"));
                    }

                    return;
                }
                case "clear" -> {
                    int i7 = WaypointStore.size();
                    WaypointStore.clear();
                    ChatUtil.addChatMessage("§aWaypoints removed: §f" + i7);
                    return;
                }
                case "color" -> {
                    if (strings.length < 3) {
                        ChatUtil.addChatMessage("§7Usage: §f.way color <name> <rrggbb>");
                        return;
                    }

                    int color;
                    try {
                        color = 0xFF000000 | Integer.parseInt(strings[2].replace("#", ""), 16);
                    } catch (NumberFormatException exception2) {
                        ChatUtil.addChatMessage("§cError: invalid color, expected hex like §fff7c4d");
                        return;
                    }

                    if (WaypointStore.setColor(strings[1], color)) {
                        ChatUtil.addChatMessage("§aWaypoint color updated: §f" + strings[1]);
                    } else {
                        ChatUtil.addChatMessage("§cWaypoint not found: §f" + strings[1]);
                    }

                    return;
                }
                case "delete", "remove", "del" -> {
                    if (strings.length < 2) {
                        ChatUtil.addChatMessage("§7Usage: §f.way delete <name>");
                        return;
                    }

                    if (WaypointStore.remove(strings[1])) {
                        ChatUtil.addChatMessage("§aWaypoint removed: §f" + strings[1]);
                    } else {
                        ChatUtil.addChatMessage("§cWaypoint not found: §f" + strings[1]);
                    }

                    return;
                }
            }

            this.printUsage();
        }
    }

    @Override
    public List<String> getSuggestions(String text) {
        String toLowerCase = text.toLowerCase();
        if (!toLowerCase.startsWith("delete ") && !toLowerCase.startsWith("del ") && !toLowerCase.startsWith("remove ")) {
            return Stream.of("add", "color", "delete", "clear", "list").filter(text2 -> text2.startsWith(toLowerCase)).toList();
        } else {
            String text3 = toLowerCase.substring(0, toLowerCase.indexOf(32));
            String text4 = toLowerCase.substring(text3.length() + 1);
            return WaypointStore.names()
                .stream()
                .filter(text5 -> text5.toLowerCase().startsWith(text4))
                .map(text6 -> text3 + " " + text6)
                .toList();
        }
    }

    private void printUsage() {
        ChatUtil.addChatMessage(
            "§7.way §fadd §7<name> [x y z] §8| §7.way §fcolor §7<name> <hex> §8| §7.way §fdelete §7<name> §8| §7.way §fclear §8| §7.way §flist"
        );
    }
}
