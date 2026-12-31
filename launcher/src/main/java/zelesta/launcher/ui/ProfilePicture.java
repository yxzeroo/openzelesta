package zelesta.launcher.ui;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D.Float;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Iterator;
import java.util.Properties;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import zelesta.launcher.core.Dirs;

final class ProfilePicture {
    private static final Path PICTURE_DIR = Dirs.CONFIGS.resolve("profile");
    private static final Path DISCORD_PICTURE = PICTURE_DIR.resolve("discord.png");
    private static final Path DISCORD_SOURCE = PICTURE_DIR.resolve("discord.source");
    private static final Path CUSTOM_PICTURE = PICTURE_DIR.resolve("custom.png");
    private static final Path AVATAR_PREFS = PICTURE_DIR.resolve("avatar.properties");
    private static final long MAX_CUSTOM_BYTES = 4194304L;
    private static final int OUTPUT_SIZE = 512;
    private static final int MAX_AVATAR_BYTES = 4194304;
    private static final int MAX_DIMENSION = 8192;
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).build();

    private ProfilePicture() {
    }

    static byte[] load(DiscordPresence.User user) throws IOException, InterruptedException {
        if (user != null) {
            try {
                cacheDiscordAvatar(user);
            } catch (IOException exception) {
                System.err.println("[Launcher] Discord avatar: " + exception.getMessage());
            }
        }

        if (customChosen()) {
            byte[] customPicture = readCustomPicture();
            if (customPicture != null) {
                return customPicture;
            }
        }

        return Files.isRegularFile(DISCORD_PICTURE) ? Files.readAllBytes(DISCORD_PICTURE) : null;
    }

    static boolean customChosen() {
        if (Files.isRegularFile(AVATAR_PREFS) && Files.isRegularFile(CUSTOM_PICTURE)) {
            Properties properties = new Properties();

            try (InputStream inputStream = Files.newInputStream(AVATAR_PREFS)) {
                properties.load(inputStream);
            } catch (IllegalArgumentException | IOException exception) {
                return false;
            }

            return "custom".equals(properties.getProperty("source"));
        } else {
            return false;
        }
    }

    private static byte[] readCustomPicture() {
        try {
            if (Files.size(CUSTOM_PICTURE) > MAX_CUSTOM_BYTES) {
                return null;
            } else {
                BufferedImage bufferedImage;
                try (InputStream inputStream = Files.newInputStream(CUSTOM_PICTURE)) {
                    bufferedImage = decodeImage(inputStream);
                }

                ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
                ImageIO.write(bufferedImage, "png", byteArrayOutputStream);
                return byteArrayOutputStream.toByteArray();
            }
        } catch (RuntimeException | IOException exception) {
            System.err.println("[Launcher] Custom profile picture unreadable: " + exception.getMessage());
            return null;
        }
    }

    private static void cacheDiscordAvatar(DiscordPresence.User user) throws IOException, InterruptedException {
        String avatarUrl = user.avatarUrl();
        if (!Files.isRegularFile(DISCORD_PICTURE) || !Files.isRegularFile(DISCORD_SOURCE) || !avatarUrl.equals(Files.readString(DISCORD_SOURCE, StandardCharsets.UTF_8))) {
            HttpResponse<InputStream> httpResponse = HTTP_CLIENT.send(
                HttpRequest.newBuilder(URI.create(avatarUrl)).timeout(Duration.ofSeconds(10L)).build(), BodyHandlers.ofInputStream()
            );

            byte[] bytes;
            try (InputStream body = httpResponse.body()) {
                if (httpResponse.statusCode() != 200) {
                    throw new IOException("Discord avatar download returned HTTP " + httpResponse.statusCode());
                }

                bytes = body.readNBytes(4194305);
            }

            if (bytes.length > MAX_AVATAR_BYTES) {
                throw new IOException("Discord avatar is too large");
            } else {
                BufferedImage bufferedImage = decodeImage(new ByteArrayInputStream(bytes));
                Files.createDirectories(PICTURE_DIR);
                Path path = PICTURE_DIR.resolve("discord.png.tmp");
                ImageIO.write(cropToCircle(bufferedImage), "png", path.toFile());
                Files.move(path, DISCORD_PICTURE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                Files.writeString(DISCORD_SOURCE, avatarUrl, StandardCharsets.UTF_8);
            }
        }
    }

    private static BufferedImage decodeImage(InputStream inputStream) throws IOException {
        try (ImageInputStream imageInputStream = ImageIO.createImageInputStream(inputStream)) {
            if (imageInputStream == null) {
                throw new IOException("Picture could not be read");
            }

            Iterator<ImageReader> imageReaders = ImageIO.getImageReaders(imageInputStream);
            if (!imageReaders.hasNext()) {
                throw new IOException("Picture is not an image");
            }

            ImageReader imageReader = imageReaders.next();

            try {
                imageReader.setInput(imageInputStream, true, true);
                if (imageReader.getWidth(0) > MAX_DIMENSION || imageReader.getHeight(0) > MAX_DIMENSION) {
                    throw new IOException("Picture is larger than 8192 px");
                }

                return imageReader.read(0);
            } finally {
                imageReader.dispose();
            }
        }
    }

    private static BufferedImage cropToCircle(BufferedImage bufferedImage) {
        int i = Math.min(bufferedImage.getWidth(), bufferedImage.getHeight());
        BufferedImage subimage = bufferedImage.getSubimage((bufferedImage.getWidth() - i) / 2, (bufferedImage.getHeight() - i) / 2, i, i);
        BufferedImage bufferedImage2 = new BufferedImage(512, 512, 2);
        Graphics2D graphics = bufferedImage2.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        graphics.setClip(new Float(0.0F, 0.0F, 512.0F, 512.0F));
        graphics.drawImage(subimage, 0, 0, 512, 512, null);
        graphics.dispose();
        return bufferedImage2;
    }
}
