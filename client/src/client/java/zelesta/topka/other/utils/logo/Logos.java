package zelesta.topka.other.utils.logo;

import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.TextureFormat;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.ConvolveOp;
import java.awt.image.Kernel;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import javax.imageio.ImageIO;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImage.Format;
import net.minecraft.util.Identifier;
import zelesta.topka.other.screen.clickgui.StandardLayout;

@Environment(EnvType.CLIENT)
public final class Logos {
    public static final Identifier ROUNDED_LOGO = Identifier.of("client", "textures/gui/clickgui/dynamic_zelesta_logo.png");
    public static final Identifier ICONS = Identifier.of("client", "textures/gui/clickgui/dynamic_icons.png");
    private static final Identifier FALLBACK_ICONS = Identifier.of("client", "textures/gui/clickgui/icons.png");
    private static final int ICON_COLUMNS = 8;
    private static final int ICON_ROWS = 28;
    private static final int ICON_MIP_LEVELS = 5;
    private static final float SHARPEN_AMOUNT = 0.12F;
    private static final double GAMMA = 2.2;
    private static final PixelLogo HUD_LOGO = new PixelLogo(
        Identifier.of("client", "textures/gui/clickgui/dynamic_zelesta_hud_logo_exact.png")
    );
    private static final PixelLogo NAMETAG_LOGO = new PixelLogo(
        Identifier.of("client", "textures/gui/clickgui/dynamic_zelesta_nametag_logo_exact.png")
    );
    private static final PixelLogo BRAND_LOGO = new PixelLogo(
        Identifier.of("client", "textures/gui/clickgui/dynamic_zelesta_brand_logo_exact.png")
    );
    private static final PixelLogo CRUMB_LOGO = new PixelLogo(
        Identifier.of("client", "textures/gui/clickgui/dynamic_zelesta_crumb_logo_exact.png")
    );
    private static volatile BufferedImage cachedLogoImage;
    private static volatile IconCell[] iconCells;
    private static volatile boolean iconsReady = false;
    private static volatile boolean ready = false;
    private static volatile boolean loading = false;

    private Logos() {
    }

    public static Identifier getLogo() {
        if (!ready && !loading) {
            loadAsync();
        }

        return ready ? ROUNDED_LOGO : StandardLayout.ZELESTA_LOGO;
    }

    public static Identifier hudLogo(int i) {
        return pixelLogo(HUD_LOGO, i);
    }

    public static Identifier nametagLogo(int i) {
        return pixelLogo(NAMETAG_LOGO, i);
    }

    public static Identifier brandLogo(int i) {
        return pixelLogo(BRAND_LOGO, i);
    }

    public static Identifier crumbLogo(int i) {
        return pixelLogo(CRUMB_LOGO, i);
    }

    private static Identifier pixelLogo(PixelLogo helper, int requestedSize) {
        Identifier logo = getLogo();
        BufferedImage bufferedImage = cachedLogoImage;
        return ready && bufferedImage != null && requestedSize < bufferedImage.getWidth()
            ? helper.get(requestedSize, logo, () -> sharpen(areaDownscale(bufferedImage, requestedSize, requestedSize), 0.12F))
            : logo;
    }

    public static Identifier icons() {
        if (!ready && !loading) {
            loadAsync();
        }

        return iconsReady ? ICONS : FALLBACK_ICONS;
    }

    public static IconCell iconCell(int i) {
        IconCell[] c_nuArray2 = iconCells;
        return c_nuArray2 == null ? IconCell.ofIndex(i, 0.5F, 0.5F) : c_nuArray2[i];
    }

    public static boolean isReady() {
        return ready;
    }

    public static void loadAsync() {
        if (!loading && !ready) {
            loading = true;
            new Thread(
                    () -> {
                        try {
                            BufferedImage logoImage = readLogoImage();
                            if (logoImage == null) {
                                loading = false;
                                return;
                            }

                            logoImage = cropSquare(logoImage);
                            BufferedImage bufferedImage = resizeSquare(logoImage, 1024);
                            List<NativeImage> mipmaps = buildMipmaps(bufferedImage);
                            cachedLogoImage = logoImage;
                            BufferedImage resourceImage = readResourceImage("/assets/client/textures/gui/clickgui/icons.png");
                            if (resourceImage != null) {
                                iconCells = measureIconCells(resourceImage);
                            }

                            List<NativeImage> nativeImages = resourceImage == null ? null : buildIconMipmaps(resourceImage, 5);
                            MinecraftClient.getInstance()
                                .execute(
                                    () -> {
                                        try {
                                            CustomAbstractTexture texture = new CustomAbstractTexture(
                                                () -> ROUNDED_LOGO.toString(), mipmaps
                                            );
                                            MinecraftClient.getInstance().getTextureManager().registerTexture(ROUNDED_LOGO, texture);
                                            ready = true;
                                            if (nativeImages != null) {
                                                MinecraftClient.getInstance()
                                                    .getTextureManager()
                                                    .registerTexture(ICONS, new CustomAbstractTexture(() -> ICONS.toString(), nativeImages));
                                                iconsReady = true;
                                            }
                                        } catch (Throwable throwable) {
                                            throwable.printStackTrace();
                                        } finally {
                                            loading = false;
                                        }
                                    }
                                );
                        } catch (Throwable throwable2) {
                            throwable2.printStackTrace();
                            loading = false;
                        }
                    },
                    "ZelestaLogo-Loader"
                )
                .start();
        }
    }

