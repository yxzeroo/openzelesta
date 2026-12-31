package zelesta.hud.module;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.resource.language.I18n;
import zelesta.hud.Minee;
import zelesta.hud.hud.HudElement;
import zelesta.hud.hud.HudManager;
import zelesta.hud.module.impl.HudSettingsModule;
import zelesta.hud.module.impl.NotificationSettingsModule;
import zelesta.hud.module.impl.PerformanceModule;
import zelesta.hud.module.impl.SoundsModule;
import zelesta.hud.module.impl.ThemeModule;
import zelesta.hud.module.impl.hud.ArmorModule;
import zelesta.hud.module.impl.hud.CarDashModule;
import zelesta.hud.module.impl.hud.CooldownsModule;
import zelesta.hud.module.impl.hud.CoordinatesModule;
import zelesta.hud.module.impl.hud.GlassBossbarModule;
import zelesta.hud.module.impl.hud.GlassHotbarModule;
import zelesta.hud.module.impl.hud.GlassScoreboardModule;
import zelesta.hud.module.impl.hud.GlassTabModule;
import zelesta.hud.module.impl.hud.HotbarModule;
import zelesta.hud.module.impl.hud.InventoryModule;
import zelesta.hud.module.impl.hud.IslandModule;
import zelesta.hud.module.impl.hud.KeyBindsModule;
import zelesta.hud.module.impl.hud.LyricsModule;
import zelesta.hud.module.impl.hud.MusicModule;
import zelesta.hud.module.impl.hud.NotificationsHudModule;
import zelesta.hud.module.impl.hud.PotionsModule;
import zelesta.hud.module.impl.hud.ScoreboardModule;
import zelesta.hud.module.impl.hud.SpeedModule;
import zelesta.hud.module.impl.hud.StaffModule;
import zelesta.hud.module.impl.hud.StopwatchModule;
import zelesta.hud.module.impl.hud.TargetHudModule;
import zelesta.hud.module.impl.hud.TitlesModule;
import zelesta.hud.module.impl.hud.WatermarkModule;
import zelesta.hud.module.impl.hud.WatermarkPartModule;
import zelesta.hud.module.impl.visual.Bloom;
import zelesta.hud.module.impl.visual.Crosshair;
import zelesta.hud.module.impl.visual.GlassTooltips;
import zelesta.hud.notify.Notifications;
import zelesta.hud.render.Backdrop;

@Environment(EnvType.CLIENT)
public final class HudModules {
    private static final List<HudModule> MODULES = new ArrayList<>();
    private static final Map<String, HudModule> MODULES_BY_ID = new HashMap<>();
    private static ThemeModule themeModule;
    private static NotificationSettingsModule notifications;
    private static SoundsModule soundsModule;
    private static PerformanceModule performanceModule;
    private static HudSettingsModule hud;
    private static PotionsModule potions;
    private static GlassHotbarModule glassHotbarModule;
    private static GlassTabModule glassTabModule;
    private static GlassScoreboardModule glassScoreboardModule;
    private static GlassBossbarModule glassBossbarModule;
    private static TitlesModule titlesModule;
    private static IslandModule island;
    private static StopwatchModule stopwatch;
    private static MusicModule music;
    private static Crosshair crosshair;
    private static Bloom bloom;
    private static GlassTooltips glassTooltips;
    private static StaffModule staff;
    private static HotbarModule hotbar;
    private static NotificationsHudModule notificationsHudModule;

    private HudModules() {
    }

    public static void init() {
        themeModule = register(new ThemeModule());
        notifications = register(new NotificationSettingsModule());
        soundsModule = register(new SoundsModule());
        performanceModule = register(new PerformanceModule());
        hud = register(new HudSettingsModule());
        WatermarkModule watermarkHud = register(new WatermarkModule());

        for (String builtInKey : WatermarkModule.BUILT_IN_KEYS) {
            register(new WatermarkPartModule(watermarkHud, builtInKey));
        }

        island = new IslandModule();
        register(new KeyBindsModule());
        register(new TargetHudModule());
        potions = register(new PotionsModule());
        register(new CooldownsModule());
        register(new ArmorModule());
        register(new InventoryModule());
        register(new CoordinatesModule());
        register(new SpeedModule());
        register(new CarDashModule());
        stopwatch = new StopwatchModule();
        music = register(new MusicModule());
        register(new LyricsModule());
        glassHotbarModule = register(new GlassHotbarModule());
        glassTabModule = register(new GlassTabModule());
        glassScoreboardModule = register(new GlassScoreboardModule());
        glassBossbarModule = register(new GlassBossbarModule());
        titlesModule = register(new TitlesModule());
        register(new Bloom());
        crosshair = register(new Crosshair());
        glassTooltips = register(new GlassTooltips());
        staff = register(new StaffModule());
        hotbar = register(new HotbarModule());
        notificationsHudModule = register(new NotificationsHudModule());
        register(new ScoreboardModule());
    }

