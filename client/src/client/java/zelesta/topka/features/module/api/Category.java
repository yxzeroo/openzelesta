package zelesta.topka.features.module.api;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.other.utils.animation.satoshi.Animation;
import zelesta.topka.other.utils.animation.satoshi.EaseAnimation;

@Environment(EnvType.CLIENT)
@Getter
@RequiredArgsConstructor
public enum Category {
    COMBAT("Combat", "B"),
    MOVEMENT("Movement", "H"),
    PLAYER("Player", "N"),
    RENDER("Render", "Q"),
    OTHER("Misc", "L");

    private final String name;
    private final String icon;
    public Animation alphaS = new EaseAnimation(300, 1.0);
    public Animation alphaS2 = new EaseAnimation(300, 1.0);
    public zelesta.topka.other.utils.animation.Animation animation = new zelesta.topka.other.utils.animation.Animation();
}
