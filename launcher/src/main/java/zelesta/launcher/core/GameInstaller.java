package zelesta.launcher.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import com.sun.jna.Platform;
import com.sun.jna.platform.win32.Crypt32Util;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.Builder;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.DoubleConsumer;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import zelesta.boot.NativeGuard;

public final class GameInstaller {
    public static final String MC_VERSION = "1.21.11";
    private static final List<String> MANAGED_MODS = List.of("fabric-api", "sodium", "viafabricplus");
    private static final Set<String> RETIRED_MODS = Set.of("in-game-account-switcher");
    private static final Map<String, String> KNOWN_PROJECT_SLUGS = Map.of("P7dR8mSH", "fabric-api");
    private static final Map<String, List<String>> RETIRED_MOD_PREFIXES = Map.of("in-game-account-switcher", List.of("in-game-account-switcher", "ias-"));
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final ProgressListener progressListener;
    private final Path librariesDir = Dirs.GAME.resolve("libraries");
    private final Path assetsDir = Dirs.GAME.resolve("assets");
    private final Path versionDir = Dirs.GAME.resolve("versions").resolve(MC_VERSION);
    private final List<String> warnings = new ArrayList<>();
    private static final List<String> REQUIRED_RUNTIME_FILES = List.of("bin/javaw.exe", "bin/java.exe", "bin/server/jvm.dll", "lib/modules");
    private static final Object RUNTIME_LOCK = new Object();
    private static final long REVERIFY_INTERVAL_MS = Duration.ofDays(3L).toMillis();
    private String jvmSha256;
    private static final long MAX_DOWNLOAD_BYTES = 536870912L;

    public GameInstaller(ProgressListener progressListener) {
        this.progressListener = progressListener;
    }

    public List<String> warnings() {
        return this.warnings;
    }

    public Installation install() throws Exception {
        this.progressListener.update("Java 21", 0.02);
        Path javaw = this.ensureRuntime();
        // Vendor Authenticode check via NativeGuard disabled.

        this.progressListener.update("Minecraft 1.21.11", 0.15);
        JsonObject jsonObject = this.loadVersionJson();
        JsonObject fabricProfile = this.loadFabricProfile();
        Map<String, Path> map = new LinkedHashMap<>();
        List<Download> downloads = new ArrayList<>();
        Map<String, String> libraryPins = this.readLibraryPins();
        List<String> texts = new ArrayList<>();

        for (JsonElement jsonElement : fabricProfile.getAsJsonArray("libraries")) {
            JsonObject json = jsonElement.getAsJsonObject();
            String name = json.get("name").getAsString();
            String mavenPath2 = mavenPath(name);
            String text4 = json.has("url") ? json.get("url").getAsString() : "https://maven.fabricmc.net/";
            Path target = this.librariesDir.resolve(mavenPath2);
            String sha = stringOrNull(json, "sha1");
            if (sha == null) {
                sha = libraryPins.get(mavenPath2);
                if (sha == null) {
                    texts.add(mavenPath2);
                }
            }

            downloads.add(new Download(text4 + mavenPath2, target, sha, json.has("size") ? json.get("size").getAsLong() : -1L));
            map.putIfAbsent(libraryKey(name), target);
        }

        for (JsonElement library : jsonObject.getAsJsonArray("libraries")) {
            JsonObject json2 = library.getAsJsonObject();
            if (Rules.allowed(json2.get("rules"))) {
                JsonObject artifact = json2.getAsJsonObject("downloads").getAsJsonObject("artifact");
                if (artifact != null) {
                    Path target2 = this.librariesDir.resolve(artifact.get("path").getAsString());
                    downloads.add(
                        new Download(
                            artifact.get("url").getAsString(), target2, stringOrNull(artifact, "sha1"), artifact.get("size").getAsLong()
                        )
                    );
                    map.putIfAbsent(libraryKey(json2.get("name").getAsString()), target2);
                }
            }
        }

        JsonObject json4 = jsonObject.getAsJsonObject("downloads").getAsJsonObject("client");
        Path target3 = this.versionDir.resolve("1.21.11.jar");
        downloads.add(
            new Download(
                json4.get("url").getAsString(), target3, stringOrNull(json4, "sha1"), json4.get("size").getAsLong()
            )
        );
        this.downloadAll(downloads, "Libraries", 0.15, 0.35);
        if (!texts.isEmpty()) {
            for (String text5 : texts) {
                try {
                    libraryPins.put(text5, sha1Hex(this.librariesDir.resolve(text5)));
                } catch (Exception ignored) {
                }
            }

            this.writeLibraryPins(libraryPins);
        }

        String assetIndex = this.installAssets(jsonObject.getAsJsonObject("assetIndex"));
        this.progressListener.update("Mods", 0.85);
        this.syncManagedMods();
        List<String> classpath = new ArrayList<>();
        map.values().forEach(path5 -> classpath.add(path5.toString()));
        classpath.add(target3.toString());
        List<String> jvmArgs = new ArrayList<>();
        Rules.addArguments(jsonObject.getAsJsonObject("arguments").getAsJsonArray("jvm"), jvmArgs);
        if (fabricProfile.has("arguments")) {
            Rules.addArguments(fabricProfile.getAsJsonObject("arguments").getAsJsonArray("jvm"), jvmArgs);
        }

        List<String> gameArgs = new ArrayList<>();
        Rules.addArguments(jsonObject.getAsJsonObject("arguments").getAsJsonArray("game"), gameArgs);
        if (fabricProfile.has("arguments")) {
            Rules.addArguments(fabricProfile.getAsJsonObject("arguments").getAsJsonArray("game"), gameArgs);
        }

        String jvmSha = this.jvmSha256;
        if (jvmSha == null) {
            jvmSha = verifiedJvmSha256(javaw.getParent().getParent());
        }

        this.progressListener.update("Ready", 1.0);
        return new Installation(javaw, fabricProfile.get("mainClass").getAsString(), classpath, jvmArgs, gameArgs, assetIndex, jvmSha);
    }

