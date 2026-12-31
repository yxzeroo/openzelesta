package zelesta.launcher.core;

import com.sun.jna.Platform;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclEntryFlag;
import java.nio.file.attribute.AclEntryPermission;
import java.nio.file.attribute.AclEntryType;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.UserPrincipal;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import zelesta.boot.NativeGuard;

public final class GameProcess {
    private static final List<String> DEFAULT_OPTIONS = List.of(
        "version:4671",
        "guiScale:2",
        "enableVsync:false",
        "maxFps:260",
        "graphicsPreset:\"fast\"",
        "ao:false",
        "biomeBlendRadius:1",
        "renderDistance:8",
        "simulationDistance:6",
        "prioritizeChunkUpdates:0",
        "entityDistanceScaling:0.75",
        "entityShadows:false",
        "particles:1",
        "mipmapLevels:2",
        "cutoutLeaves:false",
        "improvedTransparency:false",
        "renderClouds:\"fast\"",
        "cloudRange:32",
        "weatherRadius:5",
        "maxAnisotropyBit:1",
        "textureFiltering:0",
        "menuBackgroundBlurriness:2"
    );
    private static final long EXIT_WAIT_SECONDS = 10L;
    private static volatile int linkPort;
    private static volatile String linkPipe;
    private static volatile boolean discordRpc = true;
    private static volatile Path accountsFile;
    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\$\\{([a-z_]+)}");

    public static void setLinkPipe(String linkPipe2) {
        linkPipe = linkPipe2;
    }

    public static void setAccountsFile(Path accountsFile2) {
        accountsFile = accountsFile2;
    }

    public static void setDiscordRpc(boolean discordRpc2) {
        discordRpc = discordRpc2;
    }

    private GameProcess() {
    }

    public static List<String> command(GameInstaller.Installation installation, Settings settings, GameAccounts.Account account, Path path, GameLink gameLink) throws IOException {
        Path path2 = Dirs.GAME.resolve("natives").resolve("1.21.11");
        Files.createDirectories(path2);
        boolean accessValid = account.accessValid();
        String name = account.name;
        Map<String, String> map = Map.ofEntries(
            Map.entry("auth_player_name", name),
            Map.entry("version_name", "1.21.11"),
            Map.entry("game_directory", Dirs.GAME.toString()),
            Map.entry("assets_root", Dirs.GAME.resolve("assets").toString()),
            Map.entry("assets_index_name", installation.assetIndex()),
            Map.entry("auth_uuid", accessValid ? account.uuid : Nickname.offlineUuid(name)),
            Map.entry("auth_access_token", accessValid ? account.accessToken : "0"),
            Map.entry("clientid", ""),
            Map.entry("auth_xuid", ""),
            Map.entry("user_type", accessValid ? "msa" : "legacy"),
            Map.entry("version_type", "release"),
            Map.entry("natives_directory", path2.toString()),
            Map.entry("launcher_name", "Zelesta"),
            Map.entry("launcher_version", BuildInfo.VERSION),
            Map.entry("classpath", String.join(";", installation.classpath())),
            Map.entry("classpath_separator", ";"),
            Map.entry("library_directory", Dirs.GAME.resolve("libraries").toString())
        );
        List<String> texts = new ArrayList<>();
        texts.add(installation.javaw().toString());
        texts.add("-Xms1024M");
        texts.add("-Xss8M");
        texts.add("-Xmx" + settings.ramMb + "M");
        if (settings.jvmOptimization) {
            texts.addAll(List.of("-XX:+UseG1GC", "-XX:+ParallelRefProcEnabled", "-XX:MaxGCPauseMillis=200", "-XX:+UseStringDeduplication"));
        } else {
            texts.add("-XX:+UseG1GC");
        }

        if (settings.customJvmArgs != null && !settings.customJvmArgs.isBlank()) {
            for (String text : settings.customJvmArgs.split("\\s+")) {
                if (!text.isBlank()) {
                    texts.add(text);
                }
            }
        }

        if (path != null) {
            texts.add("-Dfabric.addMods=" + Dirs.MODS + File.pathSeparator + path);
        } else {
            texts.add("-Dfabric.addMods=" + Dirs.MODS);
        }

        for (String jvmArg : installation.jvmArgs()) {
            String string = substitutePlaceholders(jvmArg, map);
            if (!string.isBlank()) {
                texts.add(string);
            }
        }

        texts.add(installation.mainClass());
        List<String> gameArgs = installation.gameArgs();

        for (int i = 0; i < gameArgs.size(); i++) {
            String string2 = substitutePlaceholders(gameArgs.get(i), map);
            if (string2.startsWith("--") && i + 1 < gameArgs.size() && !gameArgs.get(i + 1).startsWith("--")) {
                String string3 = substitutePlaceholders(gameArgs.get(i + 1), map);
                i++;
                if (!string3.isEmpty()) {
                    texts.add(string2);
                    texts.add(string3);
                }
            } else {
                texts.add(string2);
            }
        }

        if (settings.fullscreen) {
            texts.add("--fullscreen");
        } else if (settings.resolutionWidth > 0 && settings.resolutionHeight > 0) {
            texts.add("--width");
            texts.add(String.valueOf(settings.resolutionWidth));
            texts.add("--height");
            texts.add(String.valueOf(settings.resolutionHeight));
        }

        return texts;
    }

