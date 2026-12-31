package zelesta.topka.features.module.impl.utils.cave;

import java.util.HashMap;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class CavePalette {
    public static final String[] NAMES = new String[]{"Violet", "Aqua", "Ember", "Mint", "Rose", "Depth"};
    private static final int[][] GRADIENT_ENDS = new int[][]{
        {4926389, 14268671}, {1793960, 9434111}, {10365455, 16765066}, {2002795, 12910553}, {10103398, 16759000}
    };
    private static final int[] DEPTH_PALETTE = new int[]{
        16734798,
        16740188,
        16024174,
        14715532,
        13208496,
        11635664,
        10259686,
        9081072,
        8165618,
        7447536,
        6926316,
        6732774,
        6932190,
        7590102,
        8641231,
        10019787
    };
    private static final Map<String, int[]> CACHE = new HashMap<>();

    private CavePalette() {
    }

    static int[] of(String text) {
        return CACHE.computeIfAbsent(text, CavePalette::buildPalette);
    }

    private static int[] buildPalette(String text) {
        if (text.equals("Depth")) {
            return DEPTH_PALETTE;
        } else {
            int[] ints = GRADIENT_ENDS[0];

            for (int i = 0; i < GRADIENT_ENDS.length; i++) {
                if (NAMES[i].equals(text)) {
                    ints = GRADIENT_ENDS[i];
                }
            }

            int[] ints2 = new int[16];

            for (int j = 0; j < 16; j++) {
                float f = j / 15.0F;
                int i2 = 0;

                for (int b = 16; b >= 0; b -= 8) {
                    int i3 = ints[0] >> b & 0xFF;
                    int i4 = ints[1] >> b & 0xFF;
                    i2 |= Math.round(i3 + (i4 - i3) * f) << b;
                }

                ints2[j] = i2;
            }

            return ints2;
        }
    }
}
