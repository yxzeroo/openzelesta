package zelesta.topka.features.module.impl.render.cars;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance.AttenuationType;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import zelesta.topka.features.module.impl.render.RealisticCars;

@Environment(EnvType.CLIENT)
public final class EngineSound {
    private static final List<CustomMovingSoundInstance> ONE_SHOT_SOUNDS = new ArrayList<>();
    private static CustomMovingSoundInstance customMovingSoundInstance;
    private static CustomMovingSoundInstance lowSound;
    private static CustomMovingSoundInstance highSound;
    private static ClientWorld clientWorld;
    private static String mountId = "";
    private static NamesHelper.Spec spec;
    private static float smoothedRpm;
    private static float smoothedThrottle;
    private static float lastStuntLevel;
    private static int popCooldown;
    private static int shiftTicks;
    private static int tickCount;
    private static int soundGeneration;
    private static int unusedResetCounter;
    private static int secondUnusedResetCounter;
    private static boolean active;
    private static boolean popArmed;

    private EngineSound() {
    }

    private static SoundEvent soundEvent(String text2) {
        return SoundEvent.of(GarageIds.id("mounts." + text2));
    }

    private static String engineSoundName(String text2) {
        return spec.engine() + "_" + text2;
    }

    public static void start(NamesHelper.Spec spec2) {
        stop();
        MinecraftClient client = MinecraftClient.getInstance();
        spec = spec2;
        if (canPlaySounds(client)) {
            clientWorld = client.world;
            active = true;
            mountId = spec2.id();
            playOneShot(soundEvent(engineSoundName("start")), spec2.x5() ? 0.89F : 1.0F, 0.95F);
        }
    }

    public static void tick(
        MinecraftClient client,
        boolean flag3,
        NamesHelper.Spec spec2,
        float f,
        float f2,
        float f3,
        int i,
        float f4,
        float lastStuntLevel2,
        float f6
    ) {
        if (flag3 && canPlaySounds(client)) {
            if (clientWorld != client.world || !mountId.equals(spec2.id())) {
                stop();
                clientWorld = client.world;
                mountId = spec2.id();
            }

            spec = spec2;
            active = true;
            tickCount++;
            if (popCooldown > 0) {
                popCooldown--;
            }

            if (shiftTicks > 0) {
                shiftTicks--;
            }

            smoothedRpm = smoothedRpm + (clampUnit(f) - smoothedRpm) * 0.27F;
            smoothedThrottle = smoothedThrottle + (clampUnit(f2) - smoothedThrottle) * 0.34F;
            float volume = RealisticCars.get().volume();
            float f7 = spec2.hasEngine() ? smoothstep((f3 - 0.38F) / 0.62F) : clampUnit(f3 * 1.35F);
            ONE_SHOT_SOUNDS.removeIf(sound -> {
                if (sound.isDone() || tickCount - sound.startTick > 10 && !client.getSoundManager().isPlaying(sound)) {
                    sound.finish(client);
                    return true;
                } else {
                    return false;
                }
            });
            if (!spec2.hasEngine()) {
                customMovingSoundInstance = ensureLoop(
                    client, customMovingSoundInstance, soundEvent(engineSoundName("roll"))
                );
                lowSound = ensureLoop(
                    client, lowSound, soundEvent(engineSoundName("pedal"))
                );
                float clampUnit2 = clampUnit(f4 / 5.6F);
                customMovingSoundInstance.target(clampUnit2 * 0.75F * volume * f7, 0.85F + clampUnit2 * 0.3F);
                lowSound.target((f2 > 0.1F ? clampUnit2 : 0.0F) * 0.65F * volume * f7, 0.8F + clampUnit2 * 0.5F);
            } else {
                customMovingSoundInstance = ensureLoop(
                    client, customMovingSoundInstance, soundEvent(engineSoundName("idle"))
                );
                lowSound = ensureLoop(
                    client, lowSound, soundEvent(engineSoundName("low"))
                );
                highSound = ensureLoop(
                    client, highSound, soundEvent(engineSoundName("high"))
                );
                float f9 = 0.42F + 0.58F * smoothedThrottle;
                float f10 = 1.0F - smoothstep(smoothedRpm / 0.34F);
                float f11 = smoothstep(smoothedRpm / 0.28F) * (1.0F - smoothstep((smoothedRpm - 0.52F) / 0.34F));
                float f12 = smoothstep((smoothedRpm - 0.46F) / 0.42F);
                float f13 = 0.82F + smoothedRpm * 1.1F;
                float f14 = 0.72F + smoothedRpm * 1.0F;
                float f15 = 0.68F + smoothedRpm * 0.62F;
                if (spec2.x5()) {
                    boolean cockpitActive = CompositeHelper.cockpitActive();
                    float f16 = Math.max(smoothedThrottle, lastStuntLevel2);
                    f10 = 1.0F - smoothstep((smoothedRpm - 0.1F) / 0.29F);
                    f11 = smoothstep((smoothedRpm - 0.08F) / 0.27F) * (1.0F - smoothstep((smoothedRpm - 0.58F) / 0.4F));
                    f12 = smoothstep((smoothedRpm - 0.48F) / 0.45F) * (cockpitActive ? 0.46F : 0.86F);
                    f13 = 0.78F + smoothedRpm * 0.98F;
                    f14 = 0.56F + smoothedRpm * 1.06F;
                    f15 = 0.54F + smoothedRpm * 0.69F;
                    f9 = (0.32F + f16 * 0.68F) * (cockpitActive ? 0.76F : 1.0F);
                    if (cockpitActive) {
                        f10 *= 0.72F;
                    }
                }

                customMovingSoundInstance.target(0.85F * f10 * volume * f7, f13);
                float f17 = shiftTicks > 4 ? 0.55F : 1.0F;
                lowSound.target(0.92F * f11 * f9 * volume * f7 * f17, f14);
                highSound.target(1.0F * f12 * f9 * volume * f7 * f17, f15);
                if ((f2 > 0.65F || lastStuntLevel2 > 0.6F) && smoothedRpm > 0.35F) {
                    popArmed = true;
                }

                if (popArmed && f2 < 0.28F && lastStuntLevel2 < 0.25F) {
                    if (smoothedRpm > 0.25F && popCooldown == 0) {
                        playOneShot(
                            soundEvent(engineSoundName("pop")), 0.93F + smoothedRpm * 0.13F, spec.x5() ? 0.16F : 0.46F + smoothedRpm * 0.16F
                        );
                        popCooldown = 18;
                    }

                    popArmed = false;
                }

                lastStuntLevel = lastStuntLevel2;
            }
        } else {
            stop();
        }
    }

