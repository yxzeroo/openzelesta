package zelesta.launcher.ui;

import com.google.gson.JsonObject;
import java.awt.AWTException;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.awt.TrayIcon.MessageType;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.Slider;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.Tooltip;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.robot.Robot;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import zelesta.launcher.core.Api;
import zelesta.launcher.core.AuthPrefs;
import zelesta.launcher.core.BuildInfo;
import zelesta.launcher.core.Dirs;
import zelesta.launcher.core.GameAccounts;
import zelesta.launcher.core.GameLink;
import zelesta.launcher.core.I18n;
import zelesta.launcher.core.InstallerStamp;
import zelesta.launcher.core.LogSanitizer;
import zelesta.launcher.core.Profile;
import zelesta.launcher.core.SessionStore;
import zelesta.launcher.core.Settings;
import zelesta.launcher.core.SingleInstance;

public final class App extends Application {
    public static final double WIDTH = 1100.0;
    public static final double HEIGHT = 680.0;
    private static final long GAME_STOP_GRACE_SECONDS = 32L;
    final Settings settings = Settings.load();
    final InstallerStamp.Stamp stamp = null;
    final AuthPrefs authPrefs = AuthPrefs.load(this.authScope());
    final GameAccounts accounts = GameAccounts.load(this.authScope());
    private final ExecutorService workerExecutor = Executors.newCachedThreadPool(daemon("zelesta-worker"));
    private final ScheduledExecutorService sessionScheduler = Executors.newSingleThreadScheduledExecutor(daemon("zelesta-session"));
    private ScheduledFuture<?> sessionCheckTask;
    private Stage stage;
    private final StackPane viewPane = new StackPane();
    private final VBox toastBox = new VBox(10.0);
    private final StackPane modalLayer = new StackPane();
    private final StackPane windowPane = new StackPane();
    private final GaussianBlur gaussianBlur = new GaussianBlur(0.0);
    private boolean modalDismissable;
    private double renderScale = 1.0;
    private WritableImage writableImage;
    private final List<ImageView> backdropViews = new ArrayList<>();
    private SkyTimer skyTimer;
    String token;
    Profile profile;
    Process game;
    volatile boolean launching;
    GameLink gameLink;
    boolean exitWhenGameEnds;
    MainView mainView;
    DiscordPresence presence;
    final ObjectProperty<Image> avatar = new SimpleObjectProperty<>();
    private TrayIcon trayIcon;
    private Stage trayStage;
    private Button trayOpenButton;
    private Button trayQuitButton;
    private boolean trayHintShown;

    @Override
    public void start(Stage stage) throws IOException {
        loadFonts();
        Spring.reduced = Ui.systemReducedMotion();
        this.stage = stage;
        Dirs.create();
        // Vendor LogSanitizer (redacting zelesta/zls stacks & paths) is disabled on startup (class kept).
        this.setupSystemTray();
        SingleInstance.listen(() -> Platform.runLater(this::restoreFromTray));
        I18n.setLanguage(this.settings.language);
        this.presence = new DiscordPresence(user -> Platform.runLater(this::refreshAvatar));
        this.presence.setEnabled(DiscordPresence.savedEnabled());
        this.refreshAvatar();
        Sounds.start();
        this.toastBox.setAlignment(Pos.TOP_RIGHT);
        this.toastBox.setPadding(new Insets(56.0, 20.0, 0.0, 0.0));
        this.toastBox.setPickOnBounds(false);
        this.modalLayer.getStyleClass().add("modal-layer");
        this.modalLayer.setVisible(false);
        this.modalLayer.setOnMouseClicked(mouseEvent -> {
            if (mouseEvent.getTarget() == this.modalLayer && this.modalDismissable) {
                this.closeDialog();
            }
        });
        Node windowControls = this.windowControls();
        StackPane.setAlignment(windowControls, Pos.TOP_RIGHT);
        this.windowPane.getChildren().setAll(this.backdrop(), this.viewPane, windowControls);
        this.windowPane.getStyleClass().add("window");
        StackPane stackPane = new StackPane(this.windowPane, this.toastBox, this.modalLayer);
        stackPane.getStyleClass().add("app-root");
        Rectangle rectangle = new Rectangle(1100.0, 680.0);
        rectangle.setArcWidth(40.0);
        rectangle.setArcHeight(40.0);
        stackPane.setClip(rectangle);
        double[] doubles = new double[2];
        stackPane.setOnMousePressed(mouseEvent2 -> {
            Node target = (Node)mouseEvent2.getTarget();
            if (isDragArea(target)) {
                doubles[0] = mouseEvent2.getScreenX() - stage.getX();
                doubles[1] = mouseEvent2.getScreenY() - stage.getY();
            } else {
                doubles[0] = -1.0;
            }
        });
        stackPane.setOnMouseDragged(mouseEvent3 -> {
            if (doubles[0] >= 0.0) {
                stage.setX(mouseEvent3.getScreenX() - doubles[0]);
                stage.setY(mouseEvent3.getScreenY() - doubles[1]);
            }
        });
        Scene scene = new Scene(stackPane, 1100.0, 680.0, Color.TRANSPARENT);
        scene.getStylesheets().add(App.class.getResource("/zelesta/launcher/style.css").toExternalForm());
        scene.addEventFilter(KeyEvent.KEY_PRESSED, this::handleShortcut);
        Sounds.wire(scene);
        stage.initStyle(StageStyle.TRANSPARENT);
        stage.setTitle("Zelesta Launcher");

        for (int i : new int[]{16, 24, 32, 48, 64, 128, 256}) {
            stage.getIcons().add(Ui.appIcon(i));
        }

        stage.setScene(scene);
        stage.setResizable(false);
        stage.showingProperty().addListener((observableValue, flag3, flag4) -> this.onShowingChanged(flag4));
        stage.iconifiedProperty().addListener((observableValue2, flag5, flag6) -> this.updateDrift());
        stage.focusedProperty().addListener((observableValue3, flag7, flag8) -> this.updateDrift());
        stage.centerOnScreen();
        stage.show();
        this.playEntrance();
        // Vendor auth, installer-stamp blocklist, version check, and session restore are bypassed (methods kept).
        this.token = "local";
        this.profile = new Profile(
            this.settings.nickname != null && !this.settings.nickname.isBlank() ? this.settings.nickname : "Player",
            "user",
            "LIFETIME",
            true,
            null,
            true
        );
        this.showMain();
    }

