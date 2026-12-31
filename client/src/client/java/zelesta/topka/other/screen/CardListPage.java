package zelesta.topka.other.screen;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.ScissorUtil;

@Environment(EnvType.CLIENT)
abstract class CardListPage<T> extends MenuPage {
    static final float CARD_RADIUS = 12.0F;
    private static final float CARD_GAP = 8.0F;
    private static final float MIN_CARD_WIDTH = 168.0F;
    private static final float DOCK_HEIGHT = 32.0F;
    protected final List<T> items = new ArrayList<>();
    private T selected;
    private float scroll;
    private float scrollTarget;
    private float maxScroll;
    private float dockProgress;

    CardListPage(MainMenuScreen mainMenu, String title) {
        super(mainMenu, title);
    }

    abstract float cardHeight();

    abstract CreateAction createAction();

    abstract void renderCard(DrawContext context, T value, MainMenuScreen.Area area, float f);

    abstract List<CreateAction> itemActions(T value);

    abstract void activate(T value);

    final T selected() {
        return this.selected;
    }

    final void setItems(List<T> items) {
        this.items.clear();
        this.items.addAll(items);
        if (!this.items.contains(this.selected)) {
            this.selected = null;
        }
    }

    private static int columnsFor(MainMenuScreen.Area area) {
        return Math.max(1, (int)((area.w() + 8.0F) / 176.0F));
    }

    private MainMenuScreen.Area gridArea(MainMenuScreen.Area area) {
        return new MainMenuScreen.Area(area.x(), area.y(), area.w(), area.h() - 40.0F * this.dockProgress);
    }

    private MainMenuScreen.Area cardArea(MainMenuScreen.Area area, int i) {
        int columnsFor2 = columnsFor(area);
        float w = (area.w() - 8.0F * (columnsFor2 - 1)) / columnsFor2;
        float cardHeight = this.cardHeight();
        return new MainMenuScreen.Area(area.x() + i % columnsFor2 * (w + 8.0F), area.y() + i / columnsFor2 * (cardHeight + 8.0F) - this.scroll, w, cardHeight);
    }

    @Override
    void scroll(double d) {
        this.scrollTarget = MathHelper.clamp(this.scrollTarget - (float)d * 30.0F, 0.0F, this.maxScroll);
    }

    @Override
    void renderBody(DrawContext context, MainMenuScreen.Area area, double d, double d2, float f) {
        this.dockProgress = MainMenuScreen.approach(this.dockProgress, this.selected != null ? 1.0F : 0.0F, this.menu.frameDt(), 14.0F);
        MainMenuScreen.Area gridArea = this.gridArea(area);
        int i = (this.items.size() + columnsFor(gridArea)) / columnsFor(gridArea);
        this.maxScroll = Math.max(0.0F, i * (this.cardHeight() + 8.0F) - 8.0F - gridArea.h());
        this.scrollTarget = MathHelper.clamp(this.scrollTarget, 0.0F, this.maxScroll);
        this.scroll = MainMenuScreen.approach(this.scroll, this.scrollTarget, this.menu.frameDt(), 16.0F);
        int client = ColorUtil.client();
        ScissorUtil.enable(gridArea.x() - 6.0F, gridArea.y(), gridArea.w() + 12.0F, gridArea.h());
        context.enableScissor(
            (int)Math.floor(gridArea.x() - 6.0F),
            (int)Math.floor(gridArea.y()),
            (int)Math.ceil(gridArea.x() + gridArea.w() + 6.0F),
            (int)Math.ceil(gridArea.y() + Math.max(0.0F, gridArea.h()))
        );
        this.drawCreateCard(this.cardArea(gridArea, 0), gridArea, d, d2, f, client);

        for (int j = 0; j < this.items.size(); j++) {
            MainMenuScreen.Area area3 = this.cardArea(gridArea, j + 1);
            if (!(area3.y() + area3.h() < gridArea.y()) && !(area3.y() > gridArea.y() + gridArea.h())) {
                Object item = this.items.get(j);
                boolean flag = item == this.selected;
                boolean flag2 = gridArea.contains(d, d2) && area3.contains(d, d2);
                if (flag) {
                    Draw2D.glow(
                        area3.x(),
                        area3.y(),
                        area3.w(),
                        area3.h(),
                        MainMenuScreen.fade(ColorUtil.replAlpha(client, 0.35F), f),
                        12.0F,
                        10.0F,
                        0.8F
                    );
                }

                Draw2D.rect(area3.x(), area3.y(), area3.w(), area3.h(), MainMenuScreen.fade(flag2 ? 452984831 : 234881023, f), 12.0F);
                this.renderCard(context, (T)item, area3, f);
                int i2 = flag ? client : (flag2 ? 1090519039 : 419430399);
                Draw2D.outline(area3.x(), area3.y(), area3.w(), area3.h(), flag ? 1.5F : 1.0F, MainMenuScreen.fade(i2, f), 12.0F);
            }
        }

        context.disableScissor();
        ScissorUtil.disable();
        if (this.dockProgress > 0.01F && this.selected != null) {
            this.drawDock(area, d, d2, f * this.dockProgress);
        }
    }

