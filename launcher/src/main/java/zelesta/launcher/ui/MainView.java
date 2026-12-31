package zelesta.launcher.ui;

import com.google.gson.JsonObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.io.RandomAccessFile;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.RotateTransition;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.InvalidationListener;
import javafx.beans.value.ChangeListener;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeLineCap;
import javafx.util.Duration;
import zelesta.launcher.core.AntiDebug;
import zelesta.launcher.core.Api;
import zelesta.launcher.core.BuildInfo;
import zelesta.launcher.core.Configs;
import zelesta.launcher.core.DeviceId;
import zelesta.launcher.core.Dirs;
import zelesta.launcher.core.GameAccounts;
import zelesta.launcher.core.GameInstaller;
import zelesta.launcher.core.GameLink;
import zelesta.launcher.core.GameProcess;
import zelesta.launcher.core.I18n;
import zelesta.launcher.core.JvmGuard;
import zelesta.launcher.core.LogSanitizer;
import zelesta.launcher.core.MicrosoftAuth;
import zelesta.launcher.core.Mods;
import zelesta.launcher.core.ModulePackage;
import zelesta.launcher.core.NativeDelivery;
import zelesta.launcher.core.Nickname;
import zelesta.launcher.core.Profile;

final class MainView {
    private static final double AVATAR_SIZE = 30.0;
    private static final double DOUBLE_72_0 = 72.0;
    private static final PseudoClass LOW = PseudoClass.getPseudoClass("low");
    private static final PseudoClass SELECTED = PseudoClass.getPseudoClass("selected");
    private static final PseudoClass ACTIVE = PseudoClass.getPseudoClass("active");
    private static final PseudoClass DONE = PseudoClass.getPseudoClass("done");
    private static final double SIDEBAR_WIDTH = 232.0;
    private static final double LAUNCH_BUTTON_WIDTH = 220.0;
    private static final double LAUNCH_BUTTON_HEIGHT = 50.0;
    private static final double LAUNCH_ICON_SIZE = 17.0;
    private static final List<String> PAGE_ORDER = List.of("play", "mods", "configs", "settings", "account");
    private final App app;
    private final HBox root = new HBox();
    private final StackPane pagesPane = new StackPane();
    private final Map<String, Node> pages = new LinkedHashMap<>();
    private final Map<String, Node> navItems = new LinkedHashMap<>();
    private final Rectangle navPill = new Rectangle();
    private final StackPane navPane = new StackPane();
    private final JellyPill jellyPill = new JellyPill(this.navPill, this.navPane, true).radius(12.0);
    private final List<Runnable> profileUpdaters = new ArrayList<>();
    private final List<Label> timeLeftLabels = new ArrayList<>();
    private final Timeline clockTimeline;
    private final ChangeListener<Boolean> changeListener = (observableValue, flag3, ticking) -> this.setTicking(ticking);
    private final InvalidationListener avatarListener = observable -> this.refreshProfile();
    private final List<Runnable> tickUpdaters = new ArrayList<>();
    private String currentPage = "play";
    private boolean expiryHandled;
    private Label planLabel;
    private ProgressRing progressRing;
    private Button launchButton;
    private Label launchLabel;
    private StackPane launchIcon;
    private Label statusLabel;
    private Node factsBar;
    private Node stepsNode;
    private final List<StackPane> stepMarks = new ArrayList<>();
    private final List<Region[]> stepLines = new ArrayList<>();
    private final List<VBox> stepItems = new ArrayList<>();
    private Label modsFact;
    private Label memoryFact;
    private Label accountFact;
    private StackPane chipAvatar;
    private Label chipName;
    private boolean launching;
    private int currentStep = -1;
    private ModsPage modsPage;
    private ConfigsPage configsPage;
    private RotateTransition rotateTransition;
    private RotateTransition stepSpinner;
    private static final long MAX_MODULE_BYTES = 134217728L;

    MainView(App app, String currentPage) {
        this.app = app;
        if (PAGE_ORDER.contains(currentPage)) {
            this.currentPage = currentPage;
        }

        this.pages.put("play", this.playPage());
        this.modsPage = new ModsPage(app);
        this.pages.put("mods", this.modsPage.root());
        this.configsPage = new ConfigsPage(app);
        this.pages.put("configs", this.configsPage.root());
        this.pages.put("settings", this.settingsPage());
        this.pages.put("account", this.accountPage());
        this.pagesPane.getStyleClass().add("pages");
        this.pagesPane.getChildren().setAll(this.pages.get(this.currentPage));
        HBox.setHgrow(this.pagesPane, Priority.ALWAYS);
        this.root.getChildren().addAll(this.sidebar(), this.pagesPane);
        this.root.getStyleClass().add("main-root");
        this.clockTimeline = new Timeline(new KeyFrame(Duration.seconds(1.0), actionEvent -> this.tick()));
        this.clockTimeline.setCycleCount(-1);
        this.clockTimeline.play();
        app.stage().showingProperty().addListener(this.changeListener);
        app.avatar.addListener(this.avatarListener);
        this.refreshProfile();
        this.tick();
        this.refreshLaunchButton();
        this.refreshFacts();
    }

    Node root() {
        return this.root;
    }

    String currentPage() {
        return this.currentPage;
    }

    void dispose() {
        this.clockTimeline.stop();
        if (this.rotateTransition != null) {
            this.rotateTransition.stop();
        }

        if (this.stepSpinner != null) {
            this.stepSpinner.stop();
        }

        this.app.stage().showingProperty().removeListener(this.changeListener);
        this.app.avatar.removeListener(this.avatarListener);
    }

    private void setTicking(boolean ticking) {
        if (ticking) {
            this.clockTimeline.play();
            this.tick();
        } else {
            this.clockTimeline.pause();
        }
    }

