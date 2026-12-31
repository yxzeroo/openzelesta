package zelesta.topka.other.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.ParentElement;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.OptionListWidget;
import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.Render2D;
import zelesta.topka.other.utils.render.ScissorUtil;
import zelesta.topka.other.utils.render.font.ClientFont;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public final class MenuOptionLayout {
    private static final ClientFont TITLE_FONT = Fonts.sf_bold;
    private static final float PADDING = 16.0F;
    private static final float HEADER_HEIGHT = 40.0F;
    private static final float MAX_WIDTH = 560.0F;
    private static final float WIDGET_HEIGHT = 20.0F;
    private static final float GAP = 6.0F;
    private static final float COLUMN_GAP = 8.0F;
    private static final float SECTION_HEADER_HEIGHT = 22.0F;
    private static final int FOOTER_BUTTON_WIDTH = 90;
    private static final float NARROW_WIDGET_WIDTH = 200.0F;
    private final List<Section> sections;
    private final List<ClickableWidget> optionWidgets;
    private float scroll;
    private float scrollTarget;
    private float maxScroll;
    private long lastFrameNanos = System.nanoTime();

    private MenuOptionLayout(List<Section> datas, List<ClickableWidget> optionWidgets) {
        this.sections = datas;
        this.optionWidgets = optionWidgets;
    }

    public static MenuOptionLayout of(OptionListWidget optionListWidget) {
        List<Section> datas = new ArrayList<>();
        List<ClickableWidget> clickableWidgets = new ArrayList<>();

        for (ParentElement parentElement : optionListWidget.children()) {
            List<ClickableWidget> widgets = new ArrayList<>();

            for (Element element : parentElement.children()) {
                if (element instanceof TextWidget textWidget) {
                    datas.add(new Section(textWidget.getMessage().getString(), List.of()));
                } else if (element instanceof ClickableWidget clickableWidget) {
                    widgets.add(clickableWidget);
                }
            }

            if (!widgets.isEmpty()) {
                if (widgets.size() == 1 && widgets.getFirst().getWidth() < 200.0F && !datas.isEmpty()) {
                    Section last = datas.getLast();
                    if (last.header() == null && last.widgets().size() == 1 && last.widgets().getFirst().getWidth() < 200.0F) {
                        last.widgets().add(widgets.getFirst());
                        clickableWidgets.addAll(widgets);
                        continue;
                    }
                }

                datas.add(new Section(null, widgets));
                clickableWidgets.addAll(widgets);
            }
        }

        return new MenuOptionLayout(datas, clickableWidgets);
    }

    public List<ClickableWidget> optionWidgets() {
        return this.optionWidgets;
    }

    private static MainMenuScreen.Area panelArea(Screen screen) {
        if (MenuFrame.active(screen)) {
            return new MainMenuScreen.Area(0.0F, 0.0F, screen.width, screen.height);
        } else {
            float w = Math.min(screen.width - 32.0F, MAX_WIDTH);
            return new MainMenuScreen.Area((screen.width - w) / 2.0F, 16.0F, w, screen.height - 32.0F);
        }
    }

    private static MainMenuScreen.Area contentArea(MainMenuScreen.Area area) {
        return new MainMenuScreen.Area(area.x() + 16.0F, area.y() + 16.0F + 40.0F, area.w() - 32.0F, area.h() - 32.0F - 40.0F);
    }

    public boolean scroll(Screen screen, double d, double d2, double d3) {
        if (!panelArea(screen).contains(d, d2)) {
            return false;
        } else {
            this.scrollTarget = MathHelper.clamp(this.scrollTarget - (float)d3 * 28.0F, 0.0F, this.maxScroll);
            return true;
        }
    }

    private float arrangeOptions(MainMenuScreen.Area area) {
        float f = area.y() - (float)Math.floor(this.scroll);
        float f2 = f;

        for (Section data : this.sections) {
            if (data.header() != null) {
                f += 22.0F;
            } else {
                int i = data.widgets().size();
                float f3 = (area.w() - 8.0F * (i - 1)) / i;
                float f4 = area.x();

                for (ClickableWidget widget : data.widgets()) {
                    widget.setWidth(Math.round(f3));
                    widget.setPosition(Math.round(f4), Math.round(f));
                    widget.visible = f + WIDGET_HEIGHT > area.y() && f < area.y() + area.h();
                    f4 += f3 + 8.0F;
                }

                f += 26.0F;
            }
        }

        return f - f2 - 6.0F;
    }

    private List<ClickableWidget> footerWidgets(Screen screen) {
        List<ClickableWidget> clickableWidgets = new ArrayList<>();

        for (Element element : screen.children()) {
            if (element instanceof ClickableWidget clickableWidget && !(clickableWidget instanceof TextWidget) && !this.optionWidgets.contains(clickableWidget)) {
                clickableWidgets.add(clickableWidget);
            }
        }

        return clickableWidgets;
    }

    void render(Screen screen, DrawContext context, int i, int i2, float f) {
        long measuringTimeMs = Util.getMeasuringTimeMs();
        long nanoTime = System.nanoTime();
        float f2 = MathHelper.clamp((float)(nanoTime - this.lastFrameNanos) / 1.0E9F, 0.0F, 0.1F);
        this.lastFrameNanos = nanoTime;
        MainMenuScreen.Area area = panelArea(screen);
        MainMenuScreen.Area area2 = contentArea(area);
        this.scroll = MainMenuScreen.approach(this.scroll, this.scrollTarget, f2, 16.0F);
        float arrangeOptions = this.arrangeOptions(area2);
        this.maxScroll = Math.max(0.0F, arrangeOptions - area2.h());
        this.scrollTarget = MathHelper.clamp(this.scrollTarget, 0.0F, this.maxScroll);
        List<ClickableWidget> clickableWidgets = this.footerWidgets(screen);
        float f4 = area.x() + area.w() - 16.0F;

        for (int j = clickableWidgets.size() - 1; j >= 0; j--) {
            ClickableWidget clickableWidget = clickableWidgets.get(j);
            clickableWidget.setWidth(FOOTER_BUTTON_WIDTH);
            f4 -= 90.0F;
            clickableWidget.setPosition(Math.round(f4), Math.round(area.y() + 16.0F));
            f4 -= 6.0F;
        }

        boolean active = MenuFrame.active(screen);
        float f5 = active ? MenuFrame.offsetX() : 0.0F;
        float f6 = active ? MenuFrame.offsetY() : 0.0F;
        float f7 = active ? MenuFrame.scale() : 1.0F;
        Render2D.beginOverlay();
        if (!active) {
            MenuOverlay.backdrop(screen);
            MenuOverlay.glassCard(area, 0.58F);
        }

        TITLE_FONT.draw(
            MainMenuScreen.ellipsize(TITLE_FONT, screen.getTitle().getString(), 17.0F, f4 - area.x() - 32.0F),
            f5 + (area.x() + 16.0F) * f7,
            f6 + (area.y() + 16.0F + 2.0F) * f7,
            17.0F * f7,
            -1
        );
        ScissorUtil.enable(f5 + area2.x() * f7, f6 + area2.y() * f7, area2.w() * f7, area2.h() * f7);
        float f8 = area2.y() - this.scroll;

        for (Section data : this.sections) {
            if (data.header() != null) {
                TITLE_FONT.draw(
                    data.header().toUpperCase(Locale.ROOT),
                    f5 + (area2.x() + 2.0F) * f7,
                    f6 + (f8 + 8.0F) * f7,
                    8.5F * f7,
                    -2130706433
                );
                f8 += 22.0F;
            } else {
                f8 += 26.0F;
            }
        }

        ScissorUtil.disable();
        if (this.maxScroll > 0.0F) {
            float f9 = area2.h();
            float f10 = Math.max(18.0F, f9 * f9 / (f9 + this.maxScroll));
            float f11 = area2.y() + (f9 - f10) * (this.scroll / this.maxScroll);
            Draw2D.rect(
                f5 + (area.x() + area.w() - 7.0F) * f7,
                f6 + f11 * f7,
                2.5F * f7,
                f10 * f7,
                1090519039,
                1.25F * f7
            );
        }

        Render2D.endOverlay();
        context.enableScissor(
            Math.round(area2.x()) - 2, Math.round(area2.y()), Math.round(area2.x() + area2.w()) + 2, Math.round(area2.y() + area2.h())
        );
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(0.0F, (float)Math.floor(this.scroll) - this.scroll);

        for (ClickableWidget optionWidget : this.optionWidgets) {
            optionWidget.render(context, i, i2, f);
        }

        context.getMatrices().popMatrix();
        context.disableScissor();

        for (ClickableWidget clickableWidget2 : clickableWidgets) {
            clickableWidget2.render(context, i, i2, f);
        }
    }

    @Environment(EnvType.CLIENT)
    private record Section(String header, List<ClickableWidget> widgets) {
    }
}