    private static long readVerifiedAt(Path path4) {
        try {
            JsonObject json = JsonParser.parseString(Files.readString(path4.resolve(".zls-runtime-manifest.json"))).getAsJsonObject();
            if (json.has("verifiedAtEpochMs")) {
                return json.get("verifiedAtEpochMs").getAsLong();
            }
        } catch (Exception exception) {
            return -1L;
        }

        return -1L;
    }

    private static String readArchiveSha256(Path path4) {
        try {
            JsonObject json = JsonParser.parseString(Files.readString(path4.resolve(".zls-runtime-manifest.json"))).getAsJsonObject();
            return stringOrNull(json, "archiveSha256");
        } catch (Exception exception) {
            return null;
        }
    }

    private static void markVerified(Path path4) {
        try {
            Path path5 = path4.resolve(".zls-runtime-manifest.json");
            JsonObject json = JsonParser.parseString(Files.readString(path5)).getAsJsonObject();
            json.addProperty("verifiedAtEpochMs", System.currentTimeMillis());
            byte[] bytes = GSON.toJson((JsonElement)json).getBytes(StandardCharsets.UTF_8);
            Files.write(path5, bytes);
            Files.write(path4.resolve(".zls-runtime-manifest.sig"), protectDigest(bytes));
        } catch (Exception ignored) {
        }
    }

    private Path ensureRuntime() throws Exception {
        return this.ensureJava(Dirs.RUNTIME, this.defaultRuntimeFetcher(), false);
    }

    RuntimeFetcher defaultRuntimeFetcher() {
        return new RuntimeFetcher() {
            @Override
            public RuntimeBuild metadata() throws Exception {
                // Vendor signed JRE manifest (/launcher/version) bypassed; fetch Adoptium directly.
                return GameInstaller.javaRuntimePackage(
                    JsonParser.parseString(
                            GameInstaller.fetchText(
                                "https://api.adoptium.net/v3/assets/latest/21/hotspot?architecture=x64&image_type=jre&os=windows"
                            )
                        )
                        .getAsJsonArray()
                );
            }

            @Override
            public void download(String text2, Path path4) throws Exception {
                Api.retryOnIoError(
                    () -> {
                        GameInstaller.downloadWithProgress(
                            text2, path4, d -> GameInstaller.this.progressListener.update("Java 21", 0.02 + d * 0.11)
                        );
                        return null;
                    }
                );
            }
        };
    }

    static JreManifest fetchApprovedJreManifest() throws Exception {
        if (BuildInfo.INSTALLER_PUBLIC_KEY.isEmpty()) {
            return null;
        } else {
            String text2 = fetchText(BuildInfo.API + "/launcher/version");
            JsonObject json = JsonParser.parseString(text2).getAsJsonObject();
            if (json.has("jreManifest") && !json.get("jreManifest").isJsonNull()) {
                return verifyApprovedJreManifest(json.getAsJsonObject("jreManifest"), BuildInfo.INSTALLER_PUBLIC_KEY);
            } else {
                throw new SecurityException("Server did not return a Zelesta-signed JRE manifest");
            }
        }
    }