    private Node sidebar() {
        Label label = Ui.label("Zelesta", "brand");
        HBox hBox = new HBox(label);
        hBox.setAlignment(Pos.CENTER_LEFT);
        hBox.setPadding(new Insets(0.0, 0.0, 0.0, 14.0));
        hBox.setMinHeight(48.0);
        String[][] strings = new String[][]{
            {
                    "play",
                    "M234.49,111.07,90.41,22.94A20,20,0,0,0,60,39.87V216.13a20,20,0,0,0,30.41,16.93l144.08-88.13a19.82,19.82,0,0,0,0-33.86ZM84,208.85V47.15L216.16,128Z",
                    I18n.t("nav.play")
            },
            {
                    "mods",
                    "M222.41,155.16a12,12,0,0,0-11.56-.69A16,16,0,0,1,188,139,16.2,16.2,0,0,1,202.8,124a15.830,15.830,0,0,1,8,1.5A12,12,0,0,0,228,114.7V72a20,20,0,0,0-20-20H176a40.15,40.15,0,0,0-12.62-29.16,39.67,39.67,0,0,0-29.94-10.76,40.08,40.08,0,0,0-37.34,37C96,50.07,96,51,96,52H64A20,20,0,0,0,44,72v28a40.15,40.15,0,0,0-29.16,12.62A40,40,0,0,0,41.1,179.9a28.3,28.3,0,0,0,2.9.1v28a20,20,0,0,0,20,20H208a20,20,0,0,0,20-20V165.31A12,12,0,0,0,222.41,155.16ZM204,204H68V165.31a12,12,0,0,0-17.15-10.84A15.9,15.9,0,0,1,42.8,156,16.2,16.2,0,0,1,28,141.06a16,16,0,0,1,22.82-15.52A12,12,0,0,0,68,114.7V76h42.7a12,12,0,0,0,10.83-17.15A15.9,15.9,0,0,1,120,50.8,16.19,16.19,0,0,1,134.94,36a16,16,0,0,1,15.53,22.81A12,12,0,0,0,161.31,76H204v24c-1,0-1.93,0-2.9.11A40,40,0,0,0,204,180h0Z",
                    I18n.t("nav.mods")
            },
            {
                    "configs",
                    "M216,68H132L105.33,48a20.12,20.12,0,0,0-12-4H40A20,20,0,0,0,20,64V200a20,20,0,0,0,20,20H216.89A19.13,19.13,0,0,0,236,200.89V88A20,20,0,0,0,216,68Zm-4,128H44V68H92l28.8,21.6A12,12,0,0,0,128,92h84Z",
                    I18n.t("nav.configs")
            },
            {
                    "settings",
                    "M128,76a52,52,0,1,0,52,52A52.06,52.06,0,0,0,128,76Zm0,80a28,28,0,1,1,28-28A28,28,0,0,1,128,156Zm113.86-49.57A12,12,0,0,0,236,98.34L208.21,82.49l-.11-31.31a12,12,0,0,0-4.25-9.12,116,116,0,0,0-38-21.41,12,12,0,0,0-9.68.89L128,37.27,99.83,21.53a12,12,0,0,0-9.7-.9,116.06,116.06,0,0,0-38,21.47,12,12,0,0,0-4.24,9.1l-.14,31.34L20,98.35a12,12,0,0,0-5.85,8.11,110.7,110.7,0,0,0,0,43.11A12,12,0,0,0,20,157.66l27.82,15.85.11,31.31a12,12,0,0,0,4.25,9.12,116,116,0,0,0,38,21.41,12,12,0,0,0,9.68-.89L128,218.73l28.14,15.74a12,12,0,0,0,9.7.9,116.06,116.06,0,0,0,38-21.47,12,12,0,0,0,4.24-9.1l.14-31.34,27.81-15.81a12,12,0,0,0,5.85-8.11A110.7,110.7,0,0,0,241.86,106.43Zm-22.63,33.18-26.88,15.28a11.94,11.94,0,0,0-4.55,4.59c-.54,1-1.11,1.93-1.7,2.88a12,12,0,0,0-1.83,6.31L184.13,199a91.83,91.83,0,0,1-21.07,11.87l-27.15-15.19a12,12,0,0,0-5.86-1.53h-.29c-1.14,0-2.3,0-3.44,0a12.08,12.08,0,0,0-6.14,1.51L93,210.82A92.27,92.27,0,0,1,71.88,199l-.11-30.24a12,12,0,0,0-1.83-6.32c-.58-.94-1.16-1.91-1.7-2.88A11.92,11.92,0,0,0,63.7,155L36.8,139.63a86.53,86.53,0,0,1,0-23.24l26.88-15.28a12,12,0,0,0,4.55-4.58c.54-1,1.11-1.94,1.7-2.89a12,12,0,0,0,1.83-6.31L71.87,57A91.83,91.83,0,0,1,92.94,45.17l27.15,15.19a11.92,11.92,0,0,0,6.15,1.52c1.14,0,2.3,0,3.44,0a12.08,12.08,0,0,0,6.14-1.51L163,45.18A92.27,92.27,0,0,1,184.12,57l.11,30.24a12,12,0,0,0,1.83,6.32c.58.94,1.16,1.91,1.7,2.88A11.92,11.92,0,0,0,192.3,101l26.9,15.33A86.53,86.53,0,0,1,219.23,139.61Z",
                    I18n.t("nav.settings")
            }
        };
        VBox vBox = new VBox(2.0);

        for (int i = 0; i < strings.length; i++) {
            String[] strings2 = strings[i];
            Label label9 = Ui.label(strings2[2], "side-text");
            StackPane stackPane = Ui.icon(strings2[1], 16.0);
            stackPane.setTranslateY(1.0);
            HBox graphic = new HBox(14.0, stackPane, label9);
            graphic.setAlignment(Pos.CENTER_LEFT);
            Button node = new Button();
            node.setGraphic(graphic);
            node.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            node.setAlignment(Pos.CENTER_LEFT);
            node.getStyleClass().add("side-item");
            node.setMaxWidth(Double.MAX_VALUE);
            node.setTooltip(new Tooltip(strings2[2] + "  (Ctrl+" + (i + 1) + ")"));
            node.setOnAction(actionEvent -> this.select(strings2[0]));
            node.addEventHandler(MouseEvent.MOUSE_PRESSED, mouseEvent -> {
                if (mouseEvent.isPrimaryButtonDown()) {
                    this.select(strings2[0]);
                }
            });
            Sounds.ownSound(node);
            this.navItems.put(strings2[0], node);
            vBox.getChildren().add(node);
        }

        Node userCard = this.userCard();
        this.navItems.put("account", userCard);
        Region region = new Region();
        region.getStyleClass().add("side-divider");
        VBox.setMargin(region, new Insets(0.0, 12.0, 10.0, 12.0));
        VBox vBox2 = new VBox(0.0, hBox, fixedSpacer(32.0), vBox, Ui.grow(), region, userCard);
        vBox2.setPadding(new Insets(13.0, 14.0, 14.0, 14.0));
        this.navPill.getStyleClass().add("side-pill");
        this.navPane.getChildren().setAll(this.navPill, vBox2);
        this.navPane.setAlignment(Pos.TOP_LEFT);
        Region region2 = new Region();
        region2.getStyleClass().add("sidebar-tint");
        StackPane stackPane6 = new StackPane(this.app.frost(0.0, SIDEBAR_WIDTH), region2, this.navPane);
        stackPane6.getStyleClass().add("sidebar");
        stackPane6.setMinWidth(SIDEBAR_WIDTH);
        stackPane6.setPrefWidth(SIDEBAR_WIDTH);
        stackPane6.setMaxWidth(SIDEBAR_WIDTH);
        stackPane6.setClip(new Rectangle(SIDEBAR_WIDTH, 680.0));
        this.markSelected(this.currentPage);
        this.navPane.sceneProperty().addListener((observableValue, scene, scene2) -> {
            if (scene2 != null) {
                Platform.runLater(() -> {
                    this.navPane.applyCss();
                    this.navPane.layout();
                    this.jellyPill.to(this.navItems.get(this.currentPage), false);
                });
            }
        });
        return stackPane6;
    }

    private Node userCard() {
        StackPane stackPane = new StackPane();
        Label label = Ui.label(this.username(), "user-name");
        this.planLabel = Ui.label("", "user-plan");
        VBox vBox = new VBox(0.0, label, this.planLabel);
        vBox.setAlignment(Pos.CENTER_LEFT);
        vBox.setMinWidth(0.0);
        HBox.setHgrow(vBox, Priority.ALWAYS);
        StackPane stackPane6 = Ui.icon(
            "M184.49,136.49l-80,80a12,12,0,0,1-17-17L159,128,87.51,56.49a12,12,0,1,1,17-17l80,80A12,12,0,0,1,184.49,136.49Z", 12.0
        );
        stackPane6.getStyleClass().add("user-chevron");
        HBox hBox = new HBox(7.0, stackPane, vBox, stackPane6);
        hBox.setAlignment(Pos.CENTER_LEFT);
        hBox.getStyleClass().addAll("user-card", "clickable-tile");
        hBox.setCursor(Cursor.HAND);
        hBox.setOnMouseClicked(mouseEvent -> this.select("account"));
        Ui.fluidButton(hBox, 1.0, 0.97, false);
        Tooltip.install(hBox, new Tooltip(I18n.t("nav.account") + "  (Ctrl+5)"));
        this.profileUpdaters.add(() -> {
            label.setText(this.username());
            stackPane.getChildren().setAll(Ui.avatar(this.username(), 30.0, this.app.avatar.get()));
        });
        return hBox;
    }

    private String username() {
        Profile profile = this.profile();
        return profile != null && profile.username() != null ? profile.username() : "Player";
    }

    private void markSelected(String text) {
        this.navItems.forEach((text2, node) -> node.pseudoClassStateChanged(SELECTED, text2.equals(text)));
    }

    void select(String currentPage) {
        if (this.pages.containsKey(currentPage)) {
            this.markSelected(currentPage);
            this.jellyPill.to(this.navItems.get(currentPage), true);
            if (!currentPage.equals(this.currentPage)) {
                int i = PAGE_ORDER.indexOf(currentPage) > PAGE_ORDER.indexOf(this.currentPage) ? 1 : -1;
                Node page = this.pages.get(this.currentPage);
                this.currentPage = currentPage;
                this.app.updateDrift();
                Sounds.play(Sounds.Sound.NAV);
                if ("mods".equals(currentPage) && this.modsPage != null) {
                    this.modsPage.refresh();
                }

                if ("configs".equals(currentPage) && this.configsPage != null) {
                    this.configsPage.refresh();
                }

                if ("play".equals(currentPage)) {
                    this.refreshFacts();
                }

                Node node = this.pages.get(currentPage);
                page.setMouseTransparent(true);
                node.setMouseTransparent(false);
                Ui.pageOut(page, i, () -> {
                    if (page != this.pages.get(this.currentPage)) {
                        this.pagesPane.getChildren().remove(page);
                    }
                });
                if (!this.pagesPane.getChildren().contains(node)) {
                    this.pagesPane.getChildren().add(node);
                }

                node.toFront();
                Ui.pageIn(node, i);
            }
        }
    }

    void refreshProfile() {
        this.profileUpdaters.forEach(Runnable::run);
    }

    private Profile profile() {
        return this.app.profile;
    }

    private static Region fixedSpacer(double prefHeightInternal) {
        Region region = new Region();
        region.setMinHeight(prefHeightInternal);
        region.setPrefHeight(prefHeightInternal);
        return region;
    }

    private Node playPage() {
        this.progressRing = new ProgressRing(250.0, 188.0);
        this.progressRing.logo().setMouseTransparent(true);
        this.launchIcon = new StackPane();
        this.launchIcon.setMinSize(17.0, 17.0);
        this.launchIcon.setMaxSize(17.0, 17.0);
        this.launchLabel = Ui.label("", "launch-label");
        HBox hBox = new HBox(10.0, this.launchIcon, this.launchLabel);
        hBox.setAlignment(Pos.CENTER);
        hBox.setMinWidth(218.0);
        hBox.setPrefWidth(218.0);
        hBox.setMaxWidth(218.0);
        hBox.setPadding(new Insets(0.0, 4.0, 0.0, 0.0));
        hBox.setMouseTransparent(true);
        this.launchButton = new Button();
        this.launchButton.setGraphic(hBox);
        this.launchButton.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        this.launchButton.setAlignment(Pos.CENTER);
        this.launchButton.getStyleClass().add("launch-action-btn");
        this.launchButton.setMinSize(220.0, 50.0);
        this.launchButton.setPrefSize(220.0, 50.0);
        this.launchButton.setMaxSize(220.0, 50.0);
        this.launchButton.setOnAction(actionEvent -> this.launch());
        StackPane stackPane = new StackPane(this.launchButton);
        stackPane.setMaxSize(220.0, 50.0);
        this.launchFeedback(stackPane);
        this.factsBar = this.factsBar();
        this.stepsNode = this.buildSteps();
        this.stepsNode.setOpacity(0.0);
        this.stepsNode.setVisible(false);
        StackPane stackPane6 = new StackPane(this.factsBar, this.stepsNode);
        stackPane6.setAlignment(Pos.CENTER);
        stackPane6.setMinHeight(76.0);
        stackPane6.setPrefHeight(76.0);
        stackPane6.setMaxWidth(540.0);
        this.statusLabel = Ui.centered(Ui.label("", "launch-status"));
        this.statusLabel.setMinHeight(18.0);
        this.statusLabel.setMaxWidth(520.0);
        VBox vBox = new VBox(
            0.0,
            this.progressRing,
            fixedSpacer(20.0),
            stackPane,
            fixedSpacer(12.0),
            this.accountChip(),
            fixedSpacer(16.0),
            stackPane6,
            fixedSpacer(10.0),
            this.statusLabel
        );
        vBox.setAlignment(Pos.CENTER);
        vBox.setFillWidth(false);
        vBox.setTranslateY(-4.0);
        StackPane stackPane7 = new StackPane(vBox);
        stackPane7.getStyleClass().add("play-page");
        stackPane7.setPadding(new Insets(24.0, 56.0, 24.0, 24.0));
        return stackPane7;
    }

