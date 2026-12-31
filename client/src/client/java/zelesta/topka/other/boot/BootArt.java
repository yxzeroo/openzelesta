package zelesta.topka.other.boot;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2fStack;
import zelesta.hud.Minee;

@Environment(EnvType.CLIENT)
final class BootArt {
    private static final int SAMPLES_PER_TEXEL = 4;
    private static final int HALO_SPREAD = 3;
    private static Identifier glowTexture;
    private static int width;
    private static Identifier[] tileTextures;
    private static int[] tileWidths;
    private static boolean loadFailed;
    private static final Map<Integer, Identifier> CAP_TEXTURES = new HashMap<>();
    private static final Map<Integer, Identifier> HALO_TEXTURES = new HashMap<>();

    private BootArt() {
    }

    static void preload(int i) {
        loadArt();
        CAP_TEXTURES.computeIfAbsent(i, BootArt::capTexture);
        HALO_TEXTURES.computeIfAbsent(i, BootArt::haloTexture);
    }

    static void mark(DrawContext context, float f, float f2, float f3, float f4, int color) {
        if (color >>> 24 != 0 && loadArt()) {
            int i2 = 0;

            while (i2 + 1 < tileWidths.length && tileWidths[i2 + 1] >= f3) {
                i2++;
            }

            drawRotated(context, tileTextures[i2], tileWidths[i2], f, f2, f3, f4, color);
        }
    }

    static void glow(DrawContext context, float f, float f2, float f3, float f4, int color) {
        if (color >>> 24 != 0 && loadArt()) {
            drawRotated(context, glowTexture, width, f, f2, f3 * 2.0F, f4, color);
        }
    }

    static void halo(DrawContext context, float f, float f2, float f3, int i, int color) {
        if (color >>> 24 != 0 && !(f3 <= 0.0F)) {
            int i3 = i * 3;
            drawCapsule(
                context, HALO_TEXTURES.computeIfAbsent(i, BootArt::haloTexture), i + i3 * 2, f - i3, f2 - i3, f3 + i3 * 2, color
            );
        }
    }

    static void capsule(DrawContext context, float f, float f2, float f3, int height, int color) {
        if (color >>> 24 != 0 && !(f3 <= 0.0F)) {
            drawCapsule(context, CAP_TEXTURES.computeIfAbsent(height, BootArt::capTexture), height, f, f2, f3, color);
        }
    }

    private static void drawRotated(DrawContext context, Identifier sprite, int width, float f, float f2, float f3, float f4, int color) {
        Matrix3x2fStack matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(f, f2);
        matrices.rotate(f4);
        matrices.scale(f3 / width);
        matrices.translate(-width / 2.0F, -width / 2.0F);
        context.drawTexture(RenderPipelines.GUI_TEXTURED, sprite, 0, 0, 0.0F, 0.0F, width, width, width, width, color);
        matrices.popMatrix();
    }

    private static void drawCapsule(DrawContext context, Identifier sprite, int height, float f, float f2, float f3, int color) {
        int width = height / 2;
        float f4 = Math.min((float)width, f3 / 2.0F);
        Matrix3x2fStack matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(f, f2);
        matrices.pushMatrix();
        matrices.scale(f4 / width, 1.0F);
        context.drawTexture(RenderPipelines.GUI_TEXTURED, sprite, 0, 0, 0.0F, 0.0F, width, height, height, height, color);
        matrices.popMatrix();
        float f5 = f3 - f4 * 2.0F;
        if (f5 > 0.0F) {
            matrices.pushMatrix();
            matrices.translate(f4, 0.0F);
            matrices.scale(f5, 1.0F);
            context.drawTexture(RenderPipelines.GUI_TEXTURED, sprite, 0, 0, width - 0.5F, 0.0F, 1, height, 1, height, height, height, color);
            matrices.popMatrix();
        }

        matrices.translate(f3 - f4, 0.0F);
        matrices.scale(f4 / width, 1.0F);
        context.drawTexture(RenderPipelines.GUI_TEXTURED, sprite, 0, 0, width, 0.0F, width, height, height, height, color);
        matrices.popMatrix();
    }

