package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import zelesta.topka.features.module.impl.render.emotes.Emote;
import zelesta.topka.features.module.impl.render.emotes.EmoteState;

@Environment(EnvType.CLIENT)
@Mixin({PlayerEntityRenderState.class})
public class MixinPlayerEntityRenderState implements EmoteState {
    @Unique
    private Emote stampedEmote;
    @Unique
    private float stampedTime;
    @Unique
    private float stampedWeight;
    @Unique
    private boolean stampedPreview;

    @Override
    public Emote getStampedEmote() {
        return this.stampedEmote;
    }

    @Override
    public float getStampedTime() {
        return this.stampedTime;
    }

    @Override
    public float getStampedWeight() {
        return this.stampedWeight;
    }

    @Override
    public boolean isStampedPreview() {
        return this.stampedPreview;
    }

    @Override
    public void stampEmote(Emote stampedEmote, float stampedTime, float stampedWeight, boolean stampedPreview) {
        this.stampedEmote = stampedEmote;
        this.stampedTime = stampedTime;
        this.stampedWeight = stampedWeight;
        this.stampedPreview = stampedPreview;
    }
}
