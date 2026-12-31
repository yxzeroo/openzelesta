package zelesta.topka.other.profile;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Iterator;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import org.jcodec.api.FrameGrab;
import org.jcodec.api.JCodecException;
import org.jcodec.common.io.FileChannelWrapper;
import org.jcodec.common.io.NIOUtils;
import org.jcodec.common.model.Picture;
import org.jcodec.common.model.Size;
import org.jcodec.scale.AWTUtil;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

@Environment(EnvType.CLIENT)
public final class AvatarPicker {
    public static final int SIZE = 256;
    private static final long MAX_PICTURE_BYTES = 20971520L;
    private static final long MAX_VIDEO_BYTES = 1073741824L;
    private static final long MAX_SAVED_BYTES = 4194304L;
    private static final int MAX_PICTURE_SIDE = 8192;
    private static final int MAX_VIDEO_SIDE = 4096;
    private static final long VIDEO_TIMEOUT_SECONDS = 15L;
    private static final String[] FILE_PATTERNS = new String[]{"*.png", "*.jpg", "*.jpeg", "*.gif", "*.bmp", "*.mp4"};
    private static final AtomicBoolean PICKING = new AtomicBoolean();

    private AvatarPicker() {
    }

    public static boolean busy() {
        return PICKING.get();
    }

    public static void pick(Consumer<String> consumer) {
        if (PICKING.compareAndSet(false, true)) {
            Thread.ofPlatform().daemon().name("zelesta-avatar-pick").start(() -> {
                try {
                    String string = openFileDialog();
                    if (string != null && !string.isBlank()) {
                        BufferedImage bufferedImage = cropToAvatar(read(Path.of(string)));
                        saveCustomPicture(bufferedImage);
                        MinecraftClient.getInstance().execute(() -> ClientAccount.get().showCustomAvatar(bufferedImage));
                        return;
                    }
                } catch (IOException exception) {
                    report(consumer, exception.getMessage());
                    return;
                } catch (OutOfMemoryError | RuntimeException throwable) {
                    report(consumer, "This file could not be read as a picture.");
                    return;
                } finally {
                    PICKING.set(false);
                }
            });
        }
    }

