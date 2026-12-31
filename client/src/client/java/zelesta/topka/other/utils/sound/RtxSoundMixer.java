package zelesta.topka.other.utils.sound;

import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.sound.Channel.SourceManager;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundSystem;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;
import org.lwjgl.openal.ALCapabilities;
import org.lwjgl.openal.EXTEfx;
import zelesta.topka.inject.SoundSourceAccessor;
import zelesta.topka.inject.SoundSystemAccessor;

@Environment(EnvType.CLIENT)
public final class RtxSoundMixer {
    private static final RtxSoundMixer instance = new RtxSoundMixer();
    private final Reverb reverb = new Reverb();
    private final LowPass lowPass = new LowPass();
    private float reverbDecayTime;
    private float reverbStrength;
    private float targetGain = 1.0F;
    private float targetGainHf = 1.0F;
    private int effectId = -1;
    private int effectSlotId = -1;
    private int lowPassFilterId = -1;
    private int bassFilterId = -1;
    private float bassBoostDb;
    private boolean initialized;
    private boolean efxSupported;
    private boolean active;
    private boolean directionalEnabled;
    private boolean pitchShiftEnabled;

    public static RtxSoundMixer getInstance() {
        return instance;
    }

    private RtxSoundMixer() {
    }

    public boolean isActive() {
        return this.active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public void setBassBoost(float bassBoost) {
        this.bassBoostDb = Math.max(0.0F, bassBoost);
    }

    public boolean isBassBoostActive() {
        return this.bassBoostDb > 0.0F;
    }

    private float bassBoostGainHf() {
        return MathHelper.clamp((float)Math.pow(10.0, -this.bassBoostDb / 20.0F), 0.125F, 1.0F);
    }

    public void update(float[] floats, boolean flag5, boolean flag6, boolean pitchShiftEnabled) {
        float f = flag5 ? 0.75F : 1.0F;
        this.reverbDecayTime = floats[0] * f;
        this.reverbStrength = floats[1] * (flag5 ? 0.4F : 0.8F);
        this.targetGain = floats[2];
        this.targetGainHf = floats[3];
        float decayTime = this.reverbDecayTime;
        float f2 = decayTime + this.reverbStrength * 8.000011F;
        this.reverb.decayTime = decayTime;
        this.reverb.reflectionsGain = f2 * (0.05F + 0.05F * decayTime);
        this.reverb.reflectionsDelay = 0.125F * decayTime;
        this.reverb.lateReverbGain = f2 * (1.26F + 0.2F * decayTime);
        this.reverb.lateReverbDelay = 0.01F * decayTime;
        this.reverb.clampParameters();
        this.lowPass.gain = lerp(this.lowPass.gain, this.targetGain, this.lowPass.gainHF > this.targetGainHf ? 0.05F : 0.1F);
        this.lowPass.gainHF = lerp(this.lowPass.gainHF, this.targetGainHf, this.lowPass.gainHF > this.targetGainHf ? 0.3F : 0.12F);
        this.lowPass.clampParameters();
        if (flag6 && MinecraftClient.getInstance().player != null) {
            this.directionalEnabled = true;
        } else {
            this.directionalEnabled = false;
        }

        this.pitchShiftEnabled = pitchShiftEnabled;
    }

    public void injectToSource(SoundInstance soundInstance, int i) {
        boolean bassBoostActive = this.isBassBoostActive();
        if (i > 0 && (this.active || bassBoostActive)) {
            if (!this.initialized) {
                this.initEfx();
                this.initialized = true;
            }

            if (this.efxSupported) {
                try {
                    if (bassBoostActive && this.bassFilterId != -1) {
                        EXTEfx.alFilterf(this.bassFilterId, 1, 1.0F);
                        EXTEfx.alFilterf(this.bassFilterId, 2, this.bassBoostGainHf());
                        AL10.alSourcei(i, 131077, this.bassFilterId);
                    } else if (this.active && this.lowPassFilterId != -1) {
                        this.applyLowPassParameters();
                        AL10.alSourcei(i, 131077, this.lowPassFilterId);
                    }

                    if (!this.active) {
                        return;
                    }

                    if (this.effectId != -1 && this.effectSlotId != -1) {
                        this.applyReverbParameters();
                        EXTEfx.alAuxiliaryEffectSloti(this.effectSlotId, 1, this.effectId);
                        if (AL10.alGetError() == 0) {
                            AL11.alSource3i(i, 131078, this.effectSlotId, 0, 0);
                        }
                    }

                    if (this.directionalEnabled && soundInstance != null && !soundInstance.isRelative()) {
                        this.applyDirectionalGain(soundInstance, i);
                    }

                    if (this.pitchShiftEnabled && soundInstance != null) {
                        float f = MathHelper.clamp(1.0F + this.reverbDecayTime * 0.05F, 0.95F, 1.05F);
                        AL10.alSourcef(i, 4099, soundInstance.getPitch() * f);
                    }
                } catch (Exception ignored) {
                }
            }
        }
    }

    private void applyReverbParameters() {
        EXTEfx.alEffectf(this.effectId, 1, this.reverb.density);
        EXTEfx.alEffectf(this.effectId, 2, this.reverb.diffusion);
        EXTEfx.alEffectf(this.effectId, 3, this.reverb.gain);
        EXTEfx.alEffectf(this.effectId, 4, this.reverb.gainHF);
        EXTEfx.alEffectf(this.effectId, 5, this.reverb.decayTime);
        EXTEfx.alEffectf(this.effectId, 6, this.reverb.decayHFRatio);
        EXTEfx.alEffectf(this.effectId, 7, this.reverb.reflectionsGain);
        EXTEfx.alEffectf(this.effectId, 8, this.reverb.reflectionsDelay);
        EXTEfx.alEffectf(this.effectId, 9, this.reverb.lateReverbGain);
        EXTEfx.alEffectf(this.effectId, 10, this.reverb.lateReverbDelay);
        EXTEfx.alEffectf(this.effectId, 11, this.reverb.airAbsorptionGainHF);
        EXTEfx.alEffectf(this.effectId, 12, this.reverb.roomRolloffFactor);
    }

    private void applyLowPassParameters() {
        EXTEfx.alFilterf(this.lowPassFilterId, 1, this.lowPass.gain);
        EXTEfx.alFilterf(this.lowPassFilterId, 2, this.lowPass.gainHF);
    }

    private void applyDirectionalGain(SoundInstance soundInstance, int i) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (player != null) {
            double x = soundInstance.getX() - player.getX();
            double d = soundInstance.getY() - player.getY();
            double y = soundInstance.getZ() - player.getZ();
            float f = (float)(MathHelper.atan2(y, x) * (180.0 / Math.PI)) - 90.0F;
            float f2 = Math.abs(player.getYaw() - f) % 360.0F;
            float f3 = f2 > 180.0F ? 360.0F - f2 : f2;
            float value = 1.0F - f3 / 180.0F * 0.3F;
            value = MathHelper.clamp(value, 0.7F, 1.0F);
            AL10.alSourcef(i, 4106, soundInstance.getVolume() * value);
        }
    }

