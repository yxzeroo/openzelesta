package zelesta.topka.other.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;

@Environment(EnvType.CLIENT)
public final class ConfigMigrator {
    private static final Path LEGACY_DIR = Path.of("C:/kittydlc/data/client1_21_11");
    private static final Path OLD_CONFIG_DIR = FabricLoader.getInstance().getConfigDir().resolve("zelesta");
    private static final Path IMPORTED_MARKER = ZelestaPaths.ROOT.resolve(".imported");
    private static final Path PRESETS_REMOVED_MARKER = ZelestaPaths.ROOT.resolve(".presets-removed");
    private static final List<String> REMOVED_PRESETS = List.of("Legit", "Rage", "HvH", "Fun");

    private ConfigMigrator() {
    }

    public static void prepare() {
        try {
            Files.createDirectories(ZelestaPaths.ROOT);
            Files.createDirectories(ZelestaPaths.CONFIGS);
            Files.createDirectories(ZelestaPaths.MODULES);
            Files.createDirectories(ZelestaPaths.NEURO);
            if (!Files.exists(IMPORTED_MARKER)) {
                importLegacyData();
                Files.writeString(IMPORTED_MARKER, Long.toString(System.currentTimeMillis()));
            }

            if (!Files.exists(PRESETS_REMOVED_MARKER)) {
                archivePresets(ZelestaPaths.CONFIGS, ZelestaPaths.ROOT.resolve("legacy-presets"));
                Files.writeString(PRESETS_REMOVED_MARKER, Long.toString(System.currentTimeMillis()));
            }

            installDefaultBrain();
        } catch (IOException exception) {
            System.err.println("[zelesta] Config folder setup failed: " + exception);
        }
    }

    static void archivePresets(Path path, Path path2) throws IOException {
        for (String text : REMOVED_PRESETS) {
            Path path3 = path.resolve(text + ".txt");
            if (Files.exists(path3)) {
                Files.createDirectories(path2);
                int i = 0;

                while (true) {
                    String text2 = i == 0 ? "" : "-" + i;
                    Path path4 = path2.resolve(text + text2 + ".txt");

                    try {
                        Files.move(path3, path4);
                        break;
                    } catch (FileAlreadyExistsException exception) {
                        i++;
                    }
                }
            }
        }
    }

    private static void importLegacyData() throws IOException {
        if (Files.isDirectory(LEGACY_DIR)) {
            try (Stream<Path> stream = Files.list(LEGACY_DIR)) {
                for (Path path : stream.toList()) {
                    String toString = path.getFileName().toString();
                    copyMissing(path, ZelestaPaths.ROOT.resolve(toString.equals("config") ? "modules" : toString));
                }
            }
        }

        if (Files.isDirectory(OLD_CONFIG_DIR)) {
            copyMissing(OLD_CONFIG_DIR, ZelestaPaths.HUD);
        }
    }

    private static void copyMissing(Path path, Path path2) throws IOException {
        try (Stream<Path> stream = Files.walk(path)) {
            for (Path path3 : stream.toList()) {
                Path path4 = path2.resolve(path.relativize(path3).toString());
                if (Files.isDirectory(path3)) {
                    Files.createDirectories(path4);
                } else if (!Files.exists(path4)) {
                    Files.copy(path3, path4);
                }
            }
        }
    }

    private static void installDefaultBrain() throws IOException {
        Path path = ZelestaPaths.NEURO.resolve("brain.bin");
        if (!Files.exists(path)) {
            try (InputStream resourceAsStream = ConfigMigrator.class.getResourceAsStream("/assets/zelesta/defaults/neuro/brain.bin")) {
                if (resourceAsStream != null) {
                    Files.createDirectories(path.getParent());
                    Files.copy(resourceAsStream, path);
                }
            }
        }
    }
}
