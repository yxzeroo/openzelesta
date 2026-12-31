package zelesta.topka.features.module.impl.utils;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.OffsetDateTime;
import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import zelesta.hud.notify.Notifications;
import zelesta.topka.features.module.impl.render.waypoints.WaypointStore;
import zelesta.topka.other.config.ZelestaPaths;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.math.ChatUtil;

@Environment(EnvType.CLIENT)
public final class FindReporter implements IMinecraft {
    private FindReporter() {
    }

    public static boolean onDonut() {
        ServerInfo currentServerEntry = mc.getCurrentServerEntry();
        if (currentServerEntry == null) {
            return false;
        } else {
            String text = currentServerEntry.address.split(":", 2)[0].toLowerCase(Locale.ROOT);
            if (text.endsWith(".")) {
                text = text.substring(0, text.length() - 1);
            }

            return text.equals("donutsmp.net") || text.endsWith(".donutsmp.net");
        }
    }

    public static String coordinates(BlockPos pos) {
        return pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
    }

    public static void announce(String text, String text2, boolean flag) {
        ChatUtil.addChatMessage("[" + text + "] " + text2);
        if (flag) {
            Notifications.show(Notifications.Kind.INFO, text, text2);
        }
    }

    public static void saveWaypoint(String text, BlockPos vec, int color) {
        if (mc.world != null && vec != null) {
            String serverAddress2 = serverAddress();
            String toString = mc.world.getRegistryKey().getValue().toString();
            String text4 = (serverAddress2.isEmpty() ? "Local" : serverAddress2) + " / " + toString;
            WaypointStore.put(text + " @ " + coordinates(vec) + " (" + text4 + ")", Vec3d.ofCenter(vec), color, serverAddress2, toString);
            ChatUtil.addChatMessage("Waypoint saved at " + coordinates(vec));
        }
    }

    public static void log(String text, String text2) {
        if (mc.world != null) {
            Path logPath2 = logPath(text);

            try {
                Files.createDirectories(logPath2.getParent());
                Files.writeString(
                    logPath2, OffsetDateTime.now() + " [" + serverAddress() + "] [" + mc.world.getRegistryKey().getValue() + "] " + text2 + System.lineSeparator(), StandardOpenOption.CREATE, StandardOpenOption.APPEND
                );
            } catch (IOException exception) {
                System.err.println("[zelesta] Could not write " + text + ": " + exception.getMessage());
            }
        }
    }

    public static void openLog(String text) {
        Path logPath2 = logPath(text);
        if (Files.isRegularFile(logPath2)) {
            Util.getOperatingSystem().open(logPath2);
        } else {
            ChatUtil.addChatMessage("No findings logged in " + text + " yet.");
        }
    }

    private static Path logPath(String text) {
        return ZelestaPaths.MODULES.resolve("findings").resolve(text);
    }

    private static String serverAddress() {
        return mc.getCurrentServerEntry() == null ? "" : mc.getCurrentServerEntry().address;
    }
}
