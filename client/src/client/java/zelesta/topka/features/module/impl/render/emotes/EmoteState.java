package zelesta.topka.features.module.impl.render.emotes;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public interface EmoteState {
    Emote getStampedEmote();

    float getStampedTime();

    float getStampedWeight();

    boolean isStampedPreview();

    void stampEmote(Emote emoteKind, float f, float f2, boolean flag);
}
