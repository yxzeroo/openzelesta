package zelesta.launcher.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class Dirs {
    public static final Path ROOT = Path.of(System.getProperty("user.home"), ".zelesta");
    public static final Path CONFIGS = ROOT.resolve("configs");
    public static final Path MODS = ROOT.resolve("mods");
    public static final Path GAME = ROOT.resolve("minecraft");
    public static final Path RUNTIME = ROOT.resolve("runtime");
    public static final Path MODULES = ROOT.resolve("modules");
    public static final Path LOGS = ROOT.resolve("logs");
    public static final Path AUTH = ROOT.resolve("auth");
    public static final Path SETTINGS = ROOT.resolve("launcher-settings.json");
    public static final Path BLOCKED = ROOT.resolve("installer-block.dat");
    public static final Path INSTANCE = ROOT.resolve("launcher-instance.dat");
    public static final Path INSTANCE_LOCK = ROOT.resolve("launcher.lock");

    private Dirs() {
    }

    public static void create() throws IOException {
        for (Path path : new Path[]{ROOT, CONFIGS, MODS, GAME, RUNTIME, MODULES, LOGS, AUTH}) {
            Files.createDirectories(path);
        }
    }

    public static Path authScopeDir(String text) {
        String text2 = text != null && !text.isBlank() ? text.replaceAll("[^A-Za-z0-9_-]", "_") : "unpackaged";
        return AUTH.resolve(text2);
    }

    public static Path sessionFile(String text) {
        return authScopeDir(text).resolve("auth-session.dat");
    }

    public static Path loginPrefsFile(String text) {
        return authScopeDir(text).resolve("login.json");
    }
}
