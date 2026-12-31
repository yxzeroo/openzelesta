package zelesta.launcher.core;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class Configs {
    public static final Path DIR = Dirs.CONFIGS.resolve("configs");
    public static final String EXTENSION = ".txt";
    public static final String DEFAULT = "Default";
    public static final int MAX_BYTES = 262144;
    public static final int MAX_NAME = 40;
    private static final Pattern NAME_PATTERN = Pattern.compile("[A-Za-z0-9 _.()-]+");
    private static final Pattern RESERVED_NAME_PATTERN = Pattern.compile("(?i)(con|prn|aux|nul|com\\d|lpt\\d|autosave)");

    private Configs() {
    }

    public static List<ConfigEntry> list(Path path) throws IOException {
        List<ConfigEntry> configEntries = new ArrayList<>();
        if (!Files.isDirectory(path)) {
            return configEntries;
        } else {
            try (DirectoryStream<Path> directoryStream = Files.newDirectoryStream(path, "*.txt")) {
                for (Path file : directoryStream) {
                    if (Files.isRegularFile(file)) {
                        String toString = file.getFileName().toString();
                        String name = toString.substring(0, toString.length() - EXTENSION.length());
                        configEntries.add(
                            new ConfigEntry(
                                name, file, Files.size(file), Files.getLastModifiedTime(file).toInstant(), isBuiltIn(name)
                            )
                        );
                    }
                }
            }

            configEntries.sort(
                Comparator.comparing(ConfigEntry::builtIn)
                    .reversed()
                    .thenComparing(ConfigEntry::modified, Comparator.reverseOrder())
                    .thenComparing(ConfigEntry::name, String.CASE_INSENSITIVE_ORDER)
            );
            return configEntries;
        }
    }

    public static boolean isBuiltIn(String text) {
        return DEFAULT.equalsIgnoreCase(text);
    }

    public static String cleanName(String text) {
        if (text == null) {
            throw new IllegalArgumentException("Config name is empty.");
        } else {
            String text2 = text.strip();
            if (text2.toLowerCase(Locale.ROOT).endsWith(EXTENSION)) {
                text2 = text2.substring(0, text2.length() - EXTENSION.length()).strip();
            }

            if (text2.isEmpty()) {
                throw new IllegalArgumentException("Config name is empty.");
            } else if (text2.length() > 40) {
                throw new IllegalArgumentException("Config name is longer than 40 characters.");
            } else if (!NAME_PATTERN.matcher(text2).matches() || text2.startsWith(".") || text2.endsWith(".")) {
                throw new IllegalArgumentException("Use only letters, digits, spaces and _ - . ( ) in the config name.");
            } else if (RESERVED_NAME_PATTERN.matcher(text2).matches()) {
                throw new IllegalArgumentException("'" + text2 + "' is a reserved name.");
            } else if (isBuiltIn(text2)) {
                throw new IllegalArgumentException("'Default' is managed by the client and cannot be replaced.");
            } else {
                return text2;
            }
        }
    }

    public static String validate(byte[] bytes) {
        if (bytes.length == 0) {
            throw new IllegalArgumentException("The config is empty.");
        } else if (bytes.length > MAX_BYTES) {
            throw new IllegalArgumentException("The config is larger than 256 KB.");
        } else {
            String text;
            try {
                text = StandardCharsets.UTF_8
                    .newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
            } catch (CharacterCodingException exception) {
                throw new IllegalArgumentException("The config is not UTF-8 text.");
            }

            if (text.startsWith("\ufeff")) {
                text = text.substring(1);
            }

            String[] strings = text.split("\r\n|\r|\n", -1);
            int i = 0;

            for (int j = 0; j < strings.length; j++) {
                String text2 = strings[j].strip();
                if (!text2.isEmpty() && !text2.startsWith("#")) {
                    if (text2.indexOf(0) >= 0) {
                        throw new IllegalArgumentException("Line " + (j + 1) + " contains binary data.");
                    }

                    int i3 = text2.indexOf(61);
                    if (i3 <= 0 || text2.substring(0, i3).isBlank()) {
                        throw new IllegalArgumentException("Line " + (j + 1) + " is not a setting (expected 'Name = value').");
                    }

                    i++;
                }
            }

            if (i == 0) {
                throw new IllegalArgumentException("The config has no settings.");
            } else {
                String text3 = String.join("\n", strings);
                return text3.endsWith("\n") ? text3 : text3 + "\n";
            }
        }
    }

    public static String read(Path path) throws IOException {
        return Files.readString(path, StandardCharsets.UTF_8);
    }

    public static Path save(Path path, String text, byte[] bytes, boolean flag) throws IOException {
        String name = cleanName(text);
        String validate2 = validate(bytes);
        Files.createDirectories(path);
        Path path2 = flag ? path.resolve(name + EXTENSION) : free(path, name);
        Path tempFile = Files.createTempFile(path, ".import-", ".tmp");

        try {
            Files.writeString(tempFile, validate2, StandardCharsets.UTF_8);
            Files.move(tempFile, path2, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(tempFile);
        }

        return path2;
    }

    public static Path importFile(Path path, Path path2) throws IOException {
        if (Files.size(path2) > 262144L) {
            throw new IllegalArgumentException("The config is larger than 256 KB.");
        } else {
            return save(path, path2.getFileName().toString(), Files.readAllBytes(path2), false);
        }
    }

    public static void delete(ConfigEntry configEntry) throws IOException {
        if (configEntry.builtIn()) {
            throw new IllegalArgumentException("'Default' is managed by the client and cannot be deleted.");
        } else {
            Files.deleteIfExists(configEntry.file());
        }
    }

    static Path free(Path path, String text) {
        Path path2 = path.resolve(text + EXTENSION);

        for (int i = 2; Files.exists(path2); i++) {
            String text2 = " (" + i + ")";
            String text3 = text.length() + text2.length() > 40 ? text.substring(0, 40 - text2.length()).strip() : text;
            path2 = path.resolve(text3 + text2 + EXTENSION);
        }

        return path2;
    }

    public record ConfigEntry(String name, Path file, long size, Instant modified, boolean builtIn) {
    }
}