    private Node accountChip() {
        this.chipAvatar = new StackPane();
        this.chipAvatar.setMinSize(22.0, 22.0);
        this.chipAvatar.setMaxSize(22.0, 22.0);
        this.chipName = Ui.label("", "account-chip-name");
        StackPane stackPane = Ui.icon(
            "M184.49,136.49l-80,80a12,12,0,0,1-17-17L159,128,87.51,56.49a12,12,0,1,1,17-17l80,80A12,12,0,0,1,184.49,136.49Z", 11.0
        );
        stackPane.setRotate(90.0);
        HBox hBox = new HBox(8.0, this.chipAvatar, this.chipName, stackPane);
        hBox.setAlignment(Pos.CENTER);
        hBox.getStyleClass().addAll("account-chip", "clickable-tile");
        hBox.setCursor(Cursor.HAND);
        hBox.setMaxWidth(Double.NEGATIVE_INFINITY);
        hBox.setOnMouseClicked(mouseEvent -> this.openAccounts());
        Ui.fluidButton(hBox, 1.0, 0.96, false);
        return hBox;
    }

    private void paintAccountChip(GameAccounts.Account account) {
        if (this.chipName != null) {
            if (account == null) {
                this.chipName.setText(this.app.text("Add account", "Dodaj konto"));
                this.chipAvatar
                    .getChildren()
                    .setAll(
                        Ui.icon(
                            "M234.38,210a123.36,123.36,0,0,0-60.78-53.23,76,76,0,1,0-91.2,0A123.36,123.36,0,0,0,21.62,210a12,12,0,1,0,20.77,12c18.12-31.32,50.12-50,85.61-50s67.49,18.69,85.61,50a12,12,0,0,0,20.77-12ZM76,96a52,52,0,1,1,52,52A52.06,52.06,0,0,1,76,96Z",
                            14.0
                        )
                    );
            } else {
                this.chipName.setText(account.name);
                Image image = SkinHeads.cached(account);
                if (image != null) {
                    this.chipAvatar.getChildren().setAll(SkinHeads.view(image, 22.0));
                } else {
                    this.chipAvatar.getChildren().setAll(Ui.avatar(account.name, 22.0));
                    this.app.async(() -> SkinHeads.load(account), image2 -> {
                        if (account == this.app.accounts.selectedAccount()) {
                            this.chipAvatar.getChildren().setAll(SkinHeads.view(image2, 22.0));
                        }
                    }, exception -> System.err.println("[Launcher] Skin: " + exception.getClass().getSimpleName()));
                }
            }
        }
    }

    private Node factsBar() {
        this.memoryFact = Ui.label("", "fact-value");
        this.modsFact = Ui.label("", "fact-value");
        this.accountFact = Ui.label("", "fact-value");
        HBox hBox = new HBox(
            this.fact(
                "M232,52H24A20,20,0,0,0,4,72V200a12,12,0,0,0,24,0V188H48v12a12,12,0,0,0,24,0V188H92v12a12,12,0,0,0,24,0V188h24v12a12,12,0,0,0,24,0V188h20v12a12,12,0,0,0,24,0V188h20v12a12,12,0,0,0,24,0V72A20,20,0,0,0,232,52ZM28,76H228v88H28Zm92,64V100a12,12,0,0,0-12-12H56a12,12,0,0,0-12,12v40a12,12,0,0,0,12,12h52A12,12,0,0,0,120,140ZM96,128H68V112H96Zm52,24h52a12,12,0,0,0,12-12V100a12,12,0,0,0-12-12H148a12,12,0,0,0-12,12v40A12,12,0,0,0,148,152Zm12-40h28v16H160Z",
                this.app.text("Memory", "Pamięć"),
                this.memoryFact,
                () -> this.select("settings")
            ),
            factDivider(),
            this.fact(
                "M222.41,155.16a12,12,0,0,0-11.56-.69A16,16,0,0,1,188,139,16.2,16.2,0,0,1,202.8,124a15.830,15.830,0,0,1,8,1.5A12,12,0,0,0,228,114.7V72a20,20,0,0,0-20-20H176a40.15,40.15,0,0,0-12.62-29.16,39.67,39.67,0,0,0-29.94-10.76,40.08,40.08,0,0,0-37.34,37C96,50.07,96,51,96,52H64A20,20,0,0,0,44,72v28a40.15,40.15,0,0,0-29.16,12.62A40,40,0,0,0,41.1,179.9a28.3,28.3,0,0,0,2.9.1v28a20,20,0,0,0,20,20H208a20,20,0,0,0,20-20V165.31A12,12,0,0,0,222.41,155.16ZM204,204H68V165.31a12,12,0,0,0-17.15-10.84A15.9,15.9,0,0,1,42.8,156,16.2,16.2,0,0,1,28,141.06a16,16,0,0,1,22.82-15.52A12,12,0,0,0,68,114.7V76h42.7a12,12,0,0,0,10.83-17.15A15.9,15.9,0,0,1,120,50.8,16.19,16.19,0,0,1,134.94,36a16,16,0,0,1,15.53,22.81A12,12,0,0,0,161.31,76H204v24c-1,0-1.93,0-2.9.11A40,40,0,0,0,204,180h0Z",
                this.app.text("Mods", "Mody"),
                this.modsFact,
                () -> this.select("mods")
            ),
            factDivider(),
            this.fact(
                "M234.38,210a123.36,123.36,0,0,0-60.78-53.23,76,76,0,1,0-91.2,0A123.36,123.36,0,0,0,21.62,210a12,12,0,1,0,20.77,12c18.12-31.32,50.12-50,85.61-50s67.49,18.69,85.61,50a12,12,0,0,0,20.77-12ZM76,96a52,52,0,1,1,52,52A52.06,52.06,0,0,1,76,96Z",
                this.app.text("Account", "Konto"),
                this.accountFact,
                this::openAccounts
            )
        );
        hBox.getStyleClass().add("facts-bar");
        hBox.setAlignment(Pos.CENTER);
        hBox.setPrefWidth(540.0);
        hBox.setMaxSize(540.0, Double.NEGATIVE_INFINITY);
        return hBox;
    }

    private static Region factDivider() {
        Region region = new Region();
        region.getStyleClass().add("facts-divider");
        region.setMinWidth(1.0);
        region.setMaxWidth(1.0);
        region.setPrefHeight(30.0);
        region.setMaxHeight(30.0);
        return region;
    }

    private VBox fact(String content, String text2, Label label, Runnable action) {
        StackPane stackPane = Ui.icon(content, 13.0);
        Label label9 = Ui.label(text2, "fact-name");
        HBox hBox = new HBox(6.0, stackPane, label9);
        hBox.setAlignment(Pos.CENTER);
        Ui.centered(label);
        VBox vBox = new VBox(4.0, hBox, label);
        vBox.setAlignment(Pos.CENTER);
        vBox.getStyleClass().addAll("fact-cell", "clickable-tile");
        vBox.setCursor(Cursor.HAND);
        vBox.setMinWidth(0.0);
        vBox.setPrefWidth(160.0);
        HBox.setHgrow(vBox, Priority.ALWAYS);
        vBox.setMaxWidth(Double.MAX_VALUE);
        vBox.setOnMouseClicked(mouseEvent -> action.run());
        Ui.fluidButton(vBox, 1.0, 0.96, false);
        return vBox;
    }

    private void refreshFacts() {
        if (this.memoryFact != null) {
            this.memoryFact.setText((this.app.settings.ramMb / 1024) + " GB");
            GameAccounts.Account selectedAccount = this.app.accounts.selectedAccount();
            this.accountFact.setText(selectedAccount == null ? this.app.text("Add one", "Dodaj") : selectedAccount.name);
            this.paintAccountChip(selectedAccount);
            this.app.async(Mods::listMods, installedMods -> {
                long count = installedMods.stream().filter(Mods.InstalledMod::enabled).count();
                Label modsFact = this.modsFact;
                String text;
                if (installedMods.isEmpty()) {
                    text = this.app.text("None yet", "Brak");
                } else {
                    text = this.app.text(count + " of " + installedMods.size() + " on", count + " z " + installedMods.size() + " wł.");
                }

                modsFact.setText(text);
            }, exception -> this.modsFact.setText(""));
        }
    }