    static BufferedImage readSaved(Path path) {
        try {
            if (Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) && Files.size(path) <= MAX_SAVED_BYTES) {
                BufferedImage bufferedImage;
                try (InputStream inputStream = Files.newInputStream(path)) {
                    BufferedImage image = decodeImage(inputStream);
                    bufferedImage = image.getWidth() <= 512 && image.getHeight() <= 512 ? image : cropToAvatar(image);
                }

                return bufferedImage;
            } else {
                return null;
            }
        } catch (RuntimeException | IOException exception) {
            System.out.println("[zelesta] saved profile picture unreadable: " + exception);
            return null;
        }
    }

    private static void report(Consumer<String> consumer, String text) {
        System.out.println("[zelesta] custom profile picture: " + text);
        MinecraftClient.getInstance().execute(() -> consumer.accept(text));
    }

    private static String openFileDialog() {
        String text;
        try (MemoryStack stackPush = MemoryStack.stackPush()) {
            PointerBuffer pointerBuffer = stackPush.mallocPointer(FILE_PATTERNS.length);

            for (String text2 : FILE_PATTERNS) {
                pointerBuffer.put(stackPush.UTF8(text2));
            }

            pointerBuffer.flip();
            text = TinyFileDialogs.tinyfd_openFileDialog("Choose a profile picture", null, pointerBuffer, "Pictures and MP4 videos", false);
        }

        return text;
    }

    public static BufferedImage read(Path path) throws IOException {
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Pick a picture file.");
        } else {
            long l = Files.size(path);
            Type type = detectType(path);
            if (type == Type.VIDEO) {
                if (l > MAX_VIDEO_BYTES) {
                    throw new IOException("The video is larger than 1 GB.");
                } else {
                    return firstFrame(path);
                }
            } else if (l > MAX_PICTURE_BYTES) {
                throw new IOException("The picture is larger than 20 MB.");
            } else {
                BufferedImage bufferedImage;
                try (InputStream inputStream = Files.newInputStream(path)) {
                    bufferedImage = decodeImage(inputStream);
                }

                return bufferedImage;
            }
        }
    }

    private static Type detectType(Path path) throws IOException {
        byte[] bytes = new byte[12];

        int i;
        try (InputStream inputStream = Files.newInputStream(path)) {
            i = inputStream.readNBytes(bytes, 0, bytes.length);
        }

        if (i >= 8 && bytes[0] == -119 && bytes[1] == 80 && bytes[2] == 78 && bytes[3] == 71) {
            return Type.IMAGE;
        } else if (i >= 3 && bytes[0] == -1 && bytes[1] == -40 && bytes[2] == -1) {
            return Type.IMAGE;
        } else if (i >= 6 && bytes[0] == 71 && bytes[1] == 73 && bytes[2] == 70 && bytes[3] == 56) {
            return Type.IMAGE;
        } else if (i >= 2 && bytes[0] == 66 && bytes[1] == 77) {
            return Type.IMAGE;
        } else if (i >= 12 && bytes[4] == 102 && bytes[5] == 116 && bytes[6] == 121 && bytes[7] == 112) {
            return Type.VIDEO;
        } else {
            throw new IOException("Only PNG, JPG, GIF, BMP or MP4 files work.");
        }
    }

    private static BufferedImage decodeImage(InputStream inputStream) throws IOException {
        BufferedImage bufferedImage;
        try (ImageInputStream imageInputStream = ImageIO.createImageInputStream(inputStream)) {
            if (imageInputStream == null) {
                throw new IOException("The picture could not be read.");
            }

            Iterator<ImageReader> imageReaders = ImageIO.getImageReaders(imageInputStream);
            if (!imageReaders.hasNext()) {
                throw new IOException("Only PNG, JPG, GIF, BMP or MP4 files work.");
            }

            ImageReader imageReader = imageReaders.next();

            try {
                imageReader.setInput(imageInputStream, true, true);
                int width = imageReader.getWidth(0);
                int height = imageReader.getHeight(0);
                if (width <= 0 || height <= 0 || width > MAX_PICTURE_SIDE || height > MAX_PICTURE_SIDE) {
                    throw new IOException("The picture is larger than 8192 px.");
                }

                BufferedImage bufferedImage2 = imageReader.read(0);
                if (bufferedImage2 == null) {
                    throw new IOException("The picture could not be read.");
                }

                bufferedImage = bufferedImage2;
            } finally {
                imageReader.dispose();
            }
        }

        return bufferedImage;
    }

    private static BufferedImage firstFrame(Path path) throws IOException {
        CompletableFuture<BufferedImage> completableFuture = CompletableFuture.supplyAsync(() -> {
            try (FileChannelWrapper fileChannelWrapper = NIOUtils.readableChannel(path.toFile())) {
                FrameGrab frameGrab = FrameGrab.createFrameGrab(fileChannelWrapper);
                Size dim = frameGrab.getMediaInfo().getDim();
                if (dim.getWidth() <= 0 || dim.getHeight() <= 0 || dim.getWidth() > MAX_VIDEO_SIDE || dim.getHeight() > MAX_VIDEO_SIDE) {
                    throw new IllegalStateException("The video is larger than 4096 px.");
                } else {
                    Picture nativeFrame = frameGrab.getNativeFrame();
                    if (nativeFrame == null) {
                        throw new IllegalStateException("The video has no frames.");
                    } else {
                        return AWTUtil.toBufferedImage(nativeFrame);
                    }
                }
            } catch (IOException | JCodecException exception) {
                throw new IllegalStateException("This video could not be read. Try an H.264 MP4 or a picture.", exception);
            }
        }, action -> Thread.ofPlatform().daemon().name("zelesta-avatar-video").start(action));

        try {
            return completableFuture.get(VIDEO_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (TimeoutException exception2) {
            completableFuture.cancel(true);
            throw new IOException("The video took too long to read.");
        } catch (InterruptedException exception3) {
            Thread.currentThread().interrupt();
            throw new IOException("Cancelled.");
        } catch (ExecutionException exception4) {
            Throwable cause = exception4.getCause();
            if (cause instanceof IllegalStateException && cause.getMessage() != null) {
                throw new IOException(cause.getMessage());
            } else {
                throw new IOException("This video could not be read. Try an H.264 MP4 or a picture.");
            }
        }
    }

    private static BufferedImage cropToAvatar(BufferedImage bufferedImage) {
        int i = Math.min(bufferedImage.getWidth(), bufferedImage.getHeight());

        BufferedImage subimage;
        for (subimage = bufferedImage.getSubimage((bufferedImage.getWidth() - i) / 2, (bufferedImage.getHeight() - i) / 2, i, i);
            i / 2 >= 256;
            subimage = scaleSquare(subimage, i)
        ) {
            i /= 2;
        }

        return scaleSquare(subimage, 256);
    }

    private static BufferedImage scaleSquare(BufferedImage bufferedImage, int i) {
        BufferedImage bufferedImage2 = new BufferedImage(i, i, 2);
        Graphics2D graphics = bufferedImage2.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.drawImage(bufferedImage, 0, 0, i, i, null);
        graphics.dispose();
        return bufferedImage2;
    }

    private static void saveCustomPicture(BufferedImage bufferedImage) throws IOException {
        Path parent = ClientAccount.CUSTOM_PICTURE.getParent();
        Files.createDirectories(parent);
        Path path = parent.resolve("custom.png.tmp");
        if (!ImageIO.write(bufferedImage, "png", path.toFile())) {
            throw new IOException("The picture could not be saved.");
        } else {
            Files.move(path, ClientAccount.CUSTOM_PICTURE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            ClientAccount.saveChoice(ClientAccount.Source.CUSTOM);
        }
    }

    @Environment(EnvType.CLIENT)
    private static enum Type {
        IMAGE,
        VIDEO;
    }
}
