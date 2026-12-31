package zelesta.topka.features.module.impl.render.hats;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;
import zelesta.topka.other.config.ZelestaPaths;
import zelesta.topka.other.profile.AvatarPicker;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.logo.Logos;
import zelesta.topka.other.utils.render.Draw2D;

@Environment(EnvType.CLIENT)
public final class HitImages {
    public static final Path FOLDER = ZelestaPaths.ROOT.resolve("decorations");
    private static final Path PLACES_FILE = FOLDER.resolve("places.properties");
    private static final float BASE_HEIGHT = 300.0F;
    private static final float EDGE_MARGIN = 10.0F;
    private static final float DEFAULT_SIZE = 0.3F;
    private static final float MIN_SIZE = 0.2F;
    private static final float MAX_SIZE = 1.5F;
    private static final float MAX_OFFSET = 3000.0F;
    private static final int MAX_IMAGE_SIDE = 1024;
    private static final int MAX_PICTURES = 64;
    private static final String[] PICTURE_FILTERS = new String[]{"*.png", "*.jpg", "*.jpeg", "*.gif", "*.bmp"};
    private static final List<Hovered> DECORATIONS = new ArrayList<>();
    private static final AtomicBoolean UPLOADING = new AtomicBoolean();
    private static final AtomicBoolean SCANNING = new AtomicBoolean();
    private static final Properties PLACEMENTS = new Properties();
    private static boolean loaded;
    private static int textureCount;
    private static Hovered hovered;

    private HitImages() {
    }

    private static void loadIfNeeded() {
        if (!loaded) {
            loaded = true;
            DECORATIONS.add(new Hovered("nerd", "Nerd", Identifier.of("client", "textures/menu/decor/nerd.png"), 1.0F, null));
            DECORATIONS.add(new Hovered("horse", "Horse", Identifier.of("client", "textures/menu/decor/horse.png"), 0.91276866F, null));
            DECORATIONS.add(new Hovered("cat", "Cat", Identifier.of("client", "textures/menu/decor/cat.png"), 0.9756098F, null));
            if (Files.isRegularFile(PLACES_FILE)) {
                try (InputStream inputStream = Files.newInputStream(PLACES_FILE)) {
                    PLACEMENTS.load(inputStream);
                } catch (IllegalArgumentException | IOException exception) {
                    System.out.println("[zelesta] decoration places unreadable: " + exception);
                }
            }

            for (Hovered hovered : DECORATIONS) {
                loadPlacement(hovered);
            }

            rescan();
        }
    }

    public static List<Hovered> all() {
        loadIfNeeded();
        return DECORATIONS;
    }

    public static boolean busy() {
        return UPLOADING.get();
    }

    public static int shown() {
        int i = 0;

        for (Hovered hovered : all()) {
            if (hovered.on) {
                i++;
            }
        }

        return i;
    }

    public static Hovered hovered() {
        return hovered;
    }

    public static void hover(Hovered hovered2) {
        hovered = hovered2;
    }

    private static void loadPlacement(Hovered hovered) {
        hovered.on = Boolean.parseBoolean(PLACEMENTS.getProperty(hovered.id + ".on", "false"));
        hovered.size = Math.clamp(readFloat(hovered.id + ".size", 0.3F), 0.2F, 1.5F);
        hovered.offsetX = Math.clamp(readFloat(hovered.id + ".x", 0.0F), -3000.0F, 10.0F);
        hovered.offsetY = Math.clamp(readFloat(hovered.id + ".y", 0.0F), -3000.0F, 10.0F);
    }

    private static float readFloat(String text, float f) {
        try {
            return Float.parseFloat(PLACEMENTS.getProperty(text, Float.toString(f)));
        } catch (NumberFormatException exception) {
            return f;
        }
    }