    private Node buildSteps() {
        String[] strings = new String[]{
            this.app.text("Game files", "Pliki gry"),
            this.app.text("License", "Licencja"),
            this.app.text("Download", "Pobieranie"),
            this.app.text("Start", "Start")
        };
        HBox hBox = new HBox(0.0);
        hBox.setAlignment(Pos.TOP_CENTER);

        for (int i = 0; i < strings.length; i++) {
            StackPane stackPane = new StackPane();
            stackPane.setMinSize(22.0, 22.0);
            stackPane.setMaxSize(22.0, 22.0);
            stackPane.getStyleClass().add("step-mark");
            Region region = new Region();
            Region region2 = new Region();

            for (Region region3 : new Region[]{region, region2}) {
                region3.getStyleClass().add("step-line");
                region3.setMinHeight(2.0);
                region3.setMaxHeight(2.0);
                HBox.setHgrow(region3, Priority.ALWAYS);
                region3.setMaxWidth(Double.MAX_VALUE);
            }

            if (i == 0) {
                region.setVisible(false);
            }

            if (i == strings.length - 1) {
                region2.setVisible(false);
            }

            HBox hBox2 = new HBox(8.0, region, stackPane, region2);
            hBox2.setAlignment(Pos.CENTER);
            Label centered = Ui.centered(Ui.label(strings[i], "step-text"));
            VBox vBox = new VBox(9.0, hBox2, centered);
            vBox.setAlignment(Pos.TOP_CENTER);
            vBox.getStyleClass().add("step-cell");
            HBox.setHgrow(vBox, Priority.ALWAYS);
            vBox.setMaxWidth(Double.MAX_VALUE);
            vBox.setPrefWidth(130.0);
            hBox.getChildren().add(vBox);
            this.stepMarks.add(stackPane);
            this.stepLines.add(new Region[]{region, region2});
            this.stepItems.add(vBox);
        }

        hBox.setMaxWidth(540.0);
        return hBox;
    }

    private void showSteps(boolean flag3) {
        Node node = flag3 ? this.stepsNode : this.factsBar;
        Node node4 = flag3 ? this.factsBar : this.stepsNode;
        if (!node.isVisible() || !(node.getOpacity() > 0.99) || node4.isVisible()) {
            Spring spring = Ui.spring(node4, "opacity", node4.opacityProperty(), 1.0, 0.25);
            spring.onRest(() -> node4.setVisible(false));
            spring.to(0.0);
            node.setVisible(true);
            Ui.enter(node, flag3 ? 10.0 : -10.0);
        }
    }

    private void showStep(int currentStep, String text) {
        if (currentStep != this.currentStep) {
            this.currentStep = currentStep;
            if (this.stepSpinner != null) {
                this.stepSpinner.stop();
            }

            this.stepSpinner = null;

            for (int j = 0; j < this.stepMarks.size(); j++) {
                this.updateStepMark(j, currentStep);
            }
        }

        if (this.statusLabel != null && text != null) {
            this.statusLabel.setText(text);
        }
    }

    private void updateStepMark(int i, int i2) {
        StackPane stepMark = this.stepMarks.get(i);
        VBox vBox = this.stepItems.get(i);
        boolean flag3 = i < i2;
        boolean flag4 = vBox.getPseudoClassStates().contains(DONE);
        vBox.pseudoClassStateChanged(DONE, flag3);
        vBox.pseudoClassStateChanged(ACTIVE, i == i2);
        this.stepLines.get(i)[0].pseudoClassStateChanged(DONE, i <= i2);
        this.stepLines.get(i)[1].pseudoClassStateChanged(DONE, i < i2);
        if (flag3) {
            if (!flag4 || stepMark.getChildren().isEmpty()) {
                StackPane node = Ui.icon(
                    "M232.49,80.49l-128,128a12,12,0,0,1-17,0l-56-56a12,12,0,1,1,17-17L96,183,215.51,63.51a12,12,0,0,1,17,17Z", 12.0
                );
                stepMark.getChildren().setAll(node);
                Ui.pop(node, 0.3);
            }
        } else if (i == i2) {
            Arc arc = new Arc(11.0, 11.0, 8.0, 8.0, 90.0, -250.0);
            arc.setType(ArcType.OPEN);
            arc.setStrokeLineCap(StrokeLineCap.ROUND);
            arc.getStyleClass().add("step-spin");
            Pane pane = new Pane(arc);
            pane.setMinSize(22.0, 22.0);
            pane.setMaxSize(22.0, 22.0);
            this.stepSpinner = new RotateTransition(Duration.millis(800.0), pane);
            this.stepSpinner.setByAngle(360.0);
            this.stepSpinner.setInterpolator(Interpolator.LINEAR);
            this.stepSpinner.setCycleCount(-1);
            this.stepSpinner.play();
            stepMark.getChildren().setAll(pane);
        } else {
            Circle circle = new Circle(11.0, 11.0, 8.0);
            circle.getStyleClass().add("step-pending");
            stepMark.getChildren().setAll(new Pane(circle));
        }
    }

    private void completeSteps() {
        if (this.stepSpinner != null) {
            this.stepSpinner.stop();
        }

        this.stepSpinner = null;
        if (this.currentStep != this.stepMarks.size()) {
            this.currentStep = this.stepMarks.size();

            for (int i = 0; i < this.stepMarks.size(); i++) {
                this.updateStepMark(i, this.stepMarks.size());
            }
        }
    }

    private void launchFeedback(Node node) {
        this.launchButton.addEventHandler(MouseEvent.MOUSE_ENTERED, mouseEvent -> {
            if (!this.isGameBusy()) {
                this.progressRing.lit(true);
            }
        });
        this.launchButton.addEventHandler(MouseEvent.MOUSE_EXITED, mouseEvent2 -> {
            if (!this.isGameBusy()) {
                this.progressRing.lit(false);
            }
        });
        this.launchButton.addEventHandler(MouseEvent.MOUSE_PRESSED, mouseEvent3 -> Ui.scaleTo(node, 0.96));
        this.launchButton.addEventHandler(MouseEvent.MOUSE_RELEASED, mouseEvent4 -> Ui.scaleTo(node, 1.0));
    }

    private boolean isGameBusy() {
        return this.launching || this.app.game != null && this.app.game.isAlive();
    }