    public static float[] scanEnclosure(boolean flag5) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        World world = client.world;
        if (player != null && world != null) {
            BlockPos blockPos = player.getBlockPos();
            int i = flag5 ? 3 : 5;
            int i2 = flag5 ? 2 : 3;
            int i3 = 0;
            int i4 = 0;

            for (int j = -i; j <= i; j++) {
                for (int k = -i2; k <= i2; k++) {
                    for (int l = -i; l <= i; l++) {
                        i4++;
                        if (!world.getBlockState(blockPos.add(j, k, l)).isReplaceable()) {
                            i3++;
                        }
                    }
                }
            }

            float f = i4 > 0 ? (float)i3 / i4 : 0.0F;
            float f2 = MathHelper.clamp(f * 2.0F, 0.0F, 1.5F);
            float f3 = MathHelper.clamp(f * 1.5F, 0.0F, 1.0F);
            float f4 = MathHelper.clamp(1.0F - f * 0.3F, 0.5F, 1.0F);
            float f5 = MathHelper.clamp(1.0F - f * 0.5F, 0.3F, 1.0F);
            if (player.isSubmergedInWater()) {
                f2 *= 0.3F;
                f3 *= 0.5F;
                f4 *= 0.6F;
                f5 *= 0.4F;
            }

            if (player.isInLava()) {
                f2 *= 0.2F;
                f3 *= 0.3F;
                f4 *= 0.5F;
                f5 *= 0.3F;
            }

            return new float[]{f2, f3, f4, f5};
        } else {
            return new float[]{0.0F, 0.0F, 1.0F, 1.0F};
        }
    }

    public void injectAllSources(SoundSystem soundSystem) {
        if ((this.active || this.isBassBoostActive()) && this.efxSupported && soundSystem != null) {
            Map<SoundInstance, SourceManager> sources = ((SoundSystemAccessor)soundSystem).getSources();
            if (sources != null && !sources.isEmpty()) {
                for (SourceManager sourceManager : sources.values()) {
                    try {
                        sourceManager.run(source -> this.injectToSource(null, ((SoundSourceAccessor)source).getPointer()));
                    } catch (Exception ignored) {
                    }
                }
            }
        }
    }

    private void initEfx() {
        try {
            ALCapabilities capabilities = AL.getCapabilities();
            if (capabilities == null || !capabilities.ALC_EXT_EFX) {
                this.efxSupported = false;
                return;
            }

            this.efxSupported = true;
            this.effectId = EXTEfx.alGenEffects();
            if (AL10.alGetError() != 0) {
                this.efxSupported = false;
                return;
            }

            EXTEfx.alEffecti(this.effectId, 32769, 1);
            this.effectSlotId = EXTEfx.alGenAuxiliaryEffectSlots();
            if (AL10.alGetError() != 0) {
                this.efxSupported = false;
                return;
            }

            this.lowPassFilterId = EXTEfx.alGenFilters();
            if (AL10.alGetError() != 0) {
                this.efxSupported = false;
                return;
            }

            EXTEfx.alFilteri(this.lowPassFilterId, 32769, 1);
            this.bassFilterId = EXTEfx.alGenFilters();
            if (AL10.alGetError() != 0) {
                this.efxSupported = false;
                return;
            }

            EXTEfx.alFilteri(this.bassFilterId, 32769, 1);
        } catch (Exception exception) {
            this.efxSupported = false;
        }
    }

    public void cleanup() {
        try {
            if (this.effectId != -1) {
                EXTEfx.alDeleteEffects(this.effectId);
                this.effectId = -1;
            }

            if (this.effectSlotId != -1) {
                EXTEfx.alDeleteAuxiliaryEffectSlots(this.effectSlotId);
                this.effectSlotId = -1;
            }

            if (this.lowPassFilterId != -1) {
                EXTEfx.alDeleteFilters(this.lowPassFilterId);
                this.lowPassFilterId = -1;
            }

            if (this.bassFilterId != -1) {
                EXTEfx.alDeleteFilters(this.bassFilterId);
                this.bassFilterId = -1;
            }
        } catch (Exception ignored) {
        }

        this.initialized = false;
    }

    private static float lerp(float f, float f2, float f3) {
        return f + (f2 - f) * f3;
    }

    @Environment(EnvType.CLIENT)
    private static final class Reverb {
        float density = 1.0F;
        float diffusion = 1.0F;
        float gain = 0.32F;
        float gainHF = 0.89F;
        float decayTime = 1.49F;
        float decayHFRatio = 0.83F;
        float reflectionsGain = 0.05F;
        float reflectionsDelay = 0.007F;
        float lateReverbGain = 1.26F;
        float lateReverbDelay = 0.011F;
        float airAbsorptionGainHF = 0.994F;
        float roomRolloffFactor = 0.0F;

        void clampParameters() {
            this.density = MathHelper.clamp(this.density, 0.0F, 1.0F);
            this.diffusion = MathHelper.clamp(this.diffusion, 0.0F, 1.0F);
            this.gain = MathHelper.clamp(this.gain, 0.0F, 1.0F);
            this.gainHF = MathHelper.clamp(this.gainHF, 0.0F, 1.0F);
            this.decayTime = MathHelper.clamp(this.decayTime, 0.1F, 20.0F);
            this.decayHFRatio = MathHelper.clamp(this.decayHFRatio, 0.1F, 2.0F);
            this.reflectionsGain = MathHelper.clamp(this.reflectionsGain, 0.0F, 3.16F);
            this.reflectionsDelay = MathHelper.clamp(this.reflectionsDelay, 0.0F, 0.3F);
            this.lateReverbGain = MathHelper.clamp(this.lateReverbGain, 0.0F, 10.0F);
            this.lateReverbDelay = MathHelper.clamp(this.lateReverbDelay, 0.0F, 0.1F);
            this.airAbsorptionGainHF = MathHelper.clamp(this.airAbsorptionGainHF, 0.892F, 1.0F);
            this.roomRolloffFactor = Math.max(0.0F, this.roomRolloffFactor);
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class LowPass {
        float gain = 1.0F;
        float gainHF = 1.0F;

        void clampParameters() {
            this.gain = MathHelper.clamp(this.gain, 0.0F, 1.0F);
            this.gainHF = MathHelper.clamp(this.gainHF, 0.0F, 1.0F);
        }
    }
}