    private void drawCreateCard(MainMenuScreen.Area area, MainMenuScreen.Area area2, double d, double d2, float f, int i) {
        boolean flag = area2.contains(d, d2) && area.contains(d, d2);
        Draw2D.rect(
            area.x(), area.y(), area.w(), area.h(), MainMenuScreen.fade(flag ? ColorUtil.replAlpha(i, 0.14F) : 150994943, f), 12.0F
        );
        Draw2D.outline(area.x(), area.y(), area.w(), area.h(), 1.0F, MainMenuScreen.fade(flag ? i : 721420287, f), 12.0F);
        float f2 = area.x() + area.w() / 2.0F;
        float f3 = area.y() + area.h() / 2.0F - 7.0F;
        int i2 = flag ? i : -1711276033;
        Draw2D.rect(f2 - 8.0F, f3 - 1.0F, 16.0F, 2.0F, MainMenuScreen.fade(i2, f), 1.0F);
        Draw2D.rect(f2 - 1.0F, f3 - 8.0F, 2.0F, 16.0F, MainMenuScreen.fade(i2, f), 1.0F);
        MEDIUM.drawCentered(this.createAction().label(), f2, f3 + 14.0F, 10.5F, MainMenuScreen.fade(flag ? -1 : -1711276033, f));
    }

    private void drawDock(MainMenuScreen.Area area, double d, double d2, float f) {
        List<CreateAction> createActions = this.itemActions(this.selected);
        float f2 = 8.0F;

        for (CreateAction createAction : createActions) {
            f2 += pillWidth(createAction.label()) + 6.0F;
        }

        f2 += 2.0F;
        float f3 = area.x() + (area.w() - f2) / 2.0F;
        float f4 = area.y() + area.h() - 32.0F + (1.0F - f) * 12.0F;
        Draw2D.rect(f3, f4, f2, 32.0F, MainMenuScreen.fade(973078528, f), 16.0F);
        Draw2D.glassOutline(f3, f4, f2, 32.0F, 1.0F, 16.0F, 0.6F * f, 0.4F);
        float x = f3 + 8.0F;

        for (int i = 0; i < createActions.size(); i++) {
            CreateAction createAction2 = createActions.get(i);
            float w = pillWidth(createAction2.label());
            this.pill(new MainMenuScreen.Area(x, f4 + 6.0F, w, 20.0F), createAction2, d, d2, f, i == 0);
            x += w + 6.0F;
        }
    }

    @Override
    boolean clickBody(MainMenuScreen.Area area, double d, double d2, boolean flag) {
        MainMenuScreen.Area gridArea = this.gridArea(area);
        if (!gridArea.contains(d, d2)) {
            return false;
        } else {
            for (int i = 0; i <= this.items.size(); i++) {
                if (this.cardArea(gridArea, i).contains(d, d2)) {
                    if (i == 0) {
                        this.menu.pressSound();
                        this.createAction().run().run();
                        return true;
                    }

                    Object item = this.items.get(i - 1);
                    if (flag && item == this.selected) {
                        this.activate((T)item);
                    } else {
                        this.selected = (T)(item == this.selected ? null : item);
                        this.menu.hoverSound();
                    }

                    return true;
                }
            }

            return false;
        }
    }
}
