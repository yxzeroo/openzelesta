package zelesta.launcher.ui;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelReader;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;
import zelesta.launcher.core.Dirs;
import zelesta.launcher.core.GameAccounts;

final class SkinHeads {
    private static final String[] DEFAULT_SKINS = new String[]{"alex", "ari", "efe", "kai", "makena", "noor", "steve", "sunny", "zuri"};
    private static final int PIXEL_SCALE = 12;
    private static final Path CACHE_DIR = Dirs.ROOT.resolve("skins");
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(8L))
        .followRedirects(Redirect.NORMAL)
        .build();
    private static final Map<String, Image> HEAD_CACHE = new ConcurrentHashMap<>();

    private SkinHeads() {
    }

    static Image cached(GameAccounts.Account account) {
        return HEAD_CACHE.get(skinKey(account));
    }

    static Image load(GameAccounts.Account account) throws IOException, InterruptedException {
        String skinKey2 = skinKey(account);
        Image image = HEAD_CACHE.get(skinKey2);
        if (image != null) {
            return image;
        } else {
            byte[] bytes = account.isMicrosoft() && !account.skinUrl.isBlank() ? downloadSkin(account.skinUrl) : defaultSkin(account.uuid);
            if (bytes == null) {
                return null;
            } else {
                Image image2 = renderHead(new Image(new ByteArrayInputStream(bytes)));
                if (image2 != null) {
                    HEAD_CACHE.put(skinKey2, image2);
                }

                return image2;
            }
        }
    }

    static StackPane view(Image image, double d) {
        ImageView imageView = new ImageView(image);
        imageView.setFitWidth(d);
        imageView.setFitHeight(d);
        imageView.setSmooth(false);
        Rectangle rectangle = new Rectangle(d, d);
        rectangle.setArcWidth(d * 0.36);
        rectangle.setArcHeight(d * 0.36);
        imageView.setClip(rectangle);
        StackPane stackPane = new StackPane(imageView);
        stackPane.setMinSize(d, d);
        stackPane.setPrefSize(d, d);
        stackPane.setMaxSize(d, d);
        return stackPane;
    }

    private static String skinKey(GameAccounts.Account account) {
        String text = account.isMicrosoft() && !account.skinUrl.isBlank() ? account.skinUrl : "default:" + account.uuid;

        return text;
    }

    private static byte[] downloadSkin(String text) throws IOException, InterruptedException {
        Path path = CACHE_DIR.resolve(text.substring(text.lastIndexOf(47) + 1).replaceAll("[^A-Za-z0-9]", "") + ".png");
        if (Files.exists(path)) {
            return Files.readAllBytes(path);
        } else {
            HttpResponse<byte[]> httpResponse = HTTP_CLIENT.send(
                HttpRequest.newBuilder(URI.create(text.replace("http://", "https://"))).timeout(Duration.ofSeconds(12L)).GET().build(),
                BodyHandlers.ofByteArray()
            );
            if (httpResponse.statusCode() != 200) {
                throw new IOException("skin HTTP " + httpResponse.statusCode());
            } else {
                Files.createDirectories(CACHE_DIR);
                Files.write(path, httpResponse.body());
                return httpResponse.body();
            }
        }
    }

    private static byte[] defaultSkin(String name) throws IOException {
        Path jar = Dirs.GAME.resolve("versions").resolve("1.21.11").resolve("1.21.11.jar");
        if (!Files.exists(jar)) {
            return null;
        }

        String skin = DEFAULT_SKINS[Math.floorMod(parseUuid(name).hashCode(), DEFAULT_SKINS.length * 2) % DEFAULT_SKINS.length];

        try (ZipFile zip = new ZipFile(jar.toFile())) {
            ZipEntry entry = zip.getEntry("assets/minecraft/textures/entity/player/wide/" + skin + ".png");
            if (entry == null) {
                return null;
            }

            try (InputStream input = zip.getInputStream(entry)) {
                return input.readAllBytes();
            }
        }
    }

    private static UUID parseUuid(String text) {
        String text2 = text.replace("-", "");
        return new UUID(Long.parseUnsignedLong(text2.substring(0, 16), 16), Long.parseUnsignedLong(text2.substring(16), 16));
    }

    private static Image renderHead(Image image) {
        if (!image.isError() && !(image.getWidth() < 64.0)) {
            PixelReader pixelReader = image.getPixelReader();
            WritableImage writableImage = new WritableImage(96, 96);
            PixelWriter pixelWriter = writableImage.getPixelWriter();

            for (int i = 0; i < 8; i++) {
                for (int j = 0; j < 8; j++) {
                    int i2 = pixelReader.getArgb(8 + j, 8 + i) | 0xFF000000;
                    int argb = pixelReader.getArgb(40 + j, 8 + i);
                    int i3 = argb >>> 24;
                    if (i3 > 0) {
                        i2 = blend(i2, argb, i3);
                    }

                    for (int k = 0; k < 12; k++) {
                        for (int l = 0; l < 12; l++) {
                            pixelWriter.setArgb(j * 12 + l, i * 12 + k, i2);
                        }
                    }
                }
            }

            return writableImage;
        } else {
            return null;
        }
    }

    private static int blend(int i, int i2, int i3) {
        int i4 = ((i2 >> 16 & 0xFF) * i3 + (i >> 16 & 0xFF) * (255 - i3)) / 255;
        int i5 = ((i2 >> 8 & 0xFF) * i3 + (i >> 8 & 0xFF) * (255 - i3)) / 255;
        int i6 = ((i2 & 0xFF) * i3 + (i & 0xFF) * (255 - i3)) / 255;
        return 0xFF000000 | i4 << 16 | i5 << 8 | i6;
    }
}
