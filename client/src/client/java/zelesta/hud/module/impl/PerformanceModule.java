package zelesta.hud.module.impl;

import com.mojang.blaze3d.platform.GLX;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.resource.language.I18n;
import zelesta.hud.Minee;
import zelesta.hud.compat.ModCompat;
import zelesta.hud.module.HudCategory;
import zelesta.hud.module.HudModule;
import zelesta.hud.module.HudModules;
import zelesta.hud.notify.Notifications;
import zelesta.hud.render.pipeline.BatchFlusher;
import zelesta.hud.setting.ActionSetting;
import zelesta.hud.setting.BooleanSetting;
import zelesta.hud.setting.NumberSetting;

@Environment(EnvType.CLIENT)
public final class PerformanceModule extends HudModule {
    private static final int FPS_SAMPLE_COUNT = 30;
    private final BooleanSetting lite = this.add(new BooleanSetting("lite", false));
    private final BooleanSetting suggest = this.add(new BooleanSetting("suggest", true)).visibleWhen(() -> !this.lite.isOn());
    private final NumberSetting threshold = this.add(new NumberSetting("threshold", 40.0, 20.0, 90.0, 5.0, "zelesta.unit.fps"))
        .visibleWhen(() -> !this.lite.isOn() && this.suggest.isOn());
    private final BooleanSetting textBatching = this.add(new BooleanSetting("text_batching", true)).onChange(this::updateTextBatching);
    private final ActionSetting diagnostics = this.add(new ActionSetting("diagnostics", 57513, PerformanceModule::copyDiagnostics));
    private final int[] fpsHistory = new int[30];
    private int fpsSampleIndex;
    private int tickCounter;
    private boolean suggestionShown;

    public PerformanceModule() {
        super("performance", HudCategory.INTERFACE, true);
    }

    @Override
    public boolean isAlwaysOn() {
        return true;
    }

    @Override
    public int icon() {
        return 57791;
    }

    @Override
    public void onConfigLoaded() {
        this.updateTextBatching();
    }

    private void updateTextBatching() {
        BatchFlusher.isEnabled = this.textBatching.isOn() && !ModCompat.immediatelyFast();
    }

    public static boolean lite() {
        PerformanceModule performance = HudModules.performance();
        return performance != null && performance.lite.isOn();
    }

    @Override
    public void onTick() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!this.lite.isOn()
            && this.suggest.isOn()
            && !this.suggestionShown
            && client.world != null
            && client.currentScreen == null
            && Minee.uiTest() == null) {
            if (++this.tickCounter % 20 == 0) {
                this.fpsHistory[this.fpsSampleIndex % 30] = client.getCurrentFps();
                this.fpsSampleIndex++;
                if (this.fpsSampleIndex >= 30) {
                    int i = 0;

                    for (int i2 : this.fpsHistory) {
                        i += i2;
                    }

                    int args = i / 30;
                    if (args < this.threshold.intValue()) {
                        this.suggestionShown = true;
                        Notifications.show(
                            Notifications.Kind.WARNING,
                            I18n.translate("zelesta.performance.suggest.title", args),
                            I18n.translate("zelesta.performance.suggest.subtitle")
                        );
                    }
                }
            }
        } else {
            this.fpsSampleIndex = 0;
        }
    }

    private static void copyDiagnostics() {
        MinecraftClient client = MinecraftClient.getInstance();
        String text = FabricLoader.getInstance()
            .getModContainer("fabricloader")
            .map(modContainer -> modContainer.getMetadata().getVersion().getFriendlyString())
            .orElse("?");
        String clipboard = String.join(
            "\n",
            "zelesta " + Minee.fullVersion() + " · Minecraft " + SharedConstants.getGameVersion().name() + " · Fabric Loader " + text,
            "OS: " + System.getProperty("os.name") + " " + System.getProperty("os.version") + " · Java " + System.getProperty("java.version"),
            "GPU: " + RenderSystem.getDevice().getRenderer() + " · " + RenderSystem.getDevice().getVendor(),
            "OpenGL: " + RenderSystem.getDevice().getVersion(),
            "CPU: " + GLX._getCpuInfo(),
            String.format(
                Locale.ROOT,
                "Window: %dx%d · GUI scale %.0f · %d FPS",
                client.getWindow().getWidth(),
                client.getWindow().getHeight(),
                client.getWindow().getScaleFactor(),
                client.getCurrentFps()
            ),
            "Mods: sodium=" + ModCompat.sodium() + " iris=" + ModCompat.iris() + (ModCompat.iris() ? " (shaderpack=" + ModCompat.shaderPackActive() + ")" : "") + " immediatelyfast=" + ModCompat.immediatelyFast() + " modmenu=" + ModCompat.modMenu(),
            "zelesta: lite=" + lite() + " textBatching=" + BatchFlusher.isEnabled
        );
        client.keyboard.setClipboard(clipboard);
        Notifications.show(
            Notifications.Kind.SUCCESS, I18n.translate("zelesta.performance.diagnostics.copied"), RenderSystem.getDevice().getRenderer()
        );
    }
}