    public static void shift() {
        if (active && shiftTicks <= 0 && spec != null && spec.hasEngine()) {
            shiftTicks = 8;
            playOneShot(soundEvent(engineSoundName("shift")), 0.98F + smoothedRpm * 0.06F, spec.x5() ? 0.42F : 0.85F);
        }
    }

    public static void stunt(NamesHelper.Spec spec) {
    }

    public static void horn() {
        if (spec == null) {
            spec = SpecHelper.spec();
        }

        if (active) {
            playOneShot(soundEvent(engineSoundName("horn")), 1.0F, 0.9F);
        }
    }

    public static void stop() {
        MinecraftClient client = MinecraftClient.getInstance();
        active = false;
        soundGeneration++;
        if (customMovingSoundInstance != null) {
            customMovingSoundInstance.finish(client);
        }

        if (lowSound != null) {
            lowSound.finish(client);
        }

        if (highSound != null) {
            highSound.finish(client);
        }

        for (CustomMovingSoundInstance customMovingSoundInstance4 : ONE_SHOT_SOUNDS) {
            customMovingSoundInstance4.finish(client);
        }

        ONE_SHOT_SOUNDS.clear();
        highSound = null;
        lowSound = null;
        customMovingSoundInstance = null;
        clientWorld = null;
        mountId = "";
        lastStuntLevel = 0.0F;
        smoothedThrottle = 0.0F;
        smoothedRpm = 0.0F;
        secondUnusedResetCounter = 0;
        unusedResetCounter = 0;
        tickCount = 0;
        shiftTicks = 0;
        popCooldown = 0;
        popArmed = false;
    }

    private static boolean canPlaySounds(MinecraftClient client) {
        return RealisticCars.get().isEnabled()
            && RealisticCars.get().sounds()
            && RealisticCars.get().volume() > 0.0
            && client.player != null
            && client.world != null
            && client.player.isAlive()
            && !client.isPaused()
            && client.currentScreen == null
            && client.getOverlay() == null
            && client.isWindowFocused()
            && client.options.getSoundVolume(SoundCategory.PLAYERS) > 0.0F;
    }

