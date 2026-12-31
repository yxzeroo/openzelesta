package zelesta.topka.other.screen;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.font.ClientFont;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
abstract class MenuPage {
    static final ClientFont BOLD = Fonts.sf_bold;
    static final ClientFont MEDIUM = Fonts.sf_medium;
    static final ClientFont REGULAR = Fonts.sf_regular;
    static final int TEXT_COLOR = -1;
    static final int SUBTLE = -1711276033;
    static final int MUTED = 1728053247;
    static final int DANGER = -38037;
    private static final float PADDING = 16.0F;
    private static final float MIN_HEADER_HEIGHT = 44.0F;
    static final float PILL_H = 20.0F;
    private static final float TITLE_GAP = 10.0F;
    protected final MainMenuScreen menu;
    protected final MinecraftClient client = MinecraftClient.getInstance();
    private final List<ClickTarget> clickTargets = new ArrayList<>();
    private final String title;
    private float headerHeight = 44.0F;

    MenuPage(MainMenuScreen menu, String title) {
        this.menu = menu;
        this.title = title;
    }

    abstract String subtitle();

    List<CreateAction> headerActions() {
        return List.of();
    }

    void open() {
    }

    void close() {
    }

    void tick() {
    }

    abstract void renderBody(DrawContext context, MainMenuScreen.Area area, double d, double d2, float f);

    boolean clickBody(MainMenuScreen.Area area, double d, double d2, boolean flag) {
        return false;
    }

    void scroll(double d) {
    }

    boolean dragBody(MainMenuScreen.Area area, double d, double d2) {
        return false;
    }

    void release() {
    }

    final void render(DrawContext context, MainMenuScreen.Area area, double d, double d2, float f) {
        this.clickTargets.clear();
        float f2 = area.x() + 16.0F;
        float f3 = area.y() + 16.0F;
        BOLD.draw(this.title, f2, f3, 17.0F, MainMenuScreen.fade(-1, f));
        String subtitle = this.subtitle();
        if (subtitle != null) {
            REGULAR.draw(subtitle, f2, f3 + 21.0F, 9.5F, MainMenuScreen.fade(MUTED, f));
        }

        float y = f3 + 2.0F;
        float f4 = area.x() + area.w() - 16.0F;
        float x = f4;
        float f5 = f2 + BOLD.getWidth(this.title, 17.0F) + 10.0F;
        List<CreateAction> headerActions = this.headerActions();

        for (int i = headerActions.size() - 1; i >= 0; i--) {
            CreateAction createAction = headerActions.get(i);
            float w = pillWidth(createAction.label());
            if (x - w < f5 && (x < f4 || f5 > f2)) {
                y += f5 > f2 ? 32.0F : 26.0F;
                x = f4;
                f5 = f2;
            }

            x -= w;
            this.pill(new MainMenuScreen.Area(x, y, w, 20.0F), createAction, d, d2, f, false);
            x -= 6.0F;
        }

        this.headerHeight = Math.max(44.0F, y - f3 + 20.0F + 8.0F);
        this.renderBody(context, this.contentArea(area), d, d2, f);
    }

    final boolean click(MainMenuScreen.Area area, double d, double d2, boolean flag) {
        for (ClickTarget data : this.clickTargets) {
            if (data.box().contains(d, d2)) {
                this.menu.pressSound();
                data.run().run();
                return true;
            }
        }

        return this.clickBody(this.contentArea(area), d, d2, flag);
    }

    final boolean drag(MainMenuScreen.Area area, double d, double d2) {
        return this.dragBody(this.contentArea(area), d, d2);
    }

    private MainMenuScreen.Area contentArea(MainMenuScreen.Area area) {
        return new MainMenuScreen.Area(area.x() + 16.0F, area.y() + 16.0F + this.headerHeight, area.w() - 32.0F, area.h() - 32.0F - this.headerHeight);
    }

    static float pillWidth(String text2) {
        return MEDIUM.getWidth(text2, 10.0F) + 22.0F;
    }

    final void pill(MainMenuScreen.Area box, CreateAction createAction, double d, double d2, float f, boolean flag) {
        boolean flag2 = box.contains(d, d2);
        int client2 = ColorUtil.client();
        boolean danger = createAction.danger();
        int i = danger ? DANGER : client2;
        int i2 = !flag && !flag2 ? 352321535 : ColorUtil.replAlpha(i, flag2 ? 0.34F : 0.22F);
        float f2 = box.h() / 2.0F;
        Draw2D.rect(box.x(), box.y(), box.w(), box.h(), MainMenuScreen.fade(i2, f), f2);
        int i3 = !flag && !flag2 ? 654311423 : ColorUtil.replAlpha(i, 0.6F);
        Draw2D.outline(box.x(), box.y(), box.w(), box.h(), 1.0F, MainMenuScreen.fade(i3, f), f2);
        int i4 = flag2 && danger ? DANGER : -1;
        MEDIUM.drawCentered(
            createAction.label(),
            box.x() + box.w() / 2.0F,
            box.y() + (box.h() - MEDIUM.getHeight(10.0F)) / 2.0F,
            10.0F,
            MainMenuScreen.fade(i4, f)
        );
        this.clickTargets.add(new ClickTarget(box, createAction.run()));
    }

    @Environment(EnvType.CLIENT)
    record CreateAction(String label, Runnable run, boolean danger) {
        CreateAction(String label, Runnable run) {
            this(label, run, false);
        }
    }

    @Environment(EnvType.CLIENT)
    private record ClickTarget(MainMenuScreen.Area box, Runnable run) {
    }
}
