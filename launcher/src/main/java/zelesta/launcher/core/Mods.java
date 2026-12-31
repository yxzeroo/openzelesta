package zelesta.launcher.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javafx.scene.image.Image;

public final class Mods {
    private static final Map<String, Image> ICON_CACHE = new ConcurrentHashMap<>();
    private static final Map<Path, Boolean> PENDING_TOGGLES = new ConcurrentHashMap<>();
    private static final Set<Path> PENDING_REMOVALS = ConcurrentHashMap.newKeySet();

    private Mods() {
    }

    public static void queueToggle(Path path, boolean flag) {
        Path path2 = path.toAbsolutePath().normalize();
        if (flag == path.getFileName().toString().endsWith(".jar")) {
            PENDING_TOGGLES.remove(path2);
        } else {
            PENDING_TOGGLES.put(path2, flag);
        }
    }

    public static void queueDelete(Path path) {
        Path path2 = path.toAbsolutePath().normalize();
        PENDING_TOGGLES.remove(path2);
        PENDING_REMOVALS.add(path2);
    }

    public static boolean hasPending() {
        return !PENDING_TOGGLES.isEmpty() || !PENDING_REMOVALS.isEmpty();
    }

    public static boolean applyPending() {
        if (!hasPending()) {
            return false;
        } else {
            for (Path path : List.copyOf(PENDING_REMOVALS)) {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException exception) {
                    System.err.println("[Launcher] Queued mod delete failed: " + exception.getMessage());
                }

                PENDING_REMOVALS.remove(path);
            }

            for (Entry<Path, Boolean> entry : List.copyOf(PENDING_TOGGLES.entrySet())) {
                Path path2 = entry.getKey();
                PENDING_TOGGLES.remove(path2);
                if (Files.exists(path2) && entry.getValue() != path2.getFileName().toString().endsWith(".jar")) {
                    try {
                        toggle(path2);
                    } catch (IOException exception2) {
                        System.err.println("[Launcher] Queued mod switch failed: " + exception2.getMessage());
                    }
                }
            }

            return true;
        }
    }

    public static List<InstalledMod> listMods() {
        return listMods(Dirs.MODS);
    }

    public static List<InstalledMod> listMods(Path path) {
        List<InstalledMod> installedMods = new ArrayList<>();
        if (!Files.exists(path)) {
            try {
                Files.createDirectories(path);
            } catch (IOException exception) {
                return installedMods;
            }
        }

        try (DirectoryStream<Path> directoryStream = Files.newDirectoryStream(path)) {
            for (Path file : directoryStream) {
                String toString = file.getFileName().toString();
                if (!Files.isDirectory(file)
                    && (toString.endsWith(".jar") || toString.endsWith(".jar.disabled"))
                    && !toString.startsWith("~zls_")) {
                    boolean enabled = toString.endsWith(".jar");
                    long sizeBytes = 0L;

                    try {
                        sizeBytes = Files.size(file);
                    } catch (IOException ignored) {
                    }

                    ModMetadata modMetadata = readMetadata(file);
                    boolean managed = isProtectedMod(modMetadata.id, toString);
                    installedMods.add(new InstalledMod(file, modMetadata.id, modMetadata.name, modMetadata.version, modMetadata.description, modMetadata.icon, enabled, managed, sizeBytes));
                }
            }
        } catch (IOException ignored2) {
        }

        installedMods.sort(
            Comparator.comparing(InstalledMod::managed)
                .reversed()
                .thenComparing(InstalledMod::name, String.CASE_INSENSITIVE_ORDER)
        );
        return installedMods;
    }

    public static Path toggle(Path path) throws IOException {
        String toString = path.getFileName().toString();
        Path path2;
        if (toString.endsWith(".disabled")) {
            String text = toString.substring(0, toString.length() - ".disabled".length());
            path2 = path.resolveSibling(text);
            if (!Files.exists(path)) {
                Path path3 = path.resolveSibling(text);
                if (Files.exists(path3)) {
                    return path3;
                }
            }
        } else {
            path2 = path.resolveSibling(toString + ".disabled");
            if (!Files.exists(path)) {
                Path path4 = path.resolveSibling(toString + ".disabled");
                if (Files.exists(path4)) {
                    return path4;
                }
            }
        }

        Files.move(path, path2, StandardCopyOption.REPLACE_EXISTING);
        return path2;
    }

    public static boolean toggle(InstalledMod installedMod) throws IOException {
        Path path = toggle(installedMod.file());
        return !path.getFileName().toString().endsWith(".disabled");
    }

    public static Path install(File file) throws IOException {
        return install(file, Dirs.MODS);
    }

    public static Path install(File file, Path path) throws IOException {
        if (file.isFile() && file.getName().endsWith(".jar")) {
            Files.createDirectories(path);
            Path path2 = path.resolve(file.getName());
            Files.copy(file.toPath(), path2, StandardCopyOption.REPLACE_EXISTING);
            return path2;
        } else {
            throw new IllegalArgumentException("Only .jar files are supported");
        }
    }

    public static boolean delete(InstalledMod installedMod) throws IOException {
        return Files.deleteIfExists(installedMod.file());
    }

    private static boolean isProtectedMod(String text, String text2) {
        String toLowerCase = text2.toLowerCase();
        return "fabric-api".equalsIgnoreCase(text) || toLowerCase.contains("fabric-api")
            ? true
            : "sodium".equalsIgnoreCase(text) || toLowerCase.contains("sodium");
    }

    private static ModMetadata readMetadata(Path path) {
        String toString = path.getFileName().toString();
        String string = baseName(toString);
        String toLowerCase = string.toLowerCase();
        String name = string;
        String version = "";
        String description = "";
        Image icon = null;

        try (ZipFile zipFile = new ZipFile(path.toFile())) {
            ZipEntry entry = zipFile.getEntry("fabric.mod.json");
            if (entry != null) {
                try (InputStream inputStream = zipFile.getInputStream(entry)) {
                    String text = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
                    JsonObject json = JsonParser.parseString(text).getAsJsonObject();
                    if (json.has("id")) {
                        toLowerCase = json.get("id").getAsString();
                    }

                    if (json.has("name")) {
                        name = json.get("name").getAsString();
                    }

                    if (json.has("version")) {
                        version = json.get("version").getAsString();
                    }

                    if (json.has("description")) {
                        description = json.get("description").getAsString();
                    }

                    if (json.has("icon")) {
                        String icon2 = json.get("icon").getAsString();
                        String text3 = toLowerCase + ":" + icon2;
                        icon = ICON_CACHE.get(text3);
                        if (icon == null) {
                            ZipEntry entry2 = zipFile.getEntry(icon2);
                            if (entry2 != null) {
                                try (InputStream inputStream2 = zipFile.getInputStream(entry2)) {
                                    byte[] allBytes = inputStream2.readAllBytes();
                                    icon = new Image(new ByteArrayInputStream(allBytes), 48.0, 48.0, true, true);
                                    ICON_CACHE.put(text3, icon);
                                }
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }

        return new ModMetadata(toLowerCase, name, version, description, icon);
    }

    private static String baseName(String text) {
        String text2 = text;
        if (text.endsWith(".disabled")) {
            text2 = text.substring(0, text.length() - ".disabled".length());
        }

        if (text2.endsWith(".jar")) {
            text2 = text2.substring(0, text2.length() - ".jar".length());
        }

        return text2;
    }

    public record InstalledMod(
        Path file, String id, String name, String version, String description, Image icon, boolean enabled, boolean managed, long sizeBytes
    ) {
        public String formatSize() {
            if (this.sizeBytes < 1024L) {
                return this.sizeBytes + " B";
            } else {
                return this.sizeBytes < 1048576L
                    ? String.format("%.1f KB", this.sizeBytes / 1024.0)
                    : String.format("%.1f MB", this.sizeBytes / 1048576.0);
            }
        }
    }

    private record ModMetadata(String id, String name, String version, String description, Image icon) {
    }
}
