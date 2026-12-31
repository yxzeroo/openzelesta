package zelesta.topka.other.utils.roles;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Formatting;
import org.jspecify.annotations.Nullable;

@Environment(EnvType.CLIENT)
public final class TpaReplies {
    private static final int CASE_INSENSITIVE = 2;
    private static final Pattern SENT = Pattern.compile(
        "^(?:you sent ([a-z0-9_]{3,16}) an? (?:tpahere|tpa|teleport(?: here)? request)|(?:teleport )?request sent to ([a-z0-9_]{3,16}))\\.?$",
        2
    );
    private static final Pattern DISABLED = Pattern.compile(
        "^(?:user disabled tpa(?:here)? requests|[a-z0-9_]{3,16} has teleportation disabled|this (?:user|player) is not accepting (?:teleport |tpa |tpahere )?requests)\\.?$",
        2
    );
    private static final Pattern NOT_ONLINE = Pattern.compile("^(?:this (?:user|player) is not online|(?:error: )?player not found)\\.?$", 2);
    private static final Pattern UNSAFE = Pattern.compile("^you cannot tpa(?:here)? because .{1,60}$", 2);
    private static final Pattern COOLDOWN = Pattern.compile("^you cannot do this right now, on cooldown\\.?$", 2);
    private static final Pattern WAIT = Pattern.compile(
        "^you need to wait another ([0-9]+(?:\\.[0-9]+)?) seconds? to execute a command\\.?$", 2
    );

    private TpaReplies() {
    }

    public static Entry read(String string) {
        String text = Formatting.strip(string);
        if (text == null) {
            return null;
        } else {
            text = text.strip();
            if (text.length() > 120) {
                return null;
            } else {
                Matcher matcher = SENT.matcher(text);
                if (matcher.find()) {
                    return new Entry(Answer.SENT, matcher.group(1) != null ? matcher.group(1) : matcher.group(2), 0.0);
                } else {
                    matcher = WAIT.matcher(text);
                    if (matcher.find()) {
                        return new Entry(Answer.WAIT, null, Double.parseDouble(matcher.group(1)));
                    } else if (DISABLED.matcher(text).find()) {
                        return new Entry(Answer.OFF, null, 0.0);
                    } else if (NOT_ONLINE.matcher(text).find()) {
                        return new Entry(Answer.OFFLINE, null, 0.0);
                    } else if (UNSAFE.matcher(text).find()) {
                        return new Entry(Answer.UNSAFE, null, 0.0);
                    } else {
                        return COOLDOWN.matcher(text).find() ? new Entry(Answer.COOLDOWN, null, 0.0) : null;
                    }
                }
            }
        }
    }

    public static String key(String text) {
        return text.toLowerCase(Locale.ROOT);
    }

    @Environment(EnvType.CLIENT)
    public record Entry(Answer kind, @Nullable String name, double seconds) {
    }

    @Environment(EnvType.CLIENT)
    public static enum Answer {
        SENT,
        OFF,
        OFFLINE,
        UNSAFE,
        COOLDOWN,
        WAIT;
    }
}
