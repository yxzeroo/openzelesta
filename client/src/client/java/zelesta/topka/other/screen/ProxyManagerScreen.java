package zelesta.topka.other.screen;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import zelesta.engine.Client;
import zelesta.topka.other.proxy.Proxy;
import zelesta.topka.other.proxy.ProxyManager;
import zelesta.topka.other.proxy.ProxyParser;
import zelesta.topka.other.utils.animation.Animation;
import zelesta.topka.other.utils.animation.Easings;
import zelesta.topka.other.utils.animation.satoshi.Direction;
import zelesta.topka.other.utils.animation.satoshi.EaseAnimation;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.math.MathUtil;
import zelesta.topka.other.utils.render.Render2D;
import zelesta.topka.other.utils.render.RenderUtil;
import zelesta.topka.other.utils.render.ScissorUtil;
import zelesta.topka.other.utils.render.font.ClientFont;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public final class ProxyManagerScreen extends Screen implements IMinecraft {
    private static final float PANEL_WIDTH = 320.0F;
    private static final float INPUT_HEIGHT = 18.0F;
    private static final float ADD_BUTTON_WIDTH = 30.0F;
    private static final float PANEL_GAP = 3.0F;
    private static final float LIST_PANEL_HEIGHT = 170.0F;
    private static final float PANEL_PADDING = 3.5F;
    private static final float TOOL_BUTTON_HEIGHT = 15.0F;
    private static final float TOOL_BUTTON_GAP = 2.5F;
    private static final float ROW_HEIGHT = 14.0F;
    private static final float ROW_GAP = 2.0F;
    private static final float DELETE_BUTTON_WIDTH = 14.0F;
    private static final float TEST_BUTTON_WIDTH = 26.0F;
    private static final float FAVORITE_BUTTON_WIDTH = 13.0F;
    private static final float FONT_SIZE = 6.5F;
    private static final float SMALL_FONT_SIZE = 5.5F;
    private static final float MODAL_WIDTH = 260.0F;
    private static final float MODAL_HEIGHT = 150.0F;
    private static final float BULK_FIELD_HEIGHT = 74.0F;
    private static final int TOAST_DURATION_MS = 1700;
    private static final int MAX_BULK_LENGTH = 10000;
    private static final int BACKGROUND_COLOR = ColorUtil.getColor(13, 13, 14, 1.0F);
    private static final int PANEL_COLOR = ColorUtil.getColor(26, 26, 27, 1.0F);
    private static final int FIELD_COLOR = ColorUtil.getColor(19, 19, 20, 1.0F);
    private static final int BORDER_COLOR = ColorUtil.getColor(42, 42, 44, 1.0F);
    private static final int BORDER_HOVER_COLOR = ColorUtil.getColor(74, 74, 78, 1.0F);
    private static final int TEXT_COLOR = ColorUtil.getColor(221, 221, 221, 1.0F);
    private static final int MUTED_TEXT_COLOR = ColorUtil.getColor(138, 138, 144, 1.0F);
    private static final int DIM_TEXT_COLOR = ColorUtil.getColor(92, 92, 98, 1.0F);
    private static final int ONLINE_COLOR = ColorUtil.getColor(61, 220, 132, 1.0F);
    private static final int OFFLINE_COLOR = ColorUtil.getColor(255, 92, 92, 1.0F);
    private static final int FAVORITE_COLOR = ColorUtil.getColor(255, 200, 87, 1.0F);
    private static final int BUTTON_COLOR = ColorUtil.getColor(233, 233, 236, 1.0F);
    private static final int BUTTON_HOVER_COLOR = ColorUtil.getColor(255, 255, 255, 1.0F);
    private static final int BUTTON_TEXT_COLOR = ColorUtil.getColor(17, 17, 17, 1.0F);
    private final Screen parent;
    private final Map<String, EaseAnimation> animations = new HashMap<>();
    private final List<Area> rowAreas = new ArrayList<>();
    private final Animation openAnimation = new Animation();
    private final Random random = new Random();
    private String addressInput = "";
    private boolean addressFocused;
    private boolean bulkOpen;
    private String bulkInput = "";
    private int lastBulkLength;
    private float bulkScroll;
    private float bulkScrollTarget;
    private int maxBulkScroll;
    private float listScroll;
    private float listScrollTarget;
    private float maxListScroll;
    private String toastMessage = "";
    private long toastShownAt;
    private boolean wasTesting;
    private boolean clearArmed;
    private long clearArmedAt;
    private Snowflake[] snowflakes;
    private float snowWidth = -1.0F;
    private float snowHeight;
    private float parallaxX;
    private float parallaxY;
    private float uiScale = 1.0F;
    private float mouseX;
    private float mouseY;
    private float panelX;
    private float panelY;
    private float inputX;
    private float inputY;
    private float inputWidth;
    private float addButtonX;
    private float addButtonY;
    private float listPanelX;
    private float listPanelY;
    private float toolbarY;
    private float toolButtonWidth;
    private float listX;
    private float listY;
    private float listWidth;
    private float listHeight;
    private float modalX;
    private float modalY;
    private String dateText = "";
    private String clockText = "";
    private long lastClockUpdate;

    public ProxyManagerScreen(Screen screen) {
        super(Text.literal("Proxy manager"));
        this.parent = screen;
    }

    private ProxyManager proxyManager() {
        return Client.get().proxyManager();
    }

    @Override
    protected void init() {
        this.openAnimation.set(0.0);
        this.openAnimation.animate(1.0, 0.45F, Easings.IOS);
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        float f = 2.0F;
        float scaleFactor = mc.getWindow().getScaleFactor();
        this.uiScale = f / scaleFactor;
        float f2 = mc.getWindow().getScaledWidth() / this.uiScale;
        float f3 = mc.getWindow().getScaledHeight() / this.uiScale;
        this.mouseX = mouseX / this.uiScale;
        this.mouseY = mouseY / this.uiScale;
        this.openAnimation.update();
        float animation = this.openAnimation.get();
        this.listScroll = this.listScroll + (this.listScrollTarget - this.listScroll) * 0.2F;
        this.bulkScroll = this.bulkScroll + (this.bulkScrollTarget - this.bulkScroll) * 0.2F;
        this.panelX = f2 / 2.0F - 160.0F;
        float f5 = 191.0F;
        this.panelY = f3 / 2.0F - f5 / 2.0F + (1.0F - animation) * 10.0F;
        this.inputX = this.panelX;
        this.inputY = this.panelY;
        this.inputWidth = 287.0F;
        this.addButtonX = this.panelX + this.inputWidth + 3.0F;
        this.addButtonY = this.panelY;
        this.listPanelX = this.panelX;
        this.listPanelY = this.panelY + 18.0F + 3.0F;
        this.toolbarY = this.listPanelY + 3.5F;
        this.toolButtonWidth = 102.666664F;
        this.listX = this.listPanelX + 3.5F;
        this.listY = this.toolbarY + 15.0F + 3.5F;
        this.listWidth = 313.0F;
        this.listHeight = this.listPanelY + 170.0F - 3.5F - this.listY;
        this.updateClock();
        Render2D.beginOverlay();
        this.drawBackground(f2, f3, animation);
        this.drawHeader(f2, animation);
        this.drawMainPanel(f2, animation);
        this.drawToast(f2, animation);
        float output = this.modalAnim().getOutput();
        if (output > 0.01F) {
            this.drawBulkModal(f2, f3, animation * output);
        }

        boolean testing = this.proxyManager().isTesting();
        if (this.wasTesting && !testing) {
            this.showToast(this.proxyManager().countOnline() + "/" + this.proxyManager().proxies().size() + " online");
        }

        this.wasTesting = testing;
        if (this.clearArmed && System.currentTimeMillis() - this.clearArmedAt > 3000L) {
            this.clearArmed = false;
        }

        Render2D.endOverlay();
    }

    private void drawBackground(float snowWidth, float snowHeight, float f3) {
        RenderUtil.Shapes.rect(0.0F, 0.0F, snowWidth, snowHeight, ColorUtil.replAlpha(BACKGROUND_COLOR, 0.97F * f3));
        RenderUtil.Shapes.glow(snowWidth / 2.0F - 150.0F, -25.0F, 300.0F, 40.0F, ColorUtil.getColor(255, 0.05F * f3), 20.0F, 45.0F, 1.0F);
        if (this.snowflakes == null || Math.abs(this.snowWidth - snowWidth) > 40.0F || Math.abs(this.snowHeight - snowHeight) > 40.0F) {
            this.spawnSnowflakes(snowWidth, snowHeight);
        }

        float f4 = (this.mouseX / snowWidth - 0.5F) * 2.0F;
        float f5 = (this.mouseY / snowHeight - 0.5F) * 2.0F;
        this.parallaxX = this.parallaxX + (f4 - this.parallaxX) * 0.06F;
        this.parallaxY = this.parallaxY + (f5 - this.parallaxY) * 0.06F;

        for (Snowflake helper : this.snowflakes) {
            helper.y = helper.y + helper.fallSpeed;
            helper.x = (float)(helper.x + Math.sin(helper.y / 20.0F) * 0.1F);
            float f6 = wrap(helper.x - this.parallaxX * helper.depth * 30.0F, snowWidth);
            float f7 = wrap(helper.y - this.parallaxY * helper.depth * 30.0F, snowHeight);
            RenderUtil.Shapes.rect(
                f6, f7, helper.size, helper.size, ColorUtil.getColor(255, helper.alpha * f3), helper.size / 2.0F
            );
        }
    }

    private void spawnSnowflakes(float snowWidth, float snowHeight) {
        int i = Math.round(snowWidth * snowHeight / 1600.0F);
        this.snowflakes = new Snowflake[Math.max(24, i)];

        for (int j = 0; j < this.snowflakes.length; j++) {
            float depth = this.random.nextFloat();
            this.snowflakes[j] = new Snowflake(
                this.random.nextFloat() * snowWidth,
                this.random.nextFloat() * snowHeight,
                depth,
                depth * 0.65F + 0.2F,
                depth * 0.45F + 0.175F,
                depth * 0.5F + 0.28F
            );
        }

        this.snowWidth = snowWidth;
        this.snowHeight = snowHeight;
    }

    private void drawHeader(float f, float f2) {
        ClientFont sf_bold = Fonts.sf_bold;
        ClientFont sf_medium = Fonts.sf_medium;
        sf_bold.draw("proxy", 8.0F, 6.0F, 11.0F, ColorUtil.getColor(255, 0.92F * f2));
        sf_medium.draw("manager", 8.0F + sf_bold.getWidth("proxy", 11.0F) + 1.0F, 6.0F, 11.0F, ColorUtil.replAlpha(MUTED_TEXT_COLOR, f2));
        sf_medium.draw(this.dateText, f - 8.0F - sf_medium.getWidth(this.dateText, 5.5F), 6.5F, 5.5F, ColorUtil.replAlpha(MUTED_TEXT_COLOR, 0.7F * f2));
        sf_bold.draw(this.clockText, f - 8.0F - sf_bold.getWidth(this.clockText, 13.0F), 11.5F, 13.0F, ColorUtil.getColor(255, 0.92F * f2));
    }

    private void drawMainPanel(float f, float f2) {
        ClientFont sf_medium = Fonts.sf_medium;
        ClientFont sf_regular = Fonts.sf_regular;
        this.drawTextField(sf_regular, this.addressInput, "host:port   •   $ = bulk", this.inputX, this.inputY, this.inputWidth, f2);
        boolean hovered = MathUtil.isHovered(this.mouseX, this.mouseY, this.addButtonX, this.addButtonY, 30.0F, 18.0F);
        float f3 = this.hoverAnim("btn:add", hovered);
        RenderUtil.Shapes.rect(this.addButtonX, this.addButtonY, 30.0F, 18.0F, ColorUtil.overCol(BUTTON_COLOR, BUTTON_HOVER_COLOR, f3), 4.0F);
        sf_medium.drawCentered("Add", this.addButtonX + 15.0F, this.addButtonY + (18.0F - sf_medium.getHeight(6.5F)) / 2.0F, 6.5F, BUTTON_TEXT_COLOR);
        RenderUtil.Shapes.glow(this.listPanelX, this.listPanelY, 320.0F, 170.0F, ColorUtil.getColor(0, 0.06F * f2), 6.0F, 12.0F, 1.0F);
        RenderUtil.Shapes.rect(this.listPanelX, this.listPanelY, 320.0F, 170.0F, ColorUtil.replAlpha(PANEL_COLOR, f2), 6.0F);
        RenderUtil.Shapes.outline(this.listPanelX, this.listPanelY, 320.0F, 170.0F, 0.5F, ColorUtil.replAlpha(BORDER_COLOR, f2), 6.0F);
        boolean testing = this.proxyManager().isTesting();
        boolean isEmpty = this.proxyManager().proxies().isEmpty();
        this.drawToolButton(sf_medium, testing ? "Testing…" : "Test all", this.listPanelX + 3.5F, this.toolbarY, f2, testing, false);
        this.drawToolButton(sf_medium, "Remove offline", this.listPanelX + 3.5F + this.toolButtonWidth + 2.5F, this.toolbarY, f2, false, true);
        this.drawToolButton(
            sf_medium,
            this.clearArmed ? "Sure?" : "Clear",
            this.listPanelX + 3.5F + (this.toolButtonWidth + 2.5F) * 2.0F,
            this.toolbarY,
            f2,
            false,
            this.clearArmed
        );
        this.maxListScroll = Math.max(0.0F, this.proxyManager().proxies().size() * 16.0F - this.listHeight);
        this.listScrollTarget = MathUtil.clamp(this.listScrollTarget, 0.0F, this.maxListScroll);
        ScissorUtil.enable(this.listX, this.listY, this.listWidth, this.listHeight, 2.0F);
        Proxy active = this.proxyManager().getActive();
        this.rowAreas.clear();
        float f4 = this.listY - this.listScroll;

        for (Proxy proxy : this.proxyManager().proxies()) {
            this.drawProxyRow(sf_regular, proxy, proxy == active, f4, f2);
            f4 += 16.0F;
        }

        ScissorUtil.disable();
        if (isEmpty) {
            sf_regular.drawCentered(
                "No proxies.",
                this.listX + this.listWidth / 2.0F,
                this.listY + this.listHeight / 2.0F - 3.0F,
                5.5F,
                ColorUtil.replAlpha(DIM_TEXT_COLOR, f2)
            );
        }
    }

    private void drawProxyRow(ClientFont clientFont, Proxy proxy, boolean flag5, float y, float f) {
        boolean hovered = MathUtil.isHovered(this.mouseX, this.mouseY, this.listX, y, this.listWidth, 14.0F);
        float f2 = this.hoverAnim("row:" + proxy.key(), hovered);
        if (f2 > 0.01F) {
            RenderUtil.Shapes.rect(this.listX, y, this.listWidth, 14.0F, ColorUtil.getColor(32, 32, 33, f * f2), 3.5F);
        }

        if (flag5) {
            RenderUtil.Shapes.outline(
                this.listX, y, this.listWidth, 14.0F, 0.5F, ColorUtil.replAlpha(ColorUtil.client(), 0.55F * f), 3.5F
            );
        }

        float f3 = this.listX + 4.0F;
        float f4 = y + 5.0F;
        this.drawStatusDot(proxy, f3, f4, f);
        float f5 = y + (14.0F - clientFont.getHeight(6.5F)) / 2.0F;
        int i = flag5 ? ColorUtil.getColor(255, 0.9F * f) : ColorUtil.replAlpha(TEXT_COLOR, 0.75F * f);
        clientFont.drawFadingText(proxy.label(), this.listX + 12.0F, f5, this.listWidth - 14.0F - 26.0F - 13.0F - 20.0F, i, 6.5F);
        String statusLabel = this.statusLabel(proxy);
        if (!statusLabel.isEmpty()) {
            float f6 = this.listX + this.listWidth - 14.0F - 26.0F - 13.0F - 4.0F;
            float f7 = f6 - clientFont.getWidth(statusLabel, 5.5F);
            int i2 = proxy.getStatus() == Proxy.Status.FAIL ? ColorUtil.replAlpha(OFFLINE_COLOR, 0.6F * f) : ColorUtil.replAlpha(MUTED_TEXT_COLOR, f);
            clientFont.draw(statusLabel, f7, y + (14.0F - clientFont.getHeight(5.5F)) / 2.0F, 5.5F, i2);
        }

        float f8 = this.listX + this.listWidth - 14.0F - 26.0F - 6.5F;
        float f9 = y + 4.0F;
        int i3 = proxy.isFavorite() ? ColorUtil.replAlpha(FAVORITE_COLOR, f) : ColorUtil.replAlpha(DIM_TEXT_COLOR, 0.8F * f);
        Fonts.sf_regular.drawCentered("★", f8, f5, 6.5F, i3);
        float f10 = this.listX + this.listWidth - 14.0F - 26.0F;
        boolean isHovered = MathUtil.isHovered(this.mouseX, this.mouseY, f10, y, 26.0F, 14.0F);
        float f11 = this.hoverAnim("test:" + proxy.key(), isHovered);
        if (f11 > 0.01F) {
            RenderUtil.Shapes.rect(f10 + 1.0F, y + 2.0F, 24.0F, 10.0F, ColorUtil.getColor(38, 38, 39, f * f11), 3.0F);
        }

        int i4 = ColorUtil.replAlpha(TEXT_COLOR, f * (0.6F + 0.4F * f11));
        ClientFont sf_medium = Fonts.sf_medium;
        sf_medium.drawCentered("Test", f10 + 13.0F, y + (14.0F - sf_medium.getHeight(5.5F)) / 2.0F, 5.5F, i4);
        boolean hovered3 = MathUtil.isHovered(this.mouseX, this.mouseY, this.listX + this.listWidth - 14.0F, y, 14.0F, 14.0F);
        float f12 = this.hoverAnim("del:" + proxy.key(), hovered3);
        int i5 = f12 > 0.5F ? ColorUtil.getColor(235, 70, 70, f) : ColorUtil.getColor(255, f * 0.35F);
        Fonts.icon.drawCentered("Q", this.listX + this.listWidth - 7.0F, y + 7.0F - 2.0F, 4.0F, i5);
        this.rowAreas.add(new Area(proxy, this.listX, y, this.listWidth, 14.0F));
    }

    private void drawStatusDot(Proxy proxy, float f, float f2, float f3) {
        Proxy.Status status = proxy.getStatus();
        if (status == Proxy.Status.CHECKING) {
            float f4 = 0.45F + 0.55F * (0.5F + 0.5F * (float)Math.sin(System.currentTimeMillis() % 1000L / 1000.0 * Math.PI * 2.0));
            RenderUtil.Shapes.rect(f, f2, 4.0F, 4.0F, ColorUtil.replAlpha(FAVORITE_COLOR, f3 * f4), 2.0F);
        } else if (status != Proxy.Status.OK && status != Proxy.Status.FAIL) {
            RenderUtil.Shapes.rect(f, f2, 4.0F, 4.0F, ColorUtil.replAlpha(BORDER_HOVER_COLOR, f3), 2.0F);
        } else {
            int i = status == Proxy.Status.OK ? ONLINE_COLOR : OFFLINE_COLOR;
            RenderUtil.Shapes.glow(f - 2.5F, f2 - 2.5F, 9.0F, 9.0F, ColorUtil.replAlpha(i, 0.55F * f3), 2.0F, 4.5F, 1.0F);
            RenderUtil.Shapes.rect(f, f2, 4.0F, 4.0F, ColorUtil.replAlpha(i, f3), 2.0F);
        }
    }

    private void drawToolButton(ClientFont clientFont, String text6, float f, float f2, float f3, boolean flag5, boolean flag6) {
        boolean flag7 = !flag5 && MathUtil.isHovered(this.mouseX, this.mouseY, f, f2, this.toolButtonWidth, 15.0F);
        float f4 = this.hoverAnim("tool:" + text6, flag7);
        RenderUtil.Shapes.rect(f, f2, this.toolButtonWidth, 15.0F, ColorUtil.replAlpha(ColorUtil.getColor(38, 38, 39, 1.0F), f3), 3.5F);
        RenderUtil.Shapes.rect(
            f,
            f2,
            this.toolButtonWidth,
            15.0F,
            flag6 ? ColorUtil.getColor(58, 32, 34, f3 * f4) : ColorUtil.getColor(50, 50, 52, f3 * f4),
            3.5F
        );
        int i = flag6
            ? (
                f4 > 0.5F
                    ? ColorUtil.replAlpha(ColorUtil.getColor(255, 144, 144, 1.0F), f3)
                    : ColorUtil.replAlpha(ColorUtil.getColor(255, 176, 176, 1.0F), f3)
            )
            : ColorUtil.replAlpha(TEXT_COLOR, f3 * (flag5 ? 0.4F : 1.0F));
        clientFont.drawCentered(text6, f + this.toolButtonWidth / 2.0F, f2 + (15.0F - clientFont.getHeight(5.5F)) / 2.0F, 5.5F, i);
    }

    private void drawTextField(ClientFont clientFont, String text6, String text7, float f, float f2, float f3, float f4) {
        boolean hovered = MathUtil.isHovered(this.mouseX, this.mouseY, f, f2, f3, 18.0F);
        float f5 = this.hoverAnim("field:address", hovered);
        float f6 = this.addressFocused ? 1.0F : f5;
        RenderUtil.Shapes.rect(f, f2, f3, 18.0F, ColorUtil.replAlpha(FIELD_COLOR, f4), 4.0F);
        RenderUtil.Shapes.outline(f, f2, f3, 18.0F, 0.5F, ColorUtil.overCol(BORDER_COLOR, BORDER_HOVER_COLOR, f6), 4.0F);
        if (text6.isEmpty()) {
            clientFont.draw(text7, f + 5.5F, f2 + (18.0F - clientFont.getHeight(6.5F)) / 2.0F, 6.5F, ColorUtil.replAlpha(DIM_TEXT_COLOR, f4));
        } else {
            clientFont.drawFadingTextReverse(
                text6, f + 5.5F, f2 + (18.0F - clientFont.getHeight(6.5F)) / 2.0F, f3 - 11.0F, ColorUtil.getColor(255, 0.9F * f4), 6.5F
            );
        }

        if (this.addressFocused && System.currentTimeMillis() / 450L % 2L == 0L) {
            RenderUtil.Shapes.rect(
                f + 5.5F + clientFont.getWidth(text6, 6.5F),
                f2 + (18.0F - clientFont.getHeight(6.5F)) / 2.0F,
                0.6F,
                clientFont.getHeight(6.5F) - 1.0F,
                ColorUtil.getColor(255, 0.8F * f4),
                0.3F
            );
        }
    }

    private void drawBulkModal(float f, float f2, float f3) {
        ClientFont sf_medium = Fonts.sf_medium;
        ClientFont sf_regular = Fonts.sf_regular;
        RenderUtil.Shapes.rect(0.0F, 0.0F, f, f2, ColorUtil.getColor(6, 6, 7, 0.72F * f3));
        this.modalX = f / 2.0F - 130.0F;
        this.modalY = f2 / 2.0F - 75.0F + (1.0F - this.modalAnim().getOutput()) * 5.0F;
        float modalX = this.modalX;
        float modalY = this.modalY;
        RenderUtil.Shapes.rect(modalX, modalY, 260.0F, 150.0F, ColorUtil.replAlpha(PANEL_COLOR, f3), 6.5F);
        RenderUtil.Shapes.outline(modalX, modalY, 260.0F, 150.0F, 0.5F, ColorUtil.replAlpha(BORDER_COLOR, f3), 6.5F);
        sf_medium.draw("Bulk add", modalX + 8.0F, modalY + 6.5F, 7.5F, ColorUtil.getColor(255, 0.92F * f3));
        sf_regular.drawWrappedText(
            "One per line. Formats: host:port • user:pass@host:port • socks5://user:pass@host:port • host:port:user:pass",
            modalX + 8.0F,
            modalY + 17.0F,
            244.0F,
            ColorUtil.replAlpha(MUTED_TEXT_COLOR, f3),
            5.5F
        );
        float f6 = modalX + 8.0F;
        float f7 = modalY + 36.0F;
        float f8 = 244.0F;
        RenderUtil.Shapes.rect(f6, f7, f8, 74.0F, ColorUtil.replAlpha(FIELD_COLOR, f3), 4.5F);
        RenderUtil.Shapes.outline(f6, f7, f8, 74.0F, 0.5F, ColorUtil.overCol(BORDER_COLOR, BORDER_HOVER_COLOR, 1.0F), 4.5F);
        String[] strings = this.bulkInput.isEmpty() ? new String[]{""} : this.bulkInput.split("\n", -1);
        float f9 = sf_regular.getHeight(5.5F) + 1.5F;
        int i = Math.max(1, (int)(68.0F / f9));
        this.maxBulkScroll = Math.max(0, strings.length - i);
        this.bulkScrollTarget = MathUtil.clamp(this.bulkScrollTarget, 0.0F, (float)this.maxBulkScroll);
        if (this.bulkInput.length() != this.lastBulkLength) {
            this.lastBulkLength = this.bulkInput.length();
            this.bulkScrollTarget = this.maxBulkScroll;
        }

        ScissorUtil.enable(f6, f7, f8, 74.0F, 2.0F);
        float f10 = f7 + 3.0F - this.bulkScroll;

        for (String text6 : strings) {
            if (!text6.isEmpty()) {
                sf_regular.draw(text6, f6 + 5.0F, f10, 5.5F, ColorUtil.getColor(255, 0.9F * f3));
            }

            f10 += f9;
        }

        if (System.currentTimeMillis() / 450L % 2L == 0L) {
            String text7 = strings[strings.length - 1];
            RenderUtil.Shapes.rect(
                f6 + 5.0F + sf_regular.getWidth(text7, 5.5F),
                f7 + 3.0F + (strings.length - 1) * f9 - this.bulkScroll,
                0.6F,
                sf_regular.getHeight(5.5F) - 0.5F,
                ColorUtil.getColor(255, 0.8F * f3),
                0.3F
            );
        }

        ScissorUtil.disable();
        float f11 = modalY + 150.0F - 8.0F - 16.0F;
        float f12 = modalX + 260.0F - 8.0F - 40.0F - 3.0F - 44.0F;
        boolean hovered = MathUtil.isHovered(this.mouseX, this.mouseY, f12, f11, 40.0F, 16.0F);
        float f13 = this.hoverAnim("btn:bulk-cancel", hovered);
        RenderUtil.Shapes.rect(
            f12,
            f11,
            40.0F,
            16.0F,
            ColorUtil.overCol(ColorUtil.getColor(38, 38, 39, 1.0F), ColorUtil.getColor(50, 50, 52, 1.0F), f13),
            4.0F
        );
        sf_medium.drawCentered("Cancel", f12 + 20.0F, f11 + (16.0F - sf_medium.getHeight(5.5F)) / 2.0F, 5.5F, ColorUtil.replAlpha(TEXT_COLOR, f3));
        float f14 = modalX + 260.0F - 8.0F - 44.0F;
        boolean isHovered = MathUtil.isHovered(this.mouseX, this.mouseY, f14, f11, 44.0F, 16.0F);
        float f15 = this.hoverAnim("btn:bulk-ok", isHovered);
        RenderUtil.Shapes.rect(f14, f11, 44.0F, 16.0F, ColorUtil.overCol(BUTTON_COLOR, BUTTON_HOVER_COLOR, f15), 4.0F);
        sf_medium.drawCentered("Add all", f14 + 22.0F, f11 + (16.0F - sf_medium.getHeight(5.5F)) / 2.0F, 5.5F, BUTTON_TEXT_COLOR);
    }

    private void drawToast(float f, float f2) {
        long l = System.currentTimeMillis() - this.toastShownAt;
        if (l <= 1700L) {
            float f3 = Math.min(1.0F, Math.min((float)l / 200.0F, (float)(1700L - l) / 200.0F));
            ClientFont sf_medium = Fonts.sf_medium;
            float f4 = sf_medium.getWidth(this.toastMessage, 5.5F) + 14.0F;
            float f5 = 13.0F;
            float f6 = f / 2.0F - f4 / 2.0F;
            float f7 = 5.0F;
            RenderUtil.Shapes.rect(f6, f7, f4, f5, ColorUtil.replAlpha(ColorUtil.getColor(38, 38, 39, 1.0F), f2 * f3), 4.5F);
            RenderUtil.Shapes.outline(f6, f7, f4, f5, 0.5F, ColorUtil.replAlpha(BORDER_COLOR, f2 * f3), 4.5F);
            sf_medium.drawCentered(
                this.toastMessage, f / 2.0F, f7 + (f5 - sf_medium.getHeight(5.5F)) / 2.0F, 5.5F, ColorUtil.getColor(255, 0.92F * f2 * f3)
            );
        }
    }

    private String statusLabel(Proxy proxy) {
        return switch (proxy.getStatus()) {
            case CHECKING -> "…";
            case OK -> {
                yield proxy.getPing() + " ms";
            }
            case FAIL -> "offline";
            case UNKNOWN -> "";
        };
    }

    private EaseAnimation modalAnim() {
        EaseAnimation ifAbsent = this.animations.computeIfAbsent("modal", text6 -> new EaseAnimation(220, 1.0));
        ifAbsent.setDirection(this.bulkOpen ? Direction.FORWARDS : Direction.BACKWARDS);
        return ifAbsent;
    }

    private float hoverAnim(String text6, boolean flag5) {
        EaseAnimation ifAbsent = this.animations.computeIfAbsent(text6, text7 -> new EaseAnimation(150, 1.0));
        ifAbsent.setDirection(flag5 ? Direction.FORWARDS : Direction.BACKWARDS);
        return ifAbsent.getOutput();
    }

    private void showToast(String toastMessage) {
        this.toastMessage = toastMessage;
        this.toastShownAt = System.currentTimeMillis();
    }

    private void addFromInput() {
        String addressInput = this.addressInput.trim();
        if (!addressInput.isEmpty()) {
            int i = 0;
            int i2 = 0;
            int i3 = 0;

            for (String text7 : addressInput.split("[\\s,;]+")) {
                Proxy proxy = ProxyParser.parse(text7);
                if (proxy == null) {
                    i3++;
                } else if (this.proxyManager().add(proxy)) {
                    i++;
                } else {
                    i2++;
                }
            }

            if (i == 0) {
                this.showToast(i2 > 0 ? "Already exists" : "Invalid format");
            } else {
                this.addressInput = "";
                this.addressFocused = false;
                this.showToast("Added " + i + (i2 > 0 ? " · skipped " + i2 : "") + (i3 > 0 ? " · invalid " + i3 : ""));
            }
        }
    }

    private void addAllFromBulk() {
        List<Proxy> proxies = new ArrayList<>();
        int i = 0;

        for (String text6 : this.bulkInput.split("\n", -1)) {
            String text7 = text6.trim();
            if (!text7.isEmpty() && !text7.startsWith("#")) {
                Proxy proxy = ProxyParser.parse(text7);
                if (proxy == null) {
                    i++;
                } else {
                    proxies.add(proxy);
                }
            }
        }

        int[] ints = this.proxyManager().addAll(proxies);
        int i2 = ints[0];
        int i3 = ints[1];
        this.bulkInput = "";
        this.lastBulkLength = 0;
        this.closeBulkModal();
        if (i2 > 0) {
            this.showToast("Added " + i2 + (i3 > 0 ? " · skipped " + i3 : "") + (i > 0 ? " · invalid " + i : ""));
        } else if (i3 > 0) {
            this.showToast("All duplicates (" + i3 + ")");
        } else {
            this.showToast("Nothing added");
        }
    }

    private void openBulkModal() {
        this.bulkOpen = true;
    }

    private void closeBulkModal() {
        this.bulkOpen = false;
    }

    private void testAllProxies() {
        if (this.proxyManager().proxies().isEmpty()) {
            this.showToast("List empty");
        } else {
            this.proxyManager().testAll();
        }
    }

    private void removeOfflineProxies() {
        int removeFailed = this.proxyManager().removeFailed();
        this.showToast(removeFailed > 0 ? "Removed " + removeFailed : "Nothing to remove");
    }

    private void clearProxies() {
        if (!this.clearArmed) {
            if (this.proxyManager().proxies().isEmpty()) {
                this.showToast("List empty");
            } else {
                this.clearArmed = true;
                this.clearArmedAt = System.currentTimeMillis();
                this.showToast("Click again to confirm");
            }
        } else {
            this.clearArmed = false;
            this.showToast(this.proxyManager().clear() ? "Cleared" : "List empty");
        }
    }

    private void updateClock() {
        long currentTimeMillis = System.currentTimeMillis();
        if (this.dateText.isEmpty() || currentTimeMillis - this.lastClockUpdate >= 1000L) {
            this.lastClockUpdate = currentTimeMillis;
            LocalDate now = LocalDate.now();
            this.dateText = now.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + ", " + now.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + now.getDayOfMonth();
            this.clockText = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        }
    }

    private boolean isControlDown() {
        return InputUtil.isKeyPressed(mc.getWindow(), 341) || InputUtil.isKeyPressed(mc.getWindow(), 345);
    }

    private static float wrap(float f, float f2) {
        return (f % f2 + f2) % f2;
    }

    private static String truncate(String text6, int i) {
        return text6.length() > i ? text6.substring(0, i) : text6;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) {
            return super.mouseClicked(click, doubled);
        } else {
            float f = (float)(click.x() / this.uiScale);
            float f2 = (float)(click.y() / this.uiScale);
            if (this.modalAnim().getOutput() > 0.5F) {
                float modalX = this.modalX;
                float modalY = this.modalY;
                float f5 = modalY + 150.0F - 8.0F - 16.0F;
                float f6 = modalX + 260.0F - 8.0F - 40.0F - 3.0F - 44.0F;
                float f7 = modalX + 260.0F - 8.0F - 44.0F;
                if (this.isHovered(f, f2, f7, f5, 44.0F, 16.0F)) {
                    this.addAllFromBulk();
                    return true;
                } else if (this.isHovered(f, f2, f6, f5, 40.0F, 16.0F)) {
                    this.closeBulkModal();
                    return true;
                } else {
                    if (!this.isHovered(f, f2, modalX, modalY, 260.0F, 150.0F)) {
                        this.closeBulkModal();
                    }

                    return true;
                }
            } else {
                this.addressFocused = this.isHovered(f, f2, this.inputX, this.inputY, this.inputWidth, 18.0F);
                if (this.addressFocused) {
                    return true;
                } else if (this.isHovered(f, f2, this.addButtonX, this.addButtonY, 30.0F, 18.0F)) {
                    this.addFromInput();
                    return true;
                } else if (this.isHovered(f, f2, this.listPanelX + 3.5F, this.toolbarY, this.toolButtonWidth, 15.0F)) {
                    this.testAllProxies();
                    return true;
                } else if (this.isHovered(
                    f, f2, this.listPanelX + 3.5F + this.toolButtonWidth + 2.5F, this.toolbarY, this.toolButtonWidth, 15.0F
                )) {
                    this.removeOfflineProxies();
                    return true;
                } else if (this.isHovered(
                    f, f2, this.listPanelX + 3.5F + (this.toolButtonWidth + 2.5F) * 2.0F, this.toolbarY, this.toolButtonWidth, 15.0F
                )) {
                    this.clearProxies();
                    return true;
                } else {
                    for (Area area : this.rowAreas) {
                        if (this.isHovered(f, f2, area.x, area.y, area.w, area.h)) {
                            if (this.isHovered(f, f2, area.x + area.w - 14.0F, area.y, 14.0F, 14.0F)) {
                                this.proxyManager().remove(area.proxy);
                                return true;
                            }

                            if (this.isHovered(f, f2, area.x + area.w - 14.0F - 26.0F, area.y, 26.0F, 14.0F)) {
                                this.proxyManager().test(area.proxy);
                                return true;
                            }

                            if (this.isHovered(f, f2, area.x + area.w - 14.0F - 26.0F - 13.0F, area.y, 13.0F, 14.0F)) {
                                this.proxyManager().toggleFavorite(area.proxy);
                                return true;
                            }

                            this.proxyManager().toggleActive(area.proxy);
                            return true;
                        }
                    }

                    return true;
                }
            }
        }
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (this.bulkOpen) {
            if (input.key() == 256) {
                this.closeBulkModal();
                return true;
            } else if (input.key() == 257) {
                if (this.isControlDown()) {
                    this.addAllFromBulk();
                } else {
                    this.appendBulkText("\n");
                }

                return true;
            } else if (input.key() == 259 && !this.bulkInput.isEmpty()) {
                this.bulkInput = this.bulkInput.substring(0, this.bulkInput.length() - 1);
                return true;
            } else if (input.key() == 86 && this.isControlDown()) {
                this.appendBulkText(mc.keyboard.getClipboard().replace("\r\n", "\n").replace('\r', '\n'));
                return true;
            } else {
                return true;
            }
        } else if (this.addressFocused) {
            if (input.key() == 257) {
                this.addFromInput();
                return true;
            } else if (input.key() == 259 && !this.addressInput.isEmpty()) {
                this.addressInput = this.addressInput.substring(0, this.addressInput.length() - 1);
                return true;
            } else if (input.key() == 256) {
                this.addressFocused = false;
                return true;
            } else {
                return true;
            }
        } else if (input.key() == 256) {
            this.client.setScreen(this.parent);
            return true;
        } else {
            return super.keyPressed(input);
        }
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (!input.isValidChar()) {
            return super.charTyped(input);
        } else if (this.bulkOpen) {
            this.appendBulkText(input.asString());
            return true;
        } else if (this.addressFocused) {
            if (input.asString().equals("$")) {
                this.addressInput = "";
                this.openBulkModal();
                return true;
            } else {
                if (this.addressInput.length() < 256) {
                    this.addressInput = this.addressInput + input.asString();
                }

                return true;
            }
        } else {
            return super.charTyped(input);
        }
    }

    private void appendBulkText(String text6) {
        if (!text6.isEmpty()) {
            this.bulkInput = truncate(this.bulkInput + text6, MAX_BULK_LENGTH);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (this.bulkOpen) {
            float f = Fonts.sf_regular.getHeight(5.5F) + 1.5F;
            this.bulkScrollTarget = MathUtil.clamp((float)(this.bulkScrollTarget - verticalAmount * f), 0.0F, (float)this.maxBulkScroll);
            return true;
        } else {
            this.listScrollTarget = MathUtil.clamp((float)(this.listScrollTarget - verticalAmount * 24.0), 0.0F, this.maxListScroll);
            return true;
        }
    }

    @Override
    public void close() {
        this.client.setScreen(this.parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private boolean isHovered(float f, float f2, float f3, float f4, float f5, float f6) {
        return MathUtil.isHovered(f, f2, f3, f4, f5, f6);
    }

    @Environment(EnvType.CLIENT)
    private record Area(Proxy proxy, float x, float y, float w, float h) {
    }

    @Environment(EnvType.CLIENT)
    private static final class Snowflake {
        private float x;
        private float y;
        private final float depth;
        private final float size;
        private final float fallSpeed;
        private final float alpha;

        private Snowflake(float f, float f2, float depth, float f4, float fallSpeed, float alpha) {
            this.x = f;
            this.y = f2;
            this.depth = depth;
            this.size = f4;
            this.fallSpeed = fallSpeed;
            this.alpha = alpha;
        }
    }
}
