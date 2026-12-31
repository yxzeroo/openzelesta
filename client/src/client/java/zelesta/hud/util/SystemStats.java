package zelesta.hud.util;

import com.sun.management.OperatingSystemMXBean;
import java.lang.management.ManagementFactory;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;

@Environment(EnvType.CLIENT)
public final class SystemStats {
    private static final long CPU_SAMPLE_INTERVAL_MILLIS = 1000L;
    private static final long GPU_DEMAND_TIMEOUT_MILLIS = 2000L;
    private static long lastCpuSampleTime;
    private static int cachedCpuPercent;
    private static long lastGpuRequestTime;

    private SystemStats() {
    }

    public static int cpuPercent() {
        long currentTimeMillis = System.currentTimeMillis();
        if (currentTimeMillis - lastCpuSampleTime >= CPU_SAMPLE_INTERVAL_MILLIS) {
            lastCpuSampleTime = currentTimeMillis;
            if (ManagementFactory.getOperatingSystemMXBean() instanceof OperatingSystemMXBean operatingSystemMXBean) {
                double cpuLoad = operatingSystemMXBean.getCpuLoad();
                if (cpuLoad >= 0.0) {
                    cachedCpuPercent = (int)Math.round(cpuLoad * 100.0);
                }
            }
        }

        return cachedCpuPercent;
    }

    public static long usedMemoryMb() {
        Runtime runtime = Runtime.getRuntime();
        return (runtime.totalMemory() - runtime.freeMemory()) / 1048576L;
    }

    public static int gpuPercent() {
        lastGpuRequestTime = System.currentTimeMillis();
        return (int)Math.round(Math.clamp(MinecraftClient.getInstance().getGpuUtilizationPercentage(), 0.0, 100.0));
    }

    public static boolean gpuMeasurementWanted() {
        return System.currentTimeMillis() - lastGpuRequestTime < GPU_DEMAND_TIMEOUT_MILLIS;
    }
}
