package zelesta.topka.other.screen;

import java.util.List;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screen.option.ChatOptionsScreen;
import net.minecraft.client.gui.screen.option.ControlsOptionsScreen;
import net.minecraft.client.gui.screen.option.LanguageOptionsScreen;
import net.minecraft.client.gui.screen.option.OnlineOptionsScreen;
import net.minecraft.client.gui.screen.option.SkinOptionsScreen;
import net.minecraft.client.gui.screen.option.SoundOptionsScreen;
import net.minecraft.client.gui.screen.option.TelemetryInfoScreen;
import net.minecraft.client.gui.screen.pack.PackScreen;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.IconGlyphs;

@Environment(EnvType.CLIENT)
final class OptionsPage extends MenuPage {
    private static final float SLIDER_HEIGHT = 44.0F;
    private static final float HOVER_RATE = 18.0F;
    private static final float CARD_GAP = 8.0F;
    private static final float SECTION_GAP = 22.0F;
    private static final float MAX_LINK_HEIGHT = 58.0F;
    private static final float MIN_LINK_HEIGHT = 36.0F;
    private static final float THREE_COLUMN_WIDTH = 520.0F;
    private static final float TWO_COLUMN_WIDTH = 340.0F;
    private static final float CARD_RADIUS = 12.0F;
    private static final float MAX_ICON_SIZE = 28.0F;
    private final List<SliderOption> sliders = List.of(
        new SliderOption(
            "Field of view",
            30.0,
            110.0,
            () -> this.client.options.getFov().getValue().intValue(),
            d -> this.client.options.getFov().setValue((int)Math.round(d)),
            d2 -> d2 == 70.0 ? "Normal" : (d2 == 110.0 ? "Quake Pro" : String.valueOf((int)d2))
        ),
        new SliderOption(
            "Brightness",
            0.0,
            1.0,
            () -> this.client.options.getGamma().getValue(),
            value -> this.client.options.getGamma().setValue(value),
            d3 -> d3 <= 0.0 ? "Moody" : (d3 >= 1.0 ? "Bright" : percent(d3))
        ),
        this.volume("Master volume", SoundCategory.MASTER),
        this.volume("Music", SoundCategory.MUSIC)
    );
    private final List<Line> links = List.of(
        new Line("Video", "Graphics, distance, frame rate", "O", this::videoOptionsScreen),
        new Line("Controls", "Key binds and mouse", "P", () -> new ControlsOptionsScreen(this.menu, this.client.options)),
        new Line("Music & sounds", "Volume per category", "Q", () -> new SoundOptionsScreen(this.menu, this.client.options)),
        new Line("Chat", "Visibility, size and links", "R", () -> new ChatOptionsScreen(this.menu, this.client.options)),
        new Line("Skin", "Visible skin layers", "S", () -> new SkinOptionsScreen(this.menu, this.client.options)),
        new Line(
            "Language",
            "Game language",
            "T",
            () -> new LanguageOptionsScreen(this.menu, this.client.options, this.client.getLanguageManager())
        ),
        new Line("Resource packs", "Textures, sounds, models", "U", this::packScreen),
        new Line(
            "Accessibility", "Narrator, contrast, motion", "V", () -> new AccessibilityOptionsScreen(this.menu, this.client.options)
        ),
        new Line("Online", "Realms and server options", "W", () -> new OnlineOptionsScreen(this.menu, this.client.options)),
        new Line("Telemetry", "What data is sent", "X", () -> new TelemetryInfoScreen(this.menu, this.client.options))
    );
    private int draggedSlider = -1;
    private float dragProgress;
    private final float[] sliderPositions = new float[this.sliders.size()];
    private final float[] sliderHoverProgresses = new float[this.sliders.size()];
    private final float[] linkHoverProgresses = new float[this.links.size()];

    OptionsPage(MainMenuScreen mainMenu) {
        super(mainMenu, "Options");
    }