    private Node settingsPage() {
        Slider slider = new Slider(2048.0, 16384.0, this.app.settings.ramMb);
        slider.setMajorTickUnit(1024.0);
        slider.setMinorTickCount(0);
        slider.setSnapToTicks(false);
        slider.setBlockIncrement(1024.0);
        slider.setPrefWidth(200.0);
        Ui.Figures figures = new Ui.Figures(52.0);
        figures.setText((this.app.settings.ramMb / 1024) + " GB");
        Spring spring = Ui.spring(slider, "value", slider.valueProperty(), 1.0, 0.3);
        Consumer<Double> consumer = d -> {
            double d2 = Math.max(2048.0, Math.min(16384.0, d));
            double target = Math.round(d2 / 1024.0) * 1024.0;
            spring.onRest(() -> this.applyRam(slider));
            spring.to(target);
        };
        Ui.fluidSlider(slider, 1024.0);
        slider.valueProperty().addListener((observableValue, number, number2) -> {
            figures.setText(Math.round(number2.doubleValue() / 1024.0) + " GB");
        });
        slider.setOnMouseReleased(mouseEvent -> consumer.accept(slider.getValue()));
        slider.setOnKeyReleased(keyEvent -> consumer.accept(slider.getValue()));
        slider.valueChangingProperty().addListener((observableValue2, flag3, flag4) -> {
            if (!flag4) {
                consumer.accept(slider.getValue());
            }
        });
        HBox hBox = new HBox(14.0, slider, figures);
        hBox.setAlignment(Pos.CENTER_RIGHT);
        Button node = Ui.button(this.app.text("Manage", "Zarządzaj"), "ghost-button", "small-btn");
        node.setOnAction(actionEvent -> this.openAccounts());
        Ui.ToggleSwitch toggleSwitch = new Ui.ToggleSwitch(this.app.settings.jvmOptimization);
        toggleSwitch.selectedProperty().addListener((observableValue3, flag5, jvmOptimization) -> {
            this.app.settings.jvmOptimization = jvmOptimization;
            this.saveSettings();
        });
        Ui.ToggleSwitch toggleSwitch2 = new Ui.ToggleSwitch(IntroPrefs.enabled());
        toggleSwitch2.selectedProperty().addListener((observableValue4, flag6, enabled) -> IntroPrefs.setEnabled(enabled));
        Ui.ToggleSwitch toggleSwitch3 = new Ui.ToggleSwitch(this.app.settings.closeOnLaunch);
        toggleSwitch3.selectedProperty().addListener((observableValue5, flag8, closeOnLaunch) -> {
            this.app.settings.closeOnLaunch = closeOnLaunch;
            this.saveSettings();
        });
        List<HBox> hBoxs = new ArrayList<>(
            List.of(
                Ui.row(
                    this.app.text("Memory", "Pamięć"),
                    this.app
                        .text(
                            "RAM for Minecraft. 4 to 6 GB suits most PCs.",
                            "RAM dla Minecrafta. 4 do 6 GB wystarczy większości komputerów."
                        ),
                    hBox
                ),
                Ui.row(
                    this.app.text("Minecraft accounts", "Konta Minecraft"),
                    this.app.text("Microsoft or offline. Also switchable in game.", "Microsoft lub offline. Można je też zmienić w grze."),
                    node
                ),
                Ui.row(
                    this.app.text("Optimized Java flags", "Zoptymalizowane flagi Javy"),
                    this.app
                        .text("Tuned garbage collection for steadier frame times.", "Dostrojony garbage collector dla równiejszych klatek."),
                    toggleSwitch
                ),
                Ui.row(
                    this.app.text("Start and close intro", "Intro przy starcie i zamknięciu"),
                    this.app
                        .text(
                            "Zelesta animation and voice when the game opens and closes.",
                            "Animacja i głos Zelesty przy otwieraniu i zamykaniu gry."
                        ),
                    toggleSwitch2
                ),
                Ui.row(
                    this.app.text("Hide launcher while playing", "Ukryj launcher podczas gry"),
                    this.app
                        .text("Use the tray icon to reopen it while Minecraft is running.", "W trakcie gry możesz go otworzyć z zasobnika."),
                    toggleSwitch3
                )
            )
        );
        VBox vBox = Ui.group(this.app.text("Game", "Gra"), hBoxs.toArray(Node[]::new));
        Ui.ToggleSwitch toggleSwitch4 = new Ui.ToggleSwitch(Sounds.effectsOn());
        toggleSwitch4.selectedProperty().addListener((observableValue6, flag9, effects) -> Sounds.setEffects(effects));
        Slider slider2 = new Slider(0.0, 100.0, Sounds.volume() * 100.0);
        slider2.setPrefWidth(200.0);
        Ui.fluidSlider(slider2, 1.0);
        slider2.valueProperty().addListener((observableValue7, number3, number4) -> Sounds.setVolume(number4.doubleValue() / 100.0, !slider2.isValueChanging()));
        slider2.valueChangingProperty().addListener((observableValue8, flag11, flag12) -> {
            if (!flag12) {
                Sounds.setVolume(slider2.getValue() / 100.0, true);
            }
        });
        Ui.Figures figures2 = new Ui.Figures(52.0);
        figures2.setText(Math.round(slider2.getValue()) + "%");
        slider2.valueProperty().addListener((observableValue9, number5, number6) -> {
            figures2.setText(Math.round(number6.doubleValue()) + "%");
        });
        HBox hBox2 = new HBox(14.0, slider2, figures2);
        hBox2.setAlignment(Pos.CENTER_RIGHT);
        VBox vBox2 = Ui.group(
            this.app.text("Sound", "Dźwięk"),
            Ui.row(this.app.text("Interface sounds", "Dźwięki interfejsu"), null, toggleSwitch4),
            Ui.row(this.app.text("Volume", "Głośność"), null, hBox2)
        );
        VBox vBox3 = Ui.group(
            this.app.text("General", "Ogólne"),
            Ui.row(I18n.t("settings.language"), null, LanguagePicker.create(this.app)),
            Ui.row(this.app.text("Configs folder", "Folder configów"), null, this.openButton(Configs.DIR)),
            Ui.row(this.app.text("Mods folder", "Folder modów"), null, this.openButton(Dirs.MODS)),
            Ui.row(
                this.app.text("Logs folder", "Folder logów"),
                this.app.text("latest-game.log holds the last game session.", "latest-game.log to log ostatniej sesji gry."),
                this.openButton(Dirs.LOGS)
            )
        );
        Label centered = Ui.centered(Ui.label("Zelesta Launcher " + BuildInfo.VERSION, "page-footnote"));
        VBox vBox4 = new VBox(26.0, Ui.pageHeader(I18n.t("settings.title"), null), vBox, vBox2, vBox3, centered);
        Ui.stagger(vBox4.getChildren().subList(1, vBox4.getChildren().size()), 12.0);
        return this.scrollPage(vBox4);
    }

    private Button openButton(Path path) {
        Button button = Ui.button(this.app.text("Open", "Otwórz"), "ghost-button", "small-btn");
        button.setOnAction(actionEvent -> this.app.openFolder(path));
        return button;
    }

    private Node scrollPage(VBox vBox) {
        vBox.setMaxWidth(720.0);
        vBox.setFillWidth(true);
        StackPane node = new StackPane(vBox);
        node.setAlignment(Pos.TOP_CENTER);
        node.setPadding(new Insets(40.0, 40.0, 36.0, 40.0));
        ScrollPane scrollPane = Ui.scroll(node);
        Ui.keepCentered(scrollPane, node);
        StackPane stackPane = new StackPane(scrollPane);
        stackPane.getStyleClass().add("page");
        return stackPane;
    }

    private Node accountPage() {
        StackPane stackPane = new StackPane();
        Label label = Ui.label(this.username(), "account-username");
        Label label9 = Ui.label("", "badge");
        Label label10 = Ui.label(I18n.t("account.verified"), "verified-badge");
        label10.setGraphic(
            Ui.icon("M232.49,80.49l-128,128a12,12,0,0,1-17,0l-56-56a12,12,0,1,1,17-17L96,183,215.51,63.51a12,12,0,0,1,17,17Z", 11.0)
        );
        HBox hBox = new HBox(8.0, label9, label10);
        hBox.setAlignment(Pos.CENTER_LEFT);
        VBox vBox = new VBox(8.0, label, hBox);
        vBox.setAlignment(Pos.CENTER_LEFT);
        HBox hBox2 = new HBox(20.0, stackPane, vBox);
        hBox2.setAlignment(Pos.CENTER_LEFT);
        hBox2.getStyleClass().add("account-hero");
        Label node = Ui.label("", "row-value");
        Label label12 = Ui.label("", "row-value");
        this.timeLeftLabels.add(label12);
        Label label13 = Ui.label("Offline", "row-value", "device-id");
        Button button = Ui.iconButton(
            "M216,28H88A12,12,0,0,0,76,40V76H40A12,12,0,0,0,28,88V216a12,12,0,0,0,12,12H168a12,12,0,0,0,12-12V180h36a12,12,0,0,0,12-12V40A12,12,0,0,0,216,28ZM156,204H52V100H156Zm48-48H180V88a12,12,0,0,0-12-12H100V52H204Z",
            this.app.text("Copy device ID", "Kopiuj ID urządzenia")
        );
        button.setDisable(true);
        // Vendor HWID/DeviceId lookup disabled (DeviceId class kept).
        HBox.setMargin(button, new Insets(-8.0, -8.0, -8.0, 0.0));
        HBox hBox3 = new HBox(4.0, label13, button);
        hBox3.setAlignment(Pos.CENTER_RIGHT);
        this.profileUpdaters.add(() -> {
            Profile profile = this.profile();
            if (profile != null) {
                label.setText(profile.username());
                stackPane.getChildren().setAll(Ui.avatar(profile.username(), 72.0, this.app.avatar.get()));
                String role = profile.role().toLowerCase(Locale.ROOT);
                label9.setText(role.isEmpty() ? "" : Character.toUpperCase(role.charAt(0)) + role.substring(1));
                label9.getStyleClass().setAll("badge", "badge-" + role);
                node.setText(this.planName(profile));
            }
        });
        VBox vBox2 = Ui.group(
            this.app.text("License", "Licencja"),
            Ui.row(this.app.text("Plan", "Plan"), null, node),
            Ui.row(this.app.text("Time left", "Pozostały czas"), null, label12),
            Ui.row(
                this.app.text("This computer", "Ten komputer"),
                this.app
                    .text(
                        "Your license is bound to one device. Staff can move it if you change PC.",
                        "Licencja jest przypisana do jednego urządzenia. Administracja może ją przenieść przy zmianie komputera."
                    ),
                Ui.label(I18n.t("account.verified"), "row-value")
            ),
            Ui.row(this.app.text("Device ID", "ID urządzenia"), null, hBox3)
        );
        VBox vBox3 = Ui.group("Discord", this.discordRow());
        Button button3 = Ui.action(
            I18n.t("account.dashboard"),
            "M234.38,210a123.36,123.36,0,0,0-60.78-53.23,76,76,0,1,0-91.2,0A123.36,123.36,0,0,0,21.62,210a12,12,0,1,0,20.77,12c18.12-31.32,50.12-50,85.61-50s67.49,18.69,85.61,50a12,12,0,0,0,20.77-12ZM76,96a52,52,0,1,1,52,52A52.06,52.06,0,0,1,76,96Z",
            "primary-button"
        );
        button3.setOnAction(actionEvent2 -> {
            this.app.openUrl(BuildInfo.WEBSITE + "/dashboard");
        });
        Button button4 = Ui.action(
            I18n.t("nav.logout"),
            "M124,216a12,12,0,0,1-12,12H48a12,12,0,0,1-12-12V40A12,12,0,0,1,48,28h64a12,12,0,0,1,0,24H60V204h52A12,12,0,0,1,124,216Zm108.49-96.49-40-40a12,12,0,0,0-17,17L195,116H112a12,12,0,0,0,0,24h83l-19.52,19.51a12,12,0,0,0,17,17l40-40A12,12,0,0,0,232.49,119.51Z",
            "ghost-button",
            "danger-hover"
        );
        button4.setOnAction(actionEvent3 -> this.app.logout(null));
        HBox hBox4 = new HBox(10.0, button3, button4);
        hBox4.setAlignment(Pos.CENTER_LEFT);
        VBox vBox4 = new VBox(26.0, Ui.pageHeader(I18n.t("account.title"), null), hBox2, vBox3, vBox2, hBox4);
        Ui.stagger(vBox4.getChildren().subList(1, vBox4.getChildren().size()), 12.0);
        return this.scrollPage(vBox4);
    }

