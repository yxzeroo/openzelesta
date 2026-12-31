package zelesta.topka.features.module.impl.render.emotes;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public enum EmoteProp {
    NONE(0.0F),
    BROOM(0.0F),
    HOBBY_HORSE(0.0F),
    BEAR(7.0F),
    TNT(0.0F),
    CARPET(0.0F),
    GUITAR(0.0F),
    PIG(2.5F),
    CASH(0.0F),
    AK47(0.0F),
    MAYBACH(1.5F);

    private final float seat;

    private EmoteProp(float seat) {
        this.seat = seat;
    }

    public float getSeat() {
        return this.seat;
    }
}