    private static String percent(double d) {
        return Math.round(d * 100.0) + "%";
    }

    private SliderOption volume(String label, SoundCategory category) {
        return new SliderOption(
            label,
            0.0,
            1.0,
            () -> this.client.options.getSoundVolumeOption(category).getValue(),
            value -> this.client.options.getSoundVolumeOption(category).setValue(value),
            d -> d <= 0.0 ? "Off" : percent(d)
        );
    }

    @Override
    String subtitle() {
        return "Quick tweaks and every game setting";
    }

    private Screen videoOptionsScreen() {
        return (Screen)(FabricLoader.getInstance().isModLoaded("sodium")
            ? new SodiumOptionsScreen(this.menu)
            : new net.minecraft.client.gui.screen.option.VideoOptionsScreen(this.menu, this.client, this.client.options));
    }

    private Screen packScreen() {
        return new PackScreen(this.client.getResourcePackManager(), resourcePackManager -> {
            this.client.options.refreshResourcePacks(resourcePackManager);
            this.client.setScreen(this.menu);
        }, this.client.getResourcePackDir(), Text.translatable("resourcePack.title"));
    }

    private static int sliderColumns(MainMenuScreen.Area area) {
        return area.w() >= TWO_COLUMN_WIDTH ? 2 : 1;
    }

    private static MainMenuScreen.Area sliderArea(MainMenuScreen.Area area, int i) {
        int sliderColumns2 = sliderColumns(area);
        float w = (area.w() - 8.0F * (sliderColumns2 - 1)) / sliderColumns2;
        return new MainMenuScreen.Area(area.x() + i % sliderColumns2 * (w + 8.0F), area.y() + i / sliderColumns2 * 52.0F, w, 44.0F);
    }

    private static MainMenuScreen.Area trackArea(MainMenuScreen.Area area) {
        return new MainMenuScreen.Area(area.x() + 12.0F, area.y() + area.h() - 13.0F, area.w() - 24.0F, 4.0F);
    }

    private float slidersBottom(MainMenuScreen.Area area) {
        int sliderColumns2 = sliderColumns(area);
        int i2 = (this.sliders.size() + sliderColumns2 - 1) / sliderColumns2;
        return area.y() + i2 * 52.0F + 6.0F;
    }

    private static int linkColumns(MainMenuScreen.Area area) {
        return area.w() >= THREE_COLUMN_WIDTH ? 3 : 2;
    }

    private MainMenuScreen.Area linkArea(MainMenuScreen.Area area, int i) {
        int linkColumns2 = linkColumns(area);
        int i3 = (this.links.size() + linkColumns2 - 1) / linkColumns2;
        float f = this.slidersBottom(area) + SECTION_GAP;
        float f2 = area.y() + area.h() - f - (i3 - 1) * 8.0F;
        float h = MathHelper.clamp(f2 / i3, 36.0F, MAX_LINK_HEIGHT);
        float w = (area.w() - 8.0F * (linkColumns2 - 1)) / linkColumns2;
        return new MainMenuScreen.Area(area.x() + i % linkColumns2 * (w + 8.0F), f + i / linkColumns2 * (h + 8.0F), w, h);
    }

