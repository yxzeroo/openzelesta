package zelesta.topka.features.module.impl.player.basefinder;

import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import zelesta.topka.other.utils.roles.CommandBudget;

@Environment(EnvType.CLIENT)
public final class BaseHome {
    private static final Pattern SUCCESS_PATTERN = Pattern.compile(
        "(home|location|spot).{0,30}\\b(set|saved|created|updated)\\b|\\bset\\b.{0,20}\\bhome\\b|(has been|was) (set|saved|created)"
    );
    private static final Pattern REFUSAL_PATTERN = Pattern.compile(
        "\\b(limit|maximum|max)\\b|too many|no permission|not allowed|cannot|can't|can not|already (have|exists)"
    );
    private static final int REPLY_TIMEOUT_TICKS = 120;
    private static final int INT_40 = 40;
    private boolean working;
    private Home home = Home.NONE;
    private String id;
    private int ticks;
    private int sentTick;
    private boolean sent;
    private int timeouts;
    private String namePrefix = "home";
    private int nameRetries;

    public boolean working() {
        return this.working;
    }

    public Home home() {
        return this.home;
    }

    public String id() {
        return this.id;
    }

    public void begin(String namePrefix) {
        this.working = true;
        this.home = Home.NONE;
        this.sent = false;
        this.timeouts = 0;
        this.ticks = 0;
        this.namePrefix = namePrefix;
        this.nameRetries = 0;
        this.id = this.makeHomeId();
    }

    private String makeHomeId() {
        return this.namePrefix + Long.toString(System.currentTimeMillis() / 1000L, 36) + (this.nameRetries == 0 ? "" : Integer.toString(this.nameRetries));
    }

    public void stop() {
        this.working = false;
    }

    public void tick(MinecraftClient client, CommandBudget commandBudget, String text2) {
        if (this.working) {
            this.ticks++;
            if (this.sent) {
                if (this.ticks - this.sentTick > 120) {
                    if (++this.timeouts >= 2) {
                        this.home = Home.UNCONFIRMED;
                        this.working = false;
                    } else {
                        this.sent = false;
                    }
                }
            } else {
                if (client.currentScreen == null && commandBudget.send(client, (text2.startsWith("/") ? text2.substring(1) : text2) + " " + this.id)) {
                    this.sent = true;
                    this.sentTick = this.ticks;
                } else if (this.ticks > 120) {
                    this.home = Home.UNCONFIRMED;
                    this.working = false;
                }
            }
        }
    }

    public boolean heard(String text2) {
        if (this.working && this.sent) {
            String toLowerCase = text2.toLowerCase();
            if (SUCCESS_PATTERN.matcher(toLowerCase).find() && !REFUSAL_PATTERN.matcher(toLowerCase).find()) {
                this.home = Home.SET;
                this.working = false;
                return true;
            } else if (!toLowerCase.contains("already") || this.nameRetries >= 2 || !toLowerCase.contains("home") && !toLowerCase.contains("set")) {
                if (!REFUSAL_PATTERN.matcher(toLowerCase).find() || !toLowerCase.contains("home") && !toLowerCase.contains("set")) {
                    return false;
                } else {
                    this.home = Home.REFUSED;
                    this.working = false;
                    return true;
                }
            } else {
                this.nameRetries++;
                this.id = this.makeHomeId();
                this.sent = false;
                return true;
            }
        } else {
            return false;
        }
    }

    @Environment(EnvType.CLIENT)
    public static enum Home {
        NONE,
        SET,
        REFUSED,
        UNCONFIRMED;
    }
}
