package zelesta.topka.other.theme;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.other.manager.Theme;
import zelesta.topka.other.utils.colors.ColorUtil;

@Environment(EnvType.CLIENT)
public final class ThemeShading {
    public static final int DEFAULT_COLOR1 = -2985473;
    public static final int DEFAULT_COLOR2 = -9321217;
    public static final int START_COLOR1 = -4806145;
    public static final int START_COLOR2 = -5197648;
    private static Mode mode = Mode.ONE_COLOR;
    private static int color1 = START_COLOR1;
    private static int color2 = START_COLOR2;
    private static float speed = 1.0F;
    private static Flow flow = Flow.SHIFTING;

    private ThemeShading() {
    }

    public static Mode getMode() {
        return mode;
    }

    public static void setMode(Mode mode2) {
        if (mode2 != null) {
            mode = mode2;
        }
    }

    public static Flow getFlow() {
        return flow;
    }

    public static void setFlow(Flow flow2) {
        if (flow2 != null) {
            flow = flow2;
        }
    }

    public static boolean staticGradient() {
        return mode == Mode.TWO_COLORS && flow == Flow.STATIC;
    }

    public static int getColor1() {
        return color1;
    }

    public static void setColor1(int color) {
        color1 = color;
    }

    public static int getColor2() {
        return color2;
    }

    public static void setColor2(int color) {
        color2 = color;
    }

    public static float getSpeed() {
        return speed;
    }

    public static void setSpeed(float speed2) {
        speed = Math.max(0.2F, Math.min(speed2, 3.0F));
    }

    public static int primary() {
        return mode == Mode.RAINBOW ? accentAt(0L) : color1;
    }

    public static int secondary() {
        return switch (mode) {
            case ONE_COLOR -> color1;
            case TWO_COLORS -> color2;
            case RAINBOW -> accentAt(1500L);
        };
    }

    public static int currentAccent() {
        return accentAt(0L);
    }

    public static int accentAt(long l) {
        return colorAt(l, flow);
    }

    public static int visualAccentAt(long l) {
        return colorAt(l, Flow.SHIFTING);
    }

    private static int colorAt(long l, Flow flow) {
        if (mode == Mode.RAINBOW) {
            return ColorUtil.getGlobalRainbow(1.0F, l);
        } else if (mode == Mode.TWO_COLORS) {
            int i = (int)(18.0F / speed);
            int i2 = (int)(l / Math.max(1, i));
            if (flow == Flow.STATIC) {
                int i3 = Math.floorMod(i2, 360);
                i3 = (i3 >= 180 ? 360 - i3 : i3) * 2;
                return ColorUtil.interpolateColor(color1, color2, i3 / 360.0F, false);
            } else {
                return ColorUtil.interpolateColorsBackAndForth(i, i2, color1, color2, false);
            }
        } else {
            return color1;
        }
    }

    public static void applyPreset(Theme theme) {
        if (theme != null) {
            if (theme == Theme.RAINBOW) {
                mode = Mode.RAINBOW;
            } else {
                mode = Mode.ONE_COLOR;
                color1 = theme.getClient();
                switch (theme) {
                    case NIGHT:
                        color2 = -6255617;
                        break;
                    case AKAR:
                        color2 = -43691;
                        break;
                    case VIOLKA:
                        color2 = -2603798;
                        break;
                    case TOXIS:
                        color2 = -11141237;
                        break;
                    case Purple:
                        color2 = -6273814;
                        break;
                    case White:
                        color2 = START_COLOR2;
                }
            }
        }
    }

    public static JsonObject toJson() {
        JsonObject json = new JsonObject();
        json.addProperty("Mode", mode.display);
        json.addProperty("Color 1", ColorUtil.hex(color1));
        json.addProperty("Color 2", ColorUtil.hex(color2));
        json.addProperty("Speed", speed);
        json.addProperty("Flow", flow.display);
        return json;
    }

    public static void fromJson(JsonObject json) {
        if (json != null) {
            JsonElement jsonElement = firstPresent(json, "Mode", "mode");
            if (jsonElement != null) {
                setMode(Mode.parse(jsonElement.getAsString()));
            }

            JsonElement jsonElement2 = firstPresent(json, "Color 1", "color1");
            if (jsonElement2 != null) {
                color1 = ColorUtil.parseColor(jsonElement2);
            }

            JsonElement jsonElement3 = firstPresent(json, "Color 2", "color2");
            if (jsonElement3 != null) {
                color2 = ColorUtil.parseColor(jsonElement3);
            }

            JsonElement jsonElement4 = firstPresent(json, "Speed", "speed");
            if (jsonElement4 != null) {
                setSpeed(jsonElement4.getAsFloat());
            }

            JsonElement jsonElement5 = firstPresent(json, "Flow", "flow");
            if (jsonElement5 != null) {
                setFlow(Flow.parse(jsonElement5.getAsString()));
            }
        }
    }

    private static JsonElement firstPresent(JsonObject json, String text, String text2) {
        if (json.has(text)) {
            return json.get(text);
        } else {
            return json.has(text2) ? json.get(text2) : null;
        }
    }

    @Environment(EnvType.CLIENT)
    public static enum Flow {
        SHIFTING("Shifting"),
        STATIC("Static");

        public final String display;

        private Flow(String display) {
            this.display = display;
        }

        public static Flow parse(String text) {
            if (text == null) {
                return null;
            } else {
                String text2 = text.trim();

                for (Flow flow : values()) {
                    if (flow.name().equalsIgnoreCase(text2) || flow.display.equalsIgnoreCase(text2)) {
                        return flow;
                    }
                }

                return null;
            }
        }
    }

    @Environment(EnvType.CLIENT)
    public static enum Mode {
        ONE_COLOR("1 Color"),
        TWO_COLORS("2 Colors"),
        RAINBOW("Rainbow");

        public final String display;

        private Mode(String display) {
            this.display = display;
        }

        public static Mode parse(String text) {
            if (text == null) {
                return null;
            } else {
                String text2 = text.trim();

                for (Mode mode : values()) {
                    if (mode.name().equalsIgnoreCase(text2) || mode.display.equalsIgnoreCase(text2)) {
                        return mode;
                    }
                }

                return !text2.equalsIgnoreCase("THREE_COLORS")
                        && !text2.equalsIgnoreCase("FOUR_COLORS")
                        && !text2.equalsIgnoreCase("3 Colors")
                        && !text2.equalsIgnoreCase("4 Colors")
                    ? null
                    : TWO_COLORS;
            }
        }
    }
}