    private static CustomMovingSoundInstance ensureLoop(
        MinecraftClient client, CustomMovingSoundInstance sound, SoundEvent soundEvent
    ) {
        if (sound == null || sound.isDone() || tickCount - sound.startTick >= 25 && !client.getSoundManager().isPlaying(sound)) {
            if (sound != null) {
                sound.finish(client);
            }

            CustomMovingSoundInstance sound2 = new CustomMovingSoundInstance(soundEvent, true, 0.0F, 1.0F);
            client.getSoundManager().play(sound2);
            return sound2;
        } else {
            return sound;
        }
    }

    private static void playOneShot(SoundEvent soundEvent, float targetPitch, float f2) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (canPlaySounds(client) && active && clientWorld == client.world) {
            CustomMovingSoundInstance sound = new CustomMovingSoundInstance(
                soundEvent, false, f2 * RealisticCars.get().volume(), targetPitch
            );
            ONE_SHOT_SOUNDS.add(sound);
            client.getSoundManager().play(sound);
        }
    }

    private static float clampUnit(float f) {
        return Math.clamp(f, 0.0F, 1.0F);
    }

    private static float smoothstep(float clampUnit2) {
        clampUnit2 = clampUnit(clampUnit2);
        return clampUnit2 * clampUnit2 * (3.0F - 2.0F * clampUnit2);
    }

    @Environment(EnvType.CLIENT)
    private static final class CustomMovingSoundInstance extends MovingSoundInstance {
        private final ClientWorld clientWorld;
        private final boolean shouldAlwaysPlay;
        private final int startTick;
        private final int generation;
        private final float baseVolume;
        private float targetVolume;
        private float targetPitch;
        private int age;
        private int maxAge = 160;

        CustomMovingSoundInstance(SoundEvent soundEvent, boolean shouldAlwaysPlay, float targetVolume, float targetPitch) {
            super(soundEvent, SoundCategory.PLAYERS, Random.create());
            this.clientWorld = EngineSound.clientWorld;
            this.shouldAlwaysPlay = shouldAlwaysPlay;
            this.startTick = EngineSound.tickCount;
            this.generation = EngineSound.soundGeneration;
            float volume = RealisticCars.get().volume();
            this.baseVolume = volume > 0.0F ? targetVolume / volume : 0.0F;
            this.repeat = shouldAlwaysPlay;
            this.repeatDelay = 0;
            this.relative = false;
            this.attenuationType = AttenuationType.LINEAR;
            this.volume = this.targetVolume = targetVolume;
            this.pitch = this.targetPitch = targetPitch;
            this.followVehicle(MinecraftClient.getInstance());
        }

        void target(float f, float f2) {
            this.targetVolume = Math.max(0.0F, f);
            this.targetPitch = Math.clamp(f2, 0.5F, 2.0F);
        }

        @Override
        public boolean shouldAlwaysPlay() {
            return this.shouldAlwaysPlay;
        }

        @Override
        public boolean canPlay() {
            MinecraftClient client = MinecraftClient.getInstance();
            return !this.isDone()
                && EngineSound.active
                && this.generation == EngineSound.soundGeneration
                && this.clientWorld == client.world
                && EngineSound.canPlaySounds(client);
        }

        @Override
        public void tick() {
            MinecraftClient client = MinecraftClient.getInstance();
            this.age++;
            if (this.canPlay() && (this.shouldAlwaysPlay || this.age <= this.maxAge)) {
                if (!this.shouldAlwaysPlay) {
                    this.targetVolume = this.baseVolume * RealisticCars.get().volume();
                }

                this.volume = this.volume + (this.targetVolume - this.volume) * 0.28F;
                this.pitch = this.pitch + (this.targetPitch - this.pitch) * 0.34F;
                this.followVehicle(client);
            } else {
                this.finish(client);
            }
        }

        private void followVehicle(MinecraftClient client) {
            if (client.player != null) {
                Vec3d vec = SpecHelper.renderPosition(1.0F);
                double radians = Math.toRadians(SpecHelper.yaw(1.0F));
                double d = 0.9;
                this.x = vec.x + Math.sin(radians) * d;
                this.y = vec.y + 0.55;
                this.z = vec.z - Math.cos(radians) * d;
            }
        }

        void finish(MinecraftClient client) {
            this.setDone();
            client.getSoundManager().stop(this);
        }
    }
}
