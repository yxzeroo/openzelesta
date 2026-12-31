package zelesta.topka.other.screen;

import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Properties;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screen.option.LanguageOptionsScreen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.option.ServerList;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.level.storage.LevelStorage;
import net.minecraft.world.level.storage.LevelStorage.LevelList;
import net.minecraft.world.level.storage.LevelStorageException;
import net.minecraft.world.level.storage.LevelSummary;
import org.joml.Vector3f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import zelesta.hud.Minee;
import zelesta.hud.gui.UiSounds;
import zelesta.hud.module.HudModules;
import zelesta.hud.module.impl.SoundsModule;
import zelesta.hud.sound.EnableSound;
import zelesta.hud.sound.HitSoundPreset;
import zelesta.hud.sound.SoundLibrary;
import zelesta.topka.other.boot.BootOverlay;
import zelesta.topka.other.config.ZelestaPaths;
import zelesta.topka.other.presence.FreezeWatchdog;
import zelesta.topka.other.theme.ThemeShading;
import zelesta.topka.other.utils.animation.Easings;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.IconGlyphs;
import zelesta.topka.other.utils.render.MainMenuShaderRenderer;
import zelesta.topka.other.utils.render.Render2D;
import zelesta.topka.other.utils.render.SceneSnapshot;
import zelesta.topka.other.utils.render.ScissorUtil;
import zelesta.topka.other.utils.render.TintGlassPipeline;
import zelesta.topka.other.utils.render.ViewportScale;
import zelesta.topka.other.utils.render.font.ClientFont;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public class MainMenuScreen extends Screen {
    private static final ClientFont BOLD_FONT = Fonts.sf_bold;
    private static final ClientFont MEDIUM_FONT = Fonts.sf_medium;
    private static final ClientFont REGULAR_FONT = Fonts.sf_regular;
    private static final Type[] NAV_TYPES = Arrays.stream(Type.values())
        .filter(type -> type != Type.MODS || FabricLoader.getInstance().isModLoaded("modmenu"))
        .toArray(Type[]::new);
    private static final Logger LOGGER = LoggerFactory.getLogger("client/MainMenu");
    private static final Path SETTINGS_PATH = ZelestaPaths.ROOT.resolve("main_menu.properties");
    private static final int[] SELECTED_OPTIONS = loadSettings();
    private static final MainMenuShaderRenderer SHADER_RENDERER = new MainMenuShaderRenderer();
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH);
    private static final float HALF_FOV_TAN = (float)Math.tan(Math.toRadians(35.0));
    private static final float[] FOG_STRENGTHS = new float[]{0.0F, 0.25F, 0.55F, 1.0F};
    private static final float[] PARALLAX_STRENGTHS = new float[]{0.0F, 0.6F, 1.3F};
    private static final float[] RENDER_SCALES = new float[]{0.75F, 1.0F, 2.0F};
    private static final float[] RAY_STEP_COUNTS = new float[]{240.0F, 300.0F, 320.0F};
    private static final LetterMaterial[] LETTER_MATERIALS = new LetterMaterial[]{
        new LetterMaterial(16766042, 14711314, 0.85F, 0.0F),
        new LetterMaterial(16054010, 8358040, 0.95F, 0.0F),
        new LetterMaterial(16054522, 14016230, 0.2F, 1.0F),
        new LetterMaterial(16764344, 12876390, 0.8F, 0.0F),
        new LetterMaterial(5788262, 1446685, 0.65F, 0.0F),
        new LetterMaterial(16777215, 15130578, 0.25F, 0.0F),
        new LetterMaterial(16777215, 13225946, 0.3F, 0.0F)
    };
    private static final Vector3f[] NO_PERCHES = new Vector3f[0];
    private static final float STAGE_DISTANCE = 40.0F;
    private static final float CAMERA_YAW = 0.0F;
    private static final float CAMERA_HEIGHT_OFFSET = 2.4F;
    private static final float FLOAT_NEG_0_02 = -0.02F;
    private static final int INT_NEG_38037 = -38037;
    private static final int INT_NEG_1 = -1;
    private static final int INT_NEG_1711276033 = -1711276033;
    private static final int LABEL_COLOR = 1728053247;
    private static final long QUIT_DELAY_MS = 650L;
    private static final long RIPPLE_LIFETIME_MS = 520L;
    private static final float MAX_NAV_ROW_HEIGHT = 33.0F;
    private static final float NAV_TOP_RESERVE = 44.0F;
    private static final float NAV_BOTTOM_GAP = 6.0F;
    private static final float NAV_ICON_INSET = 12.0F;
    private static final float NAV_LABEL_INSET = 27.0F;
    private static final float FOOTER_LINK_PADDING = 6.0F;
    private static final float NAV_SUBTITLE_GAP = 10.0F;
    private static final float RECALL_BUTTON_HEIGHT = 20.0F;
    private static final float OPTION_CHIP_HEIGHT = 18.0F;
    private static final float SETTINGS_WIDTH = 236.0F;
    private static final float SCREEN_MARGIN = 16.0F;
    private static final float GEAR_TOP = 14.0F;
    private static final float GEAR_SIZE = 34.0F;
    private static final float SCENE_FADE_SECONDS = 0.9F;
    private static final float HINT_END_SECONDS = 9.0F;
    private static MainMenuScreen frameHost;
    private static boolean openedBefore;
    private static boolean vanillaTitleRequested;
    private static boolean vanillaTitleActive;
    private static int lastSceneHash;
    private static float renderScale = 1.0F;
    private static Identifier skinTexture;
    private long measuringTimeMs = Util.getMeasuringTimeMs();
    private boolean openSoundPending;
    private boolean shownBehindBootOverlay;
    private final float[] navHoverProgresses = new float[NAV_TYPES.length];
    private final List<Row> optionRows = new ArrayList<>();
    private final List<Ripple> ripples = new ArrayList<>();
    private final MenuLetters menuLetters = new MenuLetters(new LetterSounds());
    private final MenuPlayer menuPlayer = new MenuPlayer(this.menuLetters);
    private long lastFrameNanos = System.nanoTime();
    private long previousRenderNanos;
    private long worldStageMillis;
    private long panelStageMillis;
    private long settingsStageMillis;
    private long overlayStageMillis;
    private boolean fontsWarmed;
    private boolean pipelinesWarmed;
    private float frameDt;
    private float secondsSinceOpen;
    private int hoveredNavIndex = -1;
    private int hoveredFooterIndex = -1;
    private float highlightY = -1.0F;
    private float highlightAlpha;
    private float settingsProgress;
    private float settingsScroll;
    private float settingsScrollTarget;
    private boolean settingsOpen;
    private float nextLightningAt = 3.0F;
    private float lightningStartAt = -10.0F;
    private float thunderAt = -1.0F;
    private float gearHover;
    private boolean gearWasHovered;
    private boolean renderingForAccounts;
    private float recallButtonAlpha;
    private boolean letterGrabbed;
    private float parallaxX;
    private float parallaxY;
    private float cameraHeight;
    private float parallaxZoom = 1.0F;
    private float parallaxOffsetX;
    private float parallaxOffsetY;
    private long measuringTimeMs2;
    private float quitProgress;
    private long lastLandSoundTime;
    private boolean lastWorldRequested;
    private volatile LevelSummary levelSummary;
    private ServerInfo serverInfo;
    private int serverCount;
    private Supplier<SkinTextures> skinSupplier;
    private final WorldsPage worldsPage = new WorldsPage(this);
    private final ServersPage serversPage = new ServersPage(this);
    private final OptionsPage optionsPage = new OptionsPage(this);
    private Type type;
    private MenuPage menuPage;
    private float pageProgress;
    private float highlightWidth;
    private boolean renderingAsFrame;
    private final String greeting = randomGreeting();
    private static final float APPROACH_RATE_SCALE = 0.72F;

    private static int navIndex(Type type) {
        return Arrays.asList(NAV_TYPES).indexOf(type);
    }

    public MainMenuScreen() {
        super(Text.literal("Main Menu"));
    }

    public static MainMenuScreen multiplayer() {
        MainMenuScreen mainMenu = new MainMenuScreen();
        mainMenu.type = Type.MULTIPLAYER;
        mainMenu.menuPage = mainMenu.serversPage;
        return mainMenu;
    }

    public static boolean shouldAllowVanillaTitleScreen() {
        return vanillaTitleRequested || vanillaTitleActive;
    }

    public static void finishVanillaTitleScreenOpen() {
        vanillaTitleRequested = false;
        vanillaTitleActive = true;
    }

    public static void deactivateVanillaTitleScreen() {
        vanillaTitleRequested = false;
        vanillaTitleActive = false;
    }

    private static int[] loadSettings() {
        Setting[] settings = Setting.values();
        int[] ints = new int[settings.length];

        for (Setting setting : settings) {
            ints[setting.ordinal()] = setting.fallback;
        }

        if (!Files.exists(SETTINGS_PATH)) {
            writeSettings(ints);
            return ints;
        } else {
            Properties properties = new Properties();

            try (BufferedReader bufferedReader = Files.newBufferedReader(SETTINGS_PATH, StandardCharsets.UTF_8)) {
                properties.load(bufferedReader);
            } catch (IOException exception) {
                LOGGER.warn("Failed to read main menu settings from {}", SETTINGS_PATH, exception);
                return ints;
            }

            for (Setting setting2 : settings) {
                int i = Arrays.asList(setting2.options).indexOf(properties.getProperty(setting2.name().toLowerCase(Locale.ROOT)));
                if (i >= 0) {
                    ints[setting2.ordinal()] = i;
                }
            }

            return ints;
        }
    }

    private static void saveSettings() {
        writeSettings(SELECTED_OPTIONS);
    }

    private static void writeSettings(int[] ints) {
        Properties properties = new Properties();

        for (Setting setting : Setting.values()) {
            properties.setProperty(setting.name().toLowerCase(Locale.ROOT), setting.options[ints[setting.ordinal()]]);
        }

        try {
            Files.createDirectories(SETTINGS_PATH.getParent());

            try (BufferedWriter bufferedWriter = Files.newBufferedWriter(SETTINGS_PATH, StandardCharsets.UTF_8)) {
                properties.store(bufferedWriter, null);
            }
        } catch (IOException exception) {
            LOGGER.warn("Failed to save main menu settings to {}", SETTINGS_PATH, exception);
        }
    }

    private static int selectedOption(Setting setting) {
        return SELECTED_OPTIONS[setting.ordinal()];
    }

    private static boolean isSettingShown(Setting setting) {
        return setting != Setting.TIME
            || MainMenuShaderRenderer.Biome.values()[selectedOption(Setting.BIOME)] != MainMenuShaderRenderer.Biome.DARK;
    }

    private static int contrastingTextColor(int i) {
        float f = (ColorUtil.red(i) * 0.299F + ColorUtil.green(i) * 0.587F + ColorUtil.blue(i) * 0.114F) / 255.0F;
        return f > 0.6F ? -15724010 : -1;
    }

    static MainMenuScreen frameHost() {
        return frameHost;
    }

    Area frameBox(int width, int height) {
        if (this.width != width || this.height != height) {
            this.width = width;
            this.height = height;
            this.layoutScene(false);
        }

        return this.pageArea();
    }

    void renderFrame(DrawContext context, float deltaTicks) {
        this.renderingAsFrame = true;
        this.render(context, 0, 0, deltaTicks);
        this.renderingAsFrame = false;
    }

    void renderAccountsFrame(DrawContext context, float deltaTicks) {
        this.renderingForAccounts = true;
        this.renderFrame(context, deltaTicks);
        this.renderingForAccounts = false;
    }

    boolean frameClick(Click click, boolean doubled) {
        double d = click.x();
        double d2 = click.y();
        int i = this.navItemAt(d, d2);
        boolean flag15 = i >= 0 || this.footerLinkArea(0).contains(d, d2) || this.footerLinkArea(1).contains(d, d2);
        if (!flag15 || click.button() != 0) {
            return false;
        } else if (i == navIndex(Type.ACCOUNTS) && this.client.currentScreen instanceof AccountManagerScreen) {
            this.playSound(HitSoundPreset.UI_CLICK, 0.5F, 1.0F);
            return true;
        } else {
            this.client.setScreen(this);
            if (i >= 0 && NAV_TYPES[i] == this.type) {
                this.playSound(HitSoundPreset.UI_CLICK, 0.5F, 1.0F);
            } else {
                this.mouseClicked(click, doubled);
            }

            return true;
        }
    }

    private int navItemAt(double d, double d2) {
        Type[] types = NAV_TYPES;

        for (int i = 0; i < types.length; i++) {
            Area area = this.navRowArea(i);
            float w = Math.min(area.w(), this.navItemWidth(types[i], i == this.hoveredNavIndex));
            if (new Area(area.x(), area.y() - 2.0F, w, this.navRowHeight()).contains(d, d2)) {
                return i;
            }
        }

        return -1;
    }

    @Override
    protected void init() {
        super.init();
        ViewportScale.reset();
        frameHost = this;
        SoundLibrary.prerender(
            HitSoundPreset.UI_OPEN, HitSoundPreset.UI_HOVER, HitSoundPreset.UI_CLICK, HitSoundPreset.UI_CLOSE, HitSoundPreset.UI_SELECT
        );
        this.loadServers();
        if (!this.lastWorldRequested) {
            this.lastWorldRequested = true;
            this.loadLastWorld();
        }

        this.skinSupplier = this.client.getSkinProvider().supplySkinTextures(this.client.getGameProfile(), true);
        this.layoutScene(!openedBefore);
        if (!openedBefore) {
            openedBefore = true;
            this.openSoundPending = true;
        }

        if (this.type != null) {
            this.pageFor(this.type).open();
        }
    }

    @Override
    public void removed() {
        this.previousRenderNanos = 0L;
        if (this.type != null) {
            this.pageFor(this.type).close();
        }

        super.removed();
    }

    @Override
    public void tick() {
        if (this.type != null) {
            this.pageFor(this.type).tick();
        }
    }

    private MenuPage pageFor(Type type) {
        return (switch (type) {
            case SINGLEPLAYER -> this.worldsPage;
            case MULTIPLAYER -> this.serversPage;
            default -> null;
            case OPTIONS -> this.optionsPage;
        });
    }

    private void togglePage(Type type) {
        if (this.type != null) {
            this.pageFor(this.type).close();
        }

        this.type = this.type == type ? null : type;
        if (this.type != null) {
            this.menuPage = this.pageFor(this.type);
            this.menuPage.open();
        }
    }

    private Area pageArea() {
        float x = this.navColumnWidth() + 4.0F;
        float y = headerHeight();
        return new Area(x, y, this.width - x - 16.0F, this.height - y - 16.0F);
    }

    private boolean isOverPage(double d, double d2) {
        return this.type != null && this.pageProgress > 0.5F && this.pageArea().contains(d, d2);
    }

    float frameDt() {
        return this.frameDt;
    }

    void pressSound() {
        this.playSound(HitSoundPreset.UI_CLICK, 0.5F, 1.0F);
    }

    void hoverSound() {
        this.playSound(HitSoundPreset.UI_HOVER, 0.35F, 1.05F);
    }

    private void loadServers() {
        ServerList serverList = new ServerList(this.client);
        serverList.loadFile();
        this.serverCount = serverList.size();
        this.serverInfo = this.serverCount > 0 ? serverList.get(0) : null;
    }

    private void loadLastWorld() {
        LevelStorage levelStorage = this.client.getLevelStorage();

        LevelList levels;
        try {
            levels = levelStorage.getLevelList();
        } catch (LevelStorageException exception) {
            LOGGER.warn("Failed to list worlds for the main menu", exception);
            return;
        }

        if (!levels.isEmpty()) {
            levelStorage.loadSummaries(levels)
                .thenAccept(
                    levelSummaries -> this.levelSummary = levelSummaries.stream()
                        .filter(levelSummary -> !levelSummary.isUnavailable())
                        .max(Comparator.comparingLong(LevelSummary::getLastPlayed))
                        .orElse(null)
                )
                .exceptionally(throwable -> {
                    LOGGER.warn("Failed to load world summaries for the main menu", throwable);
                    return null;
                });
        }
    }

    private static float soundVolume() {
        if (selectedOption(Setting.SOUNDS) != 0) {
            return 0.0F;
        } else {
            SoundsModule sounds = HudModules.sounds();
            return sounds == null ? 0.6F : sounds.volume(UiSounds.Category.MENU);
        }
    }

    private void playEnableSound(EnableSound enableSound, float f, float f2) {
        SoundLibrary.play(enableSound.id(), f * soundVolume(), f2);
    }

    private void playSound(HitSoundPreset hitSoundPreset, float f, float f2) {
        SoundLibrary.play(hitSoundPreset.id(), f * soundVolume(), f2);
    }

    static float approach(float f, float f2, float f3, float f4) {
        return f + (f2 - f) * (1.0F - (float)Math.exp(-f4 * APPROACH_RATE_SCALE * f3));
    }

    static int fade(int i, float value) {
        return ColorUtil.multAlpha(i, MathHelper.clamp(value, 0.0F, 1.0F));
    }

    static float easeOut(float value) {
        return (float)Easings.IOS.ease(MathHelper.clamp(value, 0.0F, 1.0F));
    }

    private float introProgress(int i) {
        return easeOut((this.secondsSinceOpen - 0.25F - i * 0.07F) / 0.75F);
    }

    static String ellipsize(ClientFont clientFont, String text2, float f, float f2) {
        if (clientFont.getWidth(text2, f) <= f2) {
            return text2;
        } else {
            String text3 = text2;

            while (text3.length() > 1 && clientFont.getWidth(text3 + "...", f) > f2) {
                text3 = text3.substring(0, text3.length() - 1);
            }

            return text3 + "...";
        }
    }

    static String timeAgo(long l) {
        long l2 = Math.max(0L, (System.currentTimeMillis() - l) / 60000L);
        if (l2 < 1L) {
            return "just now";
        } else if (l2 < 60L) {
            return l2 + "m ago";
        } else {
            long l3 = l2 / 60L;
            if (l3 < 24L) {
                return l3 + "h ago";
            } else {
                return (l3 / 24L) + "d ago";
            }
        }
    }

    private static String randomGreeting() {
        String[] greetingsForHour2 = greetingsForHour(LocalTime.now().getHour());
        return greetingsForHour2[ThreadLocalRandom.current().nextInt(greetingsForHour2.length)];
    }

    private static String[] greetingsForHour(int i) {
        if (i < 4) {
            return new String[]{
                "It's past midnight. Your bed filed a missing person report",
                "Go to sleep. The creepers will still be here tomorrow",
                "Nothing good happens after 2am. Except this, obviously"
            };
        } else if (i < 6) {
            return new String[]{"Up this early or never went to bed? Don't answer", "The sun isn't even up and neither should you be"};
        } else if (i < 9) {
            return new String[]{"Good morning. Coffee first, diamonds later", "Rise and grind. Mostly grind"};
        } else if (i < 12) {
            return new String[]{"Morning! Totally not skipping something important", "Good morning, productivity can wait"};
        } else if (i < 14) {
            return new String[]{"Lunch break counts as gaming time, right?", "Midday already. Touch grass? This grass counts"};
        } else if (i < 18) {
            return new String[]{"Good afternoon, professional block placer", "Afternoon. Homework can do itself"};
        } else {
            return i < 22
                ? new String[]{"Good evening. Just one more game, they said", "Evening! Peak gaming hours detected"}
                : new String[]{
                    "Bedtime was an hour ago, but who's counting", "Sleep is just lag for humans", "Late night session? Bold move"
                };
        }
    }

    private float navColumnWidth() {
        return MathHelper.clamp(this.width * 0.31F, 220.0F, 310.0F);
    }

    private float navRowHeight() {
        float f = this.height - NAV_TOP_RESERVE - 6.0F - 16.0F - 17.0F - 8.0F;
        return MathHelper.clamp(f / NAV_TYPES.length, 22.0F, MAX_NAV_ROW_HEIGHT);
    }

    private float navTop() {
        float f = this.navRowHeight() * NAV_TYPES.length;
        float value = this.height * 0.5F - f * 0.5F - 6.0F;
        float f2 = this.height - 16.0F - 17.0F - 8.0F - f;
        return MathHelper.clamp(value, 50.0F, Math.max(50.0F, f2));
    }

    private Area navRowArea(int i) {
        return new Area(
            16.0F, this.navTop() + i * this.navRowHeight(), this.navColumnWidth() - 36.0F, this.navRowHeight() - 4.0F
        );
    }

    private Area footerLinkArea(int i) {
        String[] strings = new String[]{"Language", "Accessibility"};
        float f = 28.0F;

        for (int j = 0; j < i; j++) {
            f += REGULAR_FONT.getWidth(strings[j], 10.5F) + 16.0F;
        }

        return new Area(f - 3.0F, this.height - 16.0F - 17.0F, REGULAR_FONT.getWidth(strings[i], 10.5F) + 6.0F, 15.0F);
    }

    private static float headerHeight() {
        return 56.0F;
    }

    private Area gearArea() {
        return new Area(this.width - 16.0F - 34.0F, 14.0F, 34.0F, 34.0F);
    }

    private Area settingsPanelArea() {
        float y = headerHeight();
        return new Area(
            this.width - SETTINGS_WIDTH - 16.0F, y, SETTINGS_WIDTH, Math.min(this.settingsContentHeight() + 16.0F, this.height - y - 16.0F)
        );
    }

    private float maxSettingsScroll() {
        return Math.max(0.0F, this.settingsContentHeight() + 16.0F - this.settingsPanelArea().h());
    }

    private Area recallButtonArea() {
        String text2 = "Recall letters";
        float w = MEDIUM_FONT.getWidth(text2, 10.5F) + 26.0F;
        return new Area(this.width - w - 16.0F, this.height - 20.0F - 16.0F, w, 20.0F);
    }

    private float settingsContentHeight() {
        float f = 0.0F;
        float f2 = 212.0F;

        for (Setting setting : Setting.values()) {
            if (isSettingShown(setting)) {
                f += 16.0F;
                float f3 = 0.0F;

                for (String option : setting.options) {
                    float f4 = MEDIUM_FONT.getWidth(option, 10.0F) + 16.0F;
                    if (f3 > 0.0F && f3 + f4 > f2) {
                        f3 = 0.0F;
                        f += 23.0F;
                    }

                    f3 += f4 + 5.0F;
                }

                f += 28.0F;
            }
        }

        return f;
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        long measuringTimeMs = Util.getMeasuringTimeMs();
        long nanoTime = System.nanoTime();
        float enterWindowScale = ViewportScale.enterWindowScale();
        boolean flag14 = false;

        try {
            if (this.previousRenderNanos != 0L) {
                long l = (nanoTime - this.previousRenderNanos) / 1000000L;
                if (l >= 100L && !FreezeWatchdog.throttled(this.client)) {
                    Area gearArea = this.gearArea();
                    LOGGER.warn(
                        "[zelesta] menu frame {} ms (settings={}, chips={}, overlay={}, boot={}, w={}, h={}, scale={}, appear={}/{}, gear={},{},{},{}, stages world={} panel={} settings={} overlay={})",
                        new Object[]{
                            l,
                            this.settingsOpen,
                            this.optionRows.size(),
                            this.client.getOverlay() == null ? "none" : this.client.getOverlay().getClass().getSimpleName(),
                            this.shownBehindBootOverlay,
                            this.width,
                            this.height,
                            this.client.getWindow().getScaleFactor(),
                            this.introProgress(0),
                            this.introProgress(1),
                            gearArea.x(),
                            gearArea.y(),
                            gearArea.w(),
                            gearArea.h(),
                            this.worldStageMillis,
                            this.panelStageMillis,
                            this.settingsStageMillis,
                            this.overlayStageMillis
                        }
                    );
                }
            }

            this.previousRenderNanos = nanoTime;
            this.frameDt = MathHelper.clamp((float)(nanoTime - this.lastFrameNanos) / 1.0E9F, 0.0F, 0.1F);
            this.lastFrameNanos = nanoTime;
            BootOverlay bootOverlay = this.client.getOverlay() instanceof BootOverlay bootOverlay2 ? bootOverlay2 : null;
            if (bootOverlay != null) {
                this.shownBehindBootOverlay = true;
            }

            boolean flag15 = this.client.getOverlay() != null && (bootOverlay == null || !bootOverlay.revealing());
            if (flag15) {
                this.measuringTimeMs = measuringTimeMs;
            } else if (this.openSoundPending) {
                this.openSoundPending = false;
                if (!this.shownBehindBootOverlay) {
                    this.playSound(HitSoundPreset.UI_OPEN, 0.55F, 1.0F);
                }
            }

            if (!flag15 && !this.fontsWarmed) {
                this.fontsWarmed = true;
                this.warmUpFonts();
            }

            this.secondsSinceOpen = (float)(measuringTimeMs - this.measuringTimeMs) / 1000.0F;
            if (this.measuringTimeMs2 != 0L && measuringTimeMs - this.measuringTimeMs2 >= QUIT_DELAY_MS) {
                this.measuringTimeMs2 = 0L;
                this.client.scheduleStop();
            }

            this.quitProgress = this.measuringTimeMs2 != 0L
                ? MathHelper.clamp((float)(measuringTimeMs - this.measuringTimeMs2) / 650.0F, 0.0F, 1.0F)
                : approach(this.quitProgress, 0.0F, this.frameDt, 10.0F);
            double d = this.client.mouse.getX() * this.width / Math.max(1, this.client.getWindow().getWidth());
            double d2 = this.client.mouse.getY() * this.height / Math.max(1, this.client.getWindow().getHeight());
            float f = MathHelper.clamp((float)(d / Math.max(1, this.width) * 2.0 - 1.0), -1.0F, 1.0F);
            float f2 = MathHelper.clamp((float)(1.0 - d2 / Math.max(1, this.height) * 2.0), -1.0F, 1.0F);
            this.parallaxX = approach(this.parallaxX, f, this.frameDt, 2.5F);
            this.parallaxY = approach(this.parallaxY, f2, this.frameDt, 2.5F);
            float f3 = PARALLAX_STRENGTHS[selectedOption(Setting.PARALLAX)];
            this.parallaxZoom = 1.0F + 0.025F * f3;
            this.parallaxOffsetX = -this.parallaxX * 0.02F * f3;
            this.parallaxOffsetY = -this.parallaxY * 0.02F * f3;
            float f4 = f / this.parallaxZoom + this.parallaxOffsetX;
            float f5 = f2 / this.parallaxZoom + this.parallaxOffsetY;
            float f6 = flag15 ? 0.0F : this.frameDt;
            this.menuLetters.update(f6, f4, f5);
            if (this.menuPlayer.held()) {
                this.menuPlayer.drag(this.menuLetters.pointAt(f4, f5, this.menuPlayer.planeZ()));
            }

            this.menuPlayer
                .update(
                    f6,
                    this.menuLetters.pointAt(f4, f5, this.menuPlayer.feet().z + 7.0F),
                    this.menuLetters.settled() ? this.menuLetters.perches() : NO_PERCHES
                );
            float takeImpact = this.menuPlayer.takeImpact();
            if (takeImpact > 1.0F) {
                this.playSound(HitSoundPreset.UI_CLOSE, MathHelper.clamp(takeImpact / 14.0F, 0.15F, 0.7F), 0.78F);
            }

            this.renderScene();
            long nanoTime2 = System.nanoTime();
            long worldStageMillis = (nanoTime2 - nanoTime) / 1000000L;
            SceneSnapshot.markNewFrame();
            Render2D.beginOverlay();
            flag14 = true;
            if (!this.pipelinesWarmed) {
                this.pipelinesWarmed = true;
                this.warmUpPipelines();
            }

            this.drawNavigation(d, d2);
            this.drawProfile();
            this.drawGearAndClock(d, d2);
            this.settingsProgress = approach(this.settingsProgress, this.settingsOpen ? 1.0F : 0.0F, this.frameDt, 13.0F);
            this.renderPage(context, d, d2);
            long panelStageMillis = (System.nanoTime() - nanoTime2) / 1000000L;
            long nanoTime3 = System.nanoTime();
            this.drawSettingsPanel();
            long settingsStageMillis = (System.nanoTime() - nanoTime3) / 1000000L;
            this.drawLetterHints(d, d2);
            this.drawRipples(measuringTimeMs);
            long overlayStageMillis = (System.nanoTime() - nanoTime3) / 1000000L;
            this.worldStageMillis = worldStageMillis;
            this.panelStageMillis = panelStageMillis;
            this.settingsStageMillis = settingsStageMillis;
            this.overlayStageMillis = overlayStageMillis;
        } finally {
            if (flag14) {
                Render2D.endOverlay();
            }

            ViewportScale.restore(enterWindowScale);
        }
    }

    private void warmUpPipelines() {
        Render2D.glass(0.0F, 0.0F, 1.0F, 1.0F, 1.0F, 32.0F, 0.002F, 26.0F, 0.0F, 0.0F, 0.0F, 0.002F);
        TintGlassPipeline.flush();
        Draw2D.glassOutline(0.0F, 0.0F, 1.0F, 1.0F, 1.0F, 1.0F, 0.002F, 0.5F);
        Draw2D.glow(0.0F, 0.0F, 1.0F, 1.0F, 33554431, 1.0F, 1.0F, 0.5F);
        Draw2D.outline(0.0F, 0.0F, 1.0F, 1.0F, 1.0F, 33554431, 1.0F);
        Draw2D.rect(0.0F, 0.0F, 1.0F, 1.0F, 16777216, 1.0F);
    }

    private void warmUpFonts() {
        BOLD_FONT.getHeight(8.5F);

        for (Setting setting : Setting.values()) {
            if (isSettingShown(setting)) {
                BOLD_FONT.getWidth(setting.title.toUpperCase(Locale.ROOT), 8.5F);

                for (String option : setting.options) {
                    MEDIUM_FONT.getWidth(option, 10.0F);
                    BOLD_FONT.getWidth(option, 10.0F);
                }
            }
        }
    }

    private MainMenuShaderRenderer.Biome selectedBiome() {
        int i = Math.clamp((long)selectedOption(Setting.BIOME), 0, MainMenuShaderRenderer.Biome.values().length - 1);
        return MainMenuShaderRenderer.Biome.values()[i];
    }

    private void layoutScene(boolean flag14) {
        MainMenuShaderRenderer.Biome biome = this.selectedBiome();
        this.cameraHeight = biome.stageHeight(40.0F, 0.0F) + 1.0F + CAMERA_HEIGHT_OFFSET;
        this.menuLetters
            .layout(
                biome,
                40.0F,
                this.cameraHeight,
                0.0F,
                -0.02F,
                HALF_FOV_TAN,
                (float)this.width / Math.max(1, this.height),
                this.navColumnWidth() / Math.max(1, this.width),
                flag14
            );
        this.menuPlayer
            .place(
                this.menuLetters.playerSpot(),
                this.menuLetters.screenLimitX(),
                this.menuLetters.clearX(),
                this.menuLetters.frontZ()
            );
    }

    private void renderScene() {
        MainMenuShaderRenderer.Biome biome = this.selectedBiome();
        int selectedOption2 = selectedOption(Setting.QUALITY);
        int selectedOption3 = selectedOption(Setting.LETTERS);
        int selectedOption4 = selectedOption(Setting.FOG);
        SHADER_RENDERER.set(1, 0.0F, -0.02F, 40.0F, biome.ordinal());
        SHADER_RENDERER.set(2, this.parallaxOffsetX, this.parallaxOffsetY, this.parallaxZoom, RAY_STEP_COUNTS[selectedOption2]);
        this.uploadSunLight();
        LetterMaterial data = LETTER_MATERIALS[selectedOption3];
        SHADER_RENDERER.set(4, FOG_STRENGTHS[selectedOption4], this.sunsetAmount(), data.metal(), 1.0F);
        int top = data.top();
        int bottom = data.bottom();
        SHADER_RENDERER.set(
            5, ColorUtil.red(top) / 255.0F, ColorUtil.green(top) / 255.0F, ColorUtil.blue(top) / 255.0F, this.cameraHeight
        );
        SHADER_RENDERER.set(6, ColorUtil.red(bottom) / 255.0F, ColorUtil.green(bottom) / 255.0F, ColorUtil.blue(bottom) / 255.0F, 0.0F);
        SHADER_RENDERER.set(80, HALF_FOV_TAN, data.glass(), 0.0F, 0.0F);
        int weatherId2 = weatherId();
        SHADER_RENDERER.set(139, weatherId2, 0.0F, this.updateLightning(weatherId2), 0.0F);
        this.menuLetters.uploadStage(SHADER_RENDERER);
        this.menuLetters.upload(SHADER_RENDERER);
        int lastSceneHash2 = Objects.hash(biome, selectedOption(Setting.TIME), weatherId2, selectedOption4, selectedOption2, this.cameraHeight, this.width, this.height);
        boolean flag14 = lastSceneHash2 != lastSceneHash;
        lastSceneHash = lastSceneHash2;
        SkinTextures skinTextures = this.skinSupplier.get();
        this.menuPlayer.upload(SHADER_RENDERER, skinTextures.model() == PlayerSkinType.SLIM);
        skinTexture = skinTextures.body().texturePath();
        renderScale = RENDER_SCALES[selectedOption2] * this.parallaxZoom;
        SHADER_RENDERER.render(renderScale, flag14, this.shownBehindBootOverlay ? 1.0F : easeOut(this.secondsSinceOpen / SCENE_FADE_SECONDS), textureViewOf(skinTexture));
    }

    private static int weatherId() {
        int selectedOption2 = selectedOption(Setting.WEATHER);
        if (selectedOption2 > 0) {
            return selectedOption2 - 1;
        } else {
            return switch (MainMenuShaderRenderer.Biome.values()[selectedOption(Setting.BIOME)]) {
                case CHERRY_GROVE -> 4;
                case SNOWY_TAIGA -> 3;
                case DARK -> 5;
                default -> 0;
            };
        }
    }

    private float updateLightning(int i) {
        if (i != 2) {
            this.nextLightningAt = this.secondsSinceOpen + 2.0F;
            return 0.0F;
        } else {
            ThreadLocalRandom current = ThreadLocalRandom.current();
            if (this.secondsSinceOpen >= this.nextLightningAt) {
                this.lightningStartAt = this.secondsSinceOpen;
                this.nextLightningAt = this.secondsSinceOpen + 5.0F + current.nextFloat() * 9.0F;
                this.thunderAt = this.secondsSinceOpen + 0.3F + current.nextFloat() * 1.2F;
            }

            if (this.thunderAt >= 0.0F && this.secondsSinceOpen >= this.thunderAt) {
                this.thunderAt = -1.0F;
                float soundVolume2 = soundVolume();
                if (soundVolume2 > 0.001F) {
                    this.client
                        .getSoundManager()
                        .play(
                            PositionedSoundInstance.ui(
                                SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 0.75F + current.nextFloat() * 0.2F, 0.45F * soundVolume2
                            )
                        );
                }
            }

            float f2 = this.secondsSinceOpen - this.lightningStartAt;
            if (!(f2 < 0.0F) && !(f2 > 1.2F)) {
                float f3 = f2 > 0.16F ? 0.75F * (float)Math.exp(-(f2 - 0.16F) * 7.0F) : 0.0F;
                return Math.max((float)Math.exp(-f2 * 11.0F), f3);
            } else {
                return 0.0F;
            }
        }
    }

    private float sunsetAmount() {
        return selectedOption(Setting.TIME) == 1 && this.selectedBiome() != MainMenuShaderRenderer.Biome.DARK ? 1.0F : 0.0F;
    }

    private void uploadSunLight() {
        if (this.selectedBiome() == MainMenuShaderRenderer.Biome.DARK) {
            SHADER_RENDERER.set(3, 0.58F, 0.25F, -0.78F, 1.0F);
        } else {
            switch (selectedOption(Setting.TIME)) {
                case 0:
                    SHADER_RENDERER.set(3, 0.35F, 0.8F, -0.45F, 0.0F);
                    break;
                case 1:
                    SHADER_RENDERER.set(3, -0.45F, 0.14F, -0.88F, 0.0F);
                    break;
                default:
                    SHADER_RENDERER.set(3, 0.3F, 0.6F, -0.7F, 1.0F);
            }
        }
    }

    private void drawNavigation(double d, double d2) {
        Draw2D.rect(0.0F, 0.0F, this.width, this.height, fade(805306368, this.introProgress(0)));
        Type[] types = NAV_TYPES;
        int hoveredNavIndex = this.isOverSettings(d, d2) ? -1 : this.navItemAt(d, d2);
        if (hoveredNavIndex >= 0 && hoveredNavIndex != this.hoveredNavIndex) {
            this.playSound(HitSoundPreset.UI_HOVER, 0.35F, 0.96F + hoveredNavIndex * 0.025F);
        }

        this.hoveredNavIndex = hoveredNavIndex;
        int i2 = hoveredNavIndex >= 0 ? hoveredNavIndex : (this.type != null ? navIndex(this.type) : (this.renderingForAccounts ? navIndex(Type.ACCOUNTS) : -1));
        if (i2 >= 0) {
            float f = this.navRowArea(i2).y();
            float f2 = this.navItemWidth(types[i2], i2 == hoveredNavIndex);
            boolean flag14 = this.highlightY < 0.0F;
            this.highlightY = flag14 ? f : approach(this.highlightY, f, this.frameDt, 18.0F);
            this.highlightWidth = flag14 ? f2 : approach(this.highlightWidth, f2, this.frameDt, 16.0F);
        }

        this.highlightAlpha = approach(this.highlightAlpha, i2 >= 0 ? 1.0F : 0.0F, this.frameDt, 14.0F);
        if (this.highlightAlpha > 0.01F && this.highlightY >= 0.0F) {
            Area area = this.navRowArea(0);
            float f3 = area.h() / 2.0F;
            int i3 = i2 == navIndex(Type.QUIT) ? -38037 : ColorUtil.client();
            TintGlassPipeline.requestGlass(
                area.x() * ViewportScale.get(),
                this.highlightY * ViewportScale.get(),
                this.highlightWidth * ViewportScale.get(),
                area.h() * ViewportScale.get(),
                f3 * ViewportScale.get(),
                32.0F * ViewportScale.get(),
                this.highlightAlpha,
                26.0F * ViewportScale.get(),
                0.1F,
                0.11F,
                0.15F,
                0.32F * this.highlightAlpha
            );
            TintGlassPipeline.flush();
            Draw2D.glassOutline(area.x(), this.highlightY, this.highlightWidth, area.h(), 1.0F, f3, 0.75F * this.highlightAlpha, 0.7F);
            Draw2D.glow(
                area.x(),
                this.highlightY,
                this.highlightWidth,
                area.h(),
                fade(ColorUtil.replAlpha(i3, 0.12F), this.highlightAlpha),
                f3,
                10.0F,
                0.8F
            );
            Draw2D.rect(area.x() - 7.0F, this.highlightY + 7.0F, 3.0F, area.h() - 14.0F, fade(i3, this.highlightAlpha), 1.5F);
        }

        for (int j = 0; j < types.length; j++) {
            Type type = types[j];
            float introProgress = this.introProgress(j + 1);
            if (!(introProgress <= 0.001F)) {
                this.navHoverProgresses[j] = approach(
                    this.navHoverProgresses[j], j != hoveredNavIndex && !this.isNavActive(type) ? 0.0F : 1.0F, this.frameDt, 14.0F
                );
                float f5 = this.navHoverProgresses[j];
                Area navRowArea = this.navRowArea(j);
                float f6 = navRowArea.x() + 12.0F - (1.0F - introProgress) * 30.0F;
                float f7 = navRowArea.y() + navRowArea.h() / 2.0F;
                boolean flag15 = type == Type.QUIT;
                int client = ColorUtil.client();
                int i4 = flag15 ? -38037 : ColorUtil.interpolateColor(-1, client, 0.85F);
                int i5 = fade(ColorUtil.interpolateColor(-855638017, i4, f5), introProgress);
                IconGlyphs.draw(type.icon, f6 + 8.5F, f7, 17.0F, i5);
                String navLabel = this.navLabel(type);
                float width = MEDIUM_FONT.getWidth(navLabel, 15.0F);
                int i6 = fade(ColorUtil.interpolateColor(-637534209, i4, f5 * 0.7F), introProgress);
                MEDIUM_FONT.draw(navLabel, f6 + 27.0F, f7 - MEDIUM_FONT.getHeight(15.0F) / 2.0F, 15.0F, i6);
                String text3 = this.navSubtitle(type, j == hoveredNavIndex);
                if (text3 != null) {
                    REGULAR_FONT.draw(
                        text3,
                        f6 + 27.0F + width + 10.0F,
                        f7 - REGULAR_FONT.getHeight(10.5F) / 2.0F + 1.0F,
                        10.5F,
                        fade(LABEL_COLOR, introProgress * f5)
                    );
                }

                if (flag15 && this.quitProgress > 0.005F) {
                    Draw2D.rect(f6 + 27.0F, f7 + 10.0F, width * this.quitProgress, 2.0F, fade(-38037, introProgress), 1.0F);
                }
            }
        }

        String[] strings = new String[]{"Language", "Accessibility"};
        int hoveredFooterIndex = -1;
        float introProgress2 = this.introProgress(types.length + 2);
        int client2 = ColorUtil.client();

        for (int k = 0; k < strings.length; k++) {
            Area footerLinkArea = this.footerLinkArea(k);
            boolean flag16 = footerLinkArea.contains(d, d2);
            if (flag16) {
                hoveredFooterIndex = k;
            }

            REGULAR_FONT.draw(strings[k], footerLinkArea.x() + 3.0F, footerLinkArea.y() + 2.0F, 10.5F, fade(flag16 ? client2 : -1711276033, introProgress2));
            if (flag16) {
                Draw2D.rect(footerLinkArea.x() + 3.0F, footerLinkArea.y() + 14.0F, footerLinkArea.w() - 6.0F, 1.0F, fade(client2, introProgress2));
            }
        }

        if (hoveredFooterIndex >= 0 && hoveredFooterIndex != this.hoveredFooterIndex) {
            this.playSound(HitSoundPreset.UI_HOVER, 0.25F, 1.12F);
        }

        this.hoveredFooterIndex = hoveredFooterIndex;
    }

    private String navLabel(Type type) {
        return type == Type.QUIT && this.measuringTimeMs2 != 0L ? "Hold to quit..." : type.label;
    }

    private boolean isNavActive(Type type) {
        return type == this.type || this.renderingForAccounts && type == Type.ACCOUNTS;
    }

    private String navSubtitle(Type type, boolean flag14) {
        return flag14 && !this.isNavActive(type) ? this.navDetail(type) : null;
    }

    private float navItemWidth(Type type, boolean flag14) {
        float f = 57.0F + MEDIUM_FONT.getWidth(this.navLabel(type), 15.0F);
        String text2 = this.navSubtitle(type, flag14);
        return text2 == null ? f : f + 10.0F + REGULAR_FONT.getWidth(text2, 10.5F);
    }

    private void renderPage(DrawContext context, double d, double d2) {
        if (this.renderingAsFrame) {
            drawPagePanel(this.pageArea(), 1.0F);
        } else {
            this.pageProgress = approach(this.pageProgress, this.type != null ? 1.0F : 0.0F, this.frameDt, 12.0F);
            if (!(this.pageProgress < 0.01F) && this.menuPage != null) {
                Area area = this.pageArea();
                float pageProgress = this.pageProgress;
                Area area2 = new Area(
                    area.x() + (1.0F - pageProgress * pageProgress * (3.0F - 2.0F * pageProgress)) * 30.0F, area.y(), area.w(), area.h()
                );
                drawPagePanel(area2, pageProgress);
                if (this.type != null) {
                    boolean flag14 = !this.isOverSettings(d, d2);
                    this.menuPage.render(context, area2, flag14 ? d : -1.0, flag14 ? d2 : -1.0, pageProgress);
                }
            }
        }
    }

    private static void drawPagePanel(Area area, float alpha) {
        Render2D.glass(area.x(), area.y(), area.w(), area.h(), 16.0F, 32.0F, alpha, 26.0F, 0.06F, 0.07F, 0.11F, 0.58F * alpha);
        TintGlassPipeline.flush();
        Draw2D.glassOutline(area.x(), area.y(), area.w(), area.h(), 1.0F, 16.0F, 0.5F * alpha, 0.0F);
    }

    private boolean isOverSettings(double d, double d2) {
        return this.settingsProgress > 0.5F && this.settingsPanelArea().contains(d, d2);
    }

    private String navDetail(Type type) {
        return switch (type) {
            case SINGLEPLAYER -> this.levelSummary == null ? null : timeAgo(this.levelSummary.getLastPlayed());
            case MULTIPLAYER -> this.serverCount == 0 ? null : this.serverCount + (this.serverCount == 1 ? " server" : " servers");
            case ACCOUNTS -> this.client.getSession().getUsername();
            default -> null;
        };
    }

    private void drawProfile() {
        float introProgress = this.introProgress(0);
        float f2 = 18.0F - (1.0F - introProgress) * 20.0F;
        float f3 = 16.0F;
        float f4 = 28.0F;
        Identifier texturePath = this.skinSupplier.get().body().texturePath();
        Draw2D.rect(f2 - 1.5F, f3 - 1.5F, f4 + 3.0F, f4 + 3.0F, fade(1090519039, introProgress), 8.5F);
        Draw2D.texture(texturePath, f2, f3, f4, f4, 0.125F, 0.125F, 0.25F, 0.25F, fade(-1, introProgress), 1.0F, 7.0F, FilterMode.NEAREST);
        Draw2D.texture(texturePath, f2, f3, f4, f4, 0.625F, 0.125F, 0.75F, 0.25F, fade(-1, introProgress), 1.0F, 7.0F, FilterMode.NEAREST);
        String username = this.client.getSession().getUsername();
        BOLD_FONT.draw(username, f2 + f4 + 10.0F, f3 + 3.0F, 13.5F, fade(-1, introProgress));
        REGULAR_FONT.draw(this.greeting, f2 + f4 + 10.0F, f3 + 18.0F, 9.5F, fade(-1711276033, introProgress));
    }

    private void drawGearAndClock(double d, double d2) {
        float introProgress = this.introProgress(1);
        Area gearArea = this.gearArea();
        boolean gearWasHovered = gearArea.contains(d, d2);
        if (gearWasHovered && !this.gearWasHovered) {
            this.playSound(HitSoundPreset.UI_HOVER, 0.3F, 1.08F);
        }

        this.gearWasHovered = gearWasHovered;
        this.gearHover = approach(this.gearHover, !gearWasHovered && !this.settingsOpen ? 0.0F : 1.0F, this.frameDt, 14.0F);
        float f2 = gearArea.h() / 2.0F;
        Render2D.glass(gearArea.x(), gearArea.y(), gearArea.w(), gearArea.h(), f2, 32.0F, introProgress, 26.0F, 0.08F, 0.1F, 0.16F, 0.45F);
        TintGlassPipeline.flush();
        Draw2D.glassOutline(gearArea.x(), gearArea.y(), gearArea.w(), gearArea.h(), 1.0F, f2, (0.45F + 0.4F * this.gearHover) * introProgress, this.gearHover);
        float f3 = 16.0F;
        int i = ColorUtil.interpolateColor(-1, ColorUtil.client(), this.gearHover);
        IconGlyphs.draw("H", gearArea.x() + gearArea.w() / 2.0F, gearArea.y() + gearArea.h() / 2.0F, f3, fade(i, introProgress));
        LocalDateTime now = LocalDateTime.now();
        String text2 = TIME_FORMAT.format(now);
        String text3 = DATE_FORMAT.format(now);
        float f4 = gearArea.x() - 12.0F;
        float height = BOLD_FONT.getHeight(15.0F);
        float f5 = gearArea.y() + (gearArea.h() - height - 2.0F - REGULAR_FONT.getHeight(9.0F)) / 2.0F;
        float f6 = f4 - REGULAR_FONT.getWidth(text3, 9.0F) / 2.0F;
        BOLD_FONT.drawCentered(text2, f6, f5, 15.0F, fade(-1, introProgress));
        REGULAR_FONT.draw(text3, f4 - REGULAR_FONT.getWidth(text3, 9.0F), f5 + height + 2.0F, 9.0F, fade(-1711276033, introProgress));
    }

    Area settingsOverlayBox() {
        if (this.settingsProgress < 0.01F) {
            return null;
        } else {
            Area area = this.settingsPanelArea();
            float settingsProgress = this.settingsProgress;
            return new Area(area.x() + (1.0F - settingsProgress * settingsProgress * (3.0F - 2.0F * settingsProgress)) * 40.0F, area.y(), area.w(), area.h());
        }
    }

    private void drawSettingsPanel() {
        this.optionRows.clear();
        Area settingsOverlayBox = this.settingsOverlayBox();
        if (settingsOverlayBox != null) {
            float settingsProgress = this.settingsProgress;
            float f2 = settingsOverlayBox.x();
            Render2D.glass(f2, settingsOverlayBox.y(), settingsOverlayBox.w(), settingsOverlayBox.h(), 16.0F, 32.0F, settingsProgress, 26.0F, 0.06F, 0.07F, 0.11F, 0.62F * settingsProgress);
            TintGlassPipeline.flush();
            Draw2D.glassOutline(f2, settingsOverlayBox.y(), settingsOverlayBox.w(), settingsOverlayBox.h(), 1.0F, 16.0F, 0.5F * settingsProgress, 0.0F);
            float f3 = settingsOverlayBox.w() - 24.0F;
            this.settingsScrollTarget = MathHelper.clamp(this.settingsScrollTarget, 0.0F, this.maxSettingsScroll());
            this.settingsScroll = approach(this.settingsScroll, this.settingsScrollTarget, this.frameDt, 16.0F);
            float y = settingsOverlayBox.y() + 10.0F - this.settingsScroll;
            ScissorUtil.enable(f2, settingsOverlayBox.y() + 1.0F, settingsOverlayBox.w(), settingsOverlayBox.h() - 2.0F);

            for (Setting setting : Setting.values()) {
                if (isSettingShown(setting)) {
                    BOLD_FONT.draw(setting.title.toUpperCase(Locale.ROOT), f2 + 12.0F, y + 2.0F, 8.5F, fade(LABEL_COLOR, settingsProgress));
                    y += 16.0F;
                    float f4 = 0.0F;

                    for (int i = 0; i < setting.options.length; i++) {
                        String text2 = setting.options[i];
                        float w = MEDIUM_FONT.getWidth(text2, 10.0F) + 16.0F;
                        if (f4 > 0.0F && f4 + w > f3) {
                            f4 = 0.0F;
                            y += 23.0F;
                        }

                        Area box = new Area(f2 + 12.0F + f4, y, w, 18.0F);
                        float f5 = y + 9.0F;
                        if (f5 > settingsOverlayBox.y() && f5 < settingsOverlayBox.y() + settingsOverlayBox.h()) {
                            this.optionRows.add(new Row(setting, i, box));
                        }

                        boolean flag14 = selectedOption(setting) == i;
                        int client = ColorUtil.client();
                        int i2 = ThemeShading.getMode() == ThemeShading.Mode.TWO_COLORS
                            ? ColorUtil.interpolateColor(ThemeShading.getColor1(), ThemeShading.getColor2(), 0.5F)
                            : client;
                        Draw2D.rect(box.x(), box.y(), box.w(), box.h(), flag14 ? fade(client, settingsProgress) : fade(352321535, settingsProgress), 9.0F);
                        if (!flag14) {
                            Draw2D.outline(box.x(), box.y(), box.w(), box.h(), 1.0F, fade(587202559, settingsProgress), 9.0F);
                        } else {
                            Draw2D.glow(
                                box.x(), box.y(), box.w(), box.h(), fade(ColorUtil.replAlpha(client, 0.4F), settingsProgress), 9.0F, 6.0F, 0.8F
                            );
                        }

                        ClientFont clientFont = flag14 ? BOLD_FONT : MEDIUM_FONT;
                        clientFont.drawCentered(
                            text2,
                            box.x() + box.w() / 2.0F,
                            box.y() + (18.0F - clientFont.getHeight(10.0F)) / 2.0F,
                            10.0F,
                            fade(flag14 ? contrastingTextColor(i2) : -570425345, settingsProgress)
                        );
                        f4 += w + 5.0F;
                    }

                    y += 28.0F;
                }
            }

            ScissorUtil.disable();
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (this.isOverSettings(mouseX, mouseY)) {
            this.settingsScrollTarget = MathHelper.clamp(this.settingsScrollTarget - (float)verticalAmount * 24.0F, 0.0F, this.maxSettingsScroll());
            return true;
        } else if (this.isOverPage(mouseX, mouseY)) {
            this.menuPage.scroll(verticalAmount);
            return true;
        } else {
            return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
        }
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        return this.type != null && this.menuPage.drag(this.pageArea(), click.x(), click.y())
            ? true
            : super.mouseDragged(click, offsetX, offsetY);
    }

    private void drawLetterHints(double d, double d2) {
        this.recallButtonAlpha = approach(this.recallButtonAlpha, this.menuLetters.anyAway() && this.type == null ? 1.0F : 0.0F, this.frameDt, 8.0F);
        if (this.recallButtonAlpha > 0.01F) {
            Area area = this.recallButtonArea();
            boolean flag14 = area.contains(d, d2);
            float f = area.y() + (1.0F - this.recallButtonAlpha) * 10.0F;
            Draw2D.rect(area.x(), f, area.w(), area.h(), fade(flag14 ? 1090519039 : 587202559, this.recallButtonAlpha), 10.0F);
            Draw2D.outline(area.x(), f, area.w(), area.h(), 1.0F, fade(1157627903, this.recallButtonAlpha), 10.0F);
            MEDIUM_FONT.drawCentered(
                "Recall letters",
                area.x() + area.w() / 2.0F,
                f + (20.0F - MEDIUM_FONT.getHeight(10.5F)) / 2.0F,
                10.5F,
                fade(-1, this.recallButtonAlpha)
            );
        }

        float f2 = !this.letterGrabbed && this.type == null
            ? MathHelper.clamp((this.secondsSinceOpen - 1.6F) * 2.0F, 0.0F, 1.0F) * MathHelper.clamp(9.0F - this.secondsSinceOpen, 0.0F, 1.0F)
            : 0.0F;
        if (f2 > 0.01F) {
            String text2 = "Grab a letter and throw it";
            float width = REGULAR_FONT.getWidth(text2, 10.0F);
            float f3 = MathHelper.sin(this.secondsSinceOpen * 3.0F) * 1.5F;
            REGULAR_FONT.draw(text2, this.width - width - 20.0F, this.height - 34.0F + f3, 10.0F, fade(-1711276033, f2));
        }
    }

    private void drawRipples(long l) {
        Iterator<Ripple> iterator = this.ripples.iterator();

        while (iterator.hasNext()) {
            Ripple particle = iterator.next();
            float f = (float)(l - particle.start()) / 520.0F;
            if (f >= 1.0F) {
                iterator.remove();
            } else {
                float f2 = 4.0F + easeOut(f) * 22.0F;
                Draw2D.outline(particle.x() - f2, particle.y() - f2, f2 * 2.0F, f2 * 2.0F, 1.5F, fade(-1426063361, 1.0F - f), f2);
            }
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) {
            return super.mouseClicked(click, doubled);
        } else {
            double d = click.x();
            double d2 = click.y();
            this.ripples.add(new Ripple((float)d, (float)d2, Util.getMeasuringTimeMs()));
            if (this.settingsProgress > 0.5F) {
                for (Row optionRow : this.optionRows) {
                    if (optionRow.box().contains(d, d2)) {
                        this.selectOption(optionRow);
                        return true;
                    }
                }
            }

            if (this.gearArea().contains(d, d2)) {
                this.toggleSettings();
                return true;
            } else if (this.settingsOpen) {
                if (!this.settingsPanelArea().contains(d, d2)) {
                    this.toggleSettings();
                }

                return true;
            } else if (this.isOverPage(d, d2)) {
                this.menuPage.click(this.pageArea(), d, d2, doubled);
                return true;
            } else if (this.recallButtonAlpha > 0.5F && this.recallButtonArea().contains(d, d2)) {
                this.playSound(HitSoundPreset.UI_CLICK, 0.5F, 1.1F);
                this.menuLetters.recallAll();
                return true;
            } else {
                int i = this.navItemAt(d, d2);
                if (i >= 0) {
                    this.activateNavItem(NAV_TYPES[i]);
                    return true;
                } else {
                    for (int j = 0; j < 2; j++) {
                        if (this.footerLinkArea(j).contains(d, d2)) {
                            this.playSound(HitSoundPreset.UI_CLICK, 0.45F, 1.05F);
                            this.client
                                .setScreen(
                                    (Screen)(j == 0
                                        ? new LanguageOptionsScreen(this, this.client.options, this.client.getLanguageManager())
                                        : new AccessibilityOptionsScreen(this, this.client.options))
                                );
                            return true;
                        }
                    }

                    float f = (float)(d / this.width * 2.0 - 1.0);
                    float f2 = (float)(1.0 - d2 / this.height * 2.0);
                    float f3 = f / this.parallaxZoom + this.parallaxOffsetX;
                    float f4 = f2 / this.parallaxZoom + this.parallaxOffsetY;
                    if (this.menuPlayer.grab(this.menuLetters.pointAt(f3, f4, this.menuPlayer.planeZ()))) {
                        this.letterGrabbed = true;
                        this.playSound(HitSoundPreset.UI_CLICK, 0.4F, 1.3F);
                        return true;
                    } else if (this.menuLetters.press(f3, f4)) {
                        this.letterGrabbed = true;
                        return true;
                    } else {
                        return super.mouseClicked(click, doubled);
                    }
                }
            }
        }
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (click.button() == 0) {
            this.measuringTimeMs2 = 0L;
            this.menuLetters.release();
            this.menuPlayer.release();
            if (this.type != null) {
                this.menuPage.release();
            }
        }

        return super.mouseReleased(click);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == 256 && this.settingsOpen) {
            this.toggleSettings();
            return true;
        } else if (input.key() == 256 && this.type != null) {
            this.playSound(HitSoundPreset.UI_CLOSE, 0.45F, 0.95F);
            this.togglePage(this.type);
            return true;
        } else if (input.key() == 82) {
            this.menuLetters.recallAll();
            return true;
        } else {
            return super.keyPressed(input);
        }
    }

    private void toggleSettings() {
        this.settingsOpen = !this.settingsOpen;
        this.playSound(HitSoundPreset.UI_CLICK, 0.45F, this.settingsOpen ? 1.15F : 0.95F);
    }

    private void selectOption(Row row) {
        if (selectedOption(row.setting()) != row.index()) {
            SELECTED_OPTIONS[row.setting().ordinal()] = row.index();
            if (row.setting() == Setting.BIOME) {
                this.layoutScene(false);
            }

            saveSettings();
            this.playSound(HitSoundPreset.UI_SELECT, 0.45F, 1.05F + row.index() * 0.04F);
        }
    }

    private void openModMenu() {
        try {
            this.client
                .setScreen(
                    (Screen)Class.forName("com.terraformersmc.modmenu.api.ModMenuApi")
                        .getMethod("createModsScreen", Screen.class)
                        .invoke(null, this)
                );
        } catch (ReflectiveOperationException exception) {
            Minee.LOGGER.warn("[zelesta] could not open Mod Menu", exception);
        }
    }

    private void activateNavItem(Type type) {
        this.playSound(HitSoundPreset.UI_CLICK, 0.5F, 1.0F);
        switch (type) {
            case SINGLEPLAYER:
            case MULTIPLAYER:
            case OPTIONS:
                this.togglePage(type);
                break;
            case ACCOUNTS:
                if (this.type != null) {
                    this.togglePage(this.type);
                }

                this.client.setScreen(new AccountManagerScreen(this));
                break;
            case MODS:
                this.openModMenu();
                break;
            case QUIT:
                this.measuringTimeMs2 = Util.getMeasuringTimeMs();
        }
    }

    private static GpuTextureView textureViewOf(Identifier id) {
        if (id == null) {
            return null;
        } else {
            AbstractTexture texture = MinecraftClient.getInstance().getTextureManager().getTexture(id);
            if (texture == null) {
                return null;
            } else {
                GpuTextureView glTextureView = texture.getGlTextureView();
                return glTextureView != null && !glTextureView.isClosed() ? glTextureView : null;
            }
        }
    }

    public static boolean renderSharedBackground() {
        if (skinTexture == null) {
            return false;
        } else {
            SHADER_RENDERER.set(139, weatherId(), 0.0F, 0.0F, 0.0F);
            SHADER_RENDERER.render(renderScale, false, 1.0F, textureViewOf(skinTexture));
            return true;
        }
    }

    public static boolean glassUi() {
        return selectedOption(Setting.GLASS_UI) == 0;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Environment(EnvType.CLIENT)
    record Area(float x, float y, float w, float h) {
        boolean contains(double d, double d2) {
            return d >= this.x && d <= this.x + this.w && d2 >= this.y && d2 <= this.y + this.h;
        }
    }

    @Environment(EnvType.CLIENT)
    private record LetterMaterial(int top, int bottom, float metal, float glass) {
    }

    @Environment(EnvType.CLIENT)
    private final class LetterSounds implements MenuLetters.Callback {
        @Override
        public void grabbed() {
            MainMenuScreen.this.playSound(HitSoundPreset.UI_CLICK, 0.5F, 0.85F);
        }

        @Override
        public void landed(float f) {
            long measuringTimeMs = Util.getMeasuringTimeMs();
            if (measuringTimeMs - MainMenuScreen.this.lastLandSoundTime >= 90L) {
                MainMenuScreen.this.lastLandSoundTime = measuringTimeMs;
                MainMenuScreen.this.playSound(
                    HitSoundPreset.UI_CLOSE, MathHelper.clamp(f / 14.0F, 0.12F, 0.7F), 0.78F + Math.min(f, 20.0F) * 0.008F
                );
            }
        }

        @Override
        public void returned() {
            MainMenuScreen.this.playSound(HitSoundPreset.UI_SELECT, 0.32F, 1.0F);
        }

        @Override
        public void splashed(float f) {
            MainMenuScreen.this.playEnableSound(EnableSound.WATER, MathHelper.clamp(f / 25.0F, 0.15F, 0.55F), 0.8F);
        }
    }

    @Environment(EnvType.CLIENT)
    private record Ripple(float x, float y, long start) {
    }

    @Environment(EnvType.CLIENT)
    private record Row(Setting setting, int index, Area box) {
    }

    @Environment(EnvType.CLIENT)
    private static enum Setting {
        BIOME(
            "Biome",
            MainMenuShaderRenderer.Biome.DARK.ordinal(),
            Arrays.stream(MainMenuShaderRenderer.Biome.values()).map(biome -> biome.label).toArray(String[]::new)
        ),
        TIME("Time", 2, "Day", "Sunset", "Night"),
        WEATHER("Weather", 0, "Auto", "Clear", "Rain", "Thunder", "Snowy", "Blossom"),
        FOG("Fog", 2, "Off", "Light", "Medium", "Heavy"),
        PARALLAX("Parallax", 1, "Off", "Soft", "Strong"),
        LETTERS("Letters", 6, "Gold", "Chrome", "Liquid Glass", "Rose Gold", "Obsidian", "Pearl", "Moonlight"),
        QUALITY("Quality", 1, "Balanced", "High", "Ultra"),
        SOUNDS("Sounds", 0, "On", "Off"),
        GLASS_UI("Glass UI", 0, "On", "Off");

        final String title;
        final int fallback;
        final String[] options;

        private Setting(String title, int fallback, String... options) {
            this.title = title;
            this.fallback = fallback;
            this.options = options;
        }
    }

    @Environment(EnvType.CLIENT)
    private static enum Type {
        SINGLEPLAYER("Singleplayer", "C"),
        MULTIPLAYER("Multiplayer", "F"),
        ACCOUNTS("Accounts", "K"),
        MODS("Mods", "U"),
        OPTIONS("Options", "H"),
        QUIT("Quit", "L");

        final String label;
        final String icon;

        private Type(String label, String icon) {
            this.label = label;
            this.icon = icon;
        }
    }
}
