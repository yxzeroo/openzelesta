package zelesta.launcher.core;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class LogSanitizer {
    private static final long MAX_LOG_BYTES = 16777216L;
    private static final Pattern OWN_STACK_FRAME = Pattern.compile("^\\s*at\\s+(?:[\\w$.]+/)?(?:zelesta|zls|minee|topka)\\b[^\\r\\n]*$", 2);
    private static final Pattern NESTED_STACK_FRAME = Pattern.compile("^\\s*at\\s+.*\\b(?:zelesta|zls)[./$_][^\\r\\n]*$", 2);
    private static final Pattern OWN_PACKAGE = Pattern.compile("\\b(?:zelesta|zls)(?:\\.[A-Za-z0-9_$]+)+", 2);
    private static final Pattern LEGACY_PACKAGE = Pattern.compile("\\b(?:minee|topka)(?:\\.[A-Za-z0-9_$]+)+", 2);
    private static final Pattern OWN_MOD_LIST_LINE = Pattern.compile(
        "^\\s*(?:\\|\\s*)?(?:[A-Za-z0-9_.\\-]*zelesta[A-Za-z0-9_.\\-]*)\\b[^\\r\\n]*$", 2
    );
    private static final Pattern OWN_JVM_PROPERTY = Pattern.compile("(?i)-D(?:zelesta|zls|fabric\\.addMods)[^\\s\"]*(?:=[^\\s\"]*)?");
    private static final Pattern OWN_ENV_ASSIGNMENT = Pattern.compile("(?i)\\b(?:ZLS_[A-Z_]+|ZELESTA_[A-Z_]+)\\s*[=:]\\s*[^\\s\"]+");
    private static final Pattern SECRET_ASSIGNMENT = Pattern.compile(
        "(?i)\\b(?:bearer|token|ticket|authorization|api[_-]?key|secret|password|passwd|session|cookie|signature)\\b\\s*[=:\"']?\\s*[A-Za-z0-9._~+/=\\-]{8,}"
    );
    private static final Pattern JWT = Pattern.compile("\\beyJ[A-Za-z0-9_\\-]{8,}\\.[A-Za-z0-9_\\-]{8,}(?:\\.[A-Za-z0-9_\\-]*)?");
    private static final Pattern LONG_TOKEN = Pattern.compile("\\b(?:[A-Fa-f0-9]{32,}|[A-Za-z0-9+/_\\-]{40,}={0,2})\\b");
    private static final Pattern URL_PATTERN = Pattern.compile("(?i)\\bhttps?://[^\\s\"'<>)]+");
    private static final Pattern PIPE_PATH = Pattern.compile("(?i)\\\\\\\\\\.\\\\pipe\\\\[^\\s\"']+");
    private static final Pattern IPV4_ADDRESS = Pattern.compile("\\b(?:\\d{1,3}\\.){3}\\d{1,3}(?::\\d{1,5})?\\b");
    private static final Pattern IPV6_ADDRESS = Pattern.compile("\\b(?:[A-Fa-f0-9]{1,4}:){4,7}[A-Fa-f0-9]{1,4}\\b");
    private static final Pattern UUID_PATTERN = Pattern.compile(
        "\\b[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\\b"
    );
    private static final Pattern EMAIL_ADDRESS = Pattern.compile("\\b[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}\\b");
    private static final Pattern MAC_ADDRESS = Pattern.compile("\\b(?:[0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}\\b");
    private static final Pattern USER_HOME = Pattern.compile("(?i)([A-Z]:[\\\\/]+Users[\\\\/]+)[^\\\\/\\s\"']+");
    private static final Pattern GAME_DIR_PATH = Pattern.compile("(?i)[A-Z]:[\\\\/][^\\s\"'<>|]*\\.zelesta[^\\s\"'<>|]*");
    private static final Pattern WINDOWS_PATH = Pattern.compile("(?i)\\b[A-Z]:[\\\\/](?:[^\\s\"'<>|\\\\/:]+[\\\\/])+[^\\s\"'<>|\\\\/:]*");
    private static final Pattern HOST_IDENTITY_LINE = Pattern.compile(
        "(?i)^(\\s*(?:user\\.name|user name|username|hostname|computer name|computername)\\s*[:=]\\s*).*$"
    );
    private static final Pattern LAUNCH_ARGUMENT_SECRET = Pattern.compile(
        "(?i)(--(?:accessToken|uuid|xuid|clientId|username|userProperties|session)\\s+)\\S+"
    );
    private static final Pattern HARDWARE_ID = Pattern.compile(
        "(?i)\\b(?:device[_ -]?id|hwid|machine[_ -]?guid|serial(?:[_ -]?number)?)\\b\\s*[:=]\\s*\\S+"
    );

    private LogSanitizer() {
    }

    public static String sanitize(String text) {
        if (text != null && !text.isEmpty()) {
            String property = System.getProperty("user.home", "");
            String name = System.getProperty("user.name", "");
            String[] strings = text.split("\\R", -1);
            StringBuilder builder = new StringBuilder(text.length());
            boolean flag = false;

            for (int i = 0; i < strings.length; i++) {
                String text2 = strings[i];
                if (!OWN_STACK_FRAME.matcher(text2).matches() && !NESTED_STACK_FRAME.matcher(text2).matches()) {
                    flag = false;
                    if (OWN_MOD_LIST_LINE.matcher(text2).matches()) {
                        builder.append("[redacted]").append('\n');
                    } else {
                        builder.append(cleanLine(text2, property, name));
                        if (i < strings.length - 1) {
                            builder.append('\n');
                        }
                    }
                } else {
                    if (!flag) {
                        builder.append("\tat [zelesta]").append('\n');
                    }

                    flag = true;
                }
            }

            return builder.toString();
        } else {
            return text;
        }
    }

    private static String cleanLine(String text, String text2, String text3) {
        Matcher matcher = HOST_IDENTITY_LINE.matcher(text);
        if (matcher.matches()) {
            return matcher.group(1) + "[redacted]";
        } else {
            String text5 = text;
            if (!text2.isEmpty()) {
                text5 = replaceIgnoreCase(text, text2, "~");
            }

            if (text3.length() > 2) {
                text5 = replaceIgnoreCase(text5, text3, "user");
            }

            text5 = GAME_DIR_PATH.matcher(text5).replaceAll("[game-dir]");
            text5 = USER_HOME.matcher(text5).replaceAll("$1user");
            text5 = OWN_JVM_PROPERTY.matcher(text5).replaceAll("-D[redacted]");
            text5 = OWN_ENV_ASSIGNMENT.matcher(text5).replaceAll("[redacted]");
            text5 = LAUNCH_ARGUMENT_SECRET.matcher(text5).replaceAll("$1[redacted]");
            text5 = HARDWARE_ID.matcher(text5).replaceAll("[redacted]");
            text5 = PIPE_PATH.matcher(text5).replaceAll("[redacted]");
            text5 = JWT.matcher(text5).replaceAll("[redacted]");
            text5 = SECRET_ASSIGNMENT.matcher(text5).replaceAll("[redacted]");
            text5 = URL_PATTERN.matcher(text5).replaceAll("[url]");
            text5 = EMAIL_ADDRESS.matcher(text5).replaceAll("[redacted]");
            text5 = MAC_ADDRESS.matcher(text5).replaceAll("[redacted]");
            text5 = UUID_PATTERN.matcher(text5).replaceAll("[redacted]");
            String text6 = text5;
            text5 = IPV4_ADDRESS.matcher(text6).replaceAll(matchResult -> followsVersionLabel(text6, matchResult.start()) ? matchResult.group() : "[ip]");
            text5 = IPV6_ADDRESS.matcher(text5).replaceAll("[ip]");
            text5 = OWN_PACKAGE.matcher(text5).replaceAll("[zelesta]");
            text5 = LEGACY_PACKAGE.matcher(text5).replaceAll("[zelesta]");
            text5 = LONG_TOKEN.matcher(text5).replaceAll("[redacted]");
            return WINDOWS_PATH.matcher(text5).replaceAll("[path]");
        }
    }

    private static boolean followsVersionLabel(String text, int i) {
        int i2 = Math.max(0, i - 24);
        String toLowerCase = text.substring(i2, i).toLowerCase();
        return toLowerCase.contains("version") || toLowerCase.contains("java") || toLowerCase.contains("jvm") || toLowerCase.contains("build");
    }

    private static String replaceIgnoreCase(String text, String text2, String text3) {
        return text2.isEmpty() ? text : Pattern.compile(Pattern.quote(text2), 2).matcher(text).replaceAll(Matcher.quoteReplacement(text3));
    }

    public static String gameErrors(String text) {
        List<String> texts = text.lines().filter(text2 -> text2.startsWith("[GameNative] ")).toList();
        if (texts.isEmpty()) {
            return "";
        } else {
            return "\n" + sanitize(String.join("\n", texts.subList(Math.max(0, texts.size() - 40), texts.size())));
        }
    }

    public static void sanitizeFile(Path path) throws IOException {
        if (Files.isRegularFile(path)) {
            if (Files.size(path) > MAX_LOG_BYTES) {
                Files.delete(path);
            } else {
                String toLowerCase = path.getFileName().toString().toLowerCase();
                if (!toLowerCase.endsWith(".gz") && !toLowerCase.endsWith(".zip")) {
                    String sanitize2 = sanitize(readLenient(path));
                    Path path2 = path.resolveSibling(path.getFileName() + ".clean");
                    Files.writeString(path2, sanitize2, StandardCharsets.UTF_8);
                    Files.move(path2, path, StandardCopyOption.REPLACE_EXISTING);
                } else {
                    Files.delete(path);
                }
            }
        }
    }

    private static String readLenient(Path path) throws IOException {
        CharsetDecoder charsetDecoder = StandardCharsets.UTF_8
            .newDecoder()
            .onMalformedInput(CodingErrorAction.REPLACE)
            .onUnmappableCharacter(CodingErrorAction.REPLACE);
        StringBuilder builder = new StringBuilder();

        try (InputStreamReader inputStreamReader = new InputStreamReader(Files.newInputStream(path), charsetDecoder)) {
            char[] cs = new char[8192];

            int i;
            while ((i = inputStreamReader.read(cs)) >= 0) {
                builder.append(cs, 0, i);
            }
        }

        return builder.toString();
    }

    public static List<Path> reportFiles() {
        List<Path> paths = new ArrayList<>();
        paths.add(Dirs.LOGS.resolve("latest-game.log"));
        addMatchingFiles(paths, Dirs.LOGS, "hs_err_pid*.log");
        addMatchingFiles(paths, Dirs.LOGS, "launcher*.log");
        addMatchingFiles(paths, Dirs.GAME.resolve("crash-reports"), "*.txt");
        addMatchingFiles(paths, Dirs.GAME.resolve("logs"), "*.log");
        addMatchingFiles(paths, Dirs.GAME.resolve("logs"), "*.gz");
        addMatchingFiles(paths, Dirs.GAME, "hs_err_pid*.log");
        addMatchingFiles(paths, Dirs.GAME, "replay_pid*.log");
        return paths;
    }

    private static void addMatchingFiles(List<Path> paths, Path path, String text) {
        if (Files.isDirectory(path)) {
            try (DirectoryStream<Path> directoryStream = Files.newDirectoryStream(path, text)) {
                for (Path path2 : directoryStream) {
                    paths.add(path2);
                }
            } catch (IOException exception) {
                System.err.println("[LogSanitizer] cannot list " + path.getFileName() + ": " + exception.getMessage());
            }
        }
    }

    public static void sanitizeAll() {
        for (Path reportFile : reportFiles()) {
            try {
                sanitizeFile(reportFile);
            } catch (IOException exception) {
                System.err.println("[LogSanitizer] failed on " + reportFile.getFileName() + ": " + exception.getMessage());
            }
        }
    }
}