    private static BufferedImage readLogoImage() {
        String[] strings = new String[]{"/assets/client/textures/gui/clickgui/zelesta_logo.png", "/assets/zelesta/textures/zelesta_logo.png"};

        for (String text : strings) {
            try (InputStream resourceAsStream = Logos.class.getResourceAsStream(text)) {
                if (resourceAsStream != null) {
                    BufferedImage bufferedImage = ImageIO.read(resourceAsStream);
                    if (bufferedImage != null) {
                        return bufferedImage;
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        return null;
    }

    private static BufferedImage cropSquare(BufferedImage bufferedImage) {
        int width = bufferedImage.getWidth();
        int height = bufferedImage.getHeight();
        if (width == height) {
            return bufferedImage;
        } else {
            int i = Math.min(width, height);
            return bufferedImage.getSubimage((width - i) / 2, (height - i) / 2, i, i);
        }
    }

    private static BufferedImage resizeSquare(BufferedImage bufferedImage, int i) {
        return bufferedImage.getWidth() == i && bufferedImage.getHeight() == i ? bufferedImage : downscale(bufferedImage, i, i);
    }

    private static BufferedImage downscale(BufferedImage bufferedImage, int i, int i2) {
        BufferedImage bufferedImage3 = bufferedImage;
        int width = bufferedImage.getWidth();

        int height;
        for (height = bufferedImage.getHeight();
            width / 2 >= i && height / 2 >= i2 && width > 1 && height > 1;
            bufferedImage3 = bicubicResize(bufferedImage3, width, height)
        ) {
            width = Math.max(1, width / 2);
            height = Math.max(1, height / 2);
        }

        if (width != i || height != i2) {
            bufferedImage3 = bicubicResize(bufferedImage3, i, i2);
        }

        return bufferedImage3;
    }

    private static BufferedImage areaDownscale(BufferedImage bufferedImage, int i, int i2) {
        int width = bufferedImage.getWidth();
        int height = bufferedImage.getHeight();
        int[] rgb = bufferedImage.getRGB(0, 0, width, height, null, 0, width);
        float[] floats = new float[256];

        for (int j = 0; j < 256; j++) {
            floats[j] = (float)Math.pow(j / 255.0, GAMMA);
        }

        float f = (float)width / i;
        float f2 = (float)height / i2;
        BufferedImage bufferedImage3 = new BufferedImage(i, i2, 2);

        for (int k = 0; k < i2; k++) {
            float f3 = k * f2;
            float f4 = f3 + f2;

            for (int l = 0; l < i; l++) {
                float f5 = l * f;
                float f6 = f5 + f;
                float f7 = 0.0F;
                float f8 = 0.0F;
                float f9 = 0.0F;
                float f10 = 0.0F;
                float f11 = 0.0F;

                for (int m = (int)f3; m < Math.min(height, (int)Math.ceil(f4)); m++) {
                    float f12 = Math.min(f4, (float)(m + 1)) - Math.max(f3, (float)m);

                    for (int n = (int)f5; n < Math.min(width, (int)Math.ceil(f6)); n++) {
                        float f13 = f12 * (Math.min(f6, (float)(n + 1)) - Math.max(f5, (float)n));
                        int i3 = rgb[m * width + n];
                        float f14 = (i3 >>> 24) / 255.0F * f13;
                        f7 += f14;
                        f8 += floats[i3 >> 16 & 0xFF] * f14;
                        f9 += floats[i3 >> 8 & 0xFF] * f14;
                        f10 += floats[i3 & 0xFF] * f14;
                        f11 += f13;
                    }
                }

                int i4 = Math.round(f7 / f11 * 255.0F);
                int i5 = i4 << 24;
                if (f7 > 0.0F) {
                    i5 |= linearToSrgb(f8 / f7) << 16 | linearToSrgb(f9 / f7) << 8 | linearToSrgb(f10 / f7);
                }

                bufferedImage3.setRGB(l, k, i5);
            }
        }

        return bufferedImage3;
    }

    private static int linearToSrgb(float f) {
        return Math.clamp((long)Math.round((float)Math.pow(f, 0.45454545454545453) * 255.0F), 0, 255);
    }

    private static BufferedImage bicubicResize(BufferedImage bufferedImage, int i, int i2) {
        BufferedImage bufferedImage3 = new BufferedImage(i, i2, 2);
        Graphics2D graphics = bufferedImage3.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_COLOR_RENDERING, RenderingHints.VALUE_COLOR_RENDER_QUALITY);
        graphics.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION, RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY);
        graphics.drawImage(bufferedImage, 0, 0, i, i2, null);
        graphics.dispose();
        return bufferedImage3;
    }

    private static List<NativeImage> buildMipmaps(BufferedImage bufferedImage) {
        List<NativeImage> nativeImages = new ArrayList<>();
        int width = bufferedImage.getWidth();

        for (int i = 0; width >= 16; i++) {
            BufferedImage bufferedImage3;
            if (i == 0) {
                bufferedImage3 = bufferedImage;
            } else {
                bufferedImage3 = downscale(bufferedImage, width, width);
                bufferedImage3 = width >= 128 ? sharpenLightly(bufferedImage3) : sharpen(bufferedImage3, 0.12F);
            }

            nativeImages.add(toNativeImage(bufferedImage3));
            width /= 2;
        }

        return nativeImages;
    }

    private static BufferedImage readResourceImage(String text) throws IOException {
        BufferedImage bufferedImage;
        try (InputStream resourceAsStream = Logos.class.getResourceAsStream(text)) {
            bufferedImage = resourceAsStream == null ? null : ImageIO.read(resourceAsStream);
        }

        return bufferedImage;
    }

    private static IconCell[] measureIconCells(BufferedImage bufferedImage) {
        int i = bufferedImage.getWidth() / 8;
        int i2 = bufferedImage.getHeight() / ICON_ROWS;
        int[] ints = new int[i * i2];
        IconCell[] datas = new IconCell[224];

        for (int j = 0; j < datas.length; j++) {
            bufferedImage.getRGB(j % 8 * i, j / 8 * i2, i, i2, ints, 0, i);
            long l = 0L;
            long l2 = 0L;
            long l3 = 0L;

            for (int k = 0; k < i2; k++) {
                for (int m = 0; m < i; m++) {
                    int i3 = ints[k * i + m] >>> 24;
                    l += i3;
                    l2 += (long)m * i3;
                    l3 += (long)k * i3;
                }
            }

            float centerX = l == 0L ? 0.5F : ((float)l2 / (float)l + 0.5F) / i;
            float centerY = l == 0L ? 0.5F : ((float)l3 / (float)l + 0.5F) / i2;
            datas[j] = IconCell.ofIndex(j, centerX, centerY);
        }

        return datas;
    }

    private static List<NativeImage> buildIconMipmaps(BufferedImage bufferedImage, int i) {
        List<NativeImage> nativeImages = new ArrayList<>();

        for (int j = 0; j < i; j++) {
            BufferedImage bufferedImage3 = j == 0 ? bufferedImage : areaDownscale(bufferedImage, bufferedImage.getWidth() >> j, bufferedImage.getHeight() >> j);
            nativeImages.add(toNativeImage(bufferedImage3));
        }

        return nativeImages;
    }

    private static BufferedImage sharpenLightly(BufferedImage bufferedImage) {
        return sharpen(bufferedImage, 0.03F);
    }

    private static BufferedImage sharpen(BufferedImage bufferedImage, float f) {
        float[] floats = new float[]{0.0F, -f, 0.0F, -f, 1.0F + 4.0F * f, -f, 0.0F, -f, 0.0F};
        ConvolveOp convolveOp = new ConvolveOp(new Kernel(3, 3, floats), 1, null);
        return convolveOp.filter(bufferedImage, null);
    }

    private static NativeImage toNativeImage(BufferedImage colorArgbInternal) {
        int width = colorArgbInternal.getWidth();
        int height = colorArgbInternal.getHeight();
        NativeImage nativeImage = new NativeImage(Format.RGBA, width, height, false);
        int[] ints = new int[width];

        for (int i = 0; i < height; i++) {
            colorArgbInternal.getRGB(0, i, width, 1, ints, 0, width);

            for (int j = 0; j < width; j++) {
                nativeImage.setColorArgb(j, i, ints[j]);
            }
        }

        return nativeImage;
    }

    public static void register(Identifier id, String text, BufferedImage bufferedImage, boolean flag3) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (flag3) {
            client.getTextureManager().destroyTexture(id);
        }

        List<NativeImage> nativeImages = new ArrayList<>();
        BufferedImage bufferedImage3 = bufferedImage;
        nativeImages.add(toNativeImage(bufferedImage));

        while (bufferedImage3.getWidth() >= 16 && bufferedImage3.getHeight() >= 16) {
            bufferedImage3 = downscaleHalve(bufferedImage3, true);
            nativeImages.add(toNativeImage(bufferedImage3));
        }

        client.getTextureManager().registerTexture(id, new CustomAbstractTexture(() -> text, nativeImages));
    }

    public static BufferedImage downscaleHalve(BufferedImage bufferedImage, boolean flag3) {
        int i = Math.max(1, bufferedImage.getWidth() / 2);
        int i2 = Math.max(1, bufferedImage.getHeight() / 2);
        BufferedImage bufferedImage3 = bicubicResize(bufferedImage, i, i2);
        return flag3 && i >= 64 ? sharpenLightly(bufferedImage3) : bufferedImage3;
    }

    @Environment(EnvType.CLIENT)
    public static final class CustomAbstractTexture extends AbstractTexture {
        private final List<NativeImage> mipmaps;

        public CustomAbstractTexture(Supplier<String> labelGetter, List<NativeImage> nativeImages) {
            this.mipmaps = nativeImages;
            NativeImage nativeImage = nativeImages.get(0);
            int width = nativeImage.getWidth();
            int height = nativeImage.getHeight();
            int mipLevels = nativeImages.size();
            GpuDevice device = RenderSystem.getDevice();
            this.glTexture = device.createTexture(labelGetter, 5, TextureFormat.RGBA8, width, height, 1, mipLevels);
            this.glTextureView = device.createTextureView(this.glTexture, 0, mipLevels);
            this.sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR, true);
            this.upload();
        }

        public void upload() {
            if (this.glTexture != null && this.mipmaps != null && !this.mipmaps.isEmpty()) {
                CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();

                for (int i = 0; i < this.mipmaps.size(); i++) {
                    NativeImage source = this.mipmaps.get(i);
                    commandEncoder.writeToTexture(this.glTexture, source, i, 0, 0, 0, source.getWidth(), source.getHeight(), 0, 0);
                }
            }
        }

        @Override
        public void close() {
            if (this.mipmaps != null) {
                for (NativeImage nativeImage : this.mipmaps) {
                    try {
                        nativeImage.close();
                    } catch (Throwable ignored) {
                    }
                }

                this.mipmaps.clear();
            }

            super.close();
        }
    }