    @Override
    public void stop() {
        if (this.trayStage != null) {
            this.trayStage.hide();
        }

        if (this.trayIcon != null && SystemTray.isSupported()) {
            try {
                SystemTray.getSystemTray().remove(this.trayIcon);
            } catch (Throwable ignored) {
            }
        }

        SingleInstance.removeInstanceFile();
        if (this.presence != null) {
            this.presence.close();
        }

        this.sessionScheduler.shutdownNow();
        this.workerExecutor.shutdownNow();
    }

    public void restoreFromTray() {
        if (this.trayStage != null) {
            this.trayStage.hide();
        }

        if (this.stage != null) {
            boolean flag3 = !this.stage.isShowing();
            this.stage.show();
            this.stage.setIconified(false);
            this.stage.toFront();
            if (flag3) {
                this.playEntrance();
            }
        }
    }

    private void playEntrance() {
        Parent root = this.stage.getScene().getRoot();
        root.setOpacity(0.0);
        root.setScaleX(0.93);
        root.setScaleY(0.93);
        root.setTranslateY(14.0);
        Ui.spring(root, "opacity", root.opacityProperty(), 1.0, 0.45).to(1.0);
        Ui.scaleTo(root, 1.0);
        Ui.spring(root, "ty", root.translateYProperty(), 1.0, 0.55).to(0.0);
    }

    private void onShowingChanged(boolean flag3) {
        this.updateDrift();
        if (!flag3 && !this.sessionScheduler.isShutdown()) {
            try {
                this.sessionScheduler.schedule(System::gc, 2L, TimeUnit.SECONDS);
            } catch (Exception ignored) {
            }
        }
    }

