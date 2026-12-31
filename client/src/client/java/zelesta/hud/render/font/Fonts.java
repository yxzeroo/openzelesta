package zelesta.hud.render.font;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.Minee;

@Environment(EnvType.CLIENT)
public final class Fonts {
    private static final Map<String, CompletableFuture<SdfFont.PreparedFont>> PENDING = new HashMap<>();
    private static final Map<String, SdfFont> LOADED = new HashMap<>();
    private static final Set<String> REQUESTED = new HashSet<>();
    private static CompletableFuture<SdfFont.PreparedFont> lucidePreparation;
    private static SdfFont sdfFont;
    private static Type type = Type.INTER;
    private static Type displayType = Type.INTER;
    private static Path customPath;
    private static long customModifiedTime;
    private static CompletableFuture<SdfFont.PreparedFont> customLoading;
    private static SdfFont customFont;
    private static boolean customFailed;

    private Fonts() {
    }

    public static void preload() {
        for (FontWeight fontWeight : FontWeight.values()) {
            request(Type.INTER.file(fontWeight));
        }

        if (lucidePreparation == null) {
            lucidePreparation = CompletableFuture.supplyAsync(() -> prepareBundled("lucide.ttf", LucideIcons.all(), 64), Fonts::startLoaderThread);
        }
    }

    public static void configure(Type type3, Type type4, Path customPath2) {
        type = type3;
        displayType = type4;
        boolean flag2 = type3 == Type.CUSTOM || type4 == Type.CUSTOM;
        if (flag2 && customPath2 != null) {
            long millis;
            try {
                millis = Files.getLastModifiedTime(customPath2).toMillis();
            } catch (IOException exception) {
                millis = 0L;
            }

            if (!customPath2.equals(customPath) || millis != customModifiedTime) {
                customPath = customPath2;
                customModifiedTime = millis;
                customFailed = false;
                String text = "custom_" + Integer.toHexString(customPath2.toAbsolutePath().toString().hashCode());
                customLoading = CompletableFuture.supplyAsync(() -> prepareCustom(customPath2, text), Fonts::startLoaderThread);
            }
        }
    }

    public static SdfFont get(FontWeight fontWeight) {
        Type type3 = fontWeight.display() ? displayType : type;
        if (type3 == Type.CUSTOM) {
            SdfFont textRenderer = loadedCustomFont();
            if (textRenderer != null) {
                return textRenderer;
            }

            type3 = Type.INTER;
        }

        return loadedFont(type3.file(fontWeight));
    }

    private static SdfFont loadedFont(String text) {
        SdfFont textRenderer = LOADED.get(text);
        if (textRenderer != null) {
            return textRenderer;
        } else {
            request(text);
            CompletableFuture<SdfFont.PreparedFont> completableFuture = PENDING.get(text);
            if (completableFuture != null && completableFuture.isDone()) {
                PENDING.remove(text);
                textRenderer = finishLoading(completableFuture, text);
                if (textRenderer != null) {
                    LOADED.put(text, textRenderer);
                }

                return textRenderer;
            } else {
                return null;
            }
        }
    }

    private static void request(String text) {
        if (REQUESTED.add(text)) {
            PENDING.put(text, CompletableFuture.supplyAsync(() -> prepareBundled(text, SdfFont.defaultCharset(), 48), Fonts::startLoaderThread));
        }
    }

    private static SdfFont loadedCustomFont() {
        if (customFailed) {
            return null;
        } else {
            if (customLoading != null && customLoading.isDone()) {
                CompletableFuture<SdfFont.PreparedFont> completableFuture = customLoading;
                customLoading = null;
                SdfFont textRenderer = finishLoading(completableFuture, String.valueOf(customPath));
                if (textRenderer == null) {
                    customFailed = true;
                } else {
                    customFont = textRenderer;
                }
            }

            return customFont;
        }
    }

    public static SdfFont textures() {
        if (sdfFont == null && lucidePreparation != null && lucidePreparation.isDone()) {
            sdfFont = finishLoading(lucidePreparation, "lucide.ttf");
            lucidePreparation = null;
            return sdfFont;
        } else {
            return sdfFont;
        }
    }

    private static SdfFont finishLoading(CompletableFuture<SdfFont.PreparedFont> completableFuture, String text) {
        try {
            return new SdfFont(completableFuture.join());
        } catch (RuntimeException exception) {
            Minee.LOGGER.error("[zelesta] font {} failed", text, exception);
            return null;
        }
    }

    private static SdfFont.PreparedFont prepareBundled(String name, int[] ints, int glyphSize) {
        long nanoTime = System.nanoTime();
        String text2 = "/assets/zelesta/fonts/" + name;

        try (InputStream resourceAsStream = Fonts.class.getResourceAsStream(text2)) {
            if (resourceAsStream == null) {
                throw new FileNotFoundException(text2);
            }

            SdfFont.PreparedFont helper = new SdfFont.PreparedFont(name, resourceAsStream.readAllBytes(), ints, glyphSize);
            Minee.LOGGER.info("[zelesta] font '{}' prepared in {} ms", name, (System.nanoTime() - nanoTime) / 1000000L);
            return helper;
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static SdfFont.PreparedFont prepareCustom(Path path2, String name) {
        long nanoTime = System.nanoTime();

        try {
            SdfFont.PreparedFont helper = new SdfFont.PreparedFont(name, Files.readAllBytes(path2), SdfFont.defaultCharset(), 48);
            Minee.LOGGER.info("[zelesta] custom font '{}' prepared in {} ms", path2.getFileName(), (System.nanoTime() - nanoTime) / 1000000L);
            return helper;
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static void startLoaderThread(Runnable action) {
        Thread thread = new Thread(action, "zelesta Font Loader");
        thread.setDaemon(true);
        thread.start();
    }

    @Environment(EnvType.CLIENT)
    public static enum Type {
        INTER,
        ONEST,
        UNBOUNDED,
        CUSTOM;

        String file(FontWeight fontWeight) {
            return switch (this) {
                case INTER -> {
                    switch (fontWeight) {
                        case REGULAR:
                            yield "inter-regular.ttf";
                        case MEDIUM:
                            yield "inter-medium.ttf";
                        case SEMIBOLD:
                        case DISPLAY:
                            yield "inter-semibold.ttf";
                        case BOLD:
                        case DISPLAY_BOLD:
                        case DISPLAY_BLACK:
                            yield "inter-bold.ttf";
                        default:
                            throw new MatchException(null, null);
                    }
                }
                case ONEST -> {
                    switch (fontWeight) {
                        case REGULAR:
                            yield "onest-regular.ttf";
                        case MEDIUM:
                            yield "onest-medium.ttf";
                        case SEMIBOLD:
                        case DISPLAY:
                            yield "onest-semibold.ttf";
                        case BOLD:
                        case DISPLAY_BOLD:
                        case DISPLAY_BLACK:
                            yield "onest-bold.ttf";
                        default:
                            throw new MatchException(null, null);
                    }
                }
                case UNBOUNDED -> {
                    switch (fontWeight) {
                        case REGULAR:
                        case MEDIUM:
                        case DISPLAY:
                            yield "unbounded-medium.ttf";
                        case SEMIBOLD:
                        case BOLD:
                        case DISPLAY_BOLD:
                            yield "unbounded-bold.ttf";
                        case DISPLAY_BLACK:
                            yield "unbounded-black.ttf";
                        default:
                            throw new MatchException(null, null);
                    }
                }
                case CUSTOM -> null;
            };
        }
    }
}