    @Environment(EnvType.CLIENT)
    public record IconCell(float u0, float v0, float u1, float v1, float centerX, float centerY) {
        private static IconCell ofIndex(int i, float centerX, float centerY) {
            int i2 = i % 8;
            int i3 = i / 8;
            return new IconCell(i2 / 8.0F, i3 / 28.0F, (i2 + 1) / 8.0F, (i3 + 1) / 28.0F, centerX, centerY);
        }

        public float left(float f, float f2) {
            return f - this.centerX * f2;
        }

        public float top(float f, float f2) {
            return f - this.centerY * f2;
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class PixelLogo {
        private final Identifier textureId;
        private int loadedSize = -1;
        private int requestedSize = -1;

        private PixelLogo(Identifier textureId) {
            this.textureId = textureId;
        }

        private Identifier get(int requestedSize, Identifier identifier, Supplier<BufferedImage> supplier) {
            if (requestedSize == this.loadedSize) {
                return this.textureId;
            } else {
                if (requestedSize > 0 && requestedSize != this.requestedSize) {
                    this.requestedSize = requestedSize;
                    MinecraftClient client = MinecraftClient.getInstance();
                    CompletableFuture.<NativeImage>supplyAsync(() -> Logos.toNativeImage(supplier.get()))
                        .thenAcceptAsync(
                            nativeImage -> {
                                if (this.requestedSize != requestedSize) {
                                    nativeImage.close();
                                } else {
                                    client.getTextureManager()
                                        .registerTexture(
                                            this.textureId,
                                            new CustomAbstractTexture(
                                                this.textureId::toString, new ArrayList<>(List.of(nativeImage))
                                            )
                                        );
                                    this.loadedSize = requestedSize;
                                }
                            },
                            client
                        )
                        .exceptionally(throwable -> {
                            throwable.printStackTrace();
                            return null;
                        });
                }

                return this.loadedSize > 0 ? this.textureId : identifier;
            }
        }
    }
}
