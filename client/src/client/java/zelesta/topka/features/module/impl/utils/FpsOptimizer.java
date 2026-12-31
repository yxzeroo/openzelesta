package zelesta.topka.features.module.impl.utils;

import java.util.Objects;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.InactivityFpsLimit;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.particle.ParticlesMode;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.other.TimerUtil;

@ModuleInfo(
    name = "Fps Optimizer",
    desc = "Lowers graphics to boost FPS",
    category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class FpsOptimizer extends Module {
    public final BooleanSetting lowGraphics = new BooleanSetting(this, "Low graphics", true);
    public final BooleanSetting noSmoothLighting = new BooleanSetting(this, "No smooth lighting", true);
    public final BooleanSetting disableShadows = new BooleanSetting(this, "Disable shadows", true);
    public final BooleanSetting disableBiomeBlend = new BooleanSetting(this, "Disable biome blend", true);
    public final BooleanSetting lowerEntityRange = new BooleanSetting(this, "Lower entity range", true);
    public final BooleanSetting noParticles = new BooleanSetting(this, "Hide particles", false);
    public final BooleanSetting maxFps = new BooleanSetting(this, "Max FPS", true);
    public final BooleanSetting capViewDistance = new BooleanSetting(this, "Cap view distance", false);
    public final SliderSetting viewDistanceCap = new SliderSetting(this, "View distance", 8.0F, 2.0F, 16.0F, 1.0F)
        .setVisible(this.capViewDistance::getValue);
    public final BooleanSetting freeMemory = new BooleanSetting(this, "Free memory", false);
    public final BooleanSetting autoRestore = new BooleanSetting(this, "Auto restore", true);
    private static final int UNLIMITED_FPS = 260;
    private static final long MEMORY_CHECK_INTERVAL_MILLIS = 60000L;
    private static final double MEMORY_PRESSURE_RATIO = 0.78;
    private final TimerUtil timerUtil = new TimerUtil();
    private boolean optionsSaved;
    private CloudRenderMode cloudRenderMode;
    private Boolean booleanValue;
    private Boolean booleanValue2;
    private Boolean booleanValue3;
    private Integer integer;
    private Integer savedWeatherRadius;
    private ParticlesMode particlesMode;
    private Boolean booleanValue4;
    private Boolean booleanValue5;
    private Integer savedBiomeBlendRadius;
    private Double doubleValue;
    private Boolean booleanValue6;
    private Integer savedMaxFps;
    private InactivityFpsLimit inactivityFpsLimit;
    private Integer savedViewDistance;

    public static FpsOptimizer get() {
        return Client.get() != null && Client.get().moduleManager() != null ? Instance.get(FpsOptimizer.class) : null;
    }

    public static boolean shouldHideParticles() {
        FpsOptimizer fpsOptimizer = get();
        return fpsOptimizer != null && fpsOptimizer.isEnabled() && fpsOptimizer.noParticles.getValue();
    }

    @Override
    public void onEnable() {
        super.onEnable();
        if (mc.options != null && !this.optionsSaved) {
            this.saveOptions();
        }

        this.applyOptimizations();
        this.timerUtil.reset();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        if (this.autoRestore.getValue() && this.optionsSaved && mc.options != null) {
            this.restoreOptions();
        }

        this.optionsSaved = false;
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.options != null) {
            if (!this.optionsSaved) {
                this.saveOptions();
            }

            this.applyOptimizations();
            if (this.freeMemory.getValue() && this.timerUtil.isReached(MEMORY_CHECK_INTERVAL_MILLIS)) {
                Runtime runtime = Runtime.getRuntime();
                long l = runtime.totalMemory() - runtime.freeMemory();
                if (runtime.maxMemory() > 0L && (double)l / runtime.maxMemory() >= MEMORY_PRESSURE_RATIO) {
                    System.gc();
                }

                this.timerUtil.reset();
            }
        }
    }

    private void saveOptions() {
        this.cloudRenderMode = mc.options.getCloudRenderMode().getValue();
        this.booleanValue = mc.options.getCutoutLeaves().getValue();
        this.booleanValue2 = mc.options.getImprovedTransparency().getValue();
        this.booleanValue3 = mc.options.getVignette().getValue();
        this.integer = mc.options.getMenuBackgroundBlurriness().getValue();
        this.savedWeatherRadius = mc.options.getWeatherRadius().getValue();
        this.particlesMode = mc.options.getParticles().getValue();
        this.booleanValue4 = mc.options.getAo().getValue();
        this.booleanValue5 = mc.options.getEntityShadows().getValue();
        this.savedBiomeBlendRadius = mc.options.getBiomeBlendRadius().getValue();
        this.doubleValue = mc.options.getEntityDistanceScaling().getValue();
        this.booleanValue6 = mc.options.getEnableVsync().getValue();
        this.savedMaxFps = mc.options.getMaxFps().getValue();
        this.inactivityFpsLimit = mc.options.getInactivityFpsLimit().getValue();
        this.savedViewDistance = mc.options.getViewDistance().getValue();
        this.optionsSaved = true;
    }

    private void applyOptimizations() {
        if (mc.options != null) {
            boolean flag2 = false;
            if (this.lowGraphics.getValue()) {
                setOption(mc.options.getCloudRenderMode(), CloudRenderMode.OFF);
                flag2 |= setOption(mc.options.getCutoutLeaves(), false);
                setOption(mc.options.getImprovedTransparency(), false);
                setOption(mc.options.getVignette(), false);
                setOption(mc.options.getMenuBackgroundBlurriness(), 0);
                setOption(mc.options.getWeatherRadius(), 3);
                setOption(mc.options.getParticles(), ParticlesMode.MINIMAL);
            }

            if (this.noSmoothLighting.getValue()) {
                flag2 |= setOption(mc.options.getAo(), false);
            }

            if (this.disableShadows.getValue()) {
                setOption(mc.options.getEntityShadows(), false);
            }

            if (this.disableBiomeBlend.getValue()) {
                flag2 |= setOption(mc.options.getBiomeBlendRadius(), 0);
            }

            if (this.lowerEntityRange.getValue()) {
                setOption(mc.options.getEntityDistanceScaling(), 0.5);
            }

            if (this.maxFps.getValue()) {
                setOption(mc.options.getEnableVsync(), false);
                setOption(mc.options.getMaxFps(), UNLIMITED_FPS);
                setOption(mc.options.getInactivityFpsLimit(), InactivityFpsLimit.MINIMIZED);
            }

            if (this.capViewDistance.getValue()) {
                int i = Math.round(this.viewDistanceCap.getValue());
                if (this.savedViewDistance != null) {
                    int i2 = Math.min(this.savedViewDistance, i);
                    setOption(mc.options.getViewDistance(), i2);
                } else {
                    setOption(mc.options.getViewDistance(), i);
                }
            }

            if (flag2 && mc.worldRenderer != null) {
                mc.worldRenderer.reload();
            }
        }
    }

    private void restoreOptions() {
        boolean flag2 = false;
        flag2 |= restoreOption(mc.options.getCloudRenderMode(), this.cloudRenderMode);
        flag2 |= restoreOption(mc.options.getCutoutLeaves(), this.booleanValue);
        restoreOption(mc.options.getImprovedTransparency(), this.booleanValue2);
        restoreOption(mc.options.getVignette(), this.booleanValue3);
        restoreOption(mc.options.getMenuBackgroundBlurriness(), this.integer);
        restoreOption(mc.options.getWeatherRadius(), this.savedWeatherRadius);
        restoreOption(mc.options.getParticles(), this.particlesMode);
        flag2 |= restoreOption(mc.options.getAo(), this.booleanValue4);
        restoreOption(mc.options.getEntityShadows(), this.booleanValue5);
        flag2 |= restoreOption(mc.options.getBiomeBlendRadius(), this.savedBiomeBlendRadius);
        restoreOption(mc.options.getEntityDistanceScaling(), this.doubleValue);
        restoreOption(mc.options.getEnableVsync(), this.booleanValue6);
        restoreOption(mc.options.getMaxFps(), this.savedMaxFps);
        restoreOption(mc.options.getInactivityFpsLimit(), this.inactivityFpsLimit);
        restoreOption(mc.options.getViewDistance(), this.savedViewDistance);
        if (flag2 && mc.worldRenderer != null) {
            mc.worldRenderer.reload();
        }
    }

    private static <T> boolean setOption(SimpleOption<T> simpleOption, T value) {
        if (simpleOption != null && !Objects.equals(simpleOption.getValue(), value)) {
            simpleOption.setValue(value);
            return true;
        } else {
            return false;
        }
    }

    private static <T> boolean restoreOption(SimpleOption<T> simpleOption, T value) {
        if (simpleOption != null && value != null && !Objects.equals(simpleOption.getValue(), value)) {
            simpleOption.setValue(value);
            return true;
        } else {
            return false;
        }
    }
}
