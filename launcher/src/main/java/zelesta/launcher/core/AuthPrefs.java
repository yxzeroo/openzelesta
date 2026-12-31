package zelesta.launcher.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class AuthPrefs {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public String lastLogin = "";
    public boolean rememberMe = true;

    public static AuthPrefs load(String username) {
        try {
            Path loginPrefsFile = Dirs.loginPrefsFile(username);
            if (Files.exists(loginPrefsFile)) {
                AuthPrefs prefs = GSON.fromJson(Files.readString(loginPrefsFile, StandardCharsets.UTF_8), AuthPrefs.class);
                if (prefs != null) {
                    return prefs.normalize();
                }
            }
        } catch (Exception ignored) {
        }

        return new AuthPrefs();
    }

    private AuthPrefs normalize() {
        if (this.lastLogin == null) {
            this.lastLogin = "";
        }

        return this;
    }

    public void save(String text) {
        try {
            Path loginPrefsFile = Dirs.loginPrefsFile(text);
            Files.createDirectories(loginPrefsFile.getParent());
            Files.writeString(loginPrefsFile, GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }
}