    private Node discordRow() {
        Ui.ToggleSwitch toggleSwitch = new Ui.ToggleSwitch(this.app.presence.enabled());
        toggleSwitch.selectedProperty().addListener((observableValue, flag3, discordStatus) -> this.app.setDiscordStatus(discordStatus));
        Label label = Ui.label("", "discord-state");
        label.setGraphic(
            Ui.icon(
                "M108,136a16,16,0,1,1-16-16A16,16,0,0,1,108,136Zm56-16a16,16,0,1,0,16,16A16,16,0,0,0,164,120Zm76.07,76.56-67,29.71A20.15,20.15,0,0,1,146,214.9l-8.54-23.13c-3.13.14-6.27.24-9.45.24s-6.32-.1-9.45-.24L110,214.9a20.19,20.19,0,0,1-27.08,11.37l-67-29.71A19.93,19.93,0,0,1,4.62,173.41L34.15,57A20,20,0,0,1,50.37,42.19l36.06-5.93A20.26,20.26,0,0,1,109.22,51.1l4.41,17.41c4.74-.33,9.52-.51,14.37-.51s9.63.18,14.37.51l4.41-17.41a20.25,20.25,0,0,1,22.79-14.84l36.06,5.93A20,20,0,0,1,221.85,57l29.53,116.38A19.93,19.93,0,0,1,240.07,196.56ZM227.28,176,199.23,65.46l-30.07-4.94-2.84,11.17c2.9.58,5.78,1.2,8.61,1.92a12,12,0,1,1-5.86,23.27A168.43,168.43,0,0,0,128,92a168.43,168.43,0,0,0-41.07,4.88,12,12,0,0,1-5.86-23.27c2.83-.72,5.71-1.34,8.61-1.92L86.85,60.52,56.77,65.46,28.72,176l60.22,26.7,5-13.57c-4.37-.76-8.67-1.65-12.88-2.71a12,12,0,0,1,5.86-23.28A168.43,168.43,0,0,0,128,168a168.43,168.43,0,0,0,41.07-4.88,12,12,0,0,1,5.86,23.28c-4.21,1.06-8.51,1.95-12.88,2.71l5,13.57Z",
                15.0
            )
        );
        label.setGraphicTextGap(7.0);
        label.setMinWidth(Double.NEGATIVE_INFINITY);
        HBox hBox = new HBox(14.0, label, toggleSwitch);
        hBox.setAlignment(Pos.CENTER_RIGHT);
        HBox hBox2 = Ui.row(this.app.text("Discord status", "Status na Discordzie"), "", hBox);
        Label lookup = (Label)hBox2.lookup(".row-detail");
        Label label10 = Ui.wrap(Ui.label("", "row-detail"));
        ((VBox)lookup.getParent()).getChildren().add(label10);
        this.tickUpdaters
            .add(
                () -> {
                    DiscordPresence.User user = this.app.presence.user();
                    boolean enabled = this.app.presence.enabled();
                    boolean flag5 = enabled && this.app.presence.connected();
                    label.pseudoClassStateChanged(SELECTED, flag5);
                    label.setText(
                        !enabled
                            ? this.app.text("Off", "Wyłączony")
                            : (flag5 ? this.app.text("Connected", "Połączono") : this.app.text("Waiting for Discord", "Czekam na Discorda"))
                    );
                    if (this.app.gameActive()) {
                        lookup.setText(
                            enabled
                                ? this.app
                                    .text(
                                        "Saved. The running game keeps its status until you launch it again.",
                                        "Zapisano. Uruchomiona gra zachowa swój status do następnego uruchomienia."
                                    )
                                : this.app
                                    .text(
                                        "Saved. Takes effect in game on the next launch.",
                                        "Zapisano. W grze zadziała przy następnym uruchomieniu."
                                    )
                        );
                    } else {
                        String text;
                        if (flag5 && user != null && !user.name().isBlank()) {
                            text = this.app.text("Visible on " + user.name() + "'s profile. In game, Discord RPC takes over.", "Widoczny na profilu " + user.name() + ". W grze przejmuje to Discord RPC.");
                        } else {
                            text = this.app
                                .text(
                                    "Shows Zelesta on your Discord profile. Discord must be open.",
                                    "Pokazuje Zelestę na Twoim profilu Discord. Discord musi być otwarty."
                                );
                        }

                        lookup.setText(text);
                    }

                    label10.setText(
                        ProfilePicture.customChosen()
                            ? this.app
                                .text(
                                    "Custom picture. Click your profile in the in-game menu to switch back to Discord.",
                                    "Własne zdjęcie. Kliknij profil w menu gry, by wrócić do Discorda."
                                )
                            : (
                                this.app.avatar.get() != null
                                    ? this.app
                                        .text(
                                            "Your Discord avatar is your picture here and in game. Click your profile in game to use your own.",
                                            "Awatar z Discorda to Twoje zdjęcie tutaj i w grze. Kliknij profil w grze, by ustawić własne."
                                        )
                                    : this.app
                                        .text(
                                            "Open Discord once to bring in your avatar, here and in game.",
                                            "Otwórz raz Discorda, by pobrać awatar, tutaj i w grze."
                                        )
                            )
                    );
                }
            );
        return hBox2;
    }

    private void applyRam(Slider slider) {
        int ramMb = (int)(Math.round(slider.getValue() / 1024.0) * 1024L);
        slider.setValue(ramMb);
        if (ramMb != this.app.settings.ramMb) {
            this.app.settings.ramMb = ramMb;
            this.saveSettings();
            this.refreshFacts();
        }
    }

    private void saveSettings() {
        this.app.settings.save();
    }

    private void tick() {
        Profile profile = this.profile();
        if (profile != null) {
            String text = profile.expiresAt() == null ? I18n.t("account.lifetime") : Ui.remaining(profile.expiresAt());
            this.timeLeftLabels.forEach(label -> label.setText(text));
            if (this.planLabel != null) {
                this.planLabel.setText(profile.expiresAt() == null ? I18n.t("account.lifetime") : this.timeLeftText(profile.expiresAt()));
                this.planLabel
                    .pseudoClassStateChanged(
                        LOW,
                        profile.expiresAt() != null && profile.expiresAt().isBefore(Instant.now().plus(java.time.Duration.ofDays(3L)))
                    );
            }

            this.tickUpdaters.forEach(Runnable::run);
            if (profile.isExpired() && !this.expiryHandled) {
                this.expiryHandled = true;
                this.app.checkSession();
            }
        }
    }

    private String timeLeftText(Instant instant) {
        long l = Math.max(0L, java.time.Duration.between(Instant.now(), instant).getSeconds());
        long l2 = l / 86400L;
        if (l2 >= 2L) {
            return this.app.text(l2 + " days left", "Zostało " + l2 + " dni");
        } else if (l2 == 1L) {
            return this.app.text("1 day left", "Został 1 dzień");
        } else {
            long l3 = Math.max(1L, l / 3600L);
            return this.app.text(l3 + "h left", "Zostało " + l3 + " h");
        }
    }

    private String planName(Profile profile) {
        if (profile == null) {
            return "";
        } else {
            return I18n.t("plan." + profile.plan());
        }
    }

    void openAccounts() {
        AccountsDialog.open(this.app, this::refreshFacts);
    }

    private void refreshLaunchButton() {
        if (this.launchButton != null) {
            boolean flag3 = this.app.game != null && this.app.game.isAlive();
            this.launchButton.getStyleClass().removeAll("launch-busy", "launch-running");
            if (this.rotateTransition != null) {
                this.rotateTransition.stop();
                this.rotateTransition = null;
            }

            this.launchIcon.setRotate(0.0);
            this.progressRing.state(this.launching, flag3);
            if (flag3) {
                this.launchButton.getStyleClass().add("launch-running");
                this.setLaunchButton(
                    "M232.49,80.49l-128,128a12,12,0,0,1-17,0l-56-56a12,12,0,1,1,17-17L96,183,215.51,63.51a12,12,0,0,1,17,17Z",
                    I18n.t("play.running"),
                    0.0
                );
                this.completeSteps();
                this.showSteps(true);
            } else if (this.launching) {
                this.launchButton.getStyleClass().add("launch-busy");
                this.setLaunchButton(
                    "M236,128a108,108,0,0,1-216,0c0-42.52,24.73-81.34,63-98.9A12,12,0,1,1,93,50.91C63.24,64.57,44,94.83,44,128a84,84,0,0,0,168,0c0-33.17-19.24-63.43-49-77.09A12,12,0,1,1,173,29.1C211.27,46.66,236,85.48,236,128Z",
                    I18n.t("play.launching"),
                    0.0
                );
                this.rotateTransition = new RotateTransition(Duration.millis(900.0), this.launchIcon);
                this.rotateTransition.setByAngle(360.0);
                this.rotateTransition.setInterpolator(Interpolator.LINEAR);
                this.rotateTransition.setCycleCount(-1);
                this.rotateTransition.play();
                this.showSteps(true);
            } else {
                this.setLaunchButton(
                    "M240,128a15.74,15.74,0,0,1-7.6,13.51L88.32,229.65a16,16,0,0,1-16.2.3A15.86,15.86,0,0,1,64,216.13V39.87a15.86,15.86,0,0,1,8.12-13.82,16,16,0,0,1,16.2.3L232.4,114.49A15.74,15.74,0,0,1,240,128Z",
                    I18n.t("play.launch"),
                    1.0
                );
                this.currentStep = -1;
                this.progressRing.lit(false);
                this.showSteps(false);
            }

            this.app.updateDrift();
        }
    }