    public static boolean stopOrphanGames() throws InterruptedException {
        Path absolutePath = Dirs.RUNTIME.toAbsolutePath();
        List<ProcessHandle> processHandles = ProcessHandle.allProcesses()
            .filter(processHandle -> processHandle.info().command().map(text -> Path.of(text).startsWith(absolutePath)).orElse(false))
            .toList();
        processHandles.forEach(ProcessHandle::destroy);

        for (ProcessHandle processHandle2 : processHandles) {
            try {
                processHandle2.onExit().get(EXIT_WAIT_SECONDS, TimeUnit.SECONDS);
            } catch (TimeoutException | ExecutionException exception) {
                processHandle2.destroyForcibly();
            }
        }

        return !processHandles.isEmpty();
    }

    public static Process start(List<String> texts, byte[] bytes, byte[] bytes2) throws IOException {
        return start(texts, bytes, bytes2, null);
    }

    public static Process start(List<String> texts, byte[] bytes, byte[] bytes2, String text) throws IOException {
        return start(texts, bytes, bytes2, text, null);
    }

    public static Process start(List<String> texts, byte[] bytes, byte[] bytes2, String text, String text2) throws IOException {
        fixGameOptions();
        ProcessBuilder processBuilder = new ProcessBuilder(texts)
            .directory(Dirs.GAME.toFile())
            .redirectErrorStream(false)
            .redirectOutput(Dirs.LOGS.resolve("latest-game.log").toFile());
        processBuilder.environment().put("ZLS_CONFIG", Dirs.CONFIGS.toString());
        if (accountsFile != null) {
            processBuilder.environment().put("ZLS_ACCOUNTS", accountsFile.toString());
        }

        processBuilder.environment().put("ZLS_DISCORD_RPC", discordRpc ? "1" : "0");
        processBuilder.environment().remove("ZLS_PRESENCE_SESSION");

        // Vendor JvmGuard env scrubbing, ZELESTA_SITE/API env vars, GameLink pipe/port handshake,
        // and NativeGuard parent attestation are disabled (original vendor flow kept in startVendor below).
        if (bytes != null) {
            Arrays.fill(bytes, (byte)0);
        }
        if (bytes2 != null) {
            Arrays.fill(bytes2, (byte)0);
        }

        return processBuilder.start();
    }