    @Override
    void renderBody(DrawContext context, MainMenuScreen.Area area, double d, double d2, float f) {
        float frameDt = this.menu.frameDt();

        for (int i = 0; i < this.sliders.size(); i++) {
            MainMenuScreen.Area area2 = sliderArea(area, i);
            float f2 = this.draggedSlider == i ? this.dragProgress : MathHelper.clamp(this.sliders.get(i).progress(), 0.0F, 1.0F);
            this.sliderPositions[i] = MainMenuScreen.approach(this.sliderPositions[i], f2, frameDt, HOVER_RATE);
            this.sliderHoverProgresses[i] = MainMenuScreen.approach(
                this.sliderHoverProgresses[i], this.draggedSlider != i && !area2.contains(d, d2) ? 0.0F : 1.0F, frameDt, 14.0F
            );
            this.drawSlider(this.sliders.get(i), area2, this.sliderPositions[i], this.sliderHoverProgresses[i], f);
        }

        float slidersBottom = this.slidersBottom(area);
        float width = BOLD.getWidth("GAME SETTINGS", 8.5F);
        BOLD.draw("GAME SETTINGS", area.x() + 2.0F, slidersBottom + 2.0F, 8.5F, MainMenuScreen.fade(1728053247, f));
        Draw2D.rect(area.x() + width + 12.0F, slidersBottom + 6.0F, area.w() - width - 12.0F, 1.0F, MainMenuScreen.fade(352321535, f));
        int client = ColorUtil.client();

        for (int j = 0; j < this.links.size(); j++) {
            MainMenuScreen.Area area3 = this.linkArea(area, j);
            this.linkHoverProgresses[j] = MainMenuScreen.approach(this.linkHoverProgresses[j], area3.contains(d, d2) ? 1.0F : 0.0F, frameDt, 14.0F);
            this.drawLinkCard(this.links.get(j), area3, this.linkHoverProgresses[j], client, f);
        }
    }

    private void drawLinkCard(Line line, MainMenuScreen.Area area, float f, int i, float f2) {
        if (f > 0.01F) {
            Draw2D.glow(
                area.x(), area.y(), area.w(), area.h(), MainMenuScreen.fade(ColorUtil.replAlpha(i, 0.18F), f2 * f), 12.0F, 10.0F, 0.8F
            );
        }

        Draw2D.rect(
            area.x(), area.y(), area.w(), area.h(), MainMenuScreen.fade(ColorUtil.interpolateColor(218103807, 452984831, f), f2), 12.0F
        );
        Draw2D.outline(
            area.x(),
            area.y(),
            area.w(),
            area.h(),
            1.0F,
            MainMenuScreen.fade(ColorUtil.interpolateColor(352321535, ColorUtil.replAlpha(i, 0.55F), f), f2),
            12.0F
        );
        float f3 = Math.min(MAX_ICON_SIZE, area.h() - 12.0F);
        float f4 = area.x() + 10.0F;
        float f5 = area.y() + (area.h() - f3) / 2.0F;
        Draw2D.rect(
            f4,
            f5,
            f3,
            f3,
            MainMenuScreen.fade(ColorUtil.interpolateColor(318767103, ColorUtil.replAlpha(i, 0.22F), f), f2),
            f3 * 0.32F
        );
        float f6 = f3 * 0.58F;
        IconGlyphs.draw(
            line.icon(),
            f4 + f3 / 2.0F,
            f5 + f3 / 2.0F,
            f6,
            MainMenuScreen.fade(ColorUtil.interpolateColor(-637534209, i, f), f2)
        );
        float f7 = f4 + f3 + 10.0F + f * 2.0F;
        float f8 = area.x() + area.w() - 10.0F - f7;
        boolean flag = area.h() >= 44.0F;
        float f9 = flag ? 25.0F : MEDIUM.getHeight(11.5F);
        float f10 = area.y() + (area.h() - f9) / 2.0F;
        MEDIUM.draw(MainMenuScreen.ellipsize(MEDIUM, line.title(), 11.5F, f8), f7, f10, 11.5F, MainMenuScreen.fade(-1, f2));
        if (flag) {
            REGULAR.draw(MainMenuScreen.ellipsize(REGULAR, line.hint(), 9.0F, f8), f7, f10 + 15.0F, 9.0F, MainMenuScreen.fade(1728053247, f2));
        }
    }

