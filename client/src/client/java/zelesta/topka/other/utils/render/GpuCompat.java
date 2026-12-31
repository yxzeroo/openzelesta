package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Environment(EnvType.CLIENT)
public final class GpuCompat {
    private static final Logger LOGGER = LoggerFactory.getLogger("zelesta-GPU");
    private static final int DEFAULT_MAX_TEXTURE_SIZE = 4096;
    private static volatile boolean detected;
    private static volatile boolean infoLogged;
    private static volatile Vendor vendor = Vendor.UNKNOWN;
    private static volatile String vendorName = "";
    private static volatile String rendererName = "";
    private static volatile String versionName = "";
    private static volatile String backendName = "";
    private static volatile int maxTextureSize = DEFAULT_MAX_TEXTURE_SIZE;
    private static volatile int uniformOffsetAlignment = 256;
    private static volatile boolean hdrDisabled;

    private GpuCompat() {
    }

    private static void detect() {
        if (!detected) {
            GpuDevice gpuDevice;
            try {
                gpuDevice = RenderSystem.getDevice();
            } catch (Throwable throwable) {
                return;
            }

            if (gpuDevice != null) {
                synchronized (GpuCompat.class) {
                    if (!detected) {
                        vendorName = orEmpty(gpuDevice.getVendor());
                        rendererName = orEmpty(gpuDevice.getRenderer());
                        versionName = orEmpty(gpuDevice.getVersion());
                        backendName = orEmpty(gpuDevice.getBackendName());
                        int maxTextureSize = gpuDevice.getMaxTextureSize();
                        maxTextureSize = maxTextureSize > 0 ? maxTextureSize : DEFAULT_MAX_TEXTURE_SIZE;
                        int uniformOffsetAlignment = gpuDevice.getUniformOffsetAlignment();
                        uniformOffsetAlignment = uniformOffsetAlignment > 0 ? uniformOffsetAlignment : 256;
                        vendor = detectVendor(vendorName, rendererName);
                        if (vendor == Vendor.SOFTWARE) {
                            hdrDisabled = true;
                        }

                        detected = true;
                    }
                }
            }
        }
    }

    public static Vendor detectVendor(String text5, String text6) {
        String text7 = (orEmpty(text5) + " " + orEmpty(text6)).toLowerCase(Locale.ROOT);
        if (containsAny(text7, "swiftshader", "llvmpipe", "softpipe", "lavapipe", "microsoft basic render", "gdi generic", "warp", "subzero")) {
            return Vendor.SOFTWARE;
        } else if (containsAny(text7, "nvidia", "geforce", "quadro", "rtx ", "gtx ", "tesla")) {
            return Vendor.NVIDIA;
        } else if (containsAny(text7, "amd", "ati ", "radeon", "radeonsi", "radv", "advanced micro devices", "firepro")) {
            return Vendor.AMD;
        } else if (containsAny(text7, "intel", "uhd graphics", "iris", "hd graphics", "arc(tm)")) {
            return Vendor.INTEL;
        } else {
            return containsAny(text7, "apple") ? Vendor.APPLE : Vendor.UNKNOWN;
        }
    }

    private static boolean containsAny(String text5, String... strings) {
        for (String text6 : strings) {
            if (text5.contains(text6)) {
                return true;
            }
        }

        return false;
    }

    private static String orEmpty(String text5) {
        return text5 == null ? "" : text5;
    }

    public static void logOnce() {
        detect();
        if (detected && !infoLogged) {
            synchronized (GpuCompat.class) {
                if (!infoLogged) {
                    infoLogged = true;
                    LOGGER.info(
                        "GPU detected: vendor={} ({}), renderer={}, version={}, backend={}, maxTex={}, uboAlign={}, hdrTargets={}",
                        new Object[]{vendor, vendorName, rendererName, versionName, backendName, maxTextureSize, uniformOffsetAlignment, supportsHdrTargets()}
                    );
                }
            }
        }
    }

    public static Vendor vendor() {
        detect();
        return vendor;
    }

    public static String renderer() {
        detect();
        return rendererName;
    }

    public static String driverVersion() {
        detect();
        return versionName;
    }

    public static boolean isNvidia() {
        return vendor() == Vendor.NVIDIA;
    }

    public static boolean isAmd() {
        return vendor() == Vendor.AMD;
    }

    public static boolean isIntel() {
        return vendor() == Vendor.INTEL;
    }

    public static boolean isSoftware() {
        return vendor() == Vendor.SOFTWARE;
    }

    public static boolean supportsHdrTargets() {
        detect();
        return !hdrDisabled;
    }

    public static void disableHdrTargets(String text5) {
        if (!hdrDisabled) {
            hdrDisabled = true;
            LOGGER.warn("Disabling RGBA16F HDR render targets and falling back to RGBA8 ({})", orEmpty(text5));
        }
    }

    public static int maxTextureSize() {
        detect();
        return maxTextureSize;
    }

    public static int clampTextureSize(int i) {
        detect();
        return Math.max(1, Math.min(i, maxTextureSize));
    }

    public static int uniformOffsetAlignment() {
        detect();
        return Math.max(1, uniformOffsetAlignment);
    }

    public static int safeUniformStride(int i) {
        int uniformOffsetAlignment2 = uniformOffsetAlignment();
        return Math.ceilDiv(Math.max(0, i), uniformOffsetAlignment2) * uniformOffsetAlignment2;
    }

    @Environment(EnvType.CLIENT)
    public static enum Vendor {
        NVIDIA,
        AMD,
        INTEL,
        APPLE,
        SOFTWARE,
        UNKNOWN;
    }
}
