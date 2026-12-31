package zelesta.launcher.ui;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import zelesta.launcher.core.Dirs;

final class IntroPrefs {
    private static final Path PREFS_PATH = Dirs.CONFIGS.resolve("intro.properties");

    private IntroPrefs() {
    }

    static boolean enabled() {
        if (!Files.isRegularFile(PREFS_PATH)) {
            return true;
        } else {
            Properties properties = new Properties();

            try (InputStream inputStream = Files.newInputStream(PREFS_PATH)) {
                properties.load(inputStream);
            } catch (IOException exception) {
                System.err.println("[Launcher] intro.properties unreadable: " + exception.getMessage());
                return true;
            }

            return !"false".equals(properties.getProperty("enabled"));
        }
    }

    static void setEnabled(boolean enabled) {
        Properties properties = new Properties();
        properties.setProperty("enabled", Boolean.toString(enabled));

        try {
            Files.createDirectories(PREFS_PATH.getParent());

            try (OutputStream outputStream = Files.newOutputStream(PREFS_PATH)) {
                properties.store(outputStream, "Zelesta game intro");
            }
        } catch (IOException exception) {
            System.err.println("[Launcher] intro.properties not saved: " + exception.getMessage());
        }
    }
}
