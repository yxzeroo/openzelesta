package zelesta.topka.other.manager;

import java.awt.Color;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.other.utils.animation.satoshi.Animation;
import zelesta.topka.other.utils.animation.satoshi.EaseAnimation;
import zelesta.topka.other.utils.colors.ColorUtil;

@Environment(EnvType.CLIENT)
public enum Theme {
    NIGHT(
        "Blue",
        new Color(9151231).getRGB(),
        new Color(-1726867157, true).getRGB(),
        ColorUtil.getColor(240),
        ColorUtil.getColor(160),
        ColorUtil.getColor(24, 24, 27),
        new Color(9151231).getRGB()
    ),
    AKAR(
        "Red",
        new Color(16747403).getRGB(),
        new Color(-1726280692, true).getRGB(),
        ColorUtil.getColor(240),
        ColorUtil.getColor(160),
        ColorUtil.getColor(24, 24, 27),
        new Color(16747403).getRGB()
    ),
    VIOLKA(
        "Violet",
        new Color(10521599).getRGB(),
        new Color(-1726672860, true).getRGB(),
        ColorUtil.getColor(240),
        ColorUtil.getColor(160),
        ColorUtil.getColor(24, 24, 27),
        new Color(10521599).getRGB()
    ),
    TOXIS(
        "Toxis",
        new Color(9961355).getRGB(),
        new Color(-1726996979, true).getRGB(),
        ColorUtil.getColor(240),
        ColorUtil.getColor(160),
        ColorUtil.getColor(24, 24, 27),
        new Color(12189579).getRGB()
    ),
    White(
        "White",
        new Color(14671839).getRGB(),
        new Color(-1728053248, true).getRGB(),
        ColorUtil.getColor(240),
        ColorUtil.getColor(160),
        ColorUtil.getColor(24, 24, 27),
        new Color(14671839).getRGB()
    ),
    RAINBOW(
        "Rainbow",
        new Color(151, 71, 255).getRGB(),
        new Color(-1726801621, true).getRGB(),
        ColorUtil.getColor(240),
        ColorUtil.getColor(160),
        ColorUtil.getColor(24, 24, 27),
        new Color(151, 71, 255).getRGB()
    ),
    Purple(
        "Purple",
        new Color(216, 68, 234).getRGB(),
        new Color(-1725690581, true).getRGB(),
        ColorUtil.getColor(240),
        ColorUtil.getColor(160),
        ColorUtil.getColor(24, 24, 27),
        new Color(216, 68, 234).getRGB()
    );

    private final String name;
    private final int clientColor;
    private final int rectColor;
    private final int textColor;
    private final int text_dark;
    private final int rect_two;
    private final int text_client_c;
    public Animation animation = new EaseAnimation(300, 1.0);

    private Theme(String name, int clientColor, int rectColor, int textColor, int text_dark, int rect_two, int text_client_c) {
        this.name = name;
        this.clientColor = clientColor;
        this.rectColor = rectColor;
        this.textColor = textColor;
        this.text_dark = text_dark;
        this.rect_two = rect_two;
        this.text_client_c = text_client_c;
    }

    public String getName() {
        return this.name;
    }

    public int getClient() {
        return this == RAINBOW ? ColorUtil.getGlobalRainbow(1.0F) : this.clientColor;
    }

    public int getRect() {
        return this == RAINBOW ? -1728053248 | ColorUtil.multDark(ColorUtil.getGlobalRainbow(1.0F), 0.18F) & 16777215 : this.rectColor;
    }

    public int getText() {
        return this.textColor;
    }

    public int getText_dark() {
        return this.text_dark;
    }

    public int getRect_two() {
        return this.rect_two;
    }

    public int getText_client_c() {
        return this.text_client_c;
    }
}