    public static void save() {
        if (loaded) {
            PLACEMENTS.clear();

            for (Hovered hovered : DECORATIONS) {
                PLACEMENTS.setProperty(hovered.id + ".on", Boolean.toString(hovered.on));
                PLACEMENTS.setProperty(hovered.id + ".size", Float.toString(hovered.size));
                PLACEMENTS.setProperty(hovered.id + ".x", Float.toString(hovered.offsetX));
                PLACEMENTS.setProperty(hovered.id + ".y", Float.toString(hovered.offsetY));
            }

            try {
                Files.createDirectories(FOLDER);
                Path path = FOLDER.resolve("places.properties.tmp");

                try (OutputStream outputStream = Files.newOutputStream(path)) {
                    PLACEMENTS.store(outputStream, "Zelesta decorations");
                }

                Files.move(path, PLACES_FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException exception) {
                System.out.println("[zelesta] decoration places not saved: " + exception);
            }
        }
    }

    public static void rescan() {
        if (SCANNING.compareAndSet(false, true)) {
            Set<String> set = new HashSet<>();

            for (Hovered hovered : DECORATIONS) {
                if (!hovered.builtIn()) {
                    set.add(hovered.id);
                }
            }

            Thread.ofPlatform().daemon().name("zelesta-decor-scan").start(() -> {
                List<Path> paths = new ArrayList<>();
                List<LoadedImage> datas = new ArrayList<>();

                try {
                    Files.createDirectories(FOLDER);

                    try (DirectoryStream<Path> directoryStream = Files.newDirectoryStream(FOLDER, "*.{png,jpg,jpeg,gif,bmp,PNG,JPG,JPEG,GIF,BMP}")) {
                        for (Path path : directoryStream) {
                            if (paths.size() >= MAX_PICTURES) {
                                break;
                            }

                            if (Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
                                paths.add(path);
                            }
                        }
                    }

                    paths.sort(null);

                    for (Path file : paths) {
                        if (!set.contains(file.getFileName().toString())) {
                            try {
                                datas.add(new LoadedImage(file, downscale(AvatarPicker.read(file))));
                            } catch (RuntimeException | OutOfMemoryError | IOException throwable) {
                                System.out.println("[zelesta] decoration skipped " + file.getFileName() + ": " + throwable.getMessage());
                            }
                        }
                    }
                } catch (IOException exception) {
                    System.out.println("[zelesta] decoration folder unreadable: " + exception);
                } finally {
                    MinecraftClient.getInstance().execute(() -> {
                        Set<String> set2 = new HashSet<>();

                        for (Path path2 : paths) {
                            set2.add(path2.getFileName().toString());
                        }

                        DECORATIONS.removeIf(hovered3 -> {
                            if (!hovered3.builtIn() && !set2.contains(hovered3.id)) {
                                MinecraftClient.getInstance().getTextureManager().destroyTexture(hovered3.texture);
                                return true;
                            } else {
                                return false;
                            }
                        });

                        for (LoadedImage data : datas) {
                            register(data.file(), data.image(), false);
                        }

                        SCANNING.set(false);
                    });
                }
            });
        }
    }

    private static Hovered register(Path path, BufferedImage bufferedImage, boolean flag2) {
        String toString = path.getFileName().toString();

        for (Hovered hovered : DECORATIONS) {
            if (hovered.id.equals(toString)) {
                return hovered;
            }
        }

        Identifier identifier = Identifier.of("client", "dynamic/decor_" + ++textureCount);
        Logos.register(identifier, "zelesta_decor_" + textureCount, bufferedImage, false);
        String name = toString.contains(".") ? toString.substring(0, toString.lastIndexOf(46)) : toString;
        Hovered hovered3 = new Hovered(toString, name, identifier, (float)bufferedImage.getWidth() / bufferedImage.getHeight(), path);
        loadPlacement(hovered3);
        if (flag2) {
            hovered3.on = true;
        }

        DECORATIONS.add(hovered3);
        return hovered3;
    }

    public static void upload(Consumer<String> consumer) {
        if (UPLOADING.compareAndSet(false, true)) {
            Thread.ofPlatform().daemon().name("zelesta-decor-pick").start(() -> {
                try {
                    String string = chooseFile();
                    if (string != null && !string.isBlank()) {
                        BufferedImage bufferedImage = downscale(AvatarPicker.read(Path.of(string)));
                        Path path = savePicture(bufferedImage, Path.of(string).getFileName().toString());
                        MinecraftClient.getInstance().execute(() -> {
                            register(path, bufferedImage, true);
                            save();
                        });
                        return;
                    }
                } catch (IOException exception) {
                    report(consumer, exception.getMessage());
                    return;
                } catch (OutOfMemoryError | RuntimeException throwable) {
                    report(consumer, "This file could not be read as a picture.");
                    return;
                } finally {
                    UPLOADING.set(false);
                }
            });
        }
    }

    private static void report(Consumer<String> consumer, String text) {
        System.out.println("[zelesta] decoration upload: " + text);
        MinecraftClient.getInstance().execute(() -> consumer.accept(text));
    }

    private static String chooseFile() {
        String text;
        try (MemoryStack stackPush = MemoryStack.stackPush()) {
            PointerBuffer pointerBuffer = stackPush.mallocPointer(PICTURE_FILTERS.length);

            for (String text2 : PICTURE_FILTERS) {
                pointerBuffer.put(stackPush.UTF8(text2));
            }

            pointerBuffer.flip();
            text = TinyFileDialogs.tinyfd_openFileDialog("Choose a decoration picture", null, pointerBuffer, "Pictures", false);
        }

        return text;
    }

    private static Path savePicture(BufferedImage bufferedImage, String text) throws IOException {
        Files.createDirectories(FOLDER);
        String text2 = text.contains(".") ? text.substring(0, text.lastIndexOf(46)) : text;
        text2 = text2.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]+", "_").replaceAll("^_+|_+$", "");
        if (text2.isEmpty()) {
            text2 = "picture";
        }

        if (text2.length() > 40) {
            text2 = text2.substring(0, 40);
        }

        Path path = FOLDER.resolve(text2 + ".png");

        for (int i = 2; Files.exists(path); i++) {
            path = FOLDER.resolve(text2 + "_" + i + ".png");
        }

        Path path2 = FOLDER.resolve(path.getFileName() + ".tmp");
        if (!ImageIO.write(bufferedImage, "png", path2.toFile())) {
            throw new IOException("The picture could not be saved.");
        } else {
            Files.move(path2, path, StandardCopyOption.ATOMIC_MOVE);
            return path;
        }
    }

