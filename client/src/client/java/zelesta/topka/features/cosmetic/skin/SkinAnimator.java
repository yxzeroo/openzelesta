package zelesta.topka.features.cosmetic.skin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import zelesta.topka.features.cosmetic.model.GeoModel;

@Environment(EnvType.CLIENT)
public final class SkinAnimator {
    private static final float BLINK_INTERVAL_SECONDS = 4.5F;
    private static final float BLEND_SECONDS = 0.2F;
    private final float[] blinkValues = new float[3];
    private long lastFrameNanos;
    private float totalSeconds;
    private float stateSeconds;
    private float blinkSeconds;
    private float blend = 1.0F;
    private SkinState skinState;
    private SkinClips.Blink blink;
    private float previousStateSeconds;

    public void apply(GeoModel geoModel, SkinClips skinClips, AbstractClientPlayerEntity player) {
        float advanceClock = this.advanceClock();

        for (SkinClips.Blink blink : skinClips.ambient()) {
            blink.apply(geoModel, blink.time(this.totalSeconds), this.blinkValues, 1.0F);
        }

        SkinState skinState = player == null ? null : SkinState.of(player);
        if (skinState != this.skinState) {
            this.blink = this.skinState == null ? null : skinClips.forState(this.skinState);
            this.previousStateSeconds = this.stateSeconds;
            this.skinState = skinState;
            this.stateSeconds = 0.0F;
            this.blend = 0.0F;
        } else {
            this.stateSeconds += advanceClock;
        }

        this.blend = Math.min(1.0F, this.blend + advanceClock / BLEND_SECONDS);
        float f2 = this.blend * this.blend * (3.0F - 2.0F * this.blend);
        if (this.blink != null && f2 < 1.0F) {
            this.blink.apply(geoModel, this.blink.time(this.previousStateSeconds), this.blinkValues, 1.0F - f2);
        }

        SkinClips.Blink blink3 = skinState == null ? null : skinClips.forState(skinState);
        if (blink3 != null) {
            blink3.apply(geoModel, blink3.time(this.stateSeconds), this.blinkValues, f2);
        }

        SkinClips.Blink blink4 = skinClips.blink();
        if (blink4 != null) {
            this.blinkSeconds += advanceClock;
            if (this.blinkSeconds >= 4.5F + blink4.length) {
                this.blinkSeconds = 0.0F;
            }

            if (this.blinkSeconds >= 4.5F) {
                blink4.apply(geoModel, this.blinkSeconds - 4.5F, this.blinkValues, 1.0F);
            }
        }
    }

    private float advanceClock() {
        long nanoTime = System.nanoTime();
        if (this.lastFrameNanos == 0L) {
            this.lastFrameNanos = nanoTime;
            return 0.0F;
        } else {
            float f = Math.clamp((float)(nanoTime - this.lastFrameNanos) / 1.0E9F, 0.0F, 0.25F);
            this.lastFrameNanos = nanoTime;
            this.totalSeconds += f;
            return f;
        }
    }
}
