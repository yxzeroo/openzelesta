package zelesta.launcher.core;

import com.sun.jna.platform.win32.Crypt32Util;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class SessionStore {
    private SessionStore() {
    }

    public static void save(String text, String text2) {
        try {
            Path sessionFile = Dirs.sessionFile(text2);
            Files.createDirectories(sessionFile.getParent());
            byte[] cryptProtectData = Crypt32Util.cryptProtectData(text.getBytes(StandardCharsets.UTF_8));
            Files.write(sessionFile, cryptProtectData);
        } catch (Exception ignored) {
        }
    }

    public static String load(String text) {
        try {
            Path sessionFile = Dirs.sessionFile(text);
            return !Files.exists(sessionFile)
                ? null
                : new String(Crypt32Util.cryptUnprotectData(Files.readAllBytes(sessionFile)), StandardCharsets.UTF_8);
        } catch (Exception exception) {
            delete(text);
            return null;
        }
    }

    public static void delete(String text) {
        try {
            Files.deleteIfExists(Dirs.sessionFile(text));
        } catch (Exception ignored) {
        }
    }
}