    private void drawSlider(SliderOption data, MainMenuScreen.Area area, float f, float f2, float f3) {
        int client = ColorUtil.client();
        Draw2D.rect(
            area.x(), area.y(), area.w(), area.h(), MainMenuScreen.fade(ColorUtil.interpolateColor(218103807, 352321535, f2), f3), 12.0F
        );
        Draw2D.outline(
            area.x(),
            area.y(),
            area.w(),
            area.h(),
            1.0F,
            MainMenuScreen.fade(ColorUtil.interpolateColor(352321535, 721420287, f2), f3),
            12.0F
        );
        String text = data.format().apply(data.value().getAsDouble());
        float width = MEDIUM.getWidth(text, 10.0F);
        float f4 = area.y() + 9.0F;
        MEDIUM.draw(
            MainMenuScreen.ellipsize(MEDIUM, data.label(), 10.5F, area.w() - width - 36.0F),
            area.x() + 12.0F,
            f4,
            10.5F,
            MainMenuScreen.fade(-1, f3)
        );
        MEDIUM.draw(
            text,
            area.x() + area.w() - 12.0F - width,
            f4 + 0.5F,
            10.0F,
            MainMenuScreen.fade(ColorUtil.interpolateColor(-1711276033, client, f2), f3)
        );
        MainMenuScreen.Area area2 = trackArea(area);
        Draw2D.rect(area2.x(), area2.y(), area2.w(), area2.h(), MainMenuScreen.fade(587202559, f3), 2.0F);
        Draw2D.rect(area2.x(), area2.y(), area2.w() * f, area2.h(), MainMenuScreen.fade(client, f3), 2.0F);
        float f5 = 9.0F + 2.0F * f2;
        float f6 = area2.x() + area2.w() * f - f5 / 2.0F;
        float f7 = area2.y() + area2.h() / 2.0F - f5 / 2.0F;
        if (f2 > 0.01F) {
            Draw2D.glow(
                f6, f7, f5, f5, MainMenuScreen.fade(ColorUtil.replAlpha(client, 0.45F), f3 * f2), f5 / 2.0F, 6.0F, 0.8F
            );
        }

        Draw2D.rect(f6, f7, f5, f5, MainMenuScreen.fade(-1, f3), f5 / 2.0F);
    }

    private void dragSlider(MainMenuScreen.Area area, int i, double d) {
        SliderOption data = this.sliders.get(i);
        MainMenuScreen.Area area2 = trackArea(sliderArea(area, i));
        double dragProgress = MathHelper.clamp((d - area2.x()) / area2.w(), 0.0, 1.0);
        this.dragProgress = (float)dragProgress;
        data.apply().accept(data.min() + dragProgress * (data.max() - data.min()));
    }

    @Override
    boolean clickBody(MainMenuScreen.Area area, double d, double d2, boolean flag) {
        for (int i = 0; i < this.sliders.size(); i++) {
            if (sliderArea(area, i).contains(d, d2)) {
                this.draggedSlider = i;
                this.dragSlider(area, i, d);
                return true;
            }
        }

        for (int j = 0; j < this.links.size(); j++) {
            if (this.linkArea(area, j).contains(d, d2)) {
                this.menu.pressSound();
                this.client.setScreen(this.links.get(j).screen().get());
                return true;
            }
        }

        return false;
    }

    @Override
    boolean dragBody(MainMenuScreen.Area area, double d, double d2) {
        if (this.draggedSlider < 0) {
            return false;
        } else {
            this.dragSlider(area, this.draggedSlider, d);
            return true;
        }
    }

    @Override
    void release() {
        if (this.draggedSlider >= 0) {
            this.draggedSlider = -1;
            this.client.options.write();
        }
    }

    @Environment(EnvType.CLIENT)
    private record SliderOption(String label, double min, double max, DoubleSupplier value, DoubleConsumer apply, DoubleFunction<String> format) {
        float progress() {
            return (float)((this.value.getAsDouble() - this.min) / (this.max - this.min));
        }
    }

    @Environment(EnvType.CLIENT)
    private record Line(String title, String hint, String icon, Supplier<Screen> screen) {
    }
}
