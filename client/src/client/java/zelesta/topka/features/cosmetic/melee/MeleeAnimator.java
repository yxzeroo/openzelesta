package zelesta.topka.features.cosmetic.melee;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.sound.SoundInstance;
import zelesta.topka.features.cosmetic.CosmeticSounds;

@Environment(EnvType.CLIENT)
final class MeleeAnimator {
    private final List<SoundInstance> activeSounds = new ArrayList<>(4);
    private MeleeKeyframes meleeKeyframes;
    private Type type = Type.ONCE_STOP;
    private float time;
    private int nextSoundIndex;
    private boolean finished = true;

    void play(MeleeKeyframes meleeKeyframes, Type type) {
        this.stopSounds();
        this.meleeKeyframes = meleeKeyframes;
        this.type = type;
        this.time = 0.0F;
        this.nextSoundIndex = 0;
        this.finished = meleeKeyframes == null;
    }

    void clear() {
        this.stopSounds();
        this.meleeKeyframes = null;
        this.type = Type.ONCE_STOP;
        this.time = 0.0F;
        this.nextSoundIndex = 0;
        this.finished = true;
    }

    private void stopSounds() {
        for (SoundInstance soundInstance : this.activeSounds) {
            CosmeticSounds.stop(soundInstance);
        }

        this.activeSounds.clear();
    }

    boolean isStopped() {
        return this.finished || this.meleeKeyframes == null;
    }

    boolean isActive() {
        return this.meleeKeyframes != null && !this.finished;
    }

    boolean isHolding() {
        return this.meleeKeyframes != null && this.type == Type.ONCE_HOLD && this.time >= this.meleeKeyframes.length;
    }

    void setProgress(float progress) {
        if (this.meleeKeyframes != null && this.meleeKeyframes.length > 0.0F) {
            this.time = Math.max(0.0F, Math.min(progress, 1.0F)) * this.meleeKeyframes.length;
        }
    }

    void advance(float f) {
        if (this.meleeKeyframes != null && !this.finished) {
            float length = this.meleeKeyframes.length;
            if (length <= 0.0F) {
                this.fireSounds(0.0F);
            } else {
                float time = this.time + f;
                if (time < length) {
                    this.time = time;
                    this.fireSounds(time);
                } else {
                    this.fireSounds(length);
                    switch (this.type) {
                        case LOOP:
                            this.time = time % length;
                            this.nextSoundIndex = 0;
                            this.fireSounds(this.time);
                            break;
                        case ONCE_STOP:
                            this.time = length;
                            this.finished = true;
                            break;
                        case ONCE_HOLD:
                            this.time = length;
                    }
                }
            }
        }
    }

    void evaluate(float[] floats) {
        if (this.meleeKeyframes != null) {
            this.meleeKeyframes.evaluate(this.time, floats);
        }
    }

    private void fireSounds(float f) {
        int soundCount = this.meleeKeyframes.soundCount();

        while (this.nextSoundIndex < soundCount && this.meleeKeyframes.soundTime(this.nextSoundIndex) <= f) {
            SoundInstance soundInstance = CosmeticSounds.play(this.meleeKeyframes.soundName(this.nextSoundIndex), 1.0F, 1.0F);
            this.nextSoundIndex++;
            if (soundInstance != null) {
                this.activeSounds.removeIf(sound -> !CosmeticSounds.isPlaying(sound));
                this.activeSounds.add(soundInstance);
            }
        }
    }

    @Environment(EnvType.CLIENT)
    static enum Type {
        LOOP,
        ONCE_STOP,
        ONCE_HOLD;
    }
}