    private static BufferedImage downscale(BufferedImage bufferedImage) {
        int width = bufferedImage.getWidth();
        int height = bufferedImage.getHeight();
        float f = Math.min(1.0F, 1024.0F / Math.max(width, height));
        int i = Math.max(1, Math.round(width * f));
        int i2 = Math.max(1, Math.round(height * f));
        BufferedImage bufferedImage2 = new BufferedImage(i, i2, 2);
        Graphics2D graphics = bufferedImage2.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        graphics.drawImage(bufferedImage, 0, 0, i, i2, null);
        graphics.dispose();
        return bufferedImage2;
    }

    public static void delete(Hovered hovered2) {
        if (!hovered2.builtIn()) {
            try {
                Files.deleteIfExists(hovered2.path);
            } catch (IOException exception) {
                System.out.println("[zelesta] decoration not deleted: " + exception);
                return;
            }

            DECORATIONS.remove(hovered2);
            if (hovered == hovered2) {
                hovered = null;
            }

            MinecraftClient.getInstance().getTextureManager().destroyTexture(hovered2.texture);
            save();
        }
    }

    public static void openFolder() {
        try {
            Files.createDirectories(FOLDER);
        } catch (IOException exception) {
            System.out.println("[zelesta] decoration folder not created: " + exception);
            return;
        }

        Util.getOperatingSystem().open(FOLDER.toFile());
    }

    public static void toggle(Hovered hovered) {
        hovered.on = !hovered.on;
        save();
    }

