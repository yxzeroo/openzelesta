package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.textures.FilterMode;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Identifier;
import zelesta.engine.Client;
import zelesta.topka.other.utils.logo.Logos;
import zelesta.topka.other.utils.render.font.FontRenderer;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public final class IconGlyphs {
    public static final String SWORDS = "A";
    public static final String FOOTPRINTS = "B";
    public static final String USER = "C";
    public static final String EYE = "D";
    public static final String GRID = "E";
    public static final String USERS = "F";
    public static final String SPARKLES = "G";
    public static final String SETTINGS = "H";
    public static final String SEARCH = "I";
    public static final String CLOSE = "J";
    public static final String ACCOUNT = "K";
    public static final String POWER = "L";
    public static final String SERVER = "M";
    public static final String EARTH = "N";
    public static final String MONITOR = "O";
    public static final String KEYBOARD = "P";
    public static final String VOLUME = "Q";
    public static final String CHAT = "R";
    public static final String SHIRT = "S";
    public static final String LANGUAGES = "T";
    public static final String PACKAGE = "U";
    public static final String ACCESSIBILITY = "V";
    public static final String GLOBE = "W";
    public static final String CHART = "X";
    public static final String TARGET = "#3";
    public static final String WORLD = "#4";
    public static final String FOLDER = "#5";
    public static final String SLIDERS = "#6";
    public static final String PALETTE = "#7";
    public static final String EFFECTS = "#8";
    public static final String VIEW = "#9";
    public static final String CLOUD = "#10";
    public static final String PASTE = "#11";
    public static final String SUN = "#12";
    public static final String MAP_PIN = "#13";
    public static final String BOX = "#14";
    public static final String LAYERS = "#15";
    public static final String PANELS = "#16";
    public static final String ORBIT = "#17";
    public static final String SHIELD = "#18";
    public static final String GEM = "#19";
    public static final String CROSSHAIR = "#20";
    public static final String WIND = "#21";
    public static final String ZAP = "#22";
    public static final String MOUNTAIN = "#23";
    public static final String BACKPACK = "#24";
    public static final String BLOCKS = "#25";
    public static final String LOG_OUT = "#26";
    public static final String MOUSE = "#27";
    public static final String WAND = "#28";
    public static final String PICKAXE = "#29";
    public static final String MESSAGE = "#30";
    public static final String PLUS = "#31";
    public static final String MINUS = "#32";
    public static final String CHEVRON_DOWN = "#33";
    public static final String TRASH = "#34";
    public static final String SAVE = "#35";
    public static final String PENCIL = "#36";
    public static final String TYPE = "#37";
    public static final String X = "#38";
    public static final String STAR = "#39";
    public static final String FOLDER_OPEN = "#40";
    public static final String USER_ROUND = "#41";
    public static final String CROWN = "#42";
    public static final String SLIDERS_H = "#43";
    public static final String CHEVRON_RIGHT = "#44";
    public static final String CLOCK = "#45";
    public static final String HARD_DRIVE = "#46";
    public static final String FLAG = "#47";
    public static final String SWORD = "#48";
    public static final String RAINBOW = "#49";
    public static final String LOCK = "#50";
    public static final String SWATCH_BOOK = "#51";
    public static final String CIRCLE_CHECK = "#52";
    public static final String NAVIGATION = "#53";
    public static final String SHIELD_HALF = "#54";
    public static final String TAG = "#55";
    public static final String COPY = "#1";

    private IconGlyphs() {
    }

    public static void draw(String text, float f, float f2, float f3, int i) {
        char c = text.charAt(0);
        if (c == '#') {
            drawCell(Integer.parseInt(text, 1, text.length(), 10), f, f2, f3, i);
        } else {
            Fonts.lucide.drawCentered(text, f, f2 - Fonts.lucide.getInkCenterY(text, f3), f3, i);
        }
    }

    public static void drawGradient(String text, float f, float f2, float f3, int i, int gradientEnd) {
        if (i != gradientEnd && text.charAt(0) != '#') {
            FontRenderer fontRenderer = Client.get().render2D().getFontRenderer();
            fontRenderer.setGradientEnd(gradientEnd);
            draw(text, f, f2, f3, i);
            fontRenderer.setGradientEnd(0);
        } else {
            draw(text, f, f2, f3, i);
        }
    }

    public static void checkmark(float f, float f2, float f3, int i) {
        drawCell(0, f, f2, f3, i);
    }

    public static void chevron(float f, float f2, float f3, float f4, int i) {
        float f5 = f3 * 0.33F;
        float f6 = f3 * 0.14F * f4;
        float f7 = 0.075F * f3;
        dottedLine(f - f5, f2 - f6, f, f2 + f6, f7, i);
        dottedLine(f, f2 + f6, f + f5, f2 - f6, f7, i);
    }

    public static void copy(float f, float f2, float f3, int i) {
        drawCell(1, f, f2, f3, i);
    }

    public static void reset(float f, float f2, float f3, int i) {
        drawCell(2, f, f2, f3, i);
    }

    private static void drawCell(int i, float f, float f2, float f3, int i2) {
        Identifier icons = Logos.icons();
        Logos.IconCell data = Logos.iconCell(i);
        Draw2D.texture(
            icons,
            data.left(f, f3),
            data.top(f2, f3),
            f3,
            f3,
            data.u0(),
            data.v0(),
            data.u1(),
            data.v1(),
            i2,
            1.0F,
            0.0F,
            FilterMode.LINEAR,
            true
        );
    }

    private static void dottedLine(float f, float f2, float f3, float f4, float f5, int i) {
        for (int j = 0; j <= 6; j++) {
            float f6 = j / 6.0F;
            Draw2D.circle(f + (f3 - f) * f6, f2 + (f4 - f2) * f6, f5, i);
        }
    }
}