    static JreManifest verifyApprovedJreManifest(JsonObject json, String text2) throws Exception {
        if (json != null && text2 != null && !text2.isBlank()) {
            byte[] bytes = Base64.getDecoder().decode(json.get("payload").getAsString());
            byte[] bytes2 = Base64.getDecoder().decode(json.get("signature").getAsString());
            PublicKey publicKey = KeyFactory.getInstance("Ed25519")
                .generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(text2.trim())));
            Signature signature = Signature.getInstance("Ed25519");
            signature.initVerify(publicKey);
            signature.update("ZLS-JRE-V1\u0000".getBytes(StandardCharsets.US_ASCII));
            signature.update(bytes);
            if (!signature.verify(bytes2)) {
                throw new SecurityException("JRE manifest Ed25519 signature verification failed");
            } else {
                JsonObject json2 = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
                if (json2.has("v") && json2.get("v").getAsInt() == 1) {
                    long expiresAtEpochSeconds = json2.get("expiresAtEpochSeconds").getAsLong();
                    if (expiresAtEpochSeconds <= System.currentTimeMillis() / 1000L) {
                        throw new SecurityException("Zelesta JRE manifest expired");
                    } else {
                        JsonArray jsonArray = json2.getAsJsonArray("approvedBuilds");
                        if (jsonArray != null && !jsonArray.isEmpty()) {
                            List<RuntimeBuild> runtimeBuilds = new ArrayList<>();

                            for (JsonElement jsonElement : jsonArray) {
                                JsonObject json3 = jsonElement.getAsJsonObject();
                                String url = json3.get("url").getAsString().trim();
                                String text3 = json3.get("sha256").getAsString().trim();
                                if (!text3.matches("(?i)[0-9a-f]{64}") || !isTrustedJavaHost(url)) {
                                    throw new SecurityException("Invalid entry in Zelesta JRE manifest");
                                }

                                runtimeBuilds.add(new RuntimeBuild(url, text3.toLowerCase(Locale.ROOT)));
                            }

                            return new JreManifest(List.copyOf(runtimeBuilds));
                        } else {
                            throw new SecurityException("Zelesta JRE manifest contains no approved builds");
                        }
                    }
                } else {
                    throw new SecurityException("Unsupported JRE manifest schema version");
                }
            }
        } else {
            throw new SecurityException("Missing JRE manifest or signing public key");
        }
    }

    Path ensureJava(Path path4, RuntimeFetcher runtimeFetcher) throws Exception {
        return this.ensureJava(path4, runtimeFetcher, false);
    }

    Path ensureJava(Path path4, RuntimeFetcher runtimeFetcher, boolean flag) throws Exception {
        Files.createDirectories(path4);
        synchronized (RUNTIME_LOCK) {
            Path path5;
            try (
                FileChannel fileChannel = FileChannel.open(path4.resolve("java-21.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                FileLock lock = fileChannel.lock();
            ) {
                Path path6 = path4.resolve("java-21");
                Path path7 = path4.resolve("java-21.bak");
                Path path8 = path4.resolve("java-21.tmp");
                Path path9 = path4.resolve("java-21.zip");
                Path path10 = path6.resolve("bin").resolve("javaw.exe");
                if (!Files.exists(path6) && Files.exists(path7) && verifyInstalledRuntime(path7)) {
                    Files.move(path7, path6);
                }

                boolean flag2 = verifyInstalledRuntime(path6);
                if (!flag && flag2) {
                    this.jvmSha256 = readManifestJvmSha256(path6);
                    deleteQuietly(path7);
                    deleteQuietly(path8);
                    long verifiedAt = readVerifiedAt(path6);
                    if (verifiedAt < 0L || System.currentTimeMillis() - verifiedAt < REVERIFY_INTERVAL_MS) {
                        return path10;
                    }

                    try {
                        RuntimeBuild metadata = runtimeFetcher.metadata();
                        String text2 = readArchiveSha256(path6);
                        if (text2 != null && text2.equalsIgnoreCase(metadata.sha256())) {
                            markVerified(path6);
                            return path10;
                        }
                    } catch (Exception exception) {
                        return path10;
                    }
                }

                boolean flag3 = Files.exists(path10) && !Files.exists(path6.resolve(".zls-runtime-manifest.json"));

                RuntimeBuild runtimeBuild;
                try {
                    runtimeBuild = runtimeFetcher.metadata();
                } catch (Exception exception2) {
                    if (!flag && Files.exists(path7) && verifyInstalledRuntime(path7)) {
                        deleteQuietly(path6);
                        Files.move(path7, path6);
                        return path10;
                    }

                    String text3 = flag3
                        ? "Existing Java runtime lacks integrity manifest and online verification failed: "
                        : "Cannot verify Java runtime (Adoptium metadata unavailable or invalid): ";
                    throw new IOException(text3 + exception2.getMessage(), exception2);
                }

                try {
                    runtimeFetcher.download(runtimeBuild.url(), path9);
                    String text4 = sha256Hex(path9);
                    if (!runtimeBuild.sha256().equalsIgnoreCase(text4)) {
                        Files.deleteIfExists(path9);
                        throw new IOException("Java runtime checksum mismatch: expected " + runtimeBuild.sha256() + ", got " + text4);
                    }

                    deleteQuietly(path8);
                    extractZip(path9, path8);
                    if (!Files.exists(path8.resolve("bin").resolve("javaw.exe"))) {
                        throw new IOException("Java runtime archive is incomplete");
                    }

                    writeRuntimeManifest(path8, runtimeBuild.sha256().toLowerCase(Locale.ROOT), runtimeBuild.url());
                    if (!verifyInstalledRuntime(path8)) {
                        throw new IOException("Staged Java runtime failed post-extract integrity verification");
                    }

                    if (Files.exists(path6)) {
                        deleteQuietly(path7);
                        Files.move(path6, path7);
                    }

                    Files.move(path8, path6);
                    if (!verifyInstalledRuntime(path6)) {
                        restoreBackup(path6, path7);
                        throw new IOException("Installed Java runtime failed final integrity verification");
                    }

                    deleteQuietly(path7);
                    Files.deleteIfExists(path9);
                    this.jvmSha256 = readManifestJvmSha256(path6);
                    path5 = path10;
                } catch (Exception exception3) {
                    deleteQuietly(path8);
                    Files.deleteIfExists(path9);
                    restoreBackup(path6, path7);
                    throw exception3;
                }
            }

            return path5;
        }
    }

    static boolean verifyInstalledRuntime(Path path4) {
        try {
            if (!Files.isDirectory(path4)) {
                return false;
            } else {
                Path path5 = path4.resolve(".zls-runtime-manifest.json");
                Path path6 = path4.resolve(".zls-runtime-manifest.sig");
                if (Files.isRegularFile(path5) && Files.isRegularFile(path6)) {
                    byte[] allBytes = Files.readAllBytes(path5);
                    if (!matchesProtectedDigest(allBytes, Files.readAllBytes(path6))) {
                        return false;
                    } else {
                        JsonObject json = JsonParser.parseString(new String(allBytes, StandardCharsets.UTF_8)).getAsJsonObject();
                        if (json.has("schema") && json.get("schema").getAsInt() == 1) {
                            String text2 = stringOrNull(json, "archiveSha256");
                            if (text2 != null && text2.matches("(?i)[0-9a-f]{64}")) {
                                if (json.has("entries") && json.get("entries").isJsonArray()) {
                                    JsonArray jsonArray = json.getAsJsonArray("entries");
                                    if (jsonArray.isEmpty()) {
                                        return false;
                                    } else {
                                        Map<String, FileHash> map = new HashMap<>();

                                        for (JsonElement jsonElement : jsonArray) {
                                            JsonObject json2 = jsonElement.getAsJsonObject();
                                            String text3 = stringOrNull(json2, "path");
                                            String text4 = stringOrNull(json2, "sha256");
                                            if (text3 != null
                                                && !text3.isBlank()
                                                && !text3.startsWith("/")
                                                && !text3.contains("\\")
                                                && !text3.contains("..")) {
                                                if (text4 != null && text4.matches("(?i)[0-9a-f]{64}")) {
                                                    if (!json2.has("size")) {
                                                        return false;
                                                    }

                                                    long size = json2.get("size").getAsLong();
                                                    if (size < 0L) {
                                                        return false;
                                                    }

                                                    Path path7 = path4.resolve(text3).normalize();
                                                    if (path7.startsWith(path4.normalize())
                                                        && !text3.equals(".zls-runtime-manifest.json")
                                                        && !text3.equals(".zls-runtime-manifest.sig")) {
                                                        if (map.put(
                                                                text3, new FileHash(size, text4.toLowerCase(Locale.ROOT))
                                                            )
                                                            != null) {
                                                            return false;
                                                        }
                                                        continue;
                                                    }

                                                    return false;
                                                }

                                                return false;
                                            }

                                            return false;
                                        }

                                        for (String text5 : REQUIRED_RUNTIME_FILES) {
                                            if (!map.containsKey(text5)) {
                                                return false;
                                            }
                                        }

                                        Path path8 = path4.normalize();

                                        List<Path> paths;
                                        try (Stream<Path> stream = Files.walk(path8)) {
                                            paths = stream.filter(path9 -> Files.isRegularFile(path9))
                                                .filter(
                                                    path10 -> {
                                                        String text6 = path8.relativize(path10).toString().replace('\\', '/');
                                                        return !text6.equals(".zls-runtime-manifest.json")
                                                            && !text6.equals(".zls-runtime-manifest.sig");
                                                    }
                                                )
                                                .toList();
                                        }

                                        return paths.size() != map.size()
                                            ? false
                                            : paths.parallelStream()
                                                .allMatch(
                                                    path11 -> {
                                                        try {
                                                            String text7 = path8.relativize(path11).toString().replace('\\', '/');
                                                            FileHash fileHash = map.get(text7);
                                                            if (fileHash == null) {
                                                                return false;
                                                            } else {
                                                                return Files.size(path11) != fileHash.size()
                                                                    ? false
                                                                    : sha256Hex(path11).equals(fileHash.sha256());
                                                            }
                                                        } catch (Exception exception) {
                                                            return false;
                                                        }
                                                    }
                                                );
                                    }
                                } else {
                                    return false;
                                }
                            } else {
                                return false;
                            }
                        } else {
                            return false;
                        }
                    }
                } else {
                    return false;
                }
            }
        } catch (Exception exception2) {
            return false;
        }
    }

    private static String readManifestJvmSha256(Path path4) {
        try {
            JsonObject json = JsonParser.parseString(Files.readString(path4.resolve(".zls-runtime-manifest.json"))).getAsJsonObject();
            JsonArray jsonArray = json.getAsJsonArray("entries");
            if (jsonArray == null) {
                return null;
            }

            for (JsonElement jsonElement : jsonArray) {
                JsonObject json2 = jsonElement.getAsJsonObject();
                if ("bin/server/jvm.dll".equals(stringOrNull(json2, "path"))) {
                    String text2 = stringOrNull(json2, "sha256");
                    return text2 != null && text2.matches("(?i)[0-9a-f]{64}") ? text2.toLowerCase(Locale.ROOT) : null;
                }
            }
        } catch (Exception ignored) {
        }

        return null;
    }

    static String verifiedJvmSha256(Path path4) {
        try {
            if (!verifyInstalledRuntime(path4)) {
                return null;
            } else {
                Path path5 = path4.resolve("bin/server/jvm.dll");
                return !Files.isRegularFile(path5) ? null : sha256Hex(path5);
            }
        } catch (Exception exception) {
            return null;
        }
    }

    private static byte[] protectDigest(byte[] bytes) throws Exception {
        byte[] bytes2 = MessageDigest.getInstance("SHA-256").digest(bytes);
        return Platform.isWindows() ? Crypt32Util.cryptProtectData(bytes2) : bytes2;
    }

    private static boolean matchesProtectedDigest(byte[] bytes, byte[] bytes2) {
        try {
            byte[] bytes3 = MessageDigest.getInstance("SHA-256").digest(bytes);
            byte[] bytes4 = Platform.isWindows() ? Crypt32Util.cryptUnprotectData(bytes2) : bytes2;
            return bytes4 != null && MessageDigest.isEqual(bytes3, bytes4);
        } catch (Exception exception) {
            return false;
        }
    }

    private static void extractZip(Path path4, Path path5) throws IOException {
        Path path6 = path5.normalize();

        while (true) {
            ZipEntry zipEntry;
            try (ZipInputStream zipInputStream = new ZipInputStream(Files.newInputStream(path4))) {
                while ((zipEntry = zipInputStream.getNextEntry()) != null) {
                    String name = zipEntry.getName();
                    int i = name.indexOf(47);
                    if (i >= 0 && i != name.length() - 1) {
                        Path path7 = path6.resolve(name.substring(i + 1)).normalize();
                        if (!path7.startsWith(path6)) {
                            throw new IOException("Bad zip entry " + name);
                        }

                        if (zipEntry.isDirectory()) {
                            Files.createDirectories(path7);
                        } else {
                            Files.createDirectories(path7.getParent());
                            Files.copy(zipInputStream, path7, StandardCopyOption.REPLACE_EXISTING);
                        }
                    }
                }
            }

            return;
        }
    }

    private static void writeRuntimeManifest(Path path4, String text2, String text3) throws Exception {
        Path path5 = path4.normalize();
        TreeMap<String, FileHash> map = new TreeMap<>();

        try (Stream<Path> stream = Files.walk(path5)) {
            for (Path path6 : stream.filter(path7 -> Files.isRegularFile(path7)).sorted(Comparator.naturalOrder()).toList()) {
                String text4 = path5.relativize(path6).toString().replace('\\', '/');
                if (!text4.equals(".zls-runtime-manifest.json") && !text4.equals(".zls-runtime-manifest.sig")) {
                    map.put(text4, new FileHash(Files.size(path6), sha256Hex(path6)));
                }
            }
        }

        JsonObject json = new JsonObject();
        json.addProperty("schema", 1);
        json.addProperty("archiveSha256", text2);
        json.addProperty("sourceUrl", text3);
        json.addProperty("verifiedAtEpochMs", System.currentTimeMillis());
        json.addProperty("fileCount", map.size());
        JsonArray jsonArray = new JsonArray();

        for (Entry<String, FileHash> entry : map.entrySet()) {
            JsonObject json2 = new JsonObject();
            json2.addProperty("path", entry.getKey());
            json2.addProperty("size", entry.getValue().size());
            json2.addProperty("sha256", entry.getValue().sha256());
            jsonArray.add(json2);
        }

        json.add("entries", jsonArray);
        byte[] bytes = GSON.toJson((JsonElement)json).getBytes(StandardCharsets.UTF_8);
        Files.write(path5.resolve(".zls-runtime-manifest.json"), bytes);
        Files.write(path5.resolve(".zls-runtime-manifest.sig"), protectDigest(bytes));
    }

    private static void restoreBackup(Path path4, Path path5) {
        try {
            if (Files.exists(path5) && verifyInstalledRuntime(path5)) {
                deleteQuietly(path4);
                Files.move(path5, path4);
            }
        } catch (Exception ignored) {
        }
    }

    private static void deleteQuietly(Path path4) {
        try {
            deleteRecursively(path4);
        } catch (Exception ignored) {
        }
    }

    private JsonObject loadVersionJson() throws Exception {
        Path target = this.versionDir.resolve("1.21.11.json");
        if (!Files.exists(target)) {
            JsonObject json = JsonParser.parseString(fetchText("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"))
                .getAsJsonObject();

            for (JsonElement jsonElement : json.getAsJsonArray("versions")) {
                JsonObject json2 = jsonElement.getAsJsonObject();
                if (MC_VERSION.equals(json2.get("id").getAsString())) {
                    this.download(new Download(json2.get("url").getAsString(), target, stringOrNull(json2, "sha1"), -1L));
                    break;
                }
            }

            if (!Files.exists(target)) {
                throw new IOException("Minecraft 1.21.11 not found in Mojang manifest");
            }
        }

        return JsonParser.parseString(Files.readString(target)).getAsJsonObject();
    }

    private JsonObject loadFabricProfile() throws Exception {
        Path path4 = Dirs.GAME.resolve("versions").resolve("fabric-1.21.11.json");
        Path path5 = Dirs.GAME.resolve("versions").resolve("fabric-1.21.11.json.sha256");
        if (Files.exists(path4) && Files.exists(path5)) {
            try {
                long l = System.currentTimeMillis() - Files.getLastModifiedTime(path5).toMillis();
                if (l >= 0L && l < REVERIFY_INTERVAL_MS) {
                    String text2 = Files.readString(path5).trim();
                    String text3 = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path4)));
                    if (text2.equalsIgnoreCase(text3)) {
                        return JsonParser.parseString(Files.readString(path4)).getAsJsonObject();
                    }
                }
            } catch (Exception ignored) {
            }
        }

        try {
            JsonArray jsonArray = JsonParser.parseString(fetchText("https://meta.fabricmc.net/v2/versions/loader/1.21.11")).getAsJsonArray();
            String version = null;

            for (JsonElement jsonElement : jsonArray) {
                JsonObject loader = jsonElement.getAsJsonObject().getAsJsonObject("loader");
                if (loader.get("stable").getAsBoolean()) {
                    version = loader.get("version").getAsString();
                    break;
                }
            }

            if (version == null) {
                throw new IOException("No stable Fabric loader for 1.21.11");
            }

            String text5 = fetchText("https://meta.fabricmc.net/v2/versions/loader/1.21.11/" + version + "/profile/json");
            Files.createDirectories(path4.getParent());
            Files.writeString(path4, text5);
            Files.writeString(
                path5, HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text5.getBytes(StandardCharsets.UTF_8)))
            );
        } catch (Exception exception) {
            if (!Files.exists(path4)) {
                throw exception;
            }

            if (Files.exists(path5)) {
                String text6 = Files.readString(path5).trim();
                String text7 = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path4)));
                if (!text6.equalsIgnoreCase(text7)) {
                    throw new IOException("Cached Fabric profile no longer matches its pinned hash", exception);
                }
            }
        }

        return JsonParser.parseString(Files.readString(path4)).getAsJsonObject();
    }

    private Map<String, String> readLibraryPins() {
        try {
            Path path4 = this.librariesDir.resolve(".zls-library-pins.json");
            if (!Files.exists(path4)) {
                return new LinkedHashMap<>();
            } else {
                Map map = GSON.fromJson(Files.readString(path4), (new TypeToken<Map<String, String>>() {}).getType());
                return map != null ? new LinkedHashMap<>(map) : new LinkedHashMap<>();
            }
        } catch (Exception exception) {
            return new LinkedHashMap<>();
        }
    }

    private void writeLibraryPins(Map<String, String> map) {
        try {
            Files.createDirectories(this.librariesDir);
            Files.writeString(this.librariesDir.resolve(".zls-library-pins.json"), GSON.toJson(map));
        } catch (IOException ignored) {
        }
    }

    private String installAssets(JsonObject json) throws Exception {
        String id = json.get("id").getAsString();
        Path target = this.assetsDir.resolve("indexes").resolve(id + ".json");
        this.download(
            new Download(json.get("url").getAsString(), target, stringOrNull(json, "sha1"), json.get("size").getAsLong())
        );
        JsonObject json2 = JsonParser.parseString(Files.readString(target)).getAsJsonObject().getAsJsonObject("objects");
        List<Download> downloads = new ArrayList<>();
        Set<String> set = new LinkedHashSet<>();

        for (Entry<String, JsonElement> entry : json2.entrySet()) {
            JsonObject json3 = entry.getValue().getAsJsonObject();
            String hash = json3.get("hash").getAsString();
            if (set.add(hash)) {
                String text4 = hash.substring(0, 2) + "/" + hash;
                downloads.add(
                    new Download(
                        "https://resources.download.minecraft.net/" + text4,
                        this.assetsDir.resolve("objects").resolve(text4),
                        hash,
                        json3.get("size").getAsLong()
                    )
                );
            }
        }

        this.downloadAll(downloads, "Assets", 0.5, 0.35);
        return id;
    }

    private void syncManagedMods() throws IOException {
        Path path4 = Dirs.ROOT.resolve("managed-mods.json");
        Path path5 = Dirs.MODS.resolve(".managed-mods.json");
        if (Files.exists(path5)) {
            if (Files.exists(path4)) {
                Files.delete(path5);
            } else {
                Files.move(path5, path4);
            }
        }

        Map<String, String> map = new LinkedHashMap<>();
        if (Files.exists(path4)) {
            Map map2 = GSON.fromJson(Files.readString(path4), (new TypeToken<Map<String, String>>() {}).getType());
            if (map2 != null) {
                map.putAll(map2);
            }
        }

        Set<String> set = new LinkedHashSet<>();

        for (String text2 : MANAGED_MODS) {
            try {
                this.updateManagedMod(text2, map, set);
            } catch (Exception exception) {
                this.warnings.add(text2 + ": " + exception.getMessage());
            }
        }

        pruneSupersededMods(map);
        this.retireRetiredMods(map);
        Files.writeString(path4, GSON.toJson(map));
    }

    private void retireRetiredMods(Map<String, String> map) {
        map.entrySet().removeIf(entry -> {
            String text2 = entry.getKey();
            String text3 = splitPin(entry.getValue())[0];
            if (KNOWN_PROJECT_SLUGS.containsKey(text2)) {
                String text4 = splitPin(map.get(KNOWN_PROJECT_SLUGS.get(text2)))[0];
                if (text3 != null && !text3.equals(text4)) {
                    try {
                        Files.deleteIfExists(Dirs.MODS.resolve(text3));
                        Files.deleteIfExists(Dirs.MODS.resolve(text3 + ".disabled"));
                    } catch (IOException exception) {
                        this.warnings.add(text2 + ": " + exception.getMessage());
                    }
                }

                return true;
            } else if (!RETIRED_MODS.contains(text2)) {
                return false;
            } else {
                if (text3 != null) {
                    try {
                        if (!text3.isBlank()) {
                            Files.deleteIfExists(Dirs.MODS.resolve(text3));
                            Files.deleteIfExists(Dirs.MODS.resolve(text3 + ".disabled"));
                        }
                    } catch (IOException exception2) {
                        this.warnings.add(text2 + ": " + exception2.getMessage());
                    }
                }

                return true;
            }
        });
        if (Files.isDirectory(Dirs.MODS)) {
            for (String text5 : RETIRED_MODS) {
                List<String> texts = RETIRED_MOD_PREFIXES.get(text5);
                if (texts != null) {
                    try (DirectoryStream<Path> directoryStream = Files.newDirectoryStream(Dirs.MODS)) {
                        for (Path path4 : directoryStream) {
                            if (!Files.isDirectory(path4)) {
                                String text6 = path4.getFileName().toString().toLowerCase(Locale.ROOT);
                                boolean flag = text6.endsWith(".jar") || text6.endsWith(".jar.disabled");
                                if (flag && texts.stream().anyMatch(text6::contains)) {
                                    Files.deleteIfExists(path4);
                                }
                            }
                        }
                    } catch (IOException exception3) {
                        this.warnings.add(text5 + ": " + exception3.getMessage());
                    }
                }
            }
        }
    }

    private static boolean isModPresent(String text2) {
        return Files.exists(Dirs.MODS.resolve(text2)) || Files.exists(Dirs.MODS.resolve(text2 + ".disabled"));
    }

    static String modFamily(String text2) {
        String text3 = text2.replaceAll("\\.jar(\\.disabled)?$", "");
        return text3.replaceFirst("[-_+ ]v?\\d.*$", "").toLowerCase(Locale.ROOT);
    }

    private static void pruneSupersededMods(Map<String, String> map) throws IOException {
        Map<String, String> map2 = new LinkedHashMap<>();

        for (String text2 : MANAGED_MODS) {
            String text3 = splitPin(map.get(text2))[0];
            if (text3 != null && isModPresent(text3)) {
                map2.put(modFamily(text3), text3);
            }
        }

        map.entrySet().removeIf(entry -> {
            if (MANAGED_MODS.contains(entry.getKey())) {
                return false;
            }

            String text4 = splitPin(entry.getValue())[0];
            return text4 != null && map2.containsKey(modFamily(text4)) && !map2.get(modFamily(text4)).equals(text4);
        });
        if (Files.isDirectory(Dirs.MODS)) {
            try (Stream<Path> stream = Files.list(Dirs.MODS)) {
                for (Path path4 : (Iterable<Path>)stream::iterator) {
                    String toString = path4.getFileName().toString();
                    if (toString.endsWith(".jar") || toString.endsWith(".jar.disabled")) {
                        String text5 = map2.get(modFamily(toString));
                        if (text5 != null && !text5.equals(toString) && !(text5 + ".disabled").equals(toString)) {
                            Files.deleteIfExists(path4);
                        }
                    }
                }
            }
        }
    }

    private void updateManagedMod(String text2, Map<String, String> map, Set<String> set) throws Exception {
        if (set.add(text2)) {
            String[] splitPin2 = splitPin(map.get(text2));
            String text3 = splitPin2[0];
            String text4 = splitPin2[1];
            if (text3 != null && isModPresent(text3)) {
                Path path4 = Files.exists(Dirs.MODS.resolve(text3)) ? Dirs.MODS.resolve(text3) : Dirs.MODS.resolve(text3 + ".disabled");
                if (text4.isEmpty() || text4.equalsIgnoreCase(sha1Hex(path4))) {
                    return;
                }
            }

            JsonArray jsonArray = JsonParser.parseString(fetchText("https://api.modrinth.com/v2/project/" + text2 + "/version" + ("?loaders=" + URLEncoder.encode("[\"fabric\"]", StandardCharsets.UTF_8) + "&game_versions=" + URLEncoder.encode("[\"1.21.11\"]", StandardCharsets.UTF_8))))
                .getAsJsonArray();
            if (jsonArray.isEmpty()) {
                throw new IOException("no build for 1.21.11");
            } else {
                JsonObject json = jsonArray.get(0).getAsJsonObject();
                JsonObject json2 = null;

                for (JsonElement jsonElement : json.getAsJsonArray("files")) {
                    if (json2 == null || jsonElement.getAsJsonObject().get("primary").getAsBoolean()) {
                        json2 = jsonElement.getAsJsonObject();
                    }
                }

                if (json2 == null) {
                    throw new IOException("no file");
                } else {
                    String toString = Path.of(json2.get("filename").getAsString()).getFileName().toString();
                    if (!toString.endsWith(".jar")) {
                        throw new IOException("unexpected file " + toString);
                    } else {
                        for (Entry<String, String> entry : map.entrySet()) {
                            String text9 = splitPin(entry.getValue())[0];
                            if (!entry.getKey().equals(text2)
                                && text9 != null
                                && modFamily(text9).equals(modFamily(toString))
                                && isModPresent(text9)) {
                                return;
                            }
                        }

                        this.progressListener.update("Mods: " + toString, 0.88);
                        Path target = Dirs.MODS.resolve(toString);
                        String sha = stringOrNull(json2.getAsJsonObject("hashes"), "sha1");
                        this.download(
                            new Download(json2.get("url").getAsString(), target, sha, json2.get("size").getAsLong())
                        );
                        if (text3 != null && !text3.equals(toString)) {
                            Files.deleteIfExists(Dirs.MODS.resolve(text3));
                            Files.deleteIfExists(Dirs.MODS.resolve(text3 + ".disabled"));
                        }

                        map.put(text2, toString + "|" + (sha != null ? sha : sha1Hex(target)));

                        for (JsonElement dependency : json.getAsJsonArray("dependencies")) {
                            JsonObject json3 = dependency.getAsJsonObject();
                            if ("required".equals(stringOrNull(json3, "dependency_type"))
                                && json3.has("project_id")
                                && !json3.get("project_id").isJsonNull()) {
                                this.updateManagedMod(json3.get("project_id").getAsString(), map, set);
                            }
                        }
                    }
                }
            }
        }
    }

    private static String[] splitPin(String text2) {
        if (text2 == null) {
            return new String[]{null, ""};
        } else {
            int i = text2.indexOf(124);
            return i < 0 ? new String[]{text2, ""} : new String[]{text2.substring(0, i), text2.substring(i + 1)};
        }
    }

    private void downloadAll(List<Download> downloads, String text2, double d, double d2) throws Exception {
        List<Download> downloads2 = Collections.synchronizedList(new ArrayList());
        ExecutorService executorService = Executors.newFixedThreadPool(12);

        try {
            AtomicInteger atomicInteger = new AtomicInteger();
            int i = downloads.size();
            List<Future<Object>> futures = new ArrayList<>(i);

            for (Download download : downloads) {
                futures.add(executorService.submit(() -> {
                    if (!isDownloaded(download)) {
                        downloads2.add(download);
                    }

                    int incrementAndGet = atomicInteger.incrementAndGet();
                    if (incrementAndGet == i || incrementAndGet % 250 == 0) {
                        this.progressListener.update(text2 + " " + incrementAndGet + "/" + i, d);
                    }

                    return null;
                }));
            }

            for (Future<Object> future : futures) {
                future.get();
            }

            if (downloads2.isEmpty()) {
                return;
            }

            AtomicInteger atomicInteger2 = new AtomicInteger();
            List<Future<Object>> futures2 = new ArrayList<>(downloads2.size());

            for (Download download2 : downloads2) {
                futures2.add(executorService.submit(() -> {
                    this.download(download2);
                    int incrementAndGet2 = atomicInteger2.incrementAndGet();
                    this.progressListener.update(text2 + " " + incrementAndGet2 + "/" + downloads2.size(), d + d2 * incrementAndGet2 / downloads2.size());
                    return null;
                }));
            }

            for (Future<Object> future2 : futures2) {
                future2.get();
            }
        } finally {
            executorService.shutdownNow();
        }
    }

    private static boolean isDownloaded(Download download) throws Exception {
        return Files.exists(download.target)
            && (download.size < 0L || Files.size(download.target) == download.size)
            && (download.sha1 == null || download.sha1.equalsIgnoreCase(sha1Hex(download.target)));
    }

    private void download(Download download) throws Exception {
        if (!isDownloaded(download) || download.size < 0L) {
            Path path4 = download.target.resolveSibling(download.target.getFileName() + ".part");

            try {
                Api.retryOnIoError(() -> {
                    downloadLimited(download.url, path4, null, download.size >= 0L ? download.size : MAX_DOWNLOAD_BYTES);
                    if (download.sha1 != null && !download.sha1.equalsIgnoreCase(sha1Hex(path4))) {
                        throw new IOException("Checksum mismatch: " + download.url);
                    } else {
                        Files.move(path4, download.target, StandardCopyOption.REPLACE_EXISTING);
                        return null;
                    }
                });
            } catch (Exception exception) {
                Files.deleteIfExists(path4);
                throw exception;
            }
        }
    }

    private static void downloadWithProgress(String text2, Path path4, DoubleConsumer doubleConsumer) throws Exception {
        downloadLimited(text2, path4, doubleConsumer, MAX_DOWNLOAD_BYTES);
    }

    private static void downloadLimited(String text2, Path path4, DoubleConsumer doubleConsumer, long l) throws Exception {
        Files.createDirectories(path4.getParent());
        HttpRequest httpRequest = HttpRequest.newBuilder(URI.create(text2)).timeout(Duration.ofMinutes(5L)).header("User-Agent", "ZelestaLauncher/" + BuildInfo.VERSION).build();
        HttpResponse<InputStream> httpResponse = Api.downloadClient().send(httpRequest, BodyHandlers.ofInputStream());
        if (httpResponse.statusCode() != 200) {
            httpResponse.body().close();
            throw new IOException("HTTP " + httpResponse.statusCode() + " " + text2);
        } else {
            long l2 = httpResponse.headers().firstValueAsLong("Content-Length").orElse(-1L);
            if (l2 > l) {
                httpResponse.body().close();
                throw new IOException("Content-Length " + l2 + " exceeds limit " + l + " for " + text2);
            } else {
                try (
                    InputStream body = httpResponse.body();
                    OutputStream outputStream = Files.newOutputStream(path4);
                ) {
                    byte[] bytes = new byte[65536];
                    long l3 = 0L;
                    long l4 = -1L;

                    int i;
                    while ((i = body.read(bytes)) > 0) {
                        l3 += i;
                        if (l3 > l) {
                            throw new IOException("Download exceeds limit " + l + " for " + text2);
                        }

                        outputStream.write(bytes, 0, i);
                        if (doubleConsumer != null && l2 > 0L && l3 * 100L / l2 != l4) {
                            l4 = l3 * 100L / l2;
                            doubleConsumer.accept((double)l3 / l2);
                        }
                    }
                }
            }
        }
    }

    private static String fetchText(String text2) throws Exception {
        return Api.retryOnIoError(() -> {
            HttpRequest httpRequest = HttpRequest.newBuilder(URI.create(text2)).timeout(Duration.ofSeconds(30L)).header("User-Agent", "ZelestaLauncher/" + BuildInfo.VERSION).build();
            HttpResponse<String> httpResponse = Api.downloadClient().send(httpRequest, BodyHandlers.ofString());
            if (httpResponse.statusCode() != 200) {
                throw new IOException("HTTP " + httpResponse.statusCode() + " " + text2);
            } else {
                return httpResponse.body();
            }
        });
    }

    static RuntimeBuild javaRuntimePackage(JsonArray builds) throws IOException {
        try {
            if (builds == null || builds.isEmpty()) {
                throw new IOException("empty metadata");
            }

            JsonObject runtimePackage = builds.get(0).getAsJsonObject().getAsJsonObject("binary").getAsJsonObject("package");
            if (runtimePackage == null || !runtimePackage.has("checksum") || !runtimePackage.has("link")) {
                throw new IOException("metadata lacks checksum or link");
            }

            String checksum = runtimePackage.get("checksum").getAsString().trim();
            String url = runtimePackage.get("link").getAsString().trim();
            if (!checksum.matches("(?i)[0-9a-f]{64}")) {
                throw new IOException("Java runtime metadata has an invalid SHA-256 value");
            }

            if (!isTrustedJavaHost(url)) {
                throw new IOException("Java runtime download host is not trusted: " + url);
            }

            return new RuntimeBuild(url, checksum);
        } catch (RuntimeException exception) {
            throw new IOException("Invalid Java runtime metadata", exception);
        }
    }

    static boolean isTrustedJavaHost(String text2) {
        try {
            URI uri = URI.create(text2);
            String host = uri.getHost();
            if (!"https".equalsIgnoreCase(uri.getScheme()) || host == null) {
                return false;
            }

            host = host.toLowerCase(Locale.ROOT);
            if (!host.equals("api.adoptium.net")
                && !host.equals("github.com")
                && !host.equals("objects.githubusercontent.com")
                && !host.endsWith(".adoptium.net")) {
                return false;
            }
        } catch (IllegalArgumentException exception) {
            return false;
        }

        return true;
    }

    private static String sha1Hex(Path path4) throws Exception {
        MessageDigest messageDigest = MessageDigest.getInstance("SHA-1");

        try (InputStream inputStream = Files.newInputStream(path4)) {
            byte[] bytes = new byte[65536];

            int i;
            while ((i = inputStream.read(bytes)) > 0) {
                messageDigest.update(bytes, 0, i);
            }
        }

        return HexFormat.of().formatHex(messageDigest.digest());
    }

    private static String sha256Hex(Path path4) throws Exception {
        MessageDigest messageDigest = MessageDigest.getInstance("SHA-256");

        try (InputStream inputStream = Files.newInputStream(path4)) {
            byte[] bytes = new byte[65536];

            int i;
            while ((i = inputStream.read(bytes)) > 0) {
                messageDigest.update(bytes, 0, i);
            }
        }

        return HexFormat.of().formatHex(messageDigest.digest());
    }

    static String mavenPath(String text2) {
        String[] strings = text2.split(":");
        String text3 = strings[1];
        String text4 = strings[2];
        String text10 = text3 + "-" + text4 + (strings.length > 3 ? "-" + strings[3] : "") + ".jar";
        text3 = strings[0].replace('.', '/');
        text4 = strings[1];
        return text3 + "/" + text4 + "/" + strings[2] + "/" + text10;
    }

    private static String libraryKey(String text2) {
        String[] strings = text2.split(":");
        return strings[0] + ":" + strings[1] + (strings.length > 3 ? ":" + strings[3] : "");
    }

    private static String stringOrNull(JsonObject json, String text2) {
        JsonElement jsonElement = json == null ? null : json.get(text2);
        return jsonElement != null && !jsonElement.isJsonNull() ? jsonElement.getAsString() : null;
    }

    private static void deleteRecursively(Path path4) throws IOException {
        if (Files.exists(path4)) {
            try (Stream<Path> stream = Files.walk(path4)) {
                for (Path path5 : stream.sorted(Comparator.reverseOrder()).toList()) {
                    Files.delete(path5);
                }
            }
        }
    }

    private record Download(String url, Path target, String sha1, long size) {
    }

    private record FileHash(long size, String sha256) {
    }

    public record Installation(
        Path javaw,
        String mainClass,
        List<String> classpath,
        List<String> jvmArgs,
        List<String> gameArgs,
        String assetIndex,
        String jvmSha256
    ) {
        public Installation(Path javaw, String mainClass, List<String> classpath, List<String> jvmArgs, List<String> gameArgs, String assetIndex) {
            this(javaw, mainClass, classpath, jvmArgs, gameArgs, assetIndex, null);
        }
    }

    record JreManifest(List<RuntimeBuild> approvedBuilds) {
        boolean isApproved(String text2, String text3) {
            return this.approvedBuilds
                .stream()
                .anyMatch(runtimeBuild -> runtimeBuild.sha256().equalsIgnoreCase(text2) && GameInstaller.isTrustedJavaHost(text3));
        }

        RuntimeBuild primary() {
            return this.approvedBuilds.get(0);
        }
    }

    public interface ProgressListener {
        void update(String text2, double d);
    }

    record RuntimeBuild(String url, String sha256) {
    }

    interface RuntimeFetcher {
        RuntimeBuild metadata() throws Exception;

        void download(String text2, Path path4) throws Exception;
    }
}