    private static <T extends HudModule> T register(T value) {
        if (MODULES_BY_ID.putIfAbsent(value.id(), value) != null) {
            throw new IllegalStateException("Duplicate module id: " + value.id());
        } else {
            MODULES.add(value);
            value.registered();
            return value;
        }
    }

    public static List<HudModule> all() {
        return Collections.unmodifiableList(MODULES);
    }

    public static List<HudModule> in(HudCategory hudCategory) {
        return MODULES.stream().filter(hudModule -> hudModule.category() == hudCategory).toList();
    }

    public static HudModule byId(String text) {
        return MODULES_BY_ID.get(text);
    }

    public static ThemeModule theme() {
        return themeModule;
    }

    public static Bloom bloom() {
        return bloom;
    }

    public static Crosshair crosshair() {
        return crosshair;
    }

    public static IslandModule island() {
        return island;
    }

    public static StopwatchModule stopwatch() {
        return stopwatch;
    }

    public static MusicModule music() {
        return music;
    }

    public static GlassTooltips glassTooltips() {
        return glassTooltips;
    }

    public static GlassHotbarModule glassHotbar() {
        return glassHotbarModule;
    }

    public static GlassTabModule glassTab() {
        return glassTabModule;
    }

    public static GlassScoreboardModule glassScoreboard() {
        return glassScoreboardModule;
    }

    public static GlassBossbarModule glassBossbar() {
        return glassBossbarModule;
    }

    public static TitlesModule titles() {
        return titlesModule;
    }

    public static PotionsModule potions() {
        return potions;
    }

    public static HudSettingsModule hud() {
        return hud;
    }

    public static HotbarModule hotbar() {
        return hotbar;
    }

    public static StaffModule staff() {
        return staff;
    }

    public static NotificationsHudModule notificationsHud() {
        return notificationsHudModule;
    }

    public static List<HudModule> search(String text) {
        String text2 = text.trim().toLowerCase(Locale.ROOT);
        return text2.isEmpty()
            ? List.of()
            : MODULES.stream()
                .filter(
                    hudModule -> hudModule.name().toLowerCase(Locale.ROOT).contains(text2)
                        || hudModule.description().toLowerCase(Locale.ROOT).contains(text2)
                )
                .toList();
    }

    public static NotificationSettingsModule notifications() {
        return notifications;
    }

    public static SoundsModule sounds() {
        return soundsModule;
    }

    public static PerformanceModule performance() {
        return performanceModule;
    }

    public static void onConfigLoaded() {
        for (HudModule hudModule : MODULES) {
            hudModule.onConfigLoaded();
        }
    }

    public static void onTick() {
        for (HudModule hudModule : MODULES) {
            if (hudModule.isEnabled()) {
                try {
                    hudModule.onTick();
                } catch (RuntimeException exception) {
                    fail(hudModule, exception);
                }
            }
        }
    }

    public static void onHud(DrawContext context, RenderTickCounter renderTickCounter) {
        Backdrop.capture();

        for (HudModule hudModule : MODULES) {
            if (hudModule.isEnabled() && !(hudModule instanceof HudElement)) {
                try {
                    hudModule.onHud(context, renderTickCounter);
                } catch (RuntimeException exception) {
                    fail(hudModule, exception);
                }
            }
        }

        HudManager.renderInGame(context, renderTickCounter);
    }

    public static void onKeyPressed(int i) {
        for (HudModule hudModule : MODULES) {
            if (hudModule.hasKeybind() && hudModule.key().get() == i) {
                hudModule.onKeyBind();
            }

            if (hudModule.isEnabled()) {
                hudModule.onRawKey(i);
            }
        }
    }

    public static void guard(HudModule hudModule, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException exception) {
            fail(hudModule, exception);
        }
    }

    public static void fail(HudModule hudModule, RuntimeException exception) {
        Minee.LOGGER.error("[zelesta] module {} crashed and was disabled", hudModule.id(), exception);
        hudModule.setState(false);
        Notifications.show(Notifications.Kind.ERROR, hudModule.name(), I18n.translate("zelesta.notify.error"));
    }
}