    private void setLaunchButton(String content, String text2, double translateX) {
        if (!text2.equals(this.launchLabel.getText())) {
            this.launchIcon.getChildren().setAll(Ui.icon(content, 17.0));
            this.launchIcon.setTranslateX(translateX);
            this.launchLabel.setText(text2);
            Node graphic = this.launchButton.getGraphic();
            graphic.setOpacity(0.0);
            graphic.setTranslateY(6.0);
            Ui.spring(graphic, "opacity", graphic.opacityProperty(), 1.0, 0.28).to(1.0);
            Ui.spring(graphic, "ty", graphic.translateYProperty(), 0.8, 0.36).to(0.0);
        }
    }

    private void step(int currentStep, String text, double d) {
        Platform.runLater(() -> {
            this.showStep(currentStep, text);
            this.progressRing.progress(d);
        });
    }

    private static Path resolveLocalModJar() {
        String configured = System.getProperty("zelesta.mod");
        if (configured != null && !configured.isBlank()) {
            Path path = Path.of(configured);
            if (Files.isRegularFile(path)) {
                return path.toAbsolutePath().normalize();
            }
        }

        List<Path> candidates = List.of(
            Dirs.ROOT.resolve("zelesta-mod.jar"),
            Dirs.MODULES.resolve("zelesta-mod.jar")
        );
        for (Path candidate : candidates) {
            if (Files.isRegularFile(candidate)) {
                return candidate.toAbsolutePath().normalize();
            }
        }

        String appPath = System.getProperty("jpackage.app-path");
        if (appPath != null && !appPath.isBlank()) {
            Path bundled = Path.of(appPath).resolveSibling("app").resolve("zelesta-mod.jar");
            if (Files.isRegularFile(bundled)) {
                return bundled.toAbsolutePath().normalize();
            }
        }

        return null;
    }

    private void launch() {
        if (!this.launching) {
            if (this.app.game == null || !this.app.game.isAlive()) {
                GameAccounts.Account selectedAccount = this.app.accounts.selectedAccount();
                if (selectedAccount == null) {
                    this.openAccounts();
                } else {
                    GameProcess.setDiscordRpc(this.app.presence.enabled());
                    this.launching = true;
                    this.app.launching = true;
                    this.app.presence.setState(DiscordPresence.State.LAUNCHING);
                    Sounds.play(Sounds.Sound.LAUNCH);
                    this.statusLabel.setText("");
                    this.showStep(0, null);
                    this.refreshLaunchButton();
                    this.app
                        .async(
                            () -> {
                                // Vendor AntiDebug, JvmGuard, /launcher/session, /launcher/native, /launcher/package,
                                // /launcher/presence/session, GameLink IPC, and parent attestation are bypassed (kept intact).
                                if (GameProcess.stopOrphanGames()) {
                                    Platform.runLater(
                                        () -> this.app.toast(I18n.t("toast.info"), I18n.t("play.orphanClosed"), false)
                                    );
                                }

                                this.step(0, this.app.text("Checking game files", "Sprawdzanie plików gry"), 0.02);
                                GameInstaller gameInstaller = new GameInstaller((text3, d) -> this.step(0, text3, 0.02 + d * 0.68));
                                GameInstaller.Installation install = gameInstaller.install();

                                this.step(1, this.app.text("Local mode", "Tryb lokalny"), 0.78);
                                Path localMod = resolveLocalModJar();
                                this.step(2, this.app.text("Preparing launch", "Przygotowywanie startu"), 0.88);
                                GameAccounts.Account account = this.renewIfExpired(selectedAccount);
                                this.step(3, I18n.t("play.step4", "1.21.11"), 0.95);
                                GameProcess.setAccountsFile(GameAccounts.file(this.app.authScope()));
                                Process process = GameProcess.start(
                                    GameProcess.command(install, this.app.settings, account, localMod, null)
                                );
                                this.step(3, I18n.t("play.step4", "1.21.11"), 1.0);
                                return new Launched(process, null, null, gameInstaller.warnings());
                            },
                            launched -> {
                                this.launching = false;
                                this.app.launching = false;
                                this.app.game = launched.process();
                                this.app.gameLink = launched.link();
                                this.app.presence.setState(DiscordPresence.State.GAME);
                                this.statusLabel.setText(I18n.t("play.started"));
                                Sounds.play(Sounds.Sound.SUCCESS);
                                this.progressRing.pulse();
                                this.refreshLaunchButton();
                                this.app.toast(I18n.t("toast.info"), I18n.t("play.started"), false);
                                if (!launched.warnings().isEmpty()) {
                                    this.app
                                        .toast(
                                            this.app.text("Some mods were skipped", "Pominięto część modów"),
                                            I18n.t("play.modWarning", String.join(", ", launched.warnings())),
                                            true
                                        );
                                }

                                if (this.app.settings.closeOnLaunch) {
                                    Platform.setImplicitExit(false);
                                    this.app.stage().hide();
                                }

                                this.watchGameExit(launched);
                            },
                            exception3 -> {
                                this.launching = false;
                                this.app.launching = false;
                                this.app.presence.setState(DiscordPresence.State.LAUNCHER);
                                this.statusLabel.setText("");
                                this.progressRing.progress(0.0);
                                this.refreshLaunchButton();
                                this.onLaunchFailed(exception3);
                            }
                        );
                }
            }
        }
    }

    @SuppressWarnings("unused")
    private void launchVendor(GameAccounts.Account selectedAccount) {
        Profile profile = this.profile();
        if (profile != null && !profile.isExpired()) {
            String token = this.app.token;
            String text = "BETA".equals(this.app.settings.channel) && !profile.betaChannel()
                ? "STABLE"
                : this.app.settings.channel;
            GameProcess.setDiscordRpc(this.app.presence.enabled());
            this.launching = true;
            this.app.launching = true;
            this.app.presence.setState(DiscordPresence.State.LAUNCHING);
            Sounds.play(Sounds.Sound.LAUNCH);
            this.statusLabel.setText("");
            this.showStep(0, null);
            this.refreshLaunchButton();
            this.app
                .async(
                    () -> {
                        AntiDebug.runStartupChecks();
                        List<String> suspiciousArguments = JvmGuard.suspiciousArguments();
                        if (!suspiciousArguments.isEmpty()) {
                            String text2 = "Blocked launcher JVM options: " + suspiciousArguments.size();
                            Api.postJson(
                                "/launcher/report", Map.of("category", "ENVIRONMENT_ALERT", "details", text2), token
                            );
                            throw new JvmGuard.BlockedOptionsException(text2);
                        }

                        if (GameProcess.stopOrphanGames()) {
                            Platform.runLater(
                                () -> this.app.toast(I18n.t("toast.info"), I18n.t("play.orphanClosed"), false)
                            );
                        }

                        this.step(0, this.app.text("Checking game files", "Sprawdzanie plików gry"), 0.02);
                        GameInstaller gameInstaller = new GameInstaller((text3, d) -> this.step(0, text3, 0.02 + d * 0.68));
                        GameInstaller.Installation install = gameInstaller.install();
                        GameLink link = new GameLink(true);
                        Path module = null;
                        Path path = null;

                        try {
                            this.step(
                                1, this.app.text("Checking your license and device", "Sprawdzanie licencji i urządzenia"), 0.74
                            );
                            JsonObject retryOnIoError = Api.retryOnIoError(
                                () -> Api.postJson("/launcher/session", Map.of("link", link.sessionHash()), token)
                            );
                            Profile from = Profile.from(retryOnIoError.getAsJsonObject("profile"));
                            String entitlement = retryOnIoError.has("entitlements") && !retryOnIoError.get("entitlements").isJsonNull()
                                ? retryOnIoError.get("entitlements").getAsString()
                                : null;
                            Platform.runLater(() -> {
                                this.app.profile = from;
                                this.refreshProfile();
                            });
                            this.step(2, this.app.text("Downloading the Zelesta module", "Pobieranie modułu Zelesta"), 0.8);
                            NativeDelivery.DeliveredNative deliveredNative = NativeDelivery.obtain(token);
                            path = deliveredNative.path();
                            link.setNativeLibrary(path.toString(), deliveredNative.sha256());
                            link.setEntitlement(entitlement);

                            JsonObject json;
                            try {
                                json = requestPackage(text, link, token);
                            } catch (Api.ApiException exception) {
                                String channel = null;
                                if (exception.status == 503 && from.betaChannel() && !"BETA".equals(text)) {
                                    channel = "BETA";
                                } else if ("BETA".equals(text)
                                    && (exception.status == 503 || exception.status == 403 && "BETA_ACCESS_REQUIRED".equals(exception.code))) {
                                    channel = "STABLE";
                                }

                                if (channel == null) {
                                    throw exception;
                                }

                                this.app.settings.channel = channel;
                                this.app.settings.save();
                                json = requestPackage(channel, link, token);
                            }

                            String payloadKey = ModulePackage.unwrapPayloadKey(json.get("outerKeyEnvelope").getAsString(), token);
                            module = GameProcess.writeModule(ModulePackage.decryptPackage(streamModule(json), payloadKey));
                            String payloadKey2 = ModulePackage.unwrapPayloadKey(json.get("payloadKeyEnvelope").getAsString(), token);
                            link.setPayloadKey(payloadKey2);
                            link.publishTicket(json.get("ticket").getAsString());
                            GameAccounts.Account account = this.renewIfExpired(selectedAccount);
                            String string = requestPresenceSession(account, token);
                            this.step(3, I18n.t("play.step4", "1.21.11"), 0.95);
                            GameProcess.setLinkPort(link.port());
                            GameProcess.setLinkPipe(link.getPipeName());
                            GameProcess.setAccountsFile(GameAccounts.file(this.app.authScope()));
                            byte[] bytes = payloadKey2 != null ? payloadKey2.getBytes(StandardCharsets.US_ASCII) : null;
                            Process process = GameProcess.start(
                                GameProcess.command(install, this.app.settings, account, module, link),
                                link.copySecret(),
                                bytes,
                                install.jvmSha256(),
                                string
                            );
                            link.setChildPid(process.pid());
                            link.attachProcess(process);
                            this.step(3, I18n.t("play.step4", "1.21.11"), 1.0);
                            return new Launched(process, module, link, gameInstaller.warnings());
                        } catch (Exception exception2) {
                            if (module != null) {
                                GameProcess.deleteModule(module);
                            }

                            NativeDelivery.deleteLibrary(path);
                            link.close();
                            throw exception2;
                        }
                    },
                    launched -> {
                        this.launching = false;
                        this.app.launching = false;
                        this.app.game = launched.process();
                        this.app.gameLink = launched.link();
                        this.statusLabel.setText(this.app.text("Minecraft is loading...", "Minecraft się wczytuje..."));
                        this.refreshLaunchButton();
                        launched.link()
                            .setOnConnected(
                                () -> Platform.runLater(
                                    () -> {
                                        if (this.app.game == launched.process() && launched.process().isAlive()) {
                                            this.app.presence.setState(DiscordPresence.State.GAME);
                                            this.statusLabel.setText(I18n.t("play.started"));
                                            Sounds.play(Sounds.Sound.SUCCESS);
                                            this.progressRing.pulse();
                                            this.app.toast(I18n.t("toast.info"), I18n.t("play.started"), false);
                                            if (!launched.warnings().isEmpty()) {
                                                this.app
                                                    .toast(
                                                        this.app.text("Some mods were skipped", "Pominięto część modów"),
                                                        I18n.t("play.modWarning", String.join(", ", launched.warnings())),
                                                        true
                                                    );
                                            }

                                            if (this.app.settings.closeOnLaunch) {
                                                Platform.setImplicitExit(false);
                                                this.app.stage().hide();
                                            }
                                        }
                                    }
                                )
                            );
                        this.watchGameExit(launched);
                    },
                    exception3 -> {
                        this.launching = false;
                        this.app.launching = false;
                        this.app.presence.setState(DiscordPresence.State.LAUNCHER);
                        this.statusLabel.setText("");
                        this.progressRing.progress(0.0);
                        this.refreshLaunchButton();
                        this.onLaunchFailed(exception3);
                    }
                );
        } else {
            this.app.showProblem(Problems.planEnded(this.app, Problems.Outcome.STAY));
        }
    }

