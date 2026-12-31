package zelesta.topka.other.boot;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.SharedConstants;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screen.Overlay;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundInstance.AttenuationType;
import net.minecraft.client.sound.SoundSystem.PlayResult;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import zelesta.hud.Minee;
import zelesta.hud.sound.SoundLibrary;
import zelesta.topka.features.module.impl.utils.Panic;
import zelesta.topka.features.module.impl.utils.VoiceAssistant;
import zelesta.topka.other.config.ZelestaPaths;

@Environment(EnvType.CLIENT)
public final class BootState {
    private static final Path SETTINGS_PATH = ZelestaPaths.ROOT.resolve("intro.properties");
    private static final Identifier WELCOME_SOUND = Identifier.of("zelesta", "boot.welcome");
    private static final long SOUND_RETRY_MILLIS = 100L;
    private static Boolean booleanValue;
    private static volatile boolean greeted;
    private static volatile boolean farewellFinished;
    private static volatile boolean shouldSkipFarewell;
    private static boolean onboardingDone;
    private static boolean welcomePlayed;
    private static long nextSoundCheckMillis;

    private BootState() {
    }

    public static boolean introOn() {
        if (booleanValue == null) {
            booleanValue = readEnabled();
        }

        return booleanValue;
    }

    public static void setIntroOn(boolean introOn) {
        booleanValue = introOn;
        Properties properties = new Properties();
        properties.setProperty("enabled", Boolean.toString(introOn));

        try (OutputStream outputStream = Files.newOutputStream(SETTINGS_PATH)) {
            properties.store(outputStream, null);
        } catch (IOException exception) {
            Minee.LOGGER.warn("[zelesta] intro.properties not saved: {}", exception.toString());
        }
    }

    private static boolean readEnabled() {
        if (!Files.isRegularFile(SETTINGS_PATH)) {
            return true;
        } else {
            Properties properties = new Properties();

            try (InputStream inputStream = Files.newInputStream(SETTINGS_PATH)) {
                properties.load(inputStream);
            } catch (IOException exception) {
                Minee.LOGGER.warn("[zelesta] intro.properties unreadable: {}", exception.toString());
                return true;
            }

            return !"false".equals(properties.getProperty("enabled"));
        }
    }

    public static boolean greeted() {
        return greeted;
    }

    public static boolean waitingForOnboarding(MinecraftClient client) {
        return !onboardingDone
            && (
                client.options.onboardAccessibility
                    || SharedConstants.FORCE_ONBOARDING_SCREEN
                    || client.currentScreen instanceof AccessibilityOnboardingScreen
            );
    }

    public static boolean canBeginIntro(MinecraftClient client) {
        return !greeted && client.currentScreen != null && !waitingForOnboarding(client);
    }

    public static void finishOnboarding(MinecraftClient client) {
        onboardingDone = true;
        if (client.getOverlay() == null && canBeginIntro(client)) {
            client.setOverlay(beginIntro(client));
        }
    }

    public static Overlay beginIntro(MinecraftClient client) {
        greeted = true;
        return introOn() ? new BootOverlay(client) : null;
    }

    public static void playWelcome(MinecraftClient client) {
        if (!welcomePlayed && introOn() && !(client.options.getSoundVolumeOption(SoundCategory.MASTER).getValue() <= 0.0)) {
            long measuringTimeMs = Util.getMeasuringTimeMs();
            if (measuringTimeMs >= nextSoundCheckMillis && client.getSoundManager().get(WELCOME_SOUND) != null) {
                nextSoundCheckMillis = measuringTimeMs + SOUND_RETRY_MILLIS;
                PositionedSoundInstance sound = new PositionedSoundInstance(
                    WELCOME_SOUND,
                    SoundCategory.MASTER,
                    1.0F,
                    1.0F,
                    SoundInstance.createRandom(),
                    false,
                    0,
                    AttenuationType.NONE,
                    0.0,
                    0.0,
                    0.0,
                    true
                );
                if (client.getSoundManager().play(sound) != PlayResult.NOT_STARTED) {
                    WelcomeVoice.start(sound);
                    welcomePlayed = true;
                    Minee.LOGGER.debug("[zelesta] startup welcome queued");
                }
            }
        }
    }

    static void finishWelcome(MinecraftClient client) {
        if (!welcomePlayed && client.options.getSoundVolumeOption(SoundCategory.MASTER).getValue() > 0.0) {
            Minee.LOGGER.warn("[zelesta] startup welcome sound did not start");
        }

        Minee.LOGGER.debug("[zelesta] startup intro finished");
    }

    public static SoundInstance play(String text) {
        SoundInstance soundInstance = SoundLibrary.playResource(Identifier.of("zelesta", "sounds/voice/" + text + ".ogg"), VoiceAssistant.volume());
        WelcomeVoice.start(soundInstance);
        return soundInstance;
    }

    static SoundInstance playIntro(String text) {
        SoundInstance soundInstance = SoundLibrary.playResource(Identifier.of("zelesta", "sounds/voice/" + text + ".ogg"), 1.0F);
        WelcomeVoice.start(soundInstance);
        return soundInstance;
    }

    public static void skipFarewell() {
        shouldSkipFarewell = true;
    }

    public static boolean shouldSkipFarewell() {
        return shouldSkipFarewell;
    }

    public static void finishFarewell() {
        farewellFinished = true;
    }

    public static boolean holdsMusic(MinecraftClient client) {
        return !greeted || client.getOverlay() instanceof BootOverlay || client.getOverlay() instanceof FarewellOverlay;
    }

    public static boolean holdStop(MinecraftClient client) {
        if (!farewellFinished && !shouldSkipFarewell && greeted && !Panic.isPanicActive() && introOn()) {
            if (!(client.getOverlay() instanceof FarewellOverlay)) {
                client.setOverlay(new FarewellOverlay(client));
            }

            return true;
        } else {
            return false;
        }
    }
}
