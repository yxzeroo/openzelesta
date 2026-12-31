package zelesta.launcher.core;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.regex.Pattern;

public final class Nickname {
    private static final Pattern NICKNAME_PATTERN = Pattern.compile("^[A-Za-z0-9_]{3,16}$");

    private Nickname() {
    }

    public static boolean isValid(String text) {
        return text != null && NICKNAME_PATTERN.matcher(text).matches();
    }

    public static String offlineUuid(String text) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + text).getBytes(StandardCharsets.UTF_8)).toString().replace("-", "");
    }
}
