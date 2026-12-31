package zelesta.topka.features.command.impl;

import java.util.List;
import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.command.Command;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.math.ChatUtil;

@Environment(EnvType.CLIENT)
public class VClipCommand extends Command implements IMinecraft {
    private static final double MAX_CLIP_DISTANCE = 20.0;

    public VClipCommand() {
        super("vclip", ".vclip <up|down> <blocks>", "Teleports you vertically");
    }

    @Override
    public void execute(String[] strings) {
        if (mc.player != null && mc.world != null) {
            String text = null;
            String text2;
            if (strings.length == 2 && isDirection(strings[0])) {
                text = strings[0].toLowerCase(Locale.ROOT);
                text2 = strings[1];
            } else {
                if (strings.length != 1 || isDirection(strings[0])) {
                    ChatUtil.addChatMessage("§7Usage: §f.vclip <up|down> <blocks>");
                    return;
                }

                text2 = strings[0];
            }

            double d;
            try {
                d = Double.parseDouble(text2);
            } catch (NumberFormatException exception) {
                ChatUtil.addChatMessage("§cError: invalid distance");
                return;
            }

            if (text != null) {
                d = "up".equals(text) ? Math.abs(d) : -Math.abs(d);
            }

            if (d == 0.0) {
                ChatUtil.addChatMessage("§cError: distance cannot be zero");
            } else {
                d = Math.clamp(d, -20.0, MAX_CLIP_DISTANCE);
                mc.player.setPosition(mc.player.getX(), mc.player.getY() + d, mc.player.getZ());
                mc.player.setVelocity(Vec3d.ZERO);
                mc.player.fallDistance = 0.0;
                ChatUtil.addChatMessage(
                    String.format(Locale.ROOT, "§aVClip §7→ §f%.1f blocks %s", Math.abs(d), d > 0.0 ? "up" : "down")
                );
            }
        } else {
            ChatUtil.addChatMessage("§cYou must be in a world");
        }
    }

    @Override
    public List<String> getSuggestions(String text) {
        return List.of("up 3", "down 3", "up 10", "down 10").stream().filter(text2 -> text2.startsWith(text.toLowerCase())).toList();
    }

    private static boolean isDirection(String text) {
        return text.equalsIgnoreCase("up") || text.equalsIgnoreCase("down");
    }
}