    private void setupSystemTray() {
        if (SystemTray.isSupported()) {
            try {
                SystemTray systemTray = SystemTray.getSystemTray();
                int i = Math.max(16, systemTray.getTrayIconSize().height) * 2;
                BufferedImage bufferedImage = new BufferedImage(i, i, 2);
                bufferedImage.setRGB(0, 0, i, i, Ui.appIconPixels(i), 0, i);
                TrayIcon trayIcon = new TrayIcon(bufferedImage);
                trayIcon.setImageAutoSize(true);
                trayIcon.addActionListener(actionEvent -> Platform.runLater(this::restoreFromTray));
                trayIcon.addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseReleased(MouseEvent mouseEvent) {
                        if (mouseEvent.getButton() == 3) {
                            Platform.runLater(App.this::showTrayMenu);
                        }
                    }
                });
                systemTray.add(trayIcon);
                this.trayIcon = trayIcon;
                Platform.setImplicitExit(false);
            } catch (AWTException | RuntimeException exception) {
                System.err.println("[Launcher] System tray unavailable: " + exception);
            }
        }
    }

    private void showTrayMenu() {
        if (this.trayStage == null) {
            this.trayOpenButton = Ui.action(
                "",
                "M234.49,111.07,90.41,22.94A20,20,0,0,0,60,39.87V216.13a20,20,0,0,0,30.41,16.93l144.08-88.13a19.82,19.82,0,0,0,0-33.86ZM84,208.85V47.15L216.16,128Z",
                "tray-action"
            );
            this.trayOpenButton.setOnAction(actionEvent -> this.restoreFromTray());
            this.trayOpenButton.setMaxWidth(Double.MAX_VALUE);
            this.trayQuitButton = Ui.action(
                "",
                "M124,216a12,12,0,0,1-12,12H48a12,12,0,0,1-12-12V40A12,12,0,0,1,48,28h64a12,12,0,0,1,0,24H60V204h52A12,12,0,0,1,124,216Zm108.49-96.49-40-40a12,12,0,0,0-17,17L195,116H112a12,12,0,0,0,0,24h83l-19.52,19.51a12,12,0,0,0,17,17l40-40A12,12,0,0,0,232.49,119.51Z",
                "tray-action"
            );
            this.trayQuitButton.setOnAction(actionEvent2 -> this.exitLauncher());
            this.trayQuitButton.setMaxWidth(Double.MAX_VALUE);
            VBox vBox = new VBox(2.0, this.trayOpenButton, this.trayQuitButton);
            vBox.getStyleClass().add("tray-menu");
            Scene scene = new Scene(vBox, Color.TRANSPARENT);
            scene.getStylesheets().setAll(this.stage.getScene().getStylesheets());
            Sounds.wire(scene);
            scene.addEventFilter(KeyEvent.KEY_PRESSED, keyEvent -> {
                if (keyEvent.getCode() == KeyCode.ESCAPE) {
                    this.trayStage.hide();
                    keyEvent.consume();
                }
            });
            this.trayStage = new Stage(StageStyle.TRANSPARENT);
            this.trayStage.initOwner(this.stage);
            this.trayStage.setTitle("Zelesta Tray");
            this.trayStage.setResizable(false);
            this.trayStage.setAlwaysOnTop(true);
            this.trayStage.setScene(scene);
            this.trayStage.focusedProperty().addListener((observableValue, flag3, flag4) -> {
                if (!flag4) {
                    this.trayStage.hide();
                }
            });
        }

        this.trayOpenButton.setText(this.text("Open Zelesta", "Otwórz Zelestę"));
        this.trayQuitButton.setText(this.text("Quit Zelesta", "Zamknij Zelestę"));
        Point2D mousePosition = new Robot().getMousePosition();
        Rectangle2D visualBounds = Screen.getScreensForRectangle(mousePosition.getX(), mousePosition.getY(), 1.0, 1.0)
            .stream()
            .findFirst()
            .orElseGet(Screen::getPrimary)
            .getVisualBounds();
        Parent root = this.trayStage.getScene().getRoot();
        root.applyCss();
        double d = Math.ceil(root.prefWidth(-1.0));
        double d2 = Math.ceil(root.prefHeight(d));
        this.trayStage.setX(Math.clamp(mousePosition.getX() - d / 2.0, visualBounds.getMinX(), visualBounds.getMaxX() - d));
        this.trayStage.setY(Math.clamp(mousePosition.getY() - d2 - 8.0, visualBounds.getMinY(), visualBounds.getMaxY() - d2));
        this.trayStage.sizeToScene();
        this.trayStage.show();
        this.trayStage.requestFocus();
    }

    public Stage stage() {
        return this.stage;
    }

    private static boolean isDragArea(Node node) {
        for (Node parent = node; parent != null; parent = parent.getParent()) {
            if (parent instanceof ButtonBase
                || parent instanceof TextInputControl
                || parent instanceof Slider
                || parent instanceof ScrollBar
                || parent instanceof Hyperlink
                || parent.getStyleClass() != null
                    && (parent.getStyleClass().contains("clickable-tile") || parent.getStyleClass().contains("toggle-switch"))) {
                return false;
            }
        }

        return true;
    }

    private void onTrayIconActivated() {
        this.restoreFromTray();
    }

    private Node windowControls() {
        Button button = windowButton(windowGlyph(false), "dot-min");
        button.setOnAction(actionEvent -> this.stage.setIconified(true));
        button.setTooltip(new Tooltip(this.text("Minimize", "Minimalizuj")));
        Button button4 = windowButton(windowGlyph(true), "dot-close");
        button4.setOnAction(actionEvent2 -> this.closeOrHideToTray());
        button4.setTooltip(new Tooltip(this.text("Close to tray", "Zamknij do zasobnika")));
        HBox hBox = new HBox(6.0, button, button4);
        hBox.setAlignment(Pos.CENTER_RIGHT);
        hBox.setPadding(new Insets(14.0, 14.0, 0.0, 0.0));
        hBox.setPickOnBounds(false);
        hBox.setMaxSize(Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY);
        return hBox;
    }

    ImageView frost(double d, double fitWidth) {
        ImageView imageView = new ImageView(this.writableImage);
        if (this.writableImage == null) {
            imageView.setOpacity(0.0);
            this.backdropViews.add(imageView);
        }

        imageView.setViewport(new Rectangle2D(d * this.renderScale, 0.0, fitWidth * this.renderScale, 680.0 * this.renderScale));
        imageView.setFitWidth(fitWidth);
        imageView.setFitHeight(680.0);
        imageView.setSmooth(true);
        imageView.setMouseTransparent(true);
        imageView.setManaged(false);
        return imageView;
    }

    private void closeOrHideToTray() {
        if (this.trayIcon == null) {
            this.exitLauncher();
        } else {
            this.stage.hide();
            if (!this.trayHintShown) {
                this.trayHintShown = true;
                this.trayIcon
                    .displayMessage(
                        "Zelesta",
                        this.text("Launcher is still running in the tray.", "Launcher działa dalej w zasobniku."),
                        MessageType.INFO
                    );
            }
        }
    }

    void exitLauncher() {
        if (this.trayStage != null) {
            this.trayStage.hide();
        }

        Process game = this.game;
        if (game == null || !game.isAlive()) {
            Platform.exit();
        } else if (!this.exitWhenGameEnds) {
            this.exitWhenGameEnds = true;
            GameLink gameLink = this.gameLink;
            this.sessionScheduler.schedule(() -> {
                if (game.isAlive()) {
                    game.destroyForcibly();
                }
            }, 32L, TimeUnit.SECONDS);
            if (gameLink != null) {
                this.workerExecutor.execute(gameLink::requestStop);
            } else {
                game.destroy();
            }
        }
    }

    private static StackPane windowGlyph(boolean flag3) {
        StackPane stackPane = new StackPane();
        stackPane.setMinSize(12.0, 12.0);
        stackPane.setPrefSize(12.0, 12.0);
        stackPane.setMaxSize(12.0, 12.0);

        for (int rotate : flag3 ? new int[]{45, -45} : new int[]{0}) {
            Rectangle rectangle = new Rectangle(flag3 ? 12.0 : 10.0, 1.6);
            rectangle.setArcWidth(1.6);
            rectangle.setArcHeight(1.6);
            rectangle.setRotate(rotate);
            rectangle.getStyleClass().add("icon-svg");
            stackPane.getChildren().add(rectangle);
        }

        stackPane.setMouseTransparent(true);
        return stackPane;
    }

    private static Button windowButton(Node node, String text) {
        Button button = new Button();
        button.setGraphic(node);
        button.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        button.setAlignment(Pos.CENTER);
        button.getStyleClass().addAll("window-btn", text);
        Ui.pressEffect(button);
        return button;
    }

    String text(String text, String text2) {
        return "pl".equals(this.settings.language) ? text2 : text;
    }

    private Node backdrop() {
        this.renderScale = Math.clamp(Screen.getPrimary().getOutputScaleX(), 1.0, 3.0);
        int i = (int)Math.ceil(1100.0 * this.renderScale);
        int i2 = (int)Math.ceil(680.0 * this.renderScale);
        ImageView imageView = backdropLayer(1100.0, 680.0);
        ImageView imageView2 = backdropLayer(1100.0, 680.0);
        Pane pane = new Pane(imageView, imageView2);
        pane.setMouseTransparent(true);
        pane.setManaged(false);
        pane.setOpacity(0.0);
        Thread.ofPlatform().daemon().name("zelesta-backdrop").start(() -> {
            Backdrop backdrop = Backdrop.render(i, i2);
            Sky sky = new Sky(1100.0, 680.0);
            int[] frame = sky.frame();
            sky.render(0.0, frame);
            Platform.runLater(() -> {
                imageView.setImage(toImage(backdrop.base, i, i2));
                WritableImage image = toImage(frame, sky.width, sky.height);
                imageView2.setImage(image);
                imageView2.setFitWidth(1100.0);
                imageView2.setFitHeight(680.0);
                this.writableImage = toImage(backdrop.frosted, i, i2);
                this.backdropViews.forEach(node -> {
                    node.setImage(this.writableImage);
                    Ui.spring(node, "opacity", node.opacityProperty(), 1.0, 0.6).to(1.0);
                });
                this.backdropViews.clear();
                Ui.spring(pane, "opacity", pane.opacityProperty(), 1.0, 0.8).to(1.0);
                this.skyTimer = new SkyTimer(sky, image);
                this.updateDrift();
            });
        });
        return pane;
    }

    private static ImageView backdropLayer(double fitWidth, double fitHeight) {
        ImageView imageView = new ImageView();
        imageView.setFitWidth(fitWidth);
        imageView.setFitHeight(fitHeight);
        imageView.setSmooth(true);
        imageView.setMouseTransparent(true);
        return imageView;
    }

    private static WritableImage toImage(int[] ints, int i, int i2) {
        WritableImage writableImage = new WritableImage(i, i2);
        writableImage.getPixelWriter().setPixels(0, 0, i, i2, PixelFormat.getIntArgbInstance(), ints, 0, i);
        return writableImage;
    }

    void updateDrift() {
        if (this.skyTimer != null) {
            boolean flag3 = this.game != null && this.game.isAlive();
            this.skyTimer
                .setRunning(!Spring.reduced && this.stage.isShowing() && !this.stage.isIconified() && this.stage.isFocused() && !flag3);
        }
    }

    void setBody(Node body) {
        for (Node node : List.copyOf(this.viewPane.getChildren())) {
            if (node != body) {
                Ui.exit(node, 0.0, () -> this.viewPane.getChildren().remove(node));
            }
        }

        if (!this.viewPane.getChildren().contains(body)) {
            this.viewPane.getChildren().add(body);
        }

        Ui.enter(body, 14.0);
    }

    private void handleShortcut(KeyEvent keyEvent) {
        if (this.modalLayer.isVisible()) {
            if (keyEvent.getCode() == KeyCode.ESCAPE && this.modalDismissable) {
                this.closeDialog();
                keyEvent.consume();
            }
        } else {
            if (this.mainView != null && keyEvent.isShortcutDown()) {
                String currentPage = switch (keyEvent.getCode()) {
                    case DIGIT1 -> "play";
                    case DIGIT2 -> "mods";
                    case DIGIT3 -> "configs";
                    case DIGIT4 -> "settings";
                    case DIGIT5 -> "account";
                    default -> null;
                };
                if (currentPage != null) {
                    this.mainView.select(currentPage);
                    keyEvent.consume();
                }
            }
        }
    }

    void dialog(Node node, boolean modalDismissable) {
        this.modalDismissable = modalDismissable;
        Spring spring = Ui.spring(this.modalLayer, "opacity", this.modalLayer.opacityProperty(), 1.0, 0.3);
        spring.onRest(null);
        if (!this.modalLayer.isVisible()) {
            this.modalLayer.setOpacity(0.0);
        }

        this.modalLayer.getChildren().setAll(node);
        StackPane.setAlignment(node, Pos.CENTER);
        this.modalLayer.setVisible(true);
        this.windowPane.setEffect(this.gaussianBlur);
        spring.to(1.0);
        Ui.spring(this.windowPane, "blur", this.gaussianBlur.radiusProperty(), 1.0, 0.4).to(18.0);
        node.setScaleX(1.07);
        node.setScaleY(1.07);
        Ui.scaleTo(node, 1.0);
    }

    void closeDialog() {
        if (this.modalLayer.isVisible() && !this.modalLayer.getChildren().isEmpty()) {
            Node node = this.modalLayer.getChildren().get(0);
            Spring spring = Ui.spring(this.modalLayer, "opacity", this.modalLayer.opacityProperty(), 1.0, 0.3);
            spring.onRest(() -> {
                this.modalLayer.setVisible(false);
                this.modalLayer.getChildren().clear();
                this.windowPane.setEffect(null);
            });
            spring.to(0.0);
            Ui.spring(this.windowPane, "blur", this.gaussianBlur.radiusProperty(), 1.0, 0.4).to(0.0);
            Ui.scaleTo(node, 0.97);
        }
    }

    void confirm(String text, String text2, String text3, String text4, Runnable action) {
        Button button = Ui.button(this.text("Cancel", "Anuluj"), "ghost-button");
        button.setCancelButton(true);
        button.setOnAction(actionEvent -> this.closeDialog());
        Button button4 = Ui.button(text4, "danger-button");
        button4.setOnAction(actionEvent2 -> {
            this.closeDialog();
            action.run();
        });
        VBox node = Ui.dialog(text, text2, text3, button, button4);
        node.getStyleClass().add("dialog-danger");
        this.dialog(node, true);
        Platform.runLater(button::requestFocus);
    }

    void showLogin(Problems.Problem problem) {
        if (this.mainView != null) {
            this.mainView.dispose();
        }

        this.mainView = null;
        this.setBody(new LoginView(this, problem).root());
    }

    void showMain() {
        this.mainView = new MainView(this, "play");
        this.setBody(this.mainView.root());
        // Vendor periodic /launcher/session polling disabled (startSessionChecks/checkSession kept below).
        if (this.accounts.accounts.size() != 1) {
            Platform.runLater(() -> {
                if (this.mainView != null) {
                    this.mainView.openAccounts();
                }
            });
        }
    }

    void rebuildForLanguage() {
        I18n.setLanguage(this.settings.language);
        this.settings.save();
        if (this.mainView != null) {
            String currentPage = this.mainView.currentPage();
            this.mainView.dispose();
            this.mainView = new MainView(this, currentPage);
            this.setBody(this.mainView.root());
        } else {
            this.setBody(new LoginView(this, null).root());
        }
    }

    void toast(String text, String text2, boolean flag3) {
        if (this.toastBox.getChildren().size() >= 3) {
            this.toastBox.getChildren().remove(0);
        }

        if (flag3) {
            Sounds.play(Sounds.Sound.ERROR);
        }

        Node[] nodes = new Node[1];
        nodes[0] = Ui.toast(text, text2, flag3, () -> this.toastBox.getChildren().remove(nodes[0]));
        this.toastBox.getChildren().add(nodes[0]);
    }

    void openUrl(String text) {
        this.getHostServices().showDocument(text);
    }

    void openFolder(Path path) {
        try {
            Dirs.create();
            Files.createDirectories(path);
            this.getHostServices().showDocument(path.toUri().toString());
        } catch (IOException exception) {
            this.toast(I18n.t("toast.error"), exception.getMessage(), true);
        }
    }

    void openDirectory(Path path) {
        this.openFolder(path);
    }

    void refreshAvatar() {
        DiscordPresence.User user = this.presence != null ? this.presence.user() : null;
        this.async(
            () -> ProfilePicture.load(user),
            bytes -> this.avatar.set(bytes == null ? null : new Image(new ByteArrayInputStream(bytes))),
            exception -> {
                System.err.println("[Launcher] Profile picture: " + exception.getMessage());
            }
        );
    }

    boolean gameActive() {
        Process game = this.game;
        return this.launching || game != null && game.isAlive();
    }

    void setDiscordStatus(boolean discordStatus) {
        DiscordPresence.saveEnabled(discordStatus);
        this.presence.setEnabled(discordStatus);
    }

    <T> void async(Callable<T> callable, Consumer<T> consumer, Consumer<Exception> consumer2) {
        this.workerExecutor.submit(() -> {
            try {
                T value2 = callable.call();
                Platform.runLater(() -> consumer.accept(value2));
            } catch (Throwable throwable) {
                Platform.runLater(() -> {
                    if (throwable instanceof Exception exception) {
                        consumer2.accept(exception);
                    } else {
                        consumer2.accept(new RuntimeException(throwable));
                    }
                });
            }
        });
    }

    void logout(Problems.Problem problem) {
        // Vendor /launcher/logout network call disabled; keep local offline profile active.
        if (this.sessionCheckTask != null) {
            this.sessionCheckTask.cancel(false);
        }
        if (problem != null) {
            this.showProblem(problem);
        }
    }

    @SuppressWarnings("unused")
    private void logoutVendor(Problems.Problem problem) {
        String token = this.token;
        this.token = null;
        Api.setSessionToken(null);
        this.profile = null;
        if (this.sessionCheckTask != null) {
            this.sessionCheckTask.cancel(false);
        }

        SessionStore.delete(this.authScope());
        this.showLogin(problem);
        if (token != null) {
            this.async(() -> Api.postJson("/launcher/logout", Map.of(), token), json -> {}, exception -> {});
        }
    }

    private void checkVersion() {
        this.async(
            () -> Api.getJson("/launcher/version"),
            json -> {
                String text = json.has("launcherVersion") && !json.get("launcherVersion").isJsonNull()
                    ? json.get("launcherVersion").getAsString()
                    : null;
                if (BuildInfo.isNewer(text, BuildInfo.VERSION)) {
                    this.showUpdateNotice(text);
                }
            },
            exception -> {}
        );
    }

    String authScope() {
        return this.stamp != null ? this.stamp.buildSignatureId() : null;
    }

    private void restoreSession() {
        String token = SessionStore.load(this.authScope());
        if (token != null) {
            this.async(() -> Api.postJson("/launcher/session", Map.of(), token), json -> {
                this.token = token;
                Api.setSessionToken(this.token);
                this.profile = Profile.from(json.getAsJsonObject("profile"));
                this.showMain();
            }, exception -> {
                if (exception instanceof Api.ApiException) {
                    this.token = token;
                    Api.setSessionToken(this.token);
                    if (!this.handleSessionError(exception, true)) {
                        this.token = null;
                        Api.setSessionToken(null);
                    }
                } else {
                    this.token = null;
                    Api.setSessionToken(null);
                    if (this.mainView == null) {
                        this.showLogin(Problems.from(this, exception, this::restoreSession));
                    }
                }
            });
        }
    }

    private void startSessionChecks() {
        if (this.sessionCheckTask != null) {
            this.sessionCheckTask.cancel(false);
        }

        this.sessionCheckTask = this.sessionScheduler
            .scheduleAtFixedRate(() -> Platform.runLater(this::checkSession), 60L, 60L, TimeUnit.SECONDS);
    }

    void checkSession() {
        // Vendor /launcher/session polling disabled (implementation kept below).
    }

    @SuppressWarnings("unused")
    private void checkSessionVendor() {
        String token = this.token;
        if (token != null) {
            GameLink gameLink = this.gameLink;
            GameLink.HealthProof healthProof = gameLink == null ? null : gameLink.getHealthProof();
            Map map = gameLink != null && healthProof != null && healthProof.ticket() != null
                ? Map.of("link", gameLink.sessionHash(), "ticket", healthProof.ticket(), "healthProof", healthProof.value())
                : (gameLink != null && gameLink.lastTicket() == null ? Map.of("link", gameLink.sessionHash()) : Map.of());
            this.async(() -> Api.postJson("/launcher/session", map, token), json -> {
                if (token.equals(this.token)) {
                    if (gameLink != null && this.gameLink == gameLink && json.has("ticket") && json.get("ticket").isJsonPrimitive()) {
                        gameLink.queueTicketRefresh(json.get("ticket").getAsString());
                    }

                    this.profile = Profile.from(json.getAsJsonObject("profile"));
                    if (this.mainView != null) {
                        this.mainView.refreshProfile();
                    }
                }
            }, exception -> {
                if (token.equals(this.token)) {
                    this.handleSessionError(exception, true);
                }
            });
        }
    }

    boolean handleSessionError(Exception exception, boolean flag3) {
        if (exception instanceof Api.ApiException exception2) {
            if ("SYSTEM_LOCKDOWN_ACTIVE".equals(exception2.code) && this.gameLink != null) {
                this.gameLink.sendLockdown();
            }

            Problems.Problem problem = Problems.from(this, exception, null);
            this.presentProblem(problem, flag3);
            return problem.outcome() != Problems.Outcome.STAY;
        } else {
            return false;
        }
    }

    void presentProblem(Problems.Problem problem, boolean flag3) {
        switch (problem.outcome()) {
            case SIGN_OUT:
                this.stopGameOnExpiry();
                this.logout(problem);
                break;
            case FATAL:
                this.stopGameOnExpiry();
                this.showFatal(problem);
                break;
            case STAY:
                if (flag3) {
                    this.toast(problem.title(), problem.body(), problem.tone() != Problems.Tone.INFO);
                } else {
                    this.showProblem(problem);
                }
        }
    }

    void showProblem(Problems.Problem problem) {
        List<Button> buttons = new ArrayList<>();
        Button button = Ui.button(this.text("Close", "Zamknij"), "ghost-button");
        button.setCancelButton(true);
        button.setOnAction(actionEvent -> this.closeDialog());
        buttons.add(button);

        for (int i = 0; i < problem.actions().size(); i++) {
            Problems.Action action = problem.actions().get(i);
            Button button4 = Ui.button(action.label(), i == 0 ? "primary-button" : "ghost-button");
            button4.setOnAction(actionEvent2 -> {
                this.closeDialog();
                action.run().run();
            });
            buttons.add(button4);
        }

        VBox node = Ui.dialog(problem.icon(), problem.title(), problem.body(), buttons.toArray(Node[]::new));
        if (buttons.size() > 3) {
            node.setPrefWidth(560.0);
        }

        node.getStyleClass().add("dialog-" + problem.tone().name().toLowerCase());
        this.dialog(node, true);
        Sounds.play(problem.tone() == Problems.Tone.INFO ? Sounds.Sound.NOTIFY : Sounds.Sound.ERROR);
    }

    void onLoggedIn(JsonObject json, boolean flag3) {
        this.token = json.get("token").getAsString();
        Api.setSessionToken(this.token);
        this.profile = Profile.from(json.getAsJsonObject("profile"));
        if (flag3) {
            SessionStore.save(this.token, this.authScope());
        } else {
            SessionStore.delete(this.authScope());
        }

        this.showMain();
        if (json.has("deviceRegistered") && json.get("deviceRegistered").getAsBoolean()) {
            this.toast(I18n.t("toast.info"), I18n.t("account.deviceRegistered"), false);
        }
    }

    private void stopGameOnExpiry() {
        Process game = this.game;
        if (game != null && game.isAlive()) {
            if (this.gameLink != null) {
                this.gameLink.requestStop();
            }

            this.sessionScheduler.schedule(() -> {
                if (game.isAlive()) {
                    game.destroy();
                }
            }, 32L, TimeUnit.SECONDS);
        }
    }

    void showFatal(Problems.Problem problem) {
        List<Button> buttons = new ArrayList<>();
        Button button = Ui.button(this.text("Quit", "Zamknij launcher"), problem.actions().isEmpty() ? "primary-button" : "ghost-button");
        button.setOnAction(actionEvent -> this.exitLauncher());
        buttons.add(button);

        for (Problems.Action action : problem.actions()) {
            Button button4 = Ui.button(action.label(), "primary-button");
            button4.setOnAction(actionEvent2 -> action.run().run());
            buttons.add(button4);
        }

        VBox node = Ui.dialog(problem.icon(), problem.title(), problem.body(), buttons.toArray(Node[]::new));
        node.getStyleClass().add("dialog-" + problem.tone().name().toLowerCase());
        this.dialog(node, false);
        Sounds.play(Sounds.Sound.ERROR);
    }

    private void showUpdateNotice(String text) {
        Button button = Ui.button(I18n.t("update.open"), "primary-button");
        button.setOnAction(actionEvent -> {
            this.openUrl(BuildInfo.WEBSITE + "/dashboard");
        });
        Button button4 = Ui.button(I18n.t("update.close"), "ghost-button");
        button4.setOnAction(actionEvent2 -> this.closeDialog());
        VBox node = Ui.dialog(
            "M244,56v48a12,12,0,0,1-12,12H184a12,12,0,1,1,0-24H201.1l-19-17.38c-.13-.12-.26-.24-.38-.37A76,76,0,1,0,127,204h1a75.53,75.53,0,0,0,52.15-20.72,12,12,0,0,1,16.49,17.45A99.45,99.45,0,0,1,128,228h-1.37A100,100,0,1,1,198.51,57.06L220,76.72V56a12,12,0,0,1,24,0Z",
            I18n.t("update.title"),
            I18n.t("update.body"),
            button4,
            button
        );
        Label label = Ui.centered(Ui.label(I18n.t("update.version", BuildInfo.VERSION, text), "small", "mono", "muted"));
        node.getChildren().add(node.getChildren().size() - 1, label);
        this.dialog(node, true);
    }

    private static ThreadFactory daemon(String text) {
        return action -> {
            Thread thread = new Thread(action, text);
            thread.setDaemon(true);
            return thread;
        };
    }

    private static void loadFonts() {
        for (String text : new String[]{
            "inter_regular.ttf", "inter_medium.ttf", "inter_semibold.ttf", "inter_bold.ttf", "inter_display_bold.ttf"
        }) {
            try (InputStream resourceAsStream = App.class.getResourceAsStream("/zelesta/launcher/fonts/" + text)) {
                if (resourceAsStream != null) {
                    Font.loadFont(resourceAsStream, 12.0);
                }
            } catch (Exception ignored) {
            }
        }
    }

    private static final class SkyTimer {
        private static final long FRAME_NANOS = 33333333L;
        private static final long MAX_STEP_NANOS = 100000000L;
        private final Sky sky;
        private final WritableImage writableImage;
        private final int[] framePixels;
        private final Thread thread;
        private final AtomicBoolean idle = new AtomicBoolean(true);
        private volatile boolean running;
        private double elapsedSeconds;

        SkyTimer(Sky sky, WritableImage writableImage) {
            this.sky = sky;
            this.writableImage = writableImage;
            this.framePixels = sky.frame();
            this.thread = Thread.ofPlatform().daemon().name("zelesta-sky").priority(4).start(this::renderLoop);
        }

        void setRunning(boolean running) {
            this.running = running;
            if (running) {
                LockSupport.unpark(this.thread);
            }
        }

        private void renderLoop() {
            long l = 0L;

            while (true) {
                while (this.running) {
                    long nanoTime = System.nanoTime();
                    if (l != 0L) {
                        this.elapsedSeconds = this.elapsedSeconds + Math.min(nanoTime - l, MAX_STEP_NANOS) / 1.0E9;
                    }

                    l = nanoTime;
                    if (this.idle.compareAndSet(true, false)) {
                        this.sky.render(this.elapsedSeconds, this.framePixels);
                        Platform.runLater(
                            () -> {
                                if (this.running) {
                                    this.writableImage
                                        .getPixelWriter()
                                        .setPixels(
                                            0,
                                            0,
                                            this.sky.width,
                                            this.sky.height,
                                            PixelFormat.getIntArgbInstance(),
                                            this.framePixels,
                                            0,
                                            this.sky.width
                                        );
                                }

                                this.idle.set(true);
                            }
                        );
                    }

                    long l2 = FRAME_NANOS - (System.nanoTime() - nanoTime);
                    if (l2 > 0L) {
                        LockSupport.parkNanos(l2);
                    }
                }

                l = 0L;
                LockSupport.park(this);
            }
        }
    }
}
