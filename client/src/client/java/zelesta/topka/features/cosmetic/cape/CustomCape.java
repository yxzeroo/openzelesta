package zelesta.topka.features.cosmetic.cape;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.ImageInputStream;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import zelesta.topka.other.config.ZelestaPaths;

@Environment(EnvType.CLIENT)
public final class CustomCape {
    public static final Path FOLDER = ZelestaPaths.ROOT.resolve("capes");
    private static final Path CACHE_PATH = FOLDER.resolve(".cache");
    private static final long MAX_FILE_BYTES = 16777216L;
    private static final int MAX_FRAMES = 256;
    private static final int MIN_FRAME_DELAY_MILLIS = 20;
    private static final int MAX_DIMENSION = 2048;
    private static final long MAX_TOTAL_PIXELS = 16000000L;
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10L))
        .followRedirects(Redirect.NORMAL)
        .build();
    private static final List<Identifier> FRAME_IDS = new ArrayList<>();
    private static int[] frameDelays = new int[0];
    private static int durationMillis;
    private static String loadedSource;
    private static int loadGeneration;

    private CustomCape() {
    }

    public static Identifier texture(String text2) {
        if (loadedSource == null && text2 != null && !text2.isBlank()) {
            load(text2);
        }

        if (FRAME_IDS.isEmpty()) {
            return null;
        } else if (FRAME_IDS.size() != 1 && durationMillis > 0) {
            long l = System.currentTimeMillis() % durationMillis;

            for (int i = 0; i < frameDelays.length; i++) {
                l -= frameDelays[i];
                if (l < 0L) {
                    return FRAME_IDS.get(i);
                }
            }

            return FRAME_IDS.get(FRAME_IDS.size() - 1);
        } else {
            return FRAME_IDS.get(0);
        }
    }

    public static void load(String text2) {
        String loadedSource2 = text2 == null ? "" : text2.trim();
        loadedSource = loadedSource2;
        int i = ++loadGeneration;
        if (loadedSource2.isEmpty()) {
            MinecraftClient.getInstance().execute(() -> apply(i, List.of(), new int[0]));
        } else {
            CompletableFuture.<Frames>supplyAsync(() -> {
                try {
                    return decode(readBytes(loadedSource2));
                } catch (Exception exception) {
                    System.err.println("[zelesta] Custom cape failed to load " + loadedSource2 + ": " + exception.getMessage());
                    return null;
                }
            }, Util.getIoWorkerExecutor()).thenAccept(data -> {
                if (data != null) {
                    MinecraftClient.getInstance().execute(() -> apply(i, data.images, data.delays));
                }
            });
        }
    }

    public static void openFolder() {
        try {
            Files.createDirectories(FOLDER);
        } catch (IOException exception) {
            System.err.println("[zelesta] Cannot create cape folder: " + exception.getMessage());
        }

        Util.getOperatingSystem().open(FOLDER.toFile());
    }

    public static void release() {
        loadGeneration++;
        loadedSource = null;
        releaseTextures();
    }

    private static void apply(int i, List<NativeImage> nativeImages, int[] countArray) {
        if (i != loadGeneration) {
            nativeImages.forEach(NativeImage::close);
        } else {
            releaseTextures();

            for (int j = 0; j < nativeImages.size(); j++) {
                NativeImageBackedTexture texture = new NativeImageBackedTexture(() -> "custom_cape", nativeImages.get(j));
                texture.upload();
                Identifier id = Identifier.of("zelesta", "custom_cape/" + i + "_" + j);
                MinecraftClient.getInstance().getTextureManager().registerTexture(id, texture);
                FRAME_IDS.add(id);
            }

            frameDelays = countArray;
            int durationMillis2 = 0;

            for (int i3 : countArray) {
                durationMillis2 += i3;
            }

            durationMillis = durationMillis2;
        }
    }

    private static void releaseTextures() {
        for (Identifier id : FRAME_IDS) {
            MinecraftClient.getInstance().getTextureManager().destroyTexture(id);
        }

        FRAME_IDS.clear();
        frameDelays = new int[0];
        durationMillis = 0;
    }

    private static byte[] readBytes(String text2) throws IOException, InterruptedException {
        String text3 = text2.toLowerCase(Locale.ROOT);
        if (!text3.startsWith("http://") && !text3.startsWith("https://")) {
            Path path = Path.of(text2);
            if (!path.isAbsolute()) {
                path = FOLDER.resolve(text2);
            }

            if (Files.size(path) > MAX_FILE_BYTES) {
                throw new IOException("file is larger than 16 MB");
            } else {
                return Files.readAllBytes(path);
            }
        } else {
            return download(text2);
        }
    }

    private static byte[] download(String text2) throws IOException, InterruptedException {
        Path path = CACHE_PATH.resolve(sha256Hex(text2) + ".cape");
        if (Files.isRegularFile(path)) {
            return Files.readAllBytes(path);
        } else {
            HttpRequest httpRequest = HttpRequest.newBuilder(URI.create(text2)).timeout(Duration.ofSeconds(20L)).GET().build();
            HttpResponse<InputStream> httpResponse = HTTP_CLIENT.send(httpRequest, BodyHandlers.ofInputStream());
            if (httpResponse.statusCode() / 100 != 2) {
                httpResponse.body().close();
                throw new IOException("HTTP " + httpResponse.statusCode());
            } else {
                byte[] bytes;
                try (InputStream body = httpResponse.body()) {
                    bytes = body.readNBytes(16777217);
                }

                if (bytes.length > MAX_FILE_BYTES) {
                    throw new IOException("download is larger than 16 MB");
                } else {
                    Files.createDirectories(CACHE_PATH);
                    Files.write(path, bytes);
                    return bytes;
                }
            }
        }
    }

    private static String sha256Hex(String text2) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text2.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static Frames decode(byte[] bytes) throws IOException {
        Frames data;
        try (ImageInputStream imageInputStream = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> imageReaders = ImageIO.getImageReaders(imageInputStream);
            if (!imageReaders.hasNext()) {
                throw new IOException("unsupported image format");
            }

            ImageReader imageReader = imageReaders.next();

            try {
                imageReader.setInput(imageInputStream, false);
                boolean flag = "gif".equalsIgnoreCase(imageReader.getFormatName());
                int i = flag ? Math.min(imageReader.getNumImages(true), MAX_FRAMES) : 1;
                List<NativeImage> nativeImages = new ArrayList<>();

                try {
                    data = decodeFrames(imageReader, flag, i, nativeImages);
                } catch (RuntimeException exception) {
                    nativeImages.forEach(NativeImage::close);
                    throw new IOException("cape decode failed: " + exception.getMessage(), exception);
                } catch (IOException exception2) {
                    nativeImages.forEach(NativeImage::close);
                    throw exception2;
                }
            } finally {
                imageReader.dispose();
            }
        }

        return data;
    }

    private static Frames decodeFrames(ImageReader imageReader, boolean flag, int i, List<NativeImage> images) throws IOException {
        int[] ints = new int[i];
        BufferedImage bufferedImage = null;
        long l = 0L;

        for (int j = 0; j < i; j++) {
            int width = imageReader.getWidth(j);
            int height = imageReader.getHeight(j);
            if (width <= 0 || height <= 0 || width > MAX_DIMENSION || height > MAX_DIMENSION) {
                throw new IOException("cape image dimensions out of bounds");
            }

            BufferedImage bufferedImage2 = imageReader.read(j);
            if (!flag) {
                l += (long)width * height;
                if (l > 16000000L) {
                    throw new IOException("cape decoded pixel budget exceeded");
                }

                images.add(toNativeImage(bufferedImage2));
                break;
            }

            IIOMetadata imageMetadata = imageReader.getImageMetadata(j);
            Node node = imageMetadata.getAsTree("javax_imageio_gif_image_1.0");
            int i2 = 0;
            int i3 = 0;
            int i4 = 10;
            String nodeValue = "none";

            for (Node firstChild = node.getFirstChild(); firstChild != null; firstChild = firstChild.getNextSibling()) {
                NamedNodeMap attributes = firstChild.getAttributes();
                if ("ImageDescriptor".equals(firstChild.getNodeName())) {
                    i2 = Integer.parseInt(attributes.getNamedItem("imageLeftPosition").getNodeValue());
                    i3 = Integer.parseInt(attributes.getNamedItem("imageTopPosition").getNodeValue());
                } else if ("GraphicControlExtension".equals(firstChild.getNodeName())) {
                    i4 = Integer.parseInt(attributes.getNamedItem("delayTime").getNodeValue());
                    nodeValue = attributes.getNamedItem("disposalMethod").getNodeValue();
                }
            }

            if (bufferedImage == null) {
                int i5 = Math.max(imageReader.getWidth(0), bufferedImage2.getWidth() + i2);
                int i6 = Math.max(imageReader.getHeight(0), bufferedImage2.getHeight() + i3);
                if (i5 > MAX_DIMENSION || i6 > MAX_DIMENSION) {
                    throw new IOException("cape canvas dimensions out of bounds");
                }

                bufferedImage = new BufferedImage(i5, i6, 2);
            }

            l += (long)bufferedImage.getWidth() * bufferedImage.getHeight();
            if (l > 16000000L) {
                throw new IOException("cape decoded pixel budget exceeded");
            }

            BufferedImage bufferedImage3 = "restoreToPrevious".equals(nodeValue) ? copyAsArgb(bufferedImage) : null;
            Graphics2D graphics = bufferedImage.createGraphics();
            graphics.drawImage(bufferedImage2, i2, i3, null);
            graphics.dispose();
            images.add(toNativeImage(bufferedImage));
            ints[j] = Math.max(i4 * 10, MIN_FRAME_DELAY_MILLIS);
            if ("restoreToBackgroundColor".equals(nodeValue)) {
                Graphics2D graphics2 = bufferedImage.createGraphics();
                graphics2.setComposite(AlphaComposite.Clear);
                graphics2.fillRect(i2, i3, bufferedImage2.getWidth(), bufferedImage2.getHeight());
                graphics2.dispose();
            } else if (bufferedImage3 != null) {
                bufferedImage = bufferedImage3;
            }
        }

        return new Frames(images, images.size() == 1 ? new int[]{0} : ints);
    }

    private static BufferedImage copyAsArgb(BufferedImage bufferedImage) {
        BufferedImage bufferedImage2 = new BufferedImage(bufferedImage.getWidth(), bufferedImage.getHeight(), 2);
        Graphics2D graphics = bufferedImage2.createGraphics();
        graphics.drawImage(bufferedImage, 0, 0, null);
        graphics.dispose();
        return bufferedImage2;
    }

    private static NativeImage toNativeImage(BufferedImage colorArgbInternal) {
        NativeImage nativeImage = new NativeImage(colorArgbInternal.getWidth(), colorArgbInternal.getHeight(), true);

        for (int i = 0; i < colorArgbInternal.getHeight(); i++) {
            for (int j = 0; j < colorArgbInternal.getWidth(); j++) {
                nativeImage.setColorArgb(j, i, colorArgbInternal.getRGB(j, i));
            }
        }

        return nativeImage;
    }

    @Environment(EnvType.CLIENT)
    private record Frames(List<NativeImage> images, int[] delays) {
    }
}
