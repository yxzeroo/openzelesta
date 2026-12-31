package zelesta.launcher.ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.twelvemonkeys.imageio.plugins.webp.WebPImageReaderSpi;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpRequest.Builder;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import zelesta.launcher.core.BuildInfo;
import zelesta.launcher.core.Dirs;

final class Modrinth {
    private static final long MAX_JAR_BYTES = 134217728L;
    private static final int MAX_ICON_BYTES = 2097152;
    private static final int ICON_SIZE = 96;
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10L))
        .followRedirects(Redirect.NORMAL)
        .build();

    private Modrinth() {
    }

    static SearchResult search(String text, int offset, int i) throws IOException, InterruptedException {
        String text2 = "[[\"project_type:mod\"],[\"categories:fabric\"],[\"versions:1.21.11\"],[\"client_side:required\",\"client_side:optional\"]]";
        String text3 = text == null ? "" : text.trim();
        String text11 = "https://api.modrinth.com/v2/search?limit="
            + i
            + "&offset="
            + offset
            + "&index="
            + (text3.isEmpty() ? "downloads" : "relevance")
            + "&facets="
            + urlEncode(text2)
            + (text3.isEmpty() ? "" : "&query=" + urlEncode(text3));
        JsonObject json = JsonParser.parseString(get(text11)).getAsJsonObject();
        List<Project> hits = new ArrayList<>();

        for (JsonElement jsonElement : json.getAsJsonArray("hits")) {
            JsonObject json2 = jsonElement.getAsJsonObject();
            String text12 = stringOrEmpty(json2, "icon_url");
            hits.add(
                new Project(
                    stringOrEmpty(json2, "project_id"),
                    stringOrEmpty(json2, "slug"),
                    stringOrEmpty(json2, "title"),
                    stringOrEmpty(json2, "description"),
                    stringOrEmpty(json2, "author"),
                    json2.has("downloads") ? json2.get("downloads").getAsLong() : 0L,
                    text12.isBlank() ? stringOrEmpty(json2, "featured_gallery") : text12
                )
            );
        }

        return new SearchResult(hits, offset, json.has("total_hits") ? json.get("total_hits").getAsInt() : hits.size());
    }

    static Set<String> installedProjects() throws IOException, InterruptedException {
        Map<String, Path> map = new LinkedHashMap<>();
        if (Files.isDirectory(Dirs.MODS)) {
            try (DirectoryStream<Path> directoryStream = Files.newDirectoryStream(Dirs.MODS)) {
                for (Path path : directoryStream) {
                    String toLowerCase = path.getFileName().toString().toLowerCase();
                    if (toLowerCase.endsWith(".jar") || toLowerCase.endsWith(".jar.disabled")) {
                        map.put(hashHex("SHA-1", Files.readAllBytes(path)), path);
                    }
                }
            }
        }

        Set<String> set = new LinkedHashSet<>();
        if (!map.isEmpty()) {
            JsonArray jsonArray = new JsonArray();
            map.keySet().forEach(jsonArray::add);
            JsonObject json = new JsonObject();
            json.add("hashes", jsonArray);
            json.addProperty("algorithm", "sha1");
            JsonObject json2 = JsonParser.parseString(post("https://api.modrinth.com/v2/version_files", json.toString()))
                .getAsJsonObject();

            for (Entry<String, JsonElement> entry : json2.entrySet()) {
                JsonObject json3 = entry.getValue().getAsJsonObject();
                if (json3.has("project_id")) {
                    set.add(json3.get("project_id").getAsString());
                }
            }
        }

        return set;
    }

    static List<Path> install(String text, Set<String> set, InstallListener installListener) throws Exception {
        List<Path> paths = new ArrayList<>();
        installWithDependencies(text, set, new LinkedHashSet<>(), paths, installListener, 0);
        return paths;
    }

    private static void installWithDependencies(String text, Set<String> set, Set<String> set2, List<Path> paths, InstallListener installListener, int i) throws Exception {
        if (i <= 4 && set2.add(text) && (i <= 0 || !set.contains(text))) {
            String text5 = "?loaders=" + urlEncode("[\"fabric\"]") + "&game_versions=" + urlEncode("[\"1.21.11\"]");
            JsonArray jsonArray = JsonParser.parseString(get("https://api.modrinth.com/v2/project/" + urlEncode(text) + "/version" + text5))
                .getAsJsonArray();
            if (jsonArray.isEmpty()) {
                throw new IOException("no Fabric build for Minecraft 1.21.11");
            } else {
                JsonObject json = jsonArray.get(0).getAsJsonObject();

                for (JsonElement jsonElement : jsonArray) {
                    if ("release".equals(stringOrEmpty(jsonElement.getAsJsonObject(), "version_type"))) {
                        json = jsonElement.getAsJsonObject();
                        break;
                    }
                }

                JsonObject json2 = null;

                for (JsonElement file : json.getAsJsonArray("files")) {
                    JsonObject json3 = file.getAsJsonObject();
                    if (json2 == null || json3.has("primary") && json3.get("primary").getAsBoolean()) {
                        json2 = json3;
                    }
                }

                if (json2 == null) {
                    throw new IOException("the release has no file");
                } else {
                    String toString = Path.of(stringOrEmpty(json2, "filename")).getFileName().toString();
                    if (toString.toLowerCase().endsWith(".jar") && !toString.contains("..")) {
                        URI uri = URI.create(stringOrEmpty(json2, "url"));
                        if ("https".equals(uri.getScheme()) && "cdn.modrinth.com".equals(uri.getHost())) {
                            long l = json2.has("size") ? json2.get("size").getAsLong() : 0L;
                            if (l > MAX_JAR_BYTES) {
                                throw new IOException(toString + " is too large");
                            } else {
                                String text7 = stringOrEmpty(json2.getAsJsonObject("hashes"), "sha512");
                                if (text7.isEmpty()) {
                                    throw new SecurityException("missing checksum for " + toString);
                                } else {
                                    installListener.update(toString, 0.2);
                                    HttpResponse<InputStream> httpResponse = HTTP_CLIENT.send(
                                        requestBuilder(uri).timeout(Duration.ofMinutes(3L)).build(), BodyHandlers.ofInputStream()
                                    );
                                    if (httpResponse.statusCode() != 200) {
                                        throw new IOException("HTTP " + httpResponse.statusCode() + " for " + toString);
                                    } else {
                                        byte[] bytes;
                                        try (InputStream body = httpResponse.body()) {
                                            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
                                            byte[] bytes2 = new byte[65536];
                                            long l2 = 0L;

                                            int i2;
                                            while ((i2 = body.read(bytes2)) != -1) {
                                                l2 += i2;
                                                if (l2 > MAX_JAR_BYTES) {
                                                    throw new IOException(toString + " is too large");
                                                }

                                                byteArrayOutputStream.write(bytes2, 0, i2);
                                            }

                                            bytes = byteArrayOutputStream.toByteArray();
                                        }

                                        if (!hashHex("SHA-512", bytes).equalsIgnoreCase(text7)) {
                                            throw new SecurityException("checksum mismatch for " + toString);
                                        } else {
                                            Files.createDirectories(Dirs.MODS);
                                            Path path = Dirs.MODS.resolve(toString).normalize();
                                            if (!path.startsWith(Dirs.MODS.normalize())) {
                                                throw new SecurityException("bad file name " + toString);
                                            } else {
                                                Path tempFile = Files.createTempFile(Dirs.MODS, ".modrinth-", ".part");

                                                try {
                                                    Files.write(tempFile, bytes);
                                                    Files.move(
                                                        tempFile, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE
                                                    );
                                                } finally {
                                                    Files.deleteIfExists(tempFile);
                                                }

                                                paths.add(path);
                                                set.add(text);
                                                installListener.update(toString, 1.0);

                                                for (JsonElement dependency : json.getAsJsonArray("dependencies")) {
                                                    JsonObject json4 = dependency.getAsJsonObject();
                                                    if ("required".equals(stringOrEmpty(json4, "dependency_type"))) {
                                                        String text8 = stringOrEmpty(json4, "project_id");
                                                        if (text8.isEmpty() && !stringOrEmpty(json4, "version_id").isEmpty()) {
                                                            text8 = stringOrEmpty(
                                                                JsonParser.parseString(
                                                                        get("https://api.modrinth.com/v2/version/" + urlEncode(stringOrEmpty(json4, "version_id")))
                                                                    )
                                                                    .getAsJsonObject(),
                                                                "project_id"
                                                            );
                                                        }

                                                        if (!text8.isEmpty()) {
                                                            installWithDependencies(text8, set, set2, paths, installListener, i + 1);
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            throw new SecurityException("download host is not Modrinth: " + uri.getHost());
                        }
                    } else {
                        throw new IOException("unexpected file " + toString);
                    }
                }
            }
        }
    }

    static Image icon(String text) throws IOException, InterruptedException {
        URI uri = URI.create(text);
        if ("https".equalsIgnoreCase(uri.getScheme()) && "cdn.modrinth.com".equalsIgnoreCase(uri.getHost())) {
            HttpResponse<InputStream> httpResponse = HTTP_CLIENT.send(requestBuilder(uri).timeout(Duration.ofSeconds(15L)).build(), BodyHandlers.ofInputStream());

            Image image;
            try (InputStream body = httpResponse.body()) {
                if (httpResponse.statusCode() != 200) {
                    throw new IOException("Modrinth icon HTTP " + httpResponse.statusCode());
                }

                byte[] nBytes = body.readNBytes(2097153);
                if (nBytes.length > MAX_ICON_BYTES) {
                    throw new IOException("Modrinth icon exceeds size limit");
                }

                image = decodeIcon(nBytes);
            }

            return image;
        } else {
            throw new IOException("Invalid Modrinth icon URL");
        }
    }

    static Image decodeIcon(byte[] bytes) throws IOException {
        ByteArrayInputStream stream = new ByteArrayInputStream(bytes);
        WebPImageReaderSpi webp = new WebPImageReaderSpi();

        try (MemoryCacheImageInputStream input = new MemoryCacheImageInputStream(stream)) {
            if (webp.canDecodeInput(input)) {
                ImageReader reader = webp.createReaderInstance();

                try {
                    reader.setInput(input);
                    int step = Math.ceilDiv(Math.max(reader.getWidth(0), reader.getHeight(0)), ICON_SIZE);
                    ImageReadParam param = reader.getDefaultReadParam();
                    param.setSourceSubsampling(step, step, 0, 0);
                    BufferedImage decoded = reader.read(0, param);
                    int width = decoded.getWidth();
                    int height = decoded.getHeight();
                    int[] pixels = decoded.getRGB(0, 0, width, height, null, 0, width);
                    WritableImage image = new WritableImage(width, height);
                    image.getPixelWriter().setPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), pixels, 0, width);
                    return image;
                } finally {
                    reader.dispose();
                }
            }
        }

        Image image = new Image(new ByteArrayInputStream(bytes), 96.0, 96.0, true, true);
        if (image.isError()) {
            throw new IOException("Modrinth icon could not be decoded", image.getException());
        }

        return image;
    }

    private static String get(String text) throws IOException, InterruptedException {
        HttpResponse<String> httpResponse = HTTP_CLIENT.send(
            requestBuilder(URI.create(text)).timeout(Duration.ofSeconds(20L)).build(), BodyHandlers.ofString()
        );
        if (httpResponse.statusCode() == 429) {
            throw new IOException("Modrinth is rate limiting requests, try again in a minute");
        } else if (httpResponse.statusCode() != 200) {
            throw new IOException("Modrinth answered HTTP " + httpResponse.statusCode());
        } else {
            return httpResponse.body();
        }
    }

    private static String post(String text, String text2) throws IOException, InterruptedException {
        HttpRequest httpRequest = requestBuilder(URI.create(text))
            .timeout(Duration.ofSeconds(20L))
            .header("Content-Type", "application/json")
            .POST(BodyPublishers.ofString(text2))
            .build();
        HttpResponse<String> httpResponse = HTTP_CLIENT.send(httpRequest, BodyHandlers.ofString());
        if (httpResponse.statusCode() != 200) {
            throw new IOException("Modrinth answered HTTP " + httpResponse.statusCode());
        } else {
            return httpResponse.body();
        }
    }

    private static Builder requestBuilder(URI uri) {
        return HttpRequest.newBuilder(uri).header("User-Agent", "ZelestaLauncher/" + BuildInfo.VERSION);
    }

    private static String urlEncode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

    private static String stringOrEmpty(JsonObject json, String text) {
        return json != null && json.has(text) && !json.get(text).isJsonNull() ? json.get(text).getAsString() : "";
    }

    private static String hashHex(String text, byte[] bytes) throws IOException {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance(text).digest(bytes));
        } catch (NoSuchAlgorithmException exception) {
            throw new IOException(exception);
        }
    }

    static String compact(long l) {
        if (l >= 1000000L) {
            return String.format(Locale.ROOT, "%.1fM", l / 1000000.0);
        } else {
            return l >= 1000L ? String.format(Locale.ROOT, "%.1fK", l / 1000.0) : Long.toString(l);
        }
    }

    interface InstallListener {
        void update(String text, double d);
    }

    record Project(String id, String slug, String title, String description, String author, long downloads, String iconUrl) {
    }

    record SearchResult(List<Project> hits, int offset, int total) {
    }
}
