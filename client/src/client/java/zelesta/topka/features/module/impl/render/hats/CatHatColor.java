package zelesta.topka.features.module.impl.render.hats;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
enum CatHatColor {
    GINGER("Ginger", -2061778, -4693990, -876380, -9816),
    BLACK("Black", -13948111, -15592938, -3569005, -11184802),
    WHITE("White", -790294, -2961722, -543810, -1);

    final String label;
    final int fur;
    final int furDark;
    final int pink;
    final int tuft;

    private CatHatColor(String label, int fur, int furDark, int pink, int tuft) {
        this.label = label;
        this.fur = fur;
        this.furDark = furDark;
        this.pink = pink;
        this.tuft = tuft;
    }

    static CatHatColor byLabel(String text) {
        for (CatHatColor catHatColor : values()) {
            if (catHatColor.label.equals(text)) {
                return catHatColor;
            }
        }

        return GINGER;
    }
}
