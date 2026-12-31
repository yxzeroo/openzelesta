package zelesta.topka.features.command.impl;

import java.util.List;
import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.engine.Client;
import zelesta.topka.features.command.Command;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.math.ChatUtil;

@Environment(EnvType.CLIENT)
public class BpsCommand extends Command implements IMinecraft {
    private static final int MAX_SECONDS = 3600;
    private static final int TICKS_PER_SECOND = 20;
    private int delayTicks;
    private int remainingTicks;
    private int seconds;
    private double totalDistance;
    private double peakSpeed;
    private double lastX;
    private double lastZ;
    private boolean measuring;

    public BpsCommand() {
        super("bps", ".bps <seconds> [delay]", "Measures your movement speed in blocks per second");
        Client.eventHandler().subscribe(this);
    }

    @Override
    public void execute(String[] strings) {
        if (mc.player != null && mc.world != null) {
            if (strings.length >= 1 && strings.length <= 2) {
                int i = 0;

                int seconds;
                try {
                    seconds = Integer.parseInt(strings[0]);
                    if (strings.length == 2) {
                        i = Integer.parseInt(strings[1]);
                    }
                } catch (NumberFormatException exception) {
                    ChatUtil.addChatMessage("§cError: invalid number");
                    return;
                }

                if (seconds >= 1 && seconds <= 3600 && i >= 0 && i <= 3600) {
                    this.reset();
                    this.delayTicks = i * 20;
                    this.remainingTicks = seconds * 20;
                    this.seconds = seconds;
                    this.measuring = this.delayTicks == 0;
                    if (this.measuring) {
                        this.storePosition();
                        ChatUtil.addChatMessage("§aBps §7→ §fmeasuring for " + seconds + "s§7, walk around");
                    } else {
                        ChatUtil.addChatMessage("§aBps §7→ §fstarts in " + i + "s§7, measuring for §f" + seconds + "s");
                    }
                } else {
                    ChatUtil.addChatMessage("§cError: seconds must be 1-3600§7, §cdelay 0-3600");
                }
            } else {
                ChatUtil.addChatMessage("§7Usage: §f.bps <seconds> [delay]");
            }
        } else {
            ChatUtil.addChatMessage("§cYou must be in a world");
        }
    }

    @Override
    public List<String> getSuggestions(String text) {
        return List.of("5", "10", "5 3", "10 3").stream().filter(text2 -> text2.startsWith(text.toLowerCase())).toList();
    }

    @EventHandler
    public void onEvent(EventUpdate event) {
        if (this.delayTicks > 0) {
            if (--this.delayTicks == 0) {
                this.measuring = true;
                this.storePosition();
                ChatUtil.addChatMessage("§aBps §7→ §fmeasuring...");
            }
        } else if (this.measuring) {
            if (mc.player != null && mc.world != null) {
                double d = mc.player.getX() - this.lastX;
                double d2 = mc.player.getZ() - this.lastZ;
                this.storePosition();
                double peakSpeed = Math.sqrt(d * d + d2 * d2) * 20.0;
                this.totalDistance = this.totalDistance + Math.sqrt(d * d + d2 * d2);
                if (peakSpeed > this.peakSpeed) {
                    this.peakSpeed = peakSpeed;
                }

                if (--this.remainingTicks <= 0) {
                    this.printReport();
                }
            } else {
                this.reset();
                ChatUtil.addChatMessage("§cBps cancelled §7(left the world)");
            }
        }
    }

    @EventHandler
    public void onEvent(WorldLoadEvent event) {
        if (this.measuring || this.delayTicks > 0) {
            this.reset();
            ChatUtil.addChatMessage("§cBps cancelled §7(world changed)");
        }
    }

    private void printReport() {
        double d = this.totalDistance / this.seconds;
        String text = String.format(
            Locale.ROOT,
            "§aBps §7→ §favg §a%.2f bps§7, peak §f%.2f bps§7, §f%.1f blocks §7in §f%ds",
            d,
            this.peakSpeed,
            this.totalDistance,
            this.seconds
        );
        this.reset();
        ChatUtil.addChatMessage(text);
    }

    private void reset() {
        this.delayTicks = 0;
        this.remainingTicks = 0;
        this.seconds = 0;
        this.totalDistance = 0.0;
        this.peakSpeed = 0.0;
        this.measuring = false;
    }

    private void storePosition() {
        this.lastX = mc.player.getX();
        this.lastZ = mc.player.getZ();
    }
}
