package zelesta.topka.other.screen;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.textures.FilterMode;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import zelesta.hud.gui.UiSounds;
import zelesta.topka.other.account.Account;
import zelesta.topka.other.account.GameAccounts;
import zelesta.topka.other.account.MicrosoftLogin;
import zelesta.topka.other.account.SessionSwitcher;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.Render2D;
import zelesta.topka.other.utils.render.SceneSnapshot;
import zelesta.topka.other.utils.render.ScissorUtil;
import zelesta.topka.other.utils.render.TintGlassPipeline;
import zelesta.topka.other.utils.render.ViewportScale;
import zelesta.topka.other.utils.render.font.ClientFont;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public class AccountManagerScreen extends Screen {
    private static final Logger LOGGER = LoggerFactory.getLogger("client/AccountManager");
    private static final Executor EXECUTOR = Executors.newSingleThreadExecutor(action -> {
        Thread thread = new Thread(action, "zelesta-accounts");
        thread.setDaemon(true);
        return thread;
    });
    private static final Pattern NICKNAME_PATTERN = Pattern.compile("[A-Za-z0-9_]{3,16}");
    private static final int INT_NEG_1 = -1;
    private static final int INT_NEG_1711276033 = -1711276033;
    private static final int LABEL_COLOR = 1728053247;
    private static final int INT_NEG_38037 = -38037;
    private static final float PADDING = 16.0F;
    private static final float HEADER_HEIGHT = 44.0F;
    private static final float CARD_HEIGHT = 64.0F;
    private static final float CARD_RADIUS = 12.0F;
    private static final float CARD_GAP = 8.0F;
    private static final float MIN_CARD_WIDTH = 168.0F;
    private static final float DOCK_HEIGHT = 32.0F;
    private static final float HEAD_SIZE = 36.0F;
    private static final float BADGE_HEIGHT = 15.0F;
    private static final float BUTTON_HEIGHT = 20.0F;
    private static final float INPUT_HEIGHT = 24.0F;
    private static final float MODAL_WIDTH = 280.0F;
    private static final long DELETE_CONFIRM_MS = 3000L;
    private static final long DOUBLE_CLICK_MS = 350L;
    private final Screen parent;
    private final Map<UUID, Supplier<SkinTextures>> skinSuppliers = new HashMap<>();
    private final List<ClickTarget> clickTargets = new ArrayList<>();
    private final TextInput textInput = new TextInput("Nickname", "Steve_123", 16);
    private final List<Account> accounts = new ArrayList<>(GameAccounts.load().accounts());
    private long lastFrameNanos = System.nanoTime();
    private float frameDelta;
    private float openProgress;
    private float modalProgress;
    private float scroll;
    private float scrollTarget;
    private float maxScroll;
    private float dockProgress;
    private MainMenuScreen.Area area = new MainMenuScreen.Area(0.0F, 0.0F, 0.0F, 0.0F);
    private int selectedIndex = -1;
    private int hoveredIndex = -1;
    private long lastClickTime;
    private long measuringTimeMs;
    private State state = State.NONE;
    private State shownState = State.EDITOR;
    private int editingIndex = -1;
    private boolean microsoftMode = true;
    private String errorMessage = "";
    private SignInTask signInTask;
    private String progressTitle = "";
    private String progressStage = "";
    private String progressError = "";
    private String loginUrl = "";

    public AccountManagerScreen(Screen screen) {
        super(Text.literal("Accounts"));
        this.parent = screen;
    }

    private List<Account> accounts() {
        return this.accounts;
    }

    private boolean isCurrentSession(Account account) {
        return account.uuid().equals(this.client.getSession().getUuidOrNull());
    }

    private MainMenuScreen.Area panelArea() {
        float w = Math.min(this.width - 40.0F, 600.0F);
        float h = Math.min(this.height - 40.0F, 380.0F);
        return new MainMenuScreen.Area((this.width - w) / 2.0F, (this.height - h) / 2.0F, w, h);
    }

    private MainMenuScreen.Area contentArea(MainMenuScreen.Area area) {
        return new MainMenuScreen.Area(area.x() + 16.0F, area.y() + 16.0F + 44.0F, area.w() - 32.0F, area.h() - 32.0F - 44.0F);
    }

    private MainMenuScreen.Area gridArea(MainMenuScreen.Area area) {
        return new MainMenuScreen.Area(area.x(), area.y(), area.w(), area.h() - 40.0F * this.dockProgress);
    }

    private static int columnsFor(MainMenuScreen.Area area) {
        return Math.max(1, (int)((area.w() + 8.0F) / 176.0F));
    }

    private MainMenuScreen.Area cardArea(MainMenuScreen.Area area, int i) {
        int columnsFor2 = columnsFor(area);
        float w = (area.w() - 8.0F * (columnsFor2 - 1)) / columnsFor2;
        return new MainMenuScreen.Area(area.x() + i % columnsFor2 * (w + 8.0F), area.y() + i / columnsFor2 * 72.0F - this.scroll, w, CARD_HEIGHT);
    }

    private boolean hasSelection() {
        return this.selectedIndex >= 0 && this.selectedIndex < this.accounts().size();
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        long measuringTimeMs = Util.getMeasuringTimeMs();
        long nanoTime = System.nanoTime();
        this.frameDelta = MathHelper.clamp((float)(nanoTime - this.lastFrameNanos) / 1.0E9F, 0.0F, 0.1F);
        this.lastFrameNanos = nanoTime;
        this.openProgress = MainMenuScreen.approach(this.openProgress, 1.0F, this.frameDelta, 12.0F);
        this.modalProgress = MainMenuScreen.approach(this.modalProgress, this.state != State.NONE ? 1.0F : 0.0F, this.frameDelta, 14.0F);
        this.dockProgress = MainMenuScreen.approach(this.dockProgress, this.hasSelection() ? 1.0F : 0.0F, this.frameDelta, 14.0F);
        this.scrollTarget = MathHelper.clamp(this.scrollTarget, 0.0F, this.maxScroll);
        this.scroll = MainMenuScreen.approach(this.scroll, this.scrollTarget, this.frameDelta, 16.0F);
        if (this.measuringTimeMs != 0L && measuringTimeMs - this.measuringTimeMs > DELETE_CONFIRM_MS) {
            this.measuringTimeMs = 0L;
        }

        if (this.state != State.NONE) {
            this.shownState = this.state;
        }

        MainMenuScreen frameHost = MainMenuScreen.frameHost();
        boolean flag2 = frameHost != null && MenuOverlay.menuContext();
        float enterWindowScale = ViewportScale.enterWindowScale();
        if (flag2) {
            this.area = frameHost.frameBox(this.width, this.height);
            frameHost.renderAccountsFrame(context, deltaTicks);
            Render2D.beginOverlay();
        } else {
            boolean renderSharedBackground = MainMenuScreen.renderSharedBackground();
            SceneSnapshot.markNewFrame();
            Render2D.beginOverlay();
            Draw2D.rect(0.0F, 0.0F, this.width, this.height, renderSharedBackground ? MainMenuScreen.fade(1426063360, this.openProgress) : -15855853);
            this.area = this.panelArea();
            Render2D.glass(
                this.area.x(),
                this.area.y(),
                this.area.w(),
                this.area.h(),
                16.0F,
                32.0F,
                this.openProgress,
                26.0F,
                0.06F,
                0.07F,
                0.11F,
                0.58F * this.openProgress
            );
            TintGlassPipeline.flush();
            Draw2D.glassOutline(this.area.x(), this.area.y(), this.area.w(), this.area.h(), 1.0F, 16.0F, 0.5F * this.openProgress, 0.0F);
        }

        this.clickTargets.clear();
        boolean flag3 = this.state == State.NONE;
        this.renderList(flag2, flag3 ? mouseX : -1, flag3 ? mouseY : -1);
        if (this.modalProgress > 0.01F) {
            int i = this.clickTargets.size();
            if (this.shownState == State.PROGRESS) {
                this.renderProgress(mouseX, mouseY, measuringTimeMs);
            } else {
                this.renderEditor(mouseX, mouseY, measuringTimeMs);
            }

            if (this.state != State.NONE) {
                this.clickTargets.subList(0, i).clear();
            } else {
                this.clickTargets.subList(i, this.clickTargets.size()).clear();
            }
        }

        Render2D.endOverlay();
        ViewportScale.restore(enterWindowScale);
    }

    private void drawBackdrop(MainMenuScreen.Area area, float f) {
        Draw2D.rect(this.area.x(), this.area.y(), this.area.w(), this.area.h(), MainMenuScreen.fade(1929379840, f), 16.0F);
        Draw2D.rect(area.x(), area.y(), area.w(), area.h(), MainMenuScreen.fade(-266986974, f), 14.0F);
        Draw2D.glassOutline(area.x(), area.y(), area.w(), area.h(), 1.0F, 14.0F, 0.6F * f, 0.0F);
    }

    private void renderList(boolean flag2, int i, int i2) {
        float f = MainMenuScreen.easeOut(this.openProgress);
        MainMenuScreen.Area area = new MainMenuScreen.Area(this.area.x() + (1.0F - f) * 30.0F, this.area.y(), this.area.w(), this.area.h());
        List<Account> accounts = this.accounts();
        int client = ColorUtil.client();
        float f2 = area.y() + 16.0F;
        Fonts.sf_bold.draw("Accounts", area.x() + 16.0F, f2, 17.0F, MainMenuScreen.fade(-1, f));
        String text6 = "Signed in as ";
        Fonts.sf_regular.draw(text6, area.x() + 16.0F, f2 + 21.0F, 9.5F, MainMenuScreen.fade(LABEL_COLOR, f));
        Fonts.sf_medium
            .draw(
                this.client.getSession().getUsername(),
                area.x() + 16.0F + Fonts.sf_regular.getWidth(text6, 9.5F),
                f2 + 21.0F,
                9.5F,
                MainMenuScreen.fade(client, f)
            );
        if (!flag2) {
            float w = dockButtonWidth("Back");
            this.drawButton(
                new MainMenuScreen.Area(area.x() + area.w() - 16.0F - w, f2 + 2.0F, w, 20.0F),
                "Back",
                Style.SECONDARY,
                true,
                i,
                i2,
                f,
                this::close
            );
        }

        MainMenuScreen.Area contentArea = this.contentArea(area);
        MainMenuScreen.Area gridArea = this.gridArea(contentArea);
        int columnsFor2 = columnsFor(gridArea);
        int i4 = (accounts.size() + columnsFor2) / columnsFor2;
        this.maxScroll = Math.max(0.0F, i4 * 72.0F - 8.0F - gridArea.h());
        this.hoveredIndex = -1;
        ScissorUtil.enable(gridArea.x() - 6.0F, gridArea.y(), gridArea.w() + 12.0F, gridArea.h());
        this.renderCreateTile(this.cardArea(gridArea, 0), gridArea, i, i2, f, client);

        for (int j = 0; j < accounts.size(); j++) {
            MainMenuScreen.Area area5 = this.cardArea(gridArea, j + 1);
            if (!(area5.y() + area5.h() < gridArea.y()) && !(area5.y() > gridArea.y() + gridArea.h())) {
                boolean flag3 = gridArea.contains(i, i2) && area5.contains(i, i2);
                if (flag3) {
                    this.hoveredIndex = j;
                }

                this.renderAccountCard(accounts.get(j), area5, j == this.selectedIndex, flag3, f, client);
            }
        }

        ScissorUtil.disable();
        if (accounts.isEmpty()) {
            MainMenuScreen.Area area6 = this.cardArea(gridArea, 0);
            Fonts.sf_regular
                .draw(
                    "Add a Microsoft or offline account to get started",
                    area6.x() + area6.w() + 14.0F,
                    area6.y() + (area6.h() - Fonts.sf_regular.getHeight(9.5F)) / 2.0F,
                    9.5F,
                    MainMenuScreen.fade(LABEL_COLOR, f)
                );
        }

        if (this.dockProgress > 0.01F && this.hasSelection()) {
            this.renderDock(contentArea, accounts.get(this.selectedIndex), i, i2, f * this.dockProgress);
        }
    }

    private void renderCreateTile(MainMenuScreen.Area box, MainMenuScreen.Area area, int i, int i2, float f, int i3) {
        boolean flag2 = area.contains(i, i2) && box.contains(i, i2);
        Draw2D.rect(
            box.x(), box.y(), box.w(), box.h(), MainMenuScreen.fade(flag2 ? ColorUtil.replAlpha(i3, 0.14F) : 150994943, f), 12.0F
        );
        Draw2D.outline(box.x(), box.y(), box.w(), box.h(), 1.0F, MainMenuScreen.fade(flag2 ? i3 : 721420287, f), 12.0F);
        float f2 = box.x() + box.w() / 2.0F;
        float height = Fonts.sf_medium.getHeight(10.5F);
        float f3 = box.y() + (box.h() - (20.0F + height)) / 2.0F + 7.0F;
        int i4 = flag2 ? i3 : -1711276033;
        Draw2D.rect(f2 - 7.0F, f3 - 1.0F, 14.0F, 2.0F, MainMenuScreen.fade(i4, f), 1.0F);
        Draw2D.rect(f2 - 1.0F, f3 - 7.0F, 2.0F, 14.0F, MainMenuScreen.fade(i4, f), 1.0F);
        Fonts.sf_medium.drawCentered("Add account", f2, f3 + 13.0F, 10.5F, MainMenuScreen.fade(flag2 ? -1 : -1711276033, f));
        this.clickTargets.add(new ClickTarget(box, () -> this.openEditor(-1)));
    }

    private void renderAccountCard(Account account, MainMenuScreen.Area area, boolean flag2, boolean flag3, float f, int i) {
        if (flag2) {
            Draw2D.glow(
                area.x(), area.y(), area.w(), area.h(), MainMenuScreen.fade(ColorUtil.replAlpha(i, 0.35F), f), 12.0F, 10.0F, 0.8F
            );
        }

        Draw2D.rect(area.x(), area.y(), area.w(), area.h(), MainMenuScreen.fade(flag3 ? 452984831 : 234881023, f), 12.0F);
        float f2 = area.x() + 12.0F;
        float f3 = area.y() + (area.h() - 36.0F) / 2.0F;
        Identifier texturePath = this.skinFor(account).body().texturePath();
        Draw2D.texture(
            texturePath, f2, f3, 36.0F, 36.0F, 0.125F, 0.125F, 0.25F, 0.25F, MainMenuScreen.fade(-1, f), 1.0F, 9.0F, FilterMode.NEAREST
        );
        Draw2D.texture(
            texturePath, f2, f3, 36.0F, 36.0F, 0.625F, 0.125F, 0.75F, 0.25F, MainMenuScreen.fade(-1, f), 1.0F, 9.0F, FilterMode.NEAREST
        );
        boolean isCurrentSession = this.isCurrentSession(account);
        float f4 = f2 + 36.0F + 10.0F;
        float f5 = area.x() + area.w() - 12.0F;
        if (isCurrentSession) {
            float f6 = 6.0F;
            Draw2D.glow(
                f5 - f6,
                area.y() + 12.0F,
                f6,
                f6,
                MainMenuScreen.fade(ColorUtil.replAlpha(i, 0.5F), f),
                f6 / 2.0F,
                6.0F,
                0.8F
            );
            Draw2D.rect(f5 - f6, area.y() + 12.0F, f6, f6, MainMenuScreen.fade(i, f), f6 / 2.0F);
            f5 -= f6 + 8.0F;
        }

        float height = Fonts.sf_bold.getHeight(11.5F);
        float f7 = area.y() + (area.h() - (height + 6.0F + 15.0F)) / 2.0F;
        float f8 = f7 + height + 6.0F;
        Fonts.sf_bold
            .draw(MainMenuScreen.ellipsize(Fonts.sf_bold, account.name(), 11.5F, f5 - f4), f4, f7, 11.5F, MainMenuScreen.fade(-1, f));
        boolean microsoft = account.microsoft();
        float f9 = drawBadge(f4, f8, microsoft ? "Microsoft" : "Offline", microsoft ? -1711276033 : LABEL_COLOR, 620756991, f);
        if (isCurrentSession) {
            drawBadge(f9 + 5.0F, f8, "In use", i, ColorUtil.replAlpha(i, 0.2F), f);
        }

        int i2 = flag2 ? i : (flag3 ? 1090519039 : 419430399);
        Draw2D.outline(area.x(), area.y(), area.w(), area.h(), flag2 ? 1.5F : 1.0F, MainMenuScreen.fade(i2, f), 12.0F);
    }

    private static float drawBadge(float f, float f2, String text6, int i, int i2, float f3) {
        float f4 = Fonts.sf_regular.getWidth(text6, 8.5F) + 12.0F;
        Draw2D.rect(f, f2, f4, 15.0F, MainMenuScreen.fade(i2, f3), 7.5F);
        Fonts.sf_regular.draw(text6, f + 6.0F, f2 + (15.0F - Fonts.sf_regular.getHeight(8.5F)) / 2.0F, 8.5F, MainMenuScreen.fade(i, f3));
        return f + f4;
    }

    private void renderDock(MainMenuScreen.Area area, Account account, int i, int i2, float f) {
        boolean flag2 = this.client.world == null && !this.isCurrentSession(account);
        String text6 = this.isCurrentSession(account) ? "In use" : "Use";
        String text7 = this.measuringTimeMs != 0L ? "Confirm delete" : "Delete";
        boolean flag3 = !account.microsoft();
        float f2 = 8.0F
            + dockButtonWidth(text6)
            + 6.0F
            + dockButtonWidth(text7)
            + 6.0F
            + (flag3 ? dockButtonWidth("Edit") + 6.0F : 0.0F)
            + 2.0F;
        float f3 = area.x() + (area.w() - f2) / 2.0F;
        float f4 = area.y() + area.h() - 32.0F + (1.0F - f) * 12.0F;
        Draw2D.rect(f3, f4, f2, 32.0F, MainMenuScreen.fade(973078528, f), 16.0F);
        Draw2D.glassOutline(f3, f4, f2, 32.0F, 1.0F, 16.0F, 0.6F * f, 0.4F);
        float y = f4 + 6.0F;
        float x = f3 + 8.0F;
        this.drawButton(
            new MainMenuScreen.Area(x, y, dockButtonWidth(text6), 20.0F),
            text6,
            Style.PRIMARY,
            flag2,
            i,
            i2,
            f,
            () -> this.login(this.selectedIndex)
        );
        x += dockButtonWidth(text6) + 6.0F;
        if (flag3) {
            this.drawButton(
                new MainMenuScreen.Area(x, y, dockButtonWidth("Edit"), 20.0F),
                "Edit",
                Style.SECONDARY,
                true,
                i,
                i2,
                f,
                () -> this.openEditor(this.selectedIndex)
            );
            x += dockButtonWidth("Edit") + 6.0F;
        }

        this.drawButton(
            new MainMenuScreen.Area(x, y, dockButtonWidth(text7), 20.0F),
            text7,
            Style.DANGER,
            true,
            i,
            i2,
            f,
            this::deleteSelected
        );
    }

    private static float dockButtonWidth(String text6) {
        return Fonts.sf_medium.getWidth(text6, 10.0F) + 22.0F;
    }

    private SkinTextures skinFor(Account account) {
        return this.isCurrentSession(account)
            ? this.skinSuppliers
                .computeIfAbsent(account.uuid(), uuid -> this.client.getSkinProvider().supplySkinTextures(this.client.getGameProfile(), true))
                .get()
            : this.skinSuppliers
                .computeIfAbsent(
                    account.uuid(), uuid2 -> this.client.getSkinProvider().supplySkinTextures(new GameProfile(uuid2, account.name()), false)
                )
                .get();
    }

    private void drawButton(
        MainMenuScreen.Area box, String text6, Style type, boolean flag2, int i, int i2, float f, Runnable action
    ) {
        boolean flag3 = flag2 && box.contains(i, i2);
        float f2 = f * (flag2 ? 1.0F : 0.45F);
        boolean flag4 = type == Style.DANGER;
        int i3 = flag4 ? -38037 : ColorUtil.client();
        boolean flag5 = type == Style.PRIMARY || flag4 && this.measuringTimeMs != 0L;
        int i4 = !flag5 && !flag3 ? 352321535 : ColorUtil.replAlpha(i3, flag3 ? 0.34F : 0.22F);
        int i5 = !flag5 && !flag3 ? 654311423 : ColorUtil.replAlpha(i3, 0.6F);
        float f3 = box.h() / 2.0F;
        Draw2D.rect(box.x(), box.y(), box.w(), box.h(), MainMenuScreen.fade(i4, f2), f3);
        Draw2D.outline(box.x(), box.y(), box.w(), box.h(), 1.0F, MainMenuScreen.fade(i5, f2), f3);
        int i6 = !flag4 || !flag3 && this.measuringTimeMs == 0L ? -1 : -38037;
        Fonts.sf_medium
            .drawCentered(
                text6,
                box.x() + box.w() / 2.0F,
                box.y() + (box.h() - Fonts.sf_medium.getHeight(10.0F)) / 2.0F,
                10.0F,
                MainMenuScreen.fade(i6, f2)
            );
        if (flag2) {
            this.clickTargets.add(new ClickTarget(box, action));
        }
    }

    private MainMenuScreen.Area modalArea(float h) {
        return new MainMenuScreen.Area(
            this.area.x() + (this.area.w() - 280.0F) / 2.0F,
            this.area.y() + (this.area.h() - h) / 2.0F + (1.0F - MainMenuScreen.easeOut(this.modalProgress)) * 12.0F,
            280.0F,
            h
        );
    }

    private void renderEditor(int i, int i2, long l) {
        float modalProgress = this.modalProgress;
        boolean flag2 = this.editingIndex < 0;
        MainMenuScreen.Area modalArea = this.modalArea(flag2 ? 214.0F : 170.0F);
        this.drawBackdrop(modalArea, modalProgress);
        Fonts.sf_bold.draw(flag2 ? "Add account" : "Edit account", modalArea.x() + 16.0F, modalArea.y() + 14.0F, 13.5F, MainMenuScreen.fade(-1, modalProgress));
        float y = modalArea.y() + 38.0F;
        if (flag2) {
            float w = (modalArea.w() - 36.0F) / 2.0F;
            Draw2D.rect(modalArea.x() + 14.0F, y - 2.0F, modalArea.w() - 28.0F, 24.0F, MainMenuScreen.fade(352321535, modalProgress), 12.0F);
            this.drawSegment(
                new MainMenuScreen.Area(modalArea.x() + 16.0F, y, w, 20.0F), "Microsoft", this.microsoftMode, i, i2, modalProgress, () -> this.setMicrosoftMode(true)
            );
            this.drawSegment(
                new MainMenuScreen.Area(modalArea.x() + 20.0F + w, y, w, 20.0F),
                "Offline",
                !this.microsoftMode,
                i,
                i2,
                modalProgress,
                () -> this.setMicrosoftMode(false)
            );
            y += 50.0F;
        } else {
            y += 18.0F;
        }

        if (this.microsoftMode) {
            float f2 = y - 6.0F;

            for (String text6 : wrapText(
                Fonts.sf_regular,
                "Sign in opens microsoft.com/link in your browser with a code. Log in there and Zelesta finishes by itself.",
                9.5F,
                modalArea.w() - 32.0F,
                4
            )) {
                Fonts.sf_regular.draw(text6, modalArea.x() + 16.0F, f2, 9.5F, MainMenuScreen.fade(-1711276033, modalProgress));
                f2 += 13.0F;
            }
        } else {
            this.drawTextInput(this.textInput, new MainMenuScreen.Area(modalArea.x() + 16.0F, y, modalArea.w() - 32.0F, 24.0F), l, modalProgress);
            Fonts.sf_regular
                .draw(
                    this.errorMessage.isEmpty() ? "Works on offline-mode servers only" : this.errorMessage,
                    modalArea.x() + 16.0F,
                    y + 24.0F + 8.0F,
                    8.0F,
                    MainMenuScreen.fade(this.errorMessage.isEmpty() ? LABEL_COLOR : -38037, modalProgress)
                );
        }

        float w2 = 86.0F;
        float y2 = modalArea.y() + modalArea.h() - 20.0F - 14.0F;
        this.drawButton(
            new MainMenuScreen.Area(modalArea.x() + modalArea.w() - 16.0F - w2 * 2.0F - 6.0F, y2, w2, 20.0F),
            "Cancel",
            Style.SECONDARY,
            true,
            i,
            i2,
            modalProgress,
            this::closeModal
        );
        this.drawButton(
            new MainMenuScreen.Area(modalArea.x() + modalArea.w() - 16.0F - w2, y2, w2, 20.0F),
            this.microsoftMode ? "Sign in" : "Save",
            Style.PRIMARY,
            this.microsoftMode || !this.textInput.text.isEmpty(),
            i,
            i2,
            modalProgress,
            this::submitEditor
        );
    }

    private void drawSegment(MainMenuScreen.Area box, String text6, boolean flag2, int i, int i2, float f, Runnable action) {
        boolean flag3 = box.contains(i, i2);
        int client = ColorUtil.client();
        if (flag2) {
            Draw2D.rect(box.x(), box.y(), box.w(), box.h(), MainMenuScreen.fade(ColorUtil.replAlpha(client, 0.32F), f), box.h() / 2.0F);
            Draw2D.outline(
                box.x(), box.y(), box.w(), box.h(), 1.0F, MainMenuScreen.fade(ColorUtil.replAlpha(client, 0.7F), f), box.h() / 2.0F
            );
        } else if (flag3) {
            Draw2D.rect(box.x(), box.y(), box.w(), box.h(), MainMenuScreen.fade(452984831, f), box.h() / 2.0F);
        }

        Fonts.sf_medium
            .drawCentered(
                text6,
                box.x() + box.w() / 2.0F,
                box.y() + (box.h() - Fonts.sf_medium.getHeight(10.0F)) / 2.0F,
                10.0F,
                MainMenuScreen.fade(flag2 ? -1 : -1711276033, f)
            );
        this.clickTargets.add(new ClickTarget(box, action));
    }

    private void renderProgress(int i, int i2, long l) {
        float modalProgress = this.modalProgress;
        boolean flag2 = !this.progressError.isEmpty();
        boolean flag3 = !flag2 && !this.loginUrl.isEmpty();
        MainMenuScreen.Area modalArea = this.modalArea(flag3 ? 170.0F : 150.0F);
        this.drawBackdrop(modalArea, modalProgress);
        Fonts.sf_bold.draw(this.progressTitle, modalArea.x() + 16.0F, modalArea.y() + 14.0F, 13.5F, MainMenuScreen.fade(-1, modalProgress));
        float f2 = modalArea.y() + 40.0F;
        if (!flag2) {
            float f3 = (float)l / 160.0F;

            for (int j = 0; j < 3; j++) {
                float f4 = 0.35F + 0.65F * (0.5F + 0.5F * MathHelper.sin(f3 - j * 0.9F));
                Draw2D.rect(modalArea.x() + 16.0F + j * 10.0F, f2 + 2.0F, 6.0F, 6.0F, MainMenuScreen.fade(-1, modalProgress * f4), 3.0F);
            }

            f2 += 16.0F;
        }

        for (String text6 : wrapText(Fonts.sf_regular, flag2 ? this.progressError : this.progressStage, 9.5F, modalArea.w() - 32.0F, 3)) {
            Fonts.sf_regular.draw(text6, modalArea.x() + 16.0F, f2, 9.5F, MainMenuScreen.fade(flag2 ? -38037 : -1711276033, modalProgress));
            f2 += 13.0F;
        }

        float w = 86.0F;
        float y = modalArea.y() + modalArea.h() - 20.0F - 14.0F;
        if (flag3) {
            this.drawButton(
                new MainMenuScreen.Area(modalArea.x() + modalArea.w() - 16.0F - w * 2.0F - 6.0F, y, w, 20.0F),
                "Open page",
                Style.PRIMARY,
                true,
                i,
                i2,
                modalProgress,
                () -> Util.getOperatingSystem().open(this.loginUrl)
            );
        }

        this.drawButton(
            new MainMenuScreen.Area(modalArea.x() + modalArea.w() - 16.0F - w, y, w, 20.0F),
            flag2 ? "Close" : "Cancel",
            Style.SECONDARY,
            true,
            i,
            i2,
            modalProgress,
            this::closeModal
        );
    }

    private static List<String> wrapText(ClientFont clientFont, String text6, float f, float f2, int i) {
        List<String> texts = new ArrayList<>();
        StringBuilder builder = new StringBuilder();

        for (String text7 : text6.split(" ")) {
            String text8 = builder.isEmpty() ? text7 : builder + " " + text7;

            if (!builder.isEmpty() && clientFont.getWidth(text8, f) > f2) {
                texts.add(builder.toString());
                builder.setLength(0);
                builder.append(text7);
            } else {
                builder.setLength(0);
                builder.append(text8);
            }
        }

        if (!builder.isEmpty()) {
            texts.add(builder.toString());
        }

        return (texts.size() > i ? texts.subList(0, i) : texts);
    }

    private void drawTextInput(TextInput helper, MainMenuScreen.Area area, long l, float f) {
        Fonts.sf_medium.draw(helper.label.toUpperCase(Locale.ROOT), area.x() + 2.0F, area.y() - 13.0F, 8.0F, MainMenuScreen.fade(LABEL_COLOR, f));
        Draw2D.rect(area.x(), area.y(), area.w(), area.h(), MainMenuScreen.fade(620756991, f), 8.0F);
        Draw2D.outline(
            area.x(), area.y(), area.w(), area.h(), 1.0F, MainMenuScreen.fade(ColorUtil.replAlpha(ColorUtil.client(), 0.75F), f), 8.0F
        );
        float f2 = area.y() + (area.h() - Fonts.sf_regular.getHeight(10.5F)) / 2.0F;
        if (helper.text.isEmpty()) {
            Fonts.sf_regular.draw(helper.placeholder, area.x() + 9.0F, f2, 10.5F, MainMenuScreen.fade(1157627903, f));
        } else {
            Fonts.sf_regular.draw(helper.text, area.x() + 9.0F, f2, 10.5F, MainMenuScreen.fade(-1, f));
        }

        if (l / 530L % 2L == 0L) {
            float f3 = area.x() + 9.0F + Fonts.sf_regular.getWidth(helper.text, 10.5F) + 1.0F;
            Draw2D.rect(f3, area.y() + 6.0F, 1.0F, area.h() - 12.0F, MainMenuScreen.fade(-1, f));
        }
    }

    private void setMicrosoftMode(boolean microsoftMode) {
        this.microsoftMode = microsoftMode;
        this.errorMessage = "";
    }

    private void openEditor(int editingIndex) {
        this.state = State.EDITOR;
        this.editingIndex = editingIndex;
        this.errorMessage = "";
        this.textInput.text = editingIndex >= 0 ? this.accounts().get(editingIndex).name() : "";
        this.setMicrosoftMode(editingIndex < 0 && this.microsoftMode);
    }

    private void closeModal() {
        if (this.signInTask != null) {
            this.signInTask.cancel();
            this.signInTask = null;
        }

        this.state = State.NONE;
        this.errorMessage = "";
    }

    private void submitEditor() {
        if (this.microsoftMode) {
            this.signInMicrosoft();
        } else {
            String name = this.textInput.text;
            if (!NICKNAME_PATTERN.matcher(name).matches()) {
                this.errorMessage = "Nickname must be 3-16 letters, digits or _";
                UiSounds.play(UiSounds.Sound.CLOSE, 0.8F);
            } else {
                List<Account> accounts = this.accounts();

                for (int i = 0; i < accounts.size(); i++) {
                    if (i != this.editingIndex
                        && !accounts.get(i).microsoft()
                        && accounts.get(i).name().equalsIgnoreCase(name)) {
                        this.errorMessage = name + " is already saved";
                        UiSounds.play(UiSounds.Sound.CLOSE, 0.8F);
                        return;
                    }
                }

                Account account = Account.offline(name);
                if (this.editingIndex < 0) {
                    accounts.add(account);
                    this.selectedIndex = accounts.size() - 1;
                } else {
                    accounts.set(this.editingIndex, account);
                    this.selectedIndex = this.editingIndex;
                }

                this.saveAccounts(null);
                this.closeModal();
            }
        }
    }

    private SignInTask beginSignIn(String progressTitle) {
        this.closeModal();
        this.signInTask = new SignInTask();
        this.progressTitle = progressTitle;
        this.progressStage = "";
        this.progressError = "";
        this.loginUrl = "";
        this.state = State.PROGRESS;
        return this.signInTask;
    }

    private void signInMicrosoft() {
        SignInTask helper = this.beginSignIn("Microsoft sign in");
        helper.stage("Starting sign-in…");
        EXECUTOR.execute(() -> {
            try (MicrosoftLogin.Begin begin = MicrosoftLogin.begin()) {
                helper.onClient(() -> {
                    this.loginUrl = begin.url();
                    this.progressStage = "Your browser opened the Microsoft sign-in page. Sign in there and Zelesta finishes by itself.";
                    Util.getOperatingSystem().open(this.loginUrl);
                });
                Account account = begin.finish(helper::cancelled);
                helper.onClient(() -> {
                    this.addOrSelectAccount(account);
                    this.saveAccounts(null);
                    helper.finish();
                });
            } catch (MicrosoftLogin.LoginException exception) {
                if (!"CANCELLED".equals(exception.getMessage())) {
                    helper.error(MicrosoftLogin.describe(exception.getMessage()));
                }
            } catch (InterruptedException exception2) {
                Thread.currentThread().interrupt();
            } catch (RuntimeException | IOException exception3) {
                LOGGER.warn("Microsoft sign-in failed", exception3);
                helper.error(MicrosoftLogin.describe("NETWORK"));
            }
        });
    }

    private void addOrSelectAccount(Account account) {
        List<Account> accounts = this.accounts();

        for (int i = 0; i < accounts.size(); i++) {
            if (accounts.get(i).sameAs(account)) {
                accounts.set(i, account);
                this.selectedIndex = i;
                return;
            }
        }

        accounts.add(account);
        this.selectedIndex = accounts.size() - 1;
    }

    private void login(int i) {
        if (this.client.world == null) {
            Account account = this.accounts().get(i);
            SignInTask helper = this.beginSignIn("Signing in as " + account.name());
            helper.stage(account.microsoft() ? "Checking the Microsoft session…" : "Switching account…");
            EXECUTOR.execute(() -> {
                try {
                    Account account2 = account.microsoft() && !account.accessValid() ? MicrosoftLogin.renew(account) : account;
                    if (helper.cancelled()) {
                        return;
                    }

                    SessionSwitcher.apply(this.client, account2).whenComplete((voidValue, throwable) -> helper.onClient(() -> {
                        if (throwable != null) {
                            LOGGER.warn("Session switch failed", throwable);
                            helper.error("Couldn't switch the session. " + rootCauseMessage(throwable));
                        } else {
                            this.addOrSelectAccount(account2);
                            this.saveAccounts(account2);
                            helper.finish();
                        }
                    }));
                } catch (MicrosoftLogin.LoginException exception) {
                    helper.error(MicrosoftLogin.describe(exception.getMessage()));
                } catch (InterruptedException exception2) {
                    Thread.currentThread().interrupt();
                } catch (RuntimeException | IOException exception3) {
                    LOGGER.warn("Account sign-in failed", exception3);
                    helper.error(MicrosoftLogin.describe("NETWORK"));
                }
            });
        }
    }

    private void deleteSelected() {
        if (this.measuringTimeMs == 0L) {
            this.measuringTimeMs = Util.getMeasuringTimeMs();
        } else {
            this.measuringTimeMs = 0L;
            this.accounts().remove(this.selectedIndex);
            this.saveAccounts(null);
            this.selectedIndex = Math.min(this.selectedIndex, this.accounts().size() - 1);
        }
    }

    private void saveAccounts(Account account) {
        Account account2 = account;
        if (account == null) {
            for (Account account3 : this.accounts()) {
                if (this.isCurrentSession(account3)) {
                    account2 = account3;
                }
            }
        }

        GameAccounts.save(List.copyOf(this.accounts()), account2);
    }

    private static String rootCauseMessage(Throwable throwable) {
        Throwable cause = throwable;

        while (cause.getCause() != null) {
            cause = cause.getCause();
        }

        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) {
            return super.mouseClicked(click, doubled);
        } else {
            MainMenuScreen frameHost = MainMenuScreen.frameHost();
            if (this.state == State.NONE && frameHost != null && MenuOverlay.menuContext() && frameHost.frameClick(click, doubled)) {
                return true;
            } else {
                double d = click.x();
                double d2 = click.y();

                for (ClickTarget data : List.copyOf(this.clickTargets)) {
                    if (data.box().contains(d, d2)) {
                        UiSounds.play(UiSounds.Sound.PRESS);
                        data.action().run();
                        return true;
                    }
                }

                if (this.state != State.NONE) {
                    return true;
                } else if (this.hoveredIndex < 0) {
                    return super.mouseClicked(click, doubled);
                } else {
                    long measuringTimeMs = Util.getMeasuringTimeMs();
                    boolean flag2 = this.hoveredIndex == this.selectedIndex && measuringTimeMs - this.lastClickTime < 350L;
                    this.selectedIndex = this.hoveredIndex;
                    this.measuringTimeMs = 0L;
                    this.lastClickTime = measuringTimeMs;
                    UiSounds.play(UiSounds.Sound.TAB, 1.05F);
                    if (flag2 && this.client.world == null && !this.isCurrentSession(this.accounts().get(this.selectedIndex))) {
                        this.login(this.selectedIndex);
                    }

                    return true;
                }
            }
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (this.state == State.NONE) {
            this.scrollTarget = MathHelper.clamp(this.scrollTarget - (float)verticalAmount * 30.0F, 0.0F, this.maxScroll);
        }

        return true;
    }

    private boolean isNicknameInputActive() {
        return this.state == State.EDITOR && !this.microsoftMode;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (this.state == State.NONE) {
            if (input.key() == 261 && this.hasSelection()) {
                this.deleteSelected();
                return true;
            } else if (input.isEnter() && this.hasSelection() && this.client.world == null) {
                this.login(this.selectedIndex);
                return true;
            } else {
                return super.keyPressed(input);
            }
        } else {
            if (input.isEscape()) {
                this.closeModal();
            } else if (input.isEnter() && this.state == State.EDITOR) {
                this.submitEditor();
            } else if (input.key() == 259 && this.isNicknameInputActive() && !this.textInput.text.isEmpty()) {
                this.textInput.text = input.hasCtrlOrCmd() ? "" : this.textInput.text.substring(0, this.textInput.text.length() - 1);
                UiSounds.play(UiSounds.Sound.CHARACTER_ERASE);
            } else if (input.isPaste() && this.isNicknameInputActive()) {
                this.typeText(this.client.keyboard.getClipboard().strip());
            }

            return true;
        }
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (this.isNicknameInputActive() && input.isValidChar()) {
            this.typeText(input.asString());
            return true;
        } else {
            return super.charTyped(input);
        }
    }

    private void typeText(String text6) {
        if (!text6.isEmpty() && this.textInput.accepts(text6)) {
            this.textInput.text += text6;
            this.errorMessage = "";
            UiSounds.play(UiSounds.Sound.CHARACTER);
        }
    }

    @Override
    public void close() {
        this.closeModal();
        this.client.setScreen(this.parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Environment(EnvType.CLIENT)
    private record ClickTarget(MainMenuScreen.Area box, Runnable action) {
    }

    @Environment(EnvType.CLIENT)
    private final class SignInTask {
        private volatile boolean cancelled;

        void cancel() {
            this.cancelled = true;
        }

        boolean cancelled() {
            return this.cancelled;
        }

        void onClient(Runnable action) {
            AccountManagerScreen.this.client.execute(() -> {
                if (!this.cancelled && AccountManagerScreen.this.signInTask == this) {
                    action.run();
                }
            });
        }

        void stage(String progressStage) {
            this.onClient(() -> AccountManagerScreen.this.progressStage = progressStage);
        }

        void finish() {
            AccountManagerScreen.this.signInTask = null;
            AccountManagerScreen.this.state = State.NONE;
            UiSounds.play(UiSounds.Sound.OPEN);
        }

        void error(String progressError) {
            this.onClient(() -> {
                AccountManagerScreen.this.progressError = progressError;
                UiSounds.play(UiSounds.Sound.CLOSE, 0.8F);
            });
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class TextInput {
        final String label;
        final String placeholder;
        final int maxLength;
        String text = "";

        TextInput(String label, String placeholder, int maxLength) {
            this.label = label;
            this.placeholder = placeholder;
            this.maxLength = maxLength;
        }

        boolean accepts(String text6) {
            return this.text.length() + text6.length() <= this.maxLength
                && text6.chars().allMatch(i -> i == 95 || i < 128 && Character.isLetterOrDigit(i));
        }
    }

    @Environment(EnvType.CLIENT)
    private static enum State {
        NONE,
        EDITOR,
        PROGRESS;
    }

    @Environment(EnvType.CLIENT)
    private static enum Style {
        PRIMARY,
        SECONDARY,
        DANGER;
    }
}
