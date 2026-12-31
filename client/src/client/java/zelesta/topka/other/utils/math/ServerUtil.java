package zelesta.topka.other.utils.math;

import lombok.Getter;
import lombok.experimental.UtilityClass;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.Team;
import net.minecraft.util.math.MathHelper;
import org.apache.commons.lang3.StringUtils;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.taskript.ScriptTimer;

@Environment(EnvType.CLIENT)
@UtilityClass
public class ServerUtil implements IMinecraft {
    private static final ScriptTimer PVP_TIMER = new ScriptTimer();
    public static String server = "Local   ";
    private static final int DEFAULT_TPS = 20;
    private static final float MAX_TPS = 100.0F;
    public static float TPS = 20.0F;
    public static long timestamp;
    @Getter
    public static int anarchy;
    @Getter
    public static boolean pvpEnd;

    public static void tick() {
        anarchy = readAnarchyNumber();
        server = detectServer();
        pvpEnd = inPvpEnd();
        if (inPvp()) {
            PVP_TIMER.reset();
        }
    }

    public static void reset() {
        TPS = 20.0F;
        timestamp = 0L;
    }

    public static void packet(EventPacket event) {
        switch (event.getPacket()) {
            case WorldTimeUpdateS2CPacket worldTimeUpdateS2CPacket:
                long nanoTime = System.nanoTime();
                if (timestamp == 0L) {
                    timestamp = nanoTime;
                    return;
                } else {
                    long l = nanoTime - timestamp;
                    timestamp = nanoTime;
                    if (l <= 0L) {
                        return;
                    } else {
                        float value = 2.0E10F / (float)l;
                        TPS = MathHelper.clamp(value, 0.0F, MAX_TPS);
                    }
                }
            default:
        }
    }

    public static boolean nullCheck() {
        return mc.player == null || mc.world == null;
    }

    private static String detectServer() {
        if (!nullCheck()
            && mc.getNetworkHandler() != null
            && mc.getNetworkHandler().getServerInfo() != null
            && mc.getNetworkHandler().getBrand() != null) {
            String toLowerCase = mc.getNetworkHandler().getServerInfo().address.toLowerCase();
            String brand = mc.getNetworkHandler().getBrand().toLowerCase();
            if (brand.contains("botfilter")) {
                return "FunTime";
            } else if (brand.contains("§6spooky§ccore")) {
                return "SpookyTime";
            } else if (brand.contains("holyworld") || brand.contains("vk.com/idwok")) {
                return "HolyWorld";
            } else {
                return toLowerCase.contains("reallyworld") ? "ReallyWorld" : toLowerCase;
            }
        } else {
            return "Vanilla";
        }
    }

    private static int readAnarchyNumber() {
        Scoreboard scoreboard = mc.world.getScoreboard();
        ScoreboardObjective objectiveForSlot = scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
        switch (server) {
            case "HolyWorld" -> {
                for (ScoreboardEntry scoreboardEntry : scoreboard.getScoreboardEntries(objectiveForSlot)) {
                    String string = Team.decorateName(scoreboard.getScoreHolderTeam(scoreboardEntry.owner()), scoreboardEntry.name()).getString();
                    if (!string.isEmpty()) {
                        String text = StringUtils.substringBetween(string, "#", " -◆-");
                        if (text != null && !text.isEmpty()) {
                            return Integer.parseInt(text.replace(" 1.20", ""));
                        }
                    }
                }
            }
            case "FunTime" -> {
                if (objectiveForSlot != null) {
                    String[] strings = objectiveForSlot.getDisplayName().getString().split("-");
                    if (strings.length > 1) {
                        return Integer.parseInt(strings[1]);
                    }
                }
            }
        }

        return -1;
    }

    public static boolean isPvp() {
        return !PVP_TIMER.finished(500.0);
    }

    private static boolean inPvp() {
        return mc.inGameHud
            .getBossBarHud()
            .bossBars
            .values()
            .stream()
            .map(clientBossBar -> clientBossBar.getName().getString().toLowerCase())
            .anyMatch(text -> text.contains("pvp") || text.contains("пвп"));
    }

    private static boolean inPvpEnd() {
        return mc.inGameHud
            .getBossBarHud()
            .bossBars
            .values()
            .stream()
            .map(clientBossBar -> clientBossBar.getName().getString().toLowerCase())
            .anyMatch(text -> (text.contains("pvp") || text.contains("пвп")) && (text.contains("0") || text.contains("1")));
    }

    public static String getWorldType() {
        return mc.world.getRegistryKey().getValue().getPath();
    }

    public static boolean isCopyTime() {
        return server.equals("SpookyTime");
    }

    public static boolean isFunTime() {
        return server.equals("FunTime");
    }

    public static boolean isReallyWorld() {
        return server.equals("ReallyWorld");
    }

    public static boolean isHolyWorld() {
        return server.equals("HolyWorld");
    }

    public static boolean isVanilla() {
        return server.equals("Vanilla");
    }
}