    @SuppressWarnings("unused")
    private static Process startVendor(List<String> texts, byte[] bytes, byte[] bytes2, String text, String text2) throws IOException {
        fixGameOptions();
        ProcessBuilder processBuilder = new ProcessBuilder(texts)
            .directory(Dirs.GAME.toFile())
            .redirectErrorStream(false)
            .redirectOutput(Dirs.LOGS.resolve("latest-game.log").toFile());
        JvmGuard.scrub(processBuilder);
        processBuilder.environment().put("ZLS_CONFIG", Dirs.CONFIGS.toString());
        if (accountsFile != null) {
            processBuilder.environment().put("ZLS_ACCOUNTS", accountsFile.toString());
        }

        processBuilder.environment().put("ZLS_LINK_PORT", Integer.toString(linkPort));
        if (linkPipe != null && !linkPipe.isBlank()) {
            processBuilder.environment().put("ZLS_LINK_PIPE", linkPipe);
        }

        processBuilder.environment().put("ZELESTA_SITE_URL", BuildInfo.WEBSITE);
        processBuilder.environment().put("ZELESTA_API_URL", BuildInfo.API);
        processBuilder.environment().put("ZLS_DISCORD_RPC", discordRpc ? "1" : "0");
        processBuilder.environment().remove("ZLS_PRESENCE_SESSION");
        if (text2 != null) {
            processBuilder.environment().put("ZLS_PRESENCE_SESSION", text2);
        }

        Process start = processBuilder.start();
        if (Platform.isWindows() && !WindowsJob.assign(start)) {
            if (bytes != null) {
                Arrays.fill(bytes, (byte)0);
            }

            if (bytes2 != null) {
                Arrays.fill(bytes2, (byte)0);
            }

            start.destroyForcibly();
            throw new IOException("Could not assign the game process to its Windows Job Object");
        } else {
            if (bytes != null && bytes.length > 0) {
                try {
                    OutputStream outputStream = start.getOutputStream();
                    String text3 = linkPipe != null && !linkPipe.isBlank() ? linkPipe : Integer.toString(linkPort);
                    outputStream.write(text3.getBytes(StandardCharsets.US_ASCII));
                    outputStream.write(32);
                    outputStream.write(bytes);
                    boolean flag = bytes2 != null && bytes2.length > 0;
                    boolean flag2 = text != null && text.matches("(?i)[0-9a-f]{64}");
                    String text4 = null;
                    if (NativeGuard.isLoaded()) {
                        try {
                            byte[] bytes3 = MessageDigest.getInstance("SHA-256").digest(bytes);
                            text4 = NativeGuard.registerAttestedChild(start.pid(), bytes3);
                        } catch (Exception ignored) {
                        }
                    }

                    boolean flag3 = text4 != null && !text4.isBlank();
                    if (flag || flag2 || flag3) {
                        outputStream.write(32);
                        outputStream.write(flag ? bytes2 : new byte[]{45});
                    }

                    if (flag2 || flag3) {
                        outputStream.write(32);
                        outputStream.write(flag2 ? text.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.US_ASCII) : new byte[]{45});
                    }

                    if (flag3) {
                        outputStream.write(32);
                        outputStream.write(text4.getBytes(StandardCharsets.US_ASCII));
                    }

                    outputStream.write(10);
                    outputStream.flush();
                } catch (IOException exception) {
                    System.err.println("[GameProcess] failed to pipe link handshake: " + exception.getMessage());
                } finally {
                    Arrays.fill(bytes, (byte)0);
                    if (bytes2 != null) {
                        Arrays.fill(bytes2, (byte)0);
                    }
                }
            }

            return start;
        }
    }

    public static Process start(List<String> texts, byte[] bytes) throws IOException {
        return start(texts, bytes, null);
    }

    public static Process start(List<String> texts, String text) throws IOException {
        byte[] bytes = text != null ? text.getBytes(StandardCharsets.US_ASCII) : null;
        return start(texts, bytes);
    }

    public static Process start(List<String> texts) throws IOException {
        return start(texts, (byte[])null);
    }

    private static void fixGameOptions() throws IOException {
        Path path = Dirs.GAME.resolve("options.txt");
        if (!Files.exists(path)) {
            Files.write(path, DEFAULT_OPTIONS);
        } else {
            List<String> allLines = Files.readAllLines(path);
            boolean flag = false;

            for (int i = 0; i < allLines.size(); i++) {
                String text = allLines.get(i);
                if (text.equals("guiScale:0")) {
                    allLines.set(i, "guiScale:2");
                    flag = true;
                } else if (text.equals("fov:0.0") || text.equals("fov:0")) {
                    allLines.set(i, "fov:70");
                    flag = true;
                }
            }

            if (flag) {
                Files.write(path, allLines);
            }
        }
    }

    public static Path writeModule(byte[] bytes) throws IOException {
        cleanUpModules();
        Path moduleDirectory = createModuleDirectory();
        Path tempFile = Files.createTempFile(moduleDirectory, "~zls_", ".tmp.jar");

        try {
            Files.write(tempFile, bytes, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            tempFile.toFile().deleteOnExit();
        } finally {
            Arrays.fill(bytes, (byte)0);
        }

        return tempFile;
    }

    private static void forceDelete(Path path) throws IOException {
        try {
            Files.setAttribute(path, "dos:readonly", false);
        } catch (Exception ignored) {
        }

        Files.deleteIfExists(path);
    }

    public static void deleteModule(Path path) {
        try {
            if (Files.isDirectory(path)) {
                try (DirectoryStream<Path> directoryStream = Files.newDirectoryStream(path)) {
                    for (Path path2 : directoryStream) {
                        deleteModule(path2);
                    }
                }

                forceDelete(path);
                return;
            }

            forceDelete(path);
            if (path.getParent() != null && !path.getParent().equals(Dirs.MODULES)) {
                try (DirectoryStream<Path> directoryStream2 = Files.newDirectoryStream(path.getParent())) {
                    if (directoryStream2.iterator().hasNext()) {
                        return;
                    }
                }

                forceDelete(path.getParent());
                return;
            }
        } catch (IOException exception) {
            System.err.println("[GameProcess] module cleanup failed: " + exception.getMessage());
        }
    }

    private static Path createModuleDirectory() throws IOException {
        Files.createDirectories(Dirs.MODULES);
        Path directory = Files.createDirectory(Dirs.MODULES.resolve(UUID.randomUUID().toString()));
        restrictDirectoryAccess(directory);
        return directory;
    }

    private static void restrictDirectoryAccess(Path path) {
        AclFileAttributeView fileAttributeView = Files.getFileAttributeView(path, AclFileAttributeView.class);
        if (fileAttributeView != null) {
            try {
                UserPrincipal owner = Files.getOwner(path);
                UserPrincipal userPrincipal = path.getFileSystem().getUserPrincipalLookupService().lookupPrincipalByName("SYSTEM");
                EnumSet<AclEntryFlag> enumSet = EnumSet.of(AclEntryFlag.FILE_INHERIT, AclEntryFlag.DIRECTORY_INHERIT);
                List<AclEntry> aclEntries = List.of(
                    AclEntry.newBuilder()
                        .setType(AclEntryType.ALLOW)
                        .setPrincipal(owner)
                        .setPermissions(EnumSet.allOf(AclEntryPermission.class))
                        .setFlags(enumSet)
                        .build(),
                    AclEntry.newBuilder()
                        .setType(AclEntryType.ALLOW)
                        .setPrincipal(userPrincipal)
                        .setPermissions(EnumSet.allOf(AclEntryPermission.class))
                        .setFlags(enumSet)
                        .build()
                );
                fileAttributeView.setAcl(aclEntries);
            } catch (IOException exception) {
                System.err.println("[GameProcess] module directory ACL fallback to profile defaults: " + exception.getMessage());
            }
        }
    }

    private static void cleanUpModules() throws IOException {
        if (Files.isDirectory(Dirs.MODULES)) {
            try (DirectoryStream<Path> directoryStream = Files.newDirectoryStream(Dirs.MODULES)) {
                for (Path path : directoryStream) {
                    deleteModule(path);
                }
            }
        }

        Path path2 = Path.of(System.getProperty("java.io.tmpdir"));

        for (String text : List.of("~zls_*", "zelesta-*.jar")) {
            try (DirectoryStream<Path> directoryStream2 = Files.newDirectoryStream(path2, text)) {
                for (Path path3 : directoryStream2) {
                    try {
                        forceDelete(path3);
                    } catch (IOException exception) {
                        System.err.println("[GameProcess] module cleanup postponed: " + path3.getFileName());
                    }
                }
            } catch (IOException ignored) {
            }
        }
    }

    public static void setLinkPort(int linkPort2) {
        linkPort = linkPort2;
    }

    private static String substitutePlaceholders(String text, Map<String, String> map) {
        Matcher matcher = PLACEHOLDER_PATTERN.matcher(text);
        StringBuilder builder = new StringBuilder();

        while (matcher.find()) {
            matcher.appendReplacement(builder, Matcher.quoteReplacement(map.getOrDefault(matcher.group(1), "")));
        }

        matcher.appendTail(builder);
        return builder.toString();
    }
}