    private static Identifier capTexture(int width) {
        float f = width / 2.0F;
        return createMask(
            "boot_cap_" + width, width, (f2, f3) -> Math.clamp(f - (float)Math.hypot(f2 - f, f3 - f) + 0.5F, 0.0F, 1.0F)
        );
    }

    private static Identifier haloTexture(int i) {
        int i2 = i * 3;
        int width = i + i2 * 2;
        float f = width / 2.0F;
        Random random = new Random(i);
        return createMask("boot_halo_" + i, width, (f2, f3) -> {
            float f4 = Math.max(0.0F, (float)Math.hypot(f2 - f, f3 - f) - i / 2.0F) / i2;
            if (f4 >= 1.0F) {
                return 0.0F;
            } else {
                float f5 = (float)Math.exp(-f4 * f4 * 4.5F) * (1.0F - f4) * (1.0F - f4);
                return Math.clamp(f5 + (random.nextFloat() - 0.5F) / 255.0F, 0.0F, 1.0F);
            }
        });
    }

    private static Identifier createMask(String text, int width, Coverage atFunction) {
        NativeImage nativeImage = new NativeImage(width, width, false);

        for (int i = 0; i < width; i++) {
            for (int j = 0; j < width; j++) {
                nativeImage.setColorArgb(j, i, Math.round(atFunction.at(j + 0.5F, i + 0.5F) * 255.0F) << 24 | 16777215);
            }
        }

        return registerTexture(text, nativeImage);
    }

    private static Identifier registerTexture(String path, NativeImage nativeImage) {
        Identifier id = Identifier.of("zelesta", path);
        MinecraftClient.getInstance().getTextureManager().registerTexture(id, new LinearTexture(id::toString, nativeImage));
        return id;
    }

    private static NativeImage readImage(String text) throws IOException {
        NativeImage nativeImage;
        try (InputStream resourceAsStream = BootArt.class.getResourceAsStream(text)) {
            if (resourceAsStream == null) {
                throw new IOException("missing " + text);
            }

            nativeImage = NativeImage.read(resourceAsStream);
        }

        return nativeImage;
    }

    private static NativeImage downscaleHalf(NativeImage nativeImage) {
        int width = nativeImage.getWidth() / 2;
        NativeImage nativeImage2 = new NativeImage(width, width, false);

        for (int i = 0; i < width; i++) {
            for (int j = 0; j < width; j++) {
                int i2 = (nativeImage.getColorArgb(j * 2, i * 2) >>> 24)
                    + (nativeImage.getColorArgb(j * 2 + 1, i * 2) >>> 24)
                    + (nativeImage.getColorArgb(j * 2, i * 2 + 1) >>> 24)
                    + (nativeImage.getColorArgb(j * 2 + 1, i * 2 + 1) >>> 24);
                nativeImage2.setColorArgb(j, i, (i2 + 2) / 4 << 24 | 16777215);
            }
        }

        return nativeImage2;
    }

    private static boolean loadArt() {
        if (tileTextures != null) {
            return true;
        } else if (loadFailed) {
            return false;
        } else {
            loadFailed = true;

            try {
                NativeImage nativeImage = readImage("/assets/zelesta/textures/boot_glow.png");
                width = nativeImage.getWidth();
                glowTexture = registerTexture("boot_glow", nativeImage);
                NativeImage image = readImage("/assets/zelesta/textures/boot_mark.png");
                Identifier[] identifiers = new Identifier[4];
                tileWidths = new int[4];

                for (int i = 0; i < 4; i++) {
                    NativeImage nativeImage3 = i + 1 < 4 ? downscaleHalf(image) : null;
                    tileWidths[i] = image.getWidth();
                    identifiers[i] = registerTexture("boot_mark_" + i, image);
                    image = nativeImage3;
                }

                tileTextures = identifiers;
                return true;
            } catch (IOException exception) {
                Minee.LOGGER.warn("[zelesta] boot art failed: {}", exception.getMessage());
                return false;
            }
        }
    }

    @Environment(EnvType.CLIENT)
    private interface Coverage {
        float at(float f, float f2);
    }
}