    public static void render(float f, float f2, float f3, Hovered hovered) {
        if (!(f3 <= 0.01F)) {
            for (Hovered hovered3 : all()) {
                if (hovered3.on) {
                    float[] floats = bounds(hovered3, f, f2);
                    float f4 = (1.0F - f3) * (floats[2] + 10.0F);
                    Draw2D.texture(
                        hovered3.texture, floats[0] - f4, floats[1], floats[2], floats[3], ColorUtil.replAlpha(ColorUtil.getColor(255), f3)
                    );
                    if (hovered3 == hovered) {
                        Draw2D.outline(
                            floats[0] - 3.0F,
                            floats[1] - 3.0F,
                            floats[2] + 6.0F,
                            floats[3] + 6.0F,
                            1.0F,
                            ColorUtil.replAlpha(ColorUtil.getColor(255), 0.35F * f3),
                            8.0F
                        );
                        Draw2D.rect(
                            floats[0] + floats[2] - 4.0F,
                            floats[1] + floats[3] - 4.0F,
                            8.0F,
                            8.0F,
                            ColorUtil.replAlpha(ColorUtil.getColor(255), 0.9F * f3),
                            4.0F
                        );
                    }
                }
            }
        }
    }

    private static float[] bounds(Hovered hovered, float f, float f2) {
        float f3 = BASE_HEIGHT * hovered.size;
        float f4 = f3 * hovered.aspect;
        return new float[]{f - f4 - 10.0F + hovered.offsetX, f2 - f3 - 10.0F + hovered.offsetY, f4, f3};
    }

    public static Hovered at(float f, float f2, float f3, float f4) {
        List<Hovered> all2 = all();

        for (int i = all2.size() - 1; i >= 0; i--) {
            Hovered hovered = all2.get(i);
            if (hovered.on) {
                float[] floats = bounds(hovered, f, f2);
                if (f3 >= floats[0] && f3 <= floats[0] + floats[2] && f4 >= floats[1] && f4 <= floats[1] + floats[3]) {
                    return hovered;
                }
            }
        }

        return null;
    }

    public static void move(Hovered hovered, float f, float f2, float f3, float f4) {
        float[] floats = bounds(hovered, f3, f4);
        float f5 = Math.max(-3000.0F, 10.0F + floats[2] * 0.5F - f3);
        float f6 = Math.max(-3000.0F, 10.0F + floats[3] * 0.5F - f4);
        float f7 = Math.min(10.0F + floats[2] * 0.5F, 10.0F);
        float f8 = Math.min(10.0F + floats[3] * 0.5F, 10.0F);
        hovered.offsetX = Math.clamp(hovered.offsetX + f, f5, Math.max(f5, f7));
        hovered.offsetY = Math.clamp(hovered.offsetY + f2, f6, Math.max(f6, f8));
    }

    public static void resize(Hovered hovered, double d) {
        float[] floats = bounds(hovered, 0.0F, 0.0F);
        hovered.size = Math.clamp((float)(hovered.size * Math.pow(1.1, d)), 0.2F, 1.5F);
        float[] floats2 = bounds(hovered, 0.0F, 0.0F);
        hovered.offsetX = Math.clamp(hovered.offsetX + (floats2[2] - floats[2]) / 2.0F, -3000.0F, 10.0F);
        hovered.offsetY = Math.clamp(hovered.offsetY + (floats2[3] - floats[3]) / 2.0F, -3000.0F, 10.0F);
    }

    public static void resetPlaces() {
        for (Hovered hovered : all()) {
            hovered.offsetX = 0.0F;
            hovered.offsetY = 0.0F;
            hovered.size = 0.3F;
        }

        save();
    }

    @Environment(EnvType.CLIENT)
    private record LoadedImage(Path file, BufferedImage image) {
    }

    @Environment(EnvType.CLIENT)
    public static final class Hovered {
        private final String id;
        private final String name;
        private final Identifier texture;
        private final float aspect;
        private final Path path;
        private boolean on;
        private float size = 0.3F;
        private float offsetX;
        private float offsetY;

        private Hovered(String id, String name, Identifier texture, float aspect, Path path2) {
            this.id = id;
            this.name = name;
            this.texture = texture;
            this.aspect = aspect;
            this.path = path2;
        }

        public String name() {
            return this.name;
        }

        public Identifier texture() {
            return this.texture;
        }

        public float aspect() {
            return this.aspect;
        }

        public boolean builtIn() {
            return this.path == null;
        }

        public boolean on() {
            return this.on;
        }
    }
}