    private static String requestPresenceSession(GameAccounts.Account account, String text) throws InterruptedException {
        if (!"https://zelesta.win/api/v1".equals(BuildInfo.API)) {
            return null;
        } else {
            String offlineUuid = Nickname.offlineUuid(account.name);
            List list7 = account.accessValid() ? List.of(account.uuid.replace("-", ""), offlineUuid) : List.of(offlineUuid);

            try {
                JsonObject json = Api.postJsonWithTimeout(
                    "/launcher/presence/session", Map.of("minecraftIds", list7), text, java.time.Duration.ofSeconds(3L)
                );
                if (json.has("session") && json.get("session").isJsonPrimitive()) {
                    return json.get("session").getAsString();
                }
            } catch (IOException | Api.ApiException exception) {
                System.err.println("[Launcher] Presence unavailable: " + exception.getClass().getSimpleName());
                return null;
            }

            return null;
        }
    }

    private GameAccounts.Account renewIfExpired(GameAccounts.Account account) throws IOException, InterruptedException, MicrosoftAuth.LoginException {
        if (account.isMicrosoft() && !account.accessValid()) {
            GameAccounts.Account renew = MicrosoftAuth.renew(account);
            synchronized (this.app.accounts) {
                this.app.accounts.reloadFrom(GameAccounts.load(this.app.authScope()));
                this.app.accounts.put(renew);
                this.app.accounts.save(this.app.authScope());
            }

            Platform.runLater(this::refreshFacts);
            return renew;
        } else {
            return account;
        }
    }

    private void watchGameExit(Launched launched) {
        launched.process()
            .onExit()
            .thenAccept(
                process -> Platform.runLater(
                    () -> {
                        if (launched.link() != null) {
                            launched.link().close();
                        }
                        if (launched.module() != null) {
                            GameProcess.deleteModule(launched.module());
                        }

                        if (Mods.applyPending() && this.modsPage != null) {
                            this.modsPage.refresh();
                        }

                        // Vendor LogSanitizer disabled (class kept).
                        int exitValue = process.exitValue();
                        if (this.app.game == process) {
                            this.app.game = null;
                            this.app.gameLink = null;
                            if (this.app.exitWhenGameEnds || exitValue == 0) {
                                Platform.exit();
                                return;
                            }

                            this.app.presence.setState(DiscordPresence.State.LAUNCHER);
                            this.app.refreshAvatar();
                            if (!this.app.stage().isShowing() || this.app.stage().isIconified()) {
                                this.app.restoreFromTray();
                            }
                        }

                        this.progressRing.progress(0.0);
                        this.refreshLaunchButton();
                        boolean flag3 = exitValue == 0 || this.app.exitWhenGameEnds || this.app.token == null;
                        this.statusLabel
                            .setText(
                                flag3
                                    ? ""
                                    : this.app.text("Minecraft closed with exit code " + exitValue, "Minecraft zamknął się z kodem " + exitValue)
                            );
                        if (!flag3) {
                            this.diagnoseCrash(exitValue, null);
                        }
                    }
                )
            );
    }

    private void diagnoseCrash(int i, Thread thread) {
        this.app
            .async(
                () -> {
                    if (thread != null) {
                        thread.join(5000L);
                    }
                    return readLogTailWithFallback(Dirs.LOGS.resolve("latest-game.log"), 524288);
                },
                text -> this.app
                    .showProblem(Problems.crash(this.app, i, text, () -> this.select("settings"), () -> this.select("mods"))),
                exception -> this.app.showProblem(Problems.crash(this.app, i, "", () -> this.select("settings"), () -> this.select("mods")))
            );
    }

    private static String readLogTailWithFallback(Path path, int i) throws IOException {
        String tail = readTail(path, i);
        if (!tail.isBlank()) {
            return tail;
        } else {
            if (!path.getFileName().toString().equals("launcher.log")) {
                String tail2 = readTail(path.resolveSibling("launcher.log"), i);
                if (!tail2.isBlank()) {
                    return tail2;
                }
            }

            return tail;
        }
    }

    private static String readTail(Path path, int i) throws IOException {
        if (!Files.exists(path)) {
            return "";
        } else {
            String text;
            try (RandomAccessFile randomAccessFile = new RandomAccessFile(path.toFile(), "r")) {
                long l = Math.max(0L, randomAccessFile.length() - i);
                byte[] bytes = new byte[(int)(randomAccessFile.length() - l)];
                randomAccessFile.seek(l);
                randomAccessFile.readFully(bytes);
                text = new String(bytes, StandardCharsets.UTF_8);
            }

            return text;
        }
    }

    private void onLaunchFailed(Exception exception) {
        System.err.println("[Launcher] Launch failed: " + exception.getClass().getName() + ": " + exception.getMessage());
        exception.printStackTrace(System.err);
        if (exception instanceof Api.ApiException) {
            this.app.handleSessionError(exception, false);
        } else {
            this.app.presentProblem(Problems.from(this.app, exception, this::launch), false);
        }
    }

    private static JsonObject requestPackage(String text, GameLink gameLink, String text2) throws Exception {
        return Api.retryOnIoError(() -> Api.postJson("/launcher/package", Map.of("channel", text, "link", gameLink.sessionHash()), text2));
    }

    private static byte[] streamModule(JsonObject json) throws Exception {
        return Api.retryOnIoError(() -> downloadModule(json));
    }

    private static byte[] downloadModule(JsonObject json) throws Exception {
        String text = json.has("sha256") && !json.get("sha256").isJsonNull() ? json.get("sha256").getAsString() : null;
        if (text == null) {
            throw new SecurityException("missing checksum");
        } else {
            HttpRequest httpRequest = Api.requestBuilder(json.get("url").getAsString()).timeout(java.time.Duration.ofMinutes(2L)).build();
            HttpResponse<InputStream> httpResponse = Api.downloadClient().send(httpRequest, BodyHandlers.ofInputStream());
            if (httpResponse.statusCode() != 200) {
                httpResponse.body().close();
                throw new IOException("HTTP " + httpResponse.statusCode());
            } else {
                ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();

                try (InputStream body = httpResponse.body()) {
                    byte[] bytes = new byte[65536];
                    long l = 0L;

                    int i;
                    while ((i = body.read(bytes)) > 0) {
                        l += i;
                        if (l > MAX_MODULE_BYTES) {
                            throw new IOException("module download exceeds size limit");
                        }

                        byteArrayOutputStream.write(bytes, 0, i);
                    }
                }

                byte[] byteArray = byteArrayOutputStream.toByteArray();
                String text2 = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(byteArray));
                if (!text2.equalsIgnoreCase(text)) {
                    throw new SecurityException("checksum mismatch");
                } else {
                    return byteArray;
                }
            }
        }
    }

    private record Launched(Process process, Path module, GameLink link, List<String> warnings) {
    }
}
