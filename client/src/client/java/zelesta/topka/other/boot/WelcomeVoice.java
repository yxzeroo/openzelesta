package zelesta.topka.other.boot;

import java.util.IdentityHashMap;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import zelesta.topka.features.module.impl.utils.VoiceAssistant;
import zelesta.topka.inject.SoundManagerAccessor;

@Environment(EnvType.CLIENT)
public final class WelcomeVoice {
    private static final float DUCKED_VOLUME = 0.3F;
    private static final float DEATH_SOUND_SCALE = 0.5F;
    private static final float DUCK_STEP = 0.35F;
    private static final float RECOVER_STEP = 0.08F;
    private static final int START_GRACE_TICKS = 10;
    private static final Map<SoundInstance, Integer> VOICES = new IdentityHashMap<>();
    private static float duckFactor = 1.0F;
    private static boolean duckingBypassed;

    private WelcomeVoice() {
    }

    public static void start(SoundInstance soundInstance) {
        if (soundInstance != null) {
            VOICES.put(soundInstance, START_GRACE_TICKS);
        }
    }

    public static void tick(MinecraftClient client) {
        VOICES.replaceAll((soundInstance, i) -> i - 1);
        VOICES.entrySet().removeIf(entry -> entry.getValue() <= 0 && !client.getSoundManager().isPlaying(entry.getKey()));
        float f = VOICES.isEmpty() ? 1.0F : DUCKED_VOLUME;
        if (duckFactor != f) {
            duckFactor = f < duckFactor ? Math.max(f, duckFactor - DUCK_STEP) : Math.min(f, duckFactor + RECOVER_STEP);
            ((SoundManagerAccessor)client.getSoundManager()).getSoundSystem().refreshSoundVolumes(SoundCategory.MASTER);
        }
    }

    public static boolean speaking() {
        return !VOICES.isEmpty();
    }

    public static void enter() {
        duckingBypassed = true;
    }

    public static void exit() {
        duckingBypassed = false;
    }

    public static float scale(SoundInstance soundInstance, float f) {
        if (VOICES.containsKey(soundInstance)) {
            return f;
        } else {
            float f2 = f * duckFactor;
            if (VoiceAssistant.isOn() && soundInstance.getId().getPath().endsWith(".death")) {
                f2 *= DEATH_SOUND_SCALE;
            }

            return f2;
        }
    }

    public static float scale(float f) {
        return duckingBypassed ? f : f * duckFactor;
    }
}
