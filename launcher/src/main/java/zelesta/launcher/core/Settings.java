package zelesta.launcher.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;

public final class Settings {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final int MIN_RAM = 2048;
    public static final int MAX_RAM = 16384;
    public String language = Locale.getDefault().getLanguage().equals("pl") ? "pl" : "en";
    public int ramMb = 4096;
    public String nickname = "Player";
    public String channel = "STABLE";
    public boolean closeOnLaunch = false;
    public boolean jvmOptimization = true;
    public boolean autoCleanLogs = true;
    public String customJvmArgs = "";
    public int resolutionWidth = 1920;
    public int resolutionHeight = 1080;
    public boolean fullscreen = false;

    public static Settings load() {
        try {
            if (Files.exists(Dirs.SETTINGS)) {
                Settings settings = GSON.fromJson(Files.readString(Dirs.SETTINGS, StandardCharsets.UTF_8), Settings.class);
                if (settings != null) {
                    return settings.sanitize();
                }
            }
        } catch (Exception ignored) {
        }

        return new Settings();
    }

    private Settings sanitize() {
        if (!"pl".equals(this.language)) {
            this.language = "en";
        }

        this.ramMb = Math.clamp((long)this.ramMb, MIN_RAM, MAX_RAM);
        if (!"BETA".equals(this.channel)) {
            this.channel = "STABLE";
        }

        if (this.nickname == null || !Nickname.isValid(this.nickname)) {
            this.nickname = "Player";
        }

        if (this.customJvmArgs == null) {
            this.customJvmArgs = "";
        }

        if (this.resolutionWidth <= 0) {
            this.resolutionWidth = 1920;
        }

        if (this.resolutionHeight <= 0) {
            this.resolutionHeight = 1080;
        }

        return this;
    }

    public void save() {
        try {
            Files.writeString(Dirs.SETTINGS, GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }
}
