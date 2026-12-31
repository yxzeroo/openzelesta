package zelesta.topka.features.module.impl.utils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.common.CommonPingS2CPacket;
import net.minecraft.network.packet.s2c.play.GameJoinS2CPacket;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerListHeaderS2CPacket;
import net.minecraft.network.packet.s2c.play.ProfilelessChatMessageS2CPacket;
import net.minecraft.text.Text;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventPacket.Type;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.math.ChatUtil;

@ModuleInfo(
    name = "Anticheat Detect",
    desc = "Detects server AC",
    category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class AnticheatDetect extends Module {
    private static final String[][] KEYWORDS = new String[][]{
        {"grim", "Grim"},
        {"vulcan", "Vulcan"},
        {"matrix", "Matrix"},
        {"intave", "Intave"},
        {"polar", "Polar"},
        {"verus", "Verus"},
        {"karhu", "Karhu"},
        {"spartan", "Spartan"},
        {"themis", "Themis"},
        {"grizzly", "Grizzly"},
        {"negativity", "Negativity"},
        {"nocheatplus", "NoCheatPlus"},
        {"ncp", "NoCheatPlus"},
        {"aac", "AAC"}
    };
    public final SliderSetting samples = new SliderSetting(this, "Samples", 8.0F, 5.0F, 16.0F, 1.0F);
    public final BooleanSetting brand = new BooleanSetting(this, "Brand", true);
    public final BooleanSetting textHints = new BooleanSetting(this, "Text Hints", true);
    private final Object lock = new Object();
    private final List<Integer> firstPings = new ArrayList<>();
    private final List<Integer> recentPings = new ArrayList<>();
    private volatile String pendingHint;
    private int pingCount;
    private boolean newPings;
    private boolean brandChecked;
    private int bestConfidence;

    @Override
    public void onEnable() {
        super.onEnable();
        this.resetDetection();
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (event.getType() != Type.RECEIVE) {
            return;
        }

        if (event.getPacket() instanceof GameJoinS2CPacket) {
            this.resetDetection();
        } else if (event.getPacket() instanceof CommonPingS2CPacket commonPingS2CPacket) {
            int i = Math.round(this.samples.getValue());
            Object lock = this.lock;
            synchronized (lock) {
                if (this.firstPings.size() < i) {
                    List<Integer> firstPings = this.firstPings;
                    int parameter = commonPingS2CPacket.getParameter();
                    Integer i2 = parameter;
                    firstPings.add(i2);
                }

                List<Integer> recentPings = this.recentPings;
                int parameter2 = commonPingS2CPacket.getParameter();
                Integer i3 = parameter2;
                recentPings.add(i3);

                while (this.recentPings.size() > i) {
                    List<Integer> recentPings2 = this.recentPings;
                    recentPings2.remove(0);
                }

                this.pingCount++;
                this.newPings = true;
            }
        } else if (this.textHints.getValue()) {
            Packet packet = event.getPacket();
            Text content;
            if (packet instanceof GameMessageS2CPacket) {
                content = ((GameMessageS2CPacket)packet).content();
            } else {
                Packet packet2 = event.getPacket();
                if (!(packet2 instanceof ProfilelessChatMessageS2CPacket)) {
                    if (event.getPacket() instanceof PlayerListHeaderS2CPacket playerListHeaderS2CPacket) {
                        this.scanText(playerListHeaderS2CPacket.header());
                        this.scanText(playerListHeaderS2CPacket.footer());
                    }

                    return;
                }

                content = ((ProfilelessChatMessageS2CPacket)packet2).message();
            }

            this.scanText(content);
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player == null || mc.getNetworkHandler() == null) {
            return;
        }

        if (this.brand.getValue() && !this.brandChecked && mc.getNetworkHandler().getBrand() != null) {
            this.brandChecked = true;
            String string = matchAnticheat(mc.getNetworkHandler().getBrand());
            if (string != null) {
                this.report(string, 90);
            }
        }

        String pendingHint = this.pendingHint;
        if (pendingHint != null) {
            this.pendingHint = null;
            this.report(pendingHint, 60);
        }

        Object lock = this.lock;
        int[] intArray;
        int[] intArray2;
        int pingCount;
        synchronized (lock) {
            if (!this.newPings) {
                return;
            }

            this.newPings = false;
            List<Integer> firstPings = this.firstPings;
            intArray = toIntArray(firstPings);
            List<Integer> recentPings = this.recentPings;
            intArray2 = toIntArray(recentPings);
            pingCount = this.pingCount;
        }

        this.reportGuess(AnticheatClassifier.buildAnticheatGuess(intArray));
        this.reportGuess(AnticheatClassifier.buildAnticheatGuess(intArray2));
        if (pingCount >= 40 && this.bestConfidence == 0) {
            this.report("Custom", 50);
        }
    }

    private void resetDetection() {
        Object lock = this.lock;
        synchronized (lock) {
            this.firstPings.clear();
            this.recentPings.clear();
            this.pingCount = 0;
            this.newPings = false;
        }

        this.pendingHint = null;
        this.brandChecked = false;
        this.bestConfidence = 0;
    }

    private static int[] toIntArray(List<Integer> list3) {
        return list3.stream().mapToInt(Integer::intValue).toArray();
    }

    private void scanText(Text text2) {
        if (text2 != null) {
            String string = matchAnticheat(text2.getString());
            if (string != null) {
                this.pendingHint = string;
            }
        }
    }

    private static String matchAnticheat(String text2) {
        String text3 = text2.toLowerCase(Locale.ROOT);
        String[][] strings = KEYWORDS;
        int length = strings.length;
        int i = 0;

        while (i < length) {
            String[] strings2 = strings[i];
            String text4 = strings2[0];
            if (!Pattern.compile("\\b" + text4 + "\\b").matcher(text3).find()) {
                i++;
                continue;
            }

            return strings2[1];
        }

        return null;
    }

    private void reportGuess(AnticheatGuess entry) {
        if (entry != null) {
            this.report(entry.name(), entry.confidence());
        }
    }

    private void report(String text2, int bestConfidence) {
        if (bestConfidence > this.bestConfidence) {
            this.bestConfidence = bestConfidence;
            ChatUtil.addChatMessage("Anticheat detected: " + text2 + " (" + bestConfidence + "%)");
        }
    }

    @Environment(EnvType.CLIENT)
    public record AnticheatGuess(String name, int confidence) {
    }

    @Environment(EnvType.CLIENT)
    public static final class AnticheatClassifier {
        private AnticheatClassifier() {
        }

        public static AnticheatGuess buildAnticheatGuess(int[] ints) {
        if (ints.length < 5) {
            return null;
        }

        int i = ints[0];
        int[] ints2 = new int[ints.length - 1];

        for (int j = 1; j < ints.length; j++) {
            int i2 = ints[j];
            int i3 = j - 1;
            ints2[i3] = i2 - ints[i3];
        }

        if (allEqualFrom(ints2, 0, 1)) {
            if (i == 1) {
                return new AnticheatGuess("AntiGamingChair", 85);
            }

            if (i == -32768) {
                return new AnticheatGuess("Intave", 85);
            }

            if (inRange(i, -23772, -23762)) {
                return new AnticheatGuess("Vulcan", 88);
            }

            if (inRange(i, 95, 105) || inRange(i, -20005, -19995)) {
                return new AnticheatGuess("Matrix", 82);
            }

            if (inRange(i, -32773, -32762)) {
                return new AnticheatGuess("Grizzly", 80);
            }

            return new AnticheatGuess("Verus / Custom", 55);
        }

        if (allEqualFrom(ints2, 0, -1)) {
            if (inRange(i, -5, 0)) {
                return new AnticheatGuess("Grim", 88);
            }

            if (inRange(i, -3000, -2995)) {
                return new AnticheatGuess("Karhu", 82);
            }

            if (inRange(i, -8287, -8280)) {
                return new AnticheatGuess("Errata", 80);
            }

            return i >= -3000 ? new AnticheatGuess("Polar / Custom", 55) : new AnticheatGuess("Intave", 75);
        }

        if (i == -32767 && inRange(ints[1], -3000, -2995) && allEqualFrom(ints2, 1, -1)) {
            return new AnticheatGuess("Karhu", 88);
        }

        if (i == -30767 && ints[1] == -30766 && ints[2] == -25767 && allEqualFrom(ints2, 3, 1)) {
            return new AnticheatGuess("Vulcan / Negativity", 88);
        }

        if (ints[0] == ints[1] && allEqualFrom(ints2, 2, 1)) {
            return new AnticheatGuess("Verus", 82);
        }

        if (ints2[0] >= 100 && allEqualFrom(ints2, 1, -1)) {
            return new AnticheatGuess("Grim / Polar", 75);
        }

        if (i >= -3000) {
            return null;
        }

        int length = ints.length;

        for (int k = 0; k < length; k++) {
            if (ints[k] == 0) {
                return new AnticheatGuess("Intave", 70);
            }
        }

        return null;
    }

        private static boolean allEqualFrom(int[] ints, int i, int i2) {
        if (i >= ints.length) {
            return false;
        }

        for (int j = i; j < ints.length; j++) {
            if (ints[j] != i2) {
                return false;
            }
        }

        return true;
    }

        private static boolean inRange(int i, int i2, int i3) {
        return i >= i2 && i <= i3;
    }
    }
}
