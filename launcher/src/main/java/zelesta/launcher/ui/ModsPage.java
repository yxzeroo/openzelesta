package zelesta.launcher.ui;

import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javafx.animation.Interpolator;
import javafx.animation.PauseTransition;
import javafx.animation.RotateTransition;
import javafx.collections.ObservableList;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelReader;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeLineCap;
import javafx.stage.FileChooser;
import javafx.stage.FileChooser.ExtensionFilter;
import javafx.util.Duration;
import zelesta.launcher.core.Dirs;
import zelesta.launcher.core.I18n;
import zelesta.launcher.core.Mods;

final class ModsPage {
    private static final int SEARCH_PAGE_SIZE = 20;
    private static final double ICON_SIZE = 40.0;
    private static final double DOUBLE_86_0 = 86.0;
    private static final int ICON_CACHE_SIZE = 256;
    private final App app;
    private final Map<String, Image> iconCache = new LinkedHashMap<>(32, 0.75F, true);
    private final StackPane root;
    private final VBox modList = new VBox(0.0);
    private final Rectangle hoverPill = new Rectangle();
    private final StackPane listPane = new StackPane(this.hoverPill, this.modList);
    private final JellyPill jellyPill = new JellyPill(this.hoverPill, this.listPane).radius(12.0);
    private final VBox resultsList = new VBox(0.0);
    private final Rectangle resultsHoverPill = new Rectangle();
    private final StackPane resultsPane = new StackPane(this.resultsHoverPill, this.resultsList);
    private final JellyPill resultsPill = new JellyPill(this.resultsHoverPill, this.resultsPane).radius(12.0);
    private final Label countLabel = Ui.label("", "list-count");
    private final TextField searchField = new TextField();
    private final PauseTransition pauseTransition = new PauseTransition(Duration.millis(380.0));
    private final ScrollPane installedScroll;
    private final ScrollPane resultsScroll;
    private List<Mods.InstalledMod> installedMods = new ArrayList<>();
    private int enabledCount;
    private boolean searchingModrinth;
    private String installedQuery = "";
    private String modrinthQuery = "";
    private int searchGeneration;
    private Set<String> installedProjects;
    private final Set<String> installingProjects = new HashSet<>();
    private Process gameProcess;
    private boolean searchedOnce;

    private void notifyRestartNeeded() {
        Process game = this.app.game;
        if (game == null || game != this.gameProcess) {
            this.gameProcess = game;
            this.app
                .toast(
                    I18n.t("toast.info"),
                    this.app
                        .text(
                            "Saved. Mod changes apply after you close Minecraft.",
                            "Zapisano. Zmiany modów zadziałają po zamknięciu Minecrafta."
                        ),
                    false
                );
        }
    }

    ModsPage(App app) {
        this.app = app;
        Button button = Ui.action(
            app.text("Open folder", "Otwórz folder"),
            "M216,68H132L105.33,48a20.12,20.12,0,0,0-12-4H40A20,20,0,0,0,20,64V200a20,20,0,0,0,20,20H216.89A19.13,19.13,0,0,0,236,200.89V88A20,20,0,0,0,216,68Zm-4,128H44V68H92l28.8,21.6A12,12,0,0,0,128,92h84Z",
            "ghost-button",
            "small-btn"
        );
        button.setOnAction(actionEvent -> app.openDirectory(Dirs.MODS));
        Button button2 = Ui.action(
            app.text("Add file", "Dodaj plik"),
            "M228,128a12,12,0,0,1-12,12H140v76a12,12,0,0,1-24,0V140H40a12,12,0,0,1,0-24h76V40a12,12,0,0,1,24,0v76h76A12,12,0,0,1,228,128Z",
            "ghost-button",
            "small-btn"
        );
        button2.setOnAction(actionEvent2 -> this.chooseModFiles());
        HBox hBox = Ui.pageHeader(
            I18n.t("nav.mods"),
            app.text(
                "Fabric mods for 1.21.11. Drop .jar files here to add them.", "Mody Fabric dla 1.21.11. Upuść tu pliki .jar, aby je dodać."
            ),
            button,
            button2
        );
        this.searchField.getStyleClass().add("search-input");
        HBox.setHgrow(this.searchField, Priority.ALWAYS);
        this.searchField.textProperty().addListener((observableValue, text3, modrinthQuery) -> {
            if (this.searchingModrinth) {
                this.modrinthQuery = modrinthQuery;
                this.pauseTransition.playFromStart();
            } else {
                this.installedQuery = modrinthQuery;
                this.filter(modrinthQuery);
            }
        });
        this.pauseTransition.setOnFinished(actionEvent3 -> this.search(0));
        HBox hBox2 = new HBox(
            10.0,
            Ui.icon(
                "M232.49,215.51,185,168a92.12,92.12,0,1,0-17,17l47.53,47.54a12,12,0,0,0,17-17ZM44,112a68,68,0,1,1,68,68A68.07,68.07,0,0,1,44,112Z",
                16.0
            ),
            this.searchField,
            this.countLabel
        );
        hBox2.setAlignment(Pos.CENTER_LEFT);
        hBox2.getStyleClass().add("search-box");
        this.searchField
            .focusedProperty()
            .addListener((observableValue2, flag3, flag4) -> hBox2.pseudoClassStateChanged(PseudoClass.getPseudoClass("focused"), flag4));
        HBox hBox3 = new HBox(12.0, this.tabs(), hBox2);
        hBox3.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(hBox2, Priority.ALWAYS);
        this.hoverPill.getStyleClass().add("list-hover-pill");
        this.listPane.getStyleClass().add("item-list");
        this.listPane.setAlignment(Pos.TOP_LEFT);
        this.listPane.addEventHandler(MouseEvent.MOUSE_EXITED, mouseEvent -> this.jellyPill.hide());
        this.resultsHoverPill.getStyleClass().add("list-hover-pill");
        this.resultsPane.getStyleClass().add("item-list");
        this.resultsPane.setAlignment(Pos.TOP_LEFT);
        this.resultsPane.addEventHandler(MouseEvent.MOUSE_EXITED, mouseEvent2 -> this.resultsPill.hide());
        this.installedScroll = Ui.scroll(this.listPane);
        this.resultsScroll = Ui.scroll(this.resultsPane);
        Ui.barInGutter(this.installedScroll);
        Ui.barInGutter(this.resultsScroll);
        this.resultsScroll.setVisible(false);
        this.resultsScroll.setOpacity(0.0);
        StackPane stackPane = new StackPane(this.installedScroll, this.resultsScroll);
        stackPane.setAlignment(Pos.TOP_CENTER);
        VBox.setVgrow(stackPane, Priority.ALWAYS);
        VBox vBox = new VBox(18.0, hBox, hBox3, stackPane);
        vBox.setMaxWidth(720.0);
        StackPane node = new StackPane(vBox);
        node.setAlignment(Pos.TOP_CENTER);
        node.setPadding(new Insets(40.0, 40.0, 28.0, 40.0));
        this.root = Ui.dropTarget(
            node,
            app.text("Drop to add these mods", "Upuść, aby dodać mody"),
            file -> file.getName().toLowerCase(Locale.ROOT).endsWith(".jar"),
            this::installFiles
        );
        this.root.getStyleClass().add("page");
        this.updateSearchPrompt();
        this.refresh();
    }

    Node root() {
        return this.root;
    }

    private Node tabs() {
        ToggleGroup toggleGroup = new ToggleGroup();
        ToggleButton toggleButton = new ToggleButton(this.app.text("Installed", "Zainstalowane"));
        ToggleButton toggleButton2 = new ToggleButton(this.app.text("Discover", "Odkrywaj"));
        HBox hBox = new HBox(2.0, toggleButton, toggleButton2);
        hBox.setAlignment(Pos.CENTER);
        hBox.getStyleClass().addAll("segmented", "tabs");
        hBox.setMaxSize(Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY);

        for (ToggleButton node : List.of(toggleButton, toggleButton2)) {
            node.setToggleGroup(toggleGroup);
            Ui.pressEffect(node, false);
            node.setOnAction(actionEvent -> {
                node.setSelected(true);
                this.show(node == toggleButton2);
            });
        }

        toggleButton.setSelected(true);
        return hBox;
    }

    private void show(boolean searchingModrinth) {
        if (this.searchingModrinth != searchingModrinth) {
            this.searchingModrinth = searchingModrinth;
            ScrollPane node = searchingModrinth ? this.resultsScroll : this.installedScroll;
            ScrollPane scrollPane = searchingModrinth ? this.installedScroll : this.resultsScroll;
            Spring spring = Ui.spring(scrollPane, "opacity", scrollPane.opacityProperty(), 1.0, 0.22);
            spring.onRest(() -> scrollPane.setVisible(false));
            spring.to(0.0);
            node.setVisible(true);
            Ui.enter(node, searchingModrinth ? 16.0 : -16.0, 0.0);
            this.searchField.setText(searchingModrinth ? this.modrinthQuery : this.installedQuery);
            this.updateSearchPrompt();
            if (searchingModrinth && !this.searchedOnce) {
                this.search(0);
            } else if (!searchingModrinth) {
                this.updateCountLabel();
            }
        }
    }

    private void updateSearchPrompt() {
        this.searchField
            .setPromptText(
                this.searchingModrinth
                    ? this.app.text("Search Modrinth for Fabric 1.21.11 mods", "Szukaj modów Fabric 1.21.11 na Modrinth")
                    : this.app.text("Search installed mods", "Szukaj zainstalowanych modów")
            );
        if (this.searchingModrinth) {
            this.countLabel.setText("Modrinth");
        }
    }

    private void installFiles(List<File> files) {
        int i = 0;

        for (File file : files) {
            try {
                Mods.install(file);
                i++;
            } catch (IOException exception) {
                this.app.toast(I18n.t("toast.error"), exception.getMessage(), true);
            }
        }

        if (i > 0) {
            this.app
                .toast(I18n.t("toast.info"), I18n.t("mods.installedSuccess", i == 1 ? files.get(0).getName() : i + " mods"), false);
            this.installedProjects = null;
            this.refresh();
        }
    }

    private void chooseModFiles() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle(this.app.text("Add mod", "Dodaj mod"));
        fileChooser.getExtensionFilters().add(new ExtensionFilter("Fabric mod (*.jar)", "*.jar"));
        List<File> files = fileChooser.showOpenMultipleDialog(this.app.stage());
        if (files != null && !files.isEmpty()) {
            this.installFiles(files);
        }
    }

    void refresh() {
        this.app.async(Mods::listMods, installedMods -> {
            this.installedMods = installedMods;
            this.enabledCount = (int)installedMods.stream().filter(Mods.InstalledMod::enabled).count();
            this.updateCountLabel();
            this.filter(this.installedQuery);
            Ui.stagger(this.modList.getChildren(), 10.0);
        }, exception -> this.app.toast(I18n.t("toast.error"), exception.getMessage(), true));
    }

    private void updateCountLabel() {
        if (!this.searchingModrinth) {
            this.countLabel.setText(this.app.text(this.enabledCount + " of " + this.installedMods.size() + " on", this.enabledCount + " z " + this.installedMods.size() + " wł."));
        }
    }

    private void filter(String text3) {
        this.jellyPill.hide();
        this.modList.getChildren().clear();
        String text4 = text3 == null ? "" : text3.trim().toLowerCase(Locale.ROOT);
        List<Mods.InstalledMod> installedMods = this.installedMods
            .stream()
            .filter(
                installedMod -> text4.isEmpty()
                    || installedMod.name().toLowerCase(Locale.ROOT).contains(text4)
                    || installedMod.id().toLowerCase(Locale.ROOT).contains(text4)
            )
            .toList();
        if (installedMods.isEmpty()) {
            ObservableList<Node> children = this.modList.getChildren();
            VBox vBox;
            if (this.installedMods.isEmpty()) {
                vBox = this.emptyState(
                    "M222.41,155.16a12,12,0,0,0-11.56-.69A16,16,0,0,1,188,139,16.2,16.2,0,0,1,202.8,124a15.830,15.830,0,0,1,8,1.5A12,12,0,0,0,228,114.7V72a20,20,0,0,0-20-20H176a40.15,40.15,0,0,0-12.62-29.16,39.67,39.67,0,0,0-29.94-10.76,40.08,40.08,0,0,0-37.34,37C96,50.07,96,51,96,52H64A20,20,0,0,0,44,72v28a40.15,40.15,0,0,0-29.16,12.62A40,40,0,0,0,41.1,179.9a28.3,28.3,0,0,0,2.9.1v28a20,20,0,0,0,20,20H208a20,20,0,0,0,20-20V165.31A12,12,0,0,0,222.41,155.16ZM204,204H68V165.31a12,12,0,0,0-17.15-10.84A15.9,15.9,0,0,1,42.8,156,16.2,16.2,0,0,1,28,141.06a16,16,0,0,1,22.82-15.52A12,12,0,0,0,68,114.7V76h42.7a12,12,0,0,0,10.83-17.15A15.9,15.9,0,0,1,120,50.8,16.19,16.19,0,0,1,134.94,36a16,16,0,0,1,15.53,22.81A12,12,0,0,0,161.31,76H204v24c-1,0-1.93,0-2.9.11A40,40,0,0,0,204,180h0Z",
                    this.app
                        .text(
                            "No mods yet. Find some in Discover, or drop a Fabric .jar here.",
                            "Brak modów. Znajdź je w Odkrywaj albo upuść tu plik .jar Fabric."
                        )
                );
            } else {
                vBox = this.emptyState(
                    "M232.49,215.51,185,168a92.12,92.12,0,1,0-17,17l47.53,47.54a12,12,0,0,0,17-17ZM44,112a68,68,0,1,1,68,68A68.07,68.07,0,0,1,44,112Z",
                    this.app.text("No installed mod matches \"" + text3.trim() + "\".", "Żaden zainstalowany mod nie pasuje do \"" + text3.trim() + "\".")
                );
            }

            children.add(vBox);
        } else {
            for (Mods.InstalledMod installedMod2 : installedMods) {
                this.modList.getChildren().add(this.modRow(installedMod2));
            }
        }
    }

    private VBox emptyState(String content, String text4) {
        StackPane stackPane = Ui.icon(content, 28.0);
        stackPane.getStyleClass().add("muted-icon");
        Label label = Ui.wrap(Ui.centered(Ui.label(text4, "empty-text")));
        label.setMaxWidth(380.0);
        VBox vBox = new VBox(12.0, stackPane, label);
        vBox.setAlignment(Pos.CENTER);
        vBox.setPadding(new Insets(44.0, 20.0, 44.0, 20.0));
        return vBox;
    }

    private static ImageView modIcon(Image image) {
        ImageView imageView = new ImageView(image);
        double d = isOpaqueSquare(image) ? 40.0 : 27.200000000000003;
        imageView.setFitWidth(d);
        imageView.setFitHeight(d);
        imageView.setPreserveRatio(true);
        imageView.setSmooth(true);
        return imageView;
    }

    private static boolean isOpaqueSquare(Image image) {
        PixelReader pixelReader = image.getPixelReader();
        int width = (int)image.getWidth();
        int height = (int)image.getHeight();
        if (pixelReader != null && width >= 4 && height >= 4 && Math.abs(width - height) <= 2) {
            int i = Math.max(1, width / 6);
            int[][] ints = new int[][]{
                {i, i},
                {width - 1 - i, i},
                {i, height - 1 - i},
                {width - 1 - i, height - 1 - i},
                {width / 2, 1},
                {1, height / 2}
            };

            for (int[] ints2 : ints) {
                if (pixelReader.getArgb(ints2[0], ints2[1]) >>> 24 < 200) {
                    return false;
                }
            }

            return true;
        } else {
            return false;
        }
    }

    private static Node placeholderIcon(Node node) {
        StackPane stackPane = new StackPane(node);
        stackPane.getStyleClass().add("item-icon-placeholder");
        stackPane.setMinSize(40.0, 40.0);
        stackPane.setMaxSize(40.0, 40.0);
        Rectangle clip = new Rectangle(40.0, 40.0);
        clip.setArcWidth(18.0);
        clip.setArcHeight(18.0);
        stackPane.setClip(clip);
        return stackPane;
    }

    private Node modRow(Mods.InstalledMod installedMod) {
        Node node;
        if (installedMod.icon() != null) {
            node = placeholderIcon(modIcon(installedMod.icon()));
        } else {
            node = placeholderIcon(
                Ui.icon(
                    "M222.41,155.16a12,12,0,0,0-11.56-.69A16,16,0,0,1,188,139,16.2,16.2,0,0,1,202.8,124a15.830,15.830,0,0,1,8,1.5A12,12,0,0,0,228,114.7V72a20,20,0,0,0-20-20H176a40.15,40.15,0,0,0-12.62-29.16,39.67,39.67,0,0,0-29.94-10.76,40.08,40.08,0,0,0-37.34,37C96,50.07,96,51,96,52H64A20,20,0,0,0,44,72v28a40.15,40.15,0,0,0-29.16,12.62A40,40,0,0,0,41.1,179.9a28.3,28.3,0,0,0,2.9.1v28a20,20,0,0,0,20,20H208a20,20,0,0,0,20-20V165.31A12,12,0,0,0,222.41,155.16ZM204,204H68V165.31a12,12,0,0,0-17.15-10.84A15.9,15.9,0,0,1,42.8,156,16.2,16.2,0,0,1,28,141.06a16,16,0,0,1,22.82-15.52A12,12,0,0,0,68,114.7V76h42.7a12,12,0,0,0,10.83-17.15A15.9,15.9,0,0,1,120,50.8,16.19,16.19,0,0,1,134.94,36a16,16,0,0,1,15.53,22.81A12,12,0,0,0,161.31,76H204v24c-1,0-1.93,0-2.9.11A40,40,0,0,0,204,180h0Z",
                    16.0
                )
            );
        }

        Label label = Ui.label(installedMod.name(), "item-name");
        HBox hBox = new HBox(8.0, label);
        hBox.setAlignment(Pos.CENTER_LEFT);
        if (!installedMod.version().isEmpty()) {
            hBox.getChildren().add(Ui.label(installedMod.version(), "item-tag"));
        }

        if (installedMod.managed()) {
            hBox.getChildren().add(Ui.label(this.app.text("Included", "Wbudowany"), "item-tag", "item-tag-system"));
        }

        String text3 = installedMod.description().isEmpty() ? installedMod.file().getFileName().toString() : installedMod.description();
        Label label3 = Ui.label(text3, "item-detail");
        label3.setMaxWidth(420.0);
        VBox vBox = new VBox(3.0, hBox, label3);
        vBox.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(vBox, Priority.ALWAYS);
        Label label4 = Ui.label(installedMod.formatSize(), "item-meta");
        boolean[] flags = new boolean[1];
        Path[] paths = new Path[]{installedMod.file()};
        Ui.ToggleSwitch toggleSwitch = new Ui.ToggleSwitch(installedMod.enabled());
        toggleSwitch.selectedProperty().addListener((observableValue, selected, flag4) -> {
            if (!flags[0]) {
                if (this.app.gameActive()) {
                    Mods.queueToggle(paths[0], flag4);
                    this.enabledCount = this.enabledCount + (flag4 ? 1 : -1);
                    this.updateCountLabel();
                    this.notifyRestartNeeded();
                } else {
                    try {
                        paths[0] = Mods.toggle(paths[0]);
                        this.enabledCount = this.enabledCount + (flag4 ? 1 : -1);
                        this.updateCountLabel();
                    } catch (Exception exception) {
                        flags[0] = true;
                        toggleSwitch.setSelected(selected);
                        flags[0] = false;
                        this.app.toast(this.app.text("Couldn't switch the mod", "Nie udało się przełączyć moda"), this.app.text("Close Minecraft first if it is running. " + exception.getMessage(), "Najpierw zamknij Minecrafta, jeśli działa. " + exception.getMessage()), true);
                    }
                }
            }
        });
        Button button = Ui.iconButton(
            "M216,48H180V36A28,28,0,0,0,152,8H104A28,28,0,0,0,76,36V48H40a12,12,0,0,0,0,24h4V208a20,20,0,0,0,20,20H192a20,20,0,0,0,20-20V72h4a12,12,0,0,0,0-24ZM100,36a4,4,0,0,1,4-4h48a4,4,0,0,1,4,4V48H100Zm88,168H68V72H188ZM116,104v64a12,12,0,0,1-24,0V104a12,12,0,0,1,24,0Zm48,0v64a12,12,0,0,1-24,0V104a12,12,0,0,1,24,0Z",
            this.app.text("Delete", "Usuń")
        );
        button.getStyleClass().add("delete-btn");
        if (installedMod.managed()) {
            button.setDisable(true);
            button.setOpacity(0.3);
        } else {
            button.setOnAction(
                actionEvent -> this.app
                    .confirm(
                        "M216,48H180V36A28,28,0,0,0,152,8H104A28,28,0,0,0,76,36V48H40a12,12,0,0,0,0,24h4V208a20,20,0,0,0,20,20H192a20,20,0,0,0,20-20V72h4a12,12,0,0,0,0-24ZM100,36a4,4,0,0,1,4-4h48a4,4,0,0,1,4,4V48H100Zm88,168H68V72H188ZM116,104v64a12,12,0,0,1-24,0V104a12,12,0,0,1,24,0Zm48,0v64a12,12,0,0,1-24,0V104a12,12,0,0,1,24,0Z",
                        I18n.t("mods.deleteConfirm", installedMod.name()),
                        this.app
                            .text(
                                "The file is removed from your mods folder. This cannot be undone.",
                                "Plik zostanie usunięty z folderu modów. Tej operacji nie można cofnąć."
                            ),
                        this.app.text("Delete", "Usuń"),
                        () -> {
                            if (this.app.gameActive()) {
                                Mods.queueDelete(paths[0]);
                                this.notifyRestartNeeded();
                                this.installedProjects = null;
                                this.refresh();
                            } else {
                                try {
                                    Mods.delete(
                                        new Mods.InstalledMod(
                                            paths[0],
                                            installedMod.id(),
                                            installedMod.name(),
                                            installedMod.version(),
                                            installedMod.description(),
                                            installedMod.icon(),
                                            toggleSwitch.isSelected(),
                                            installedMod.managed(),
                                            installedMod.sizeBytes()
                                        )
                                    );
                                    this.app.toast(I18n.t("toast.info"), I18n.t("mods.deletedSuccess", installedMod.name()), false);
                                    this.installedProjects = null;
                                    this.refresh();
                                } catch (IOException exception2) {
                                    this.app.toast(
                                        this.app.text("Couldn't delete the mod", "Nie udało się usunąć moda"), this.app.text("Close Minecraft first if it is running. " + exception2.getMessage(), "Najpierw zamknij Minecrafta, jeśli działa. " + exception2.getMessage()), true
                                    );
                                }
                            }
                        }
                    )
            );
        }

        HBox hBox2 = new HBox(14.0, label4, toggleSwitch, button);
        hBox2.setAlignment(Pos.CENTER_RIGHT);
        HBox target = new HBox(14.0, node, vBox, hBox2);
        target.getStyleClass().add("item-row");
        target.setAlignment(Pos.CENTER_LEFT);
        target.setMaxWidth(Double.MAX_VALUE);
        target.addEventHandler(MouseEvent.MOUSE_ENTERED, mouseEvent -> this.jellyPill.to(target, true));
        return target;
    }

    private void search(int offset) {
        int i2 = ++this.searchGeneration;
        String modrinthQuery = this.modrinthQuery;
        if (offset == 0) {
            this.resultsPill.hide();
            this.resultsList.getChildren().setAll(this.loadingRow());
        }

        this.app
            .async(
                () -> {
                    Modrinth.SearchResult searchResult = Modrinth.search(modrinthQuery, offset, SEARCH_PAGE_SIZE);
                    Object installedProjects = this.installedProjects;
                    if (installedProjects == null) {
                        try {
                            installedProjects = Modrinth.installedProjects();
                        } catch (Exception exception) {
                            installedProjects = new HashSet();
                        }
                    }

                    return new Object[]{searchResult, installedProjects};
                },
                objects -> {
                    if (i2 == this.searchGeneration) {
                        this.searchedOnce = true;
                        Modrinth.SearchResult searchResult2 = (Modrinth.SearchResult)objects[0];
                        Set set3 = (Set)objects[1];
                        this.installedProjects = new HashSet<>(set3);
                        this.resultsList
                            .getChildren()
                            .removeIf(node -> node.getStyleClass().contains("load-more") || node.getStyleClass().contains("loading-row"));
                        if (offset == 0) {
                            this.resultsList.getChildren().clear();
                        }

                        if (searchResult2.hits().isEmpty() && offset == 0) {
                            this.resultsList.getChildren().add(
                                this.emptyState(
                                    "M232.49,215.51,185,168a92.12,92.12,0,1,0-17,17l47.53,47.54a12,12,0,0,0,17-17ZM44,112a68,68,0,1,1,68,68A68.07,68.07,0,0,1,44,112Z",
                                    this.app.text("Nothing on Modrinth matches \"" + modrinthQuery.trim() + "\" for Fabric 1.21.11.", "Nic na Modrinth nie pasuje do \"" + modrinthQuery.trim() + "\" dla Fabric 1.21.11.")
                                )
                            );
                        } else {
                            int i3 = this.resultsList.getChildren().size();

                            for (Modrinth.Project hit : searchResult2.hits()) {
                                this.resultsList.getChildren().add(this.hitRow(hit));
                            }

                            Ui.stagger(this.resultsList.getChildren().subList(i3, this.resultsList.getChildren().size()), 10.0);
                            int i4 = searchResult2.offset() + searchResult2.hits().size();
                            if (i4 < searchResult2.total()) {
                                this.resultsList.getChildren().add(this.loadMore(i4, searchResult2.total()));
                            }

                            this.countLabel.setText(this.app.text(Modrinth.compact(searchResult2.total()) + " results", Modrinth.compact(searchResult2.total()) + " wyników"));
                        }
                    }
                },
                exception2 -> {
                    if (i2 == this.searchGeneration) {
                        this.resultsList.getChildren().removeIf(node2 -> node2.getStyleClass().contains("loading-row"));
                        Problems.Problem problem = Problems.from(this.app, exception2, () -> this.search(offset));
                        VBox vBox = new VBox(Ui.problemCard(problem));
                        vBox.setPadding(new Insets(10.0));
                        if (offset == 0) {
                            this.resultsList.getChildren().setAll(vBox);
                        } else {
                            this.resultsList.getChildren().add(vBox);
                        }
                    }
                }
            );
    }

    private Node loadingRow() {
        Arc arc = new Arc(10.0, 10.0, 8.0, 8.0, 90.0, -250.0);
        arc.setType(ArcType.OPEN);
        arc.setStrokeLineCap(StrokeLineCap.ROUND);
        arc.getStyleClass().add("step-spin");
        Pane pane = new Pane(arc);
        pane.setMinSize(20.0, 20.0);
        pane.setMaxSize(20.0, 20.0);
        RotateTransition rotateTransition = new RotateTransition(Duration.millis(800.0), pane);
        rotateTransition.setByAngle(360.0);
        rotateTransition.setInterpolator(Interpolator.LINEAR);
        rotateTransition.setCycleCount(-1);
        rotateTransition.play();
        pane.sceneProperty().addListener((observableValue, scene, scene2) -> {
            if (scene2 == null) {
                rotateTransition.stop();
            }
        });
        HBox hBox = new HBox(12.0, pane, Ui.label(this.app.text("Searching Modrinth...", "Szukanie na Modrinth..."), "empty-text"));
        hBox.setAlignment(Pos.CENTER);
        hBox.setPadding(new Insets(40.0));
        hBox.getStyleClass().add("loading-row");
        return hBox;
    }

    private Node loadMore(int offset, int i2) {
        Button button = Ui.button(this.app.text("Show more (" + (i2 - offset) + " left)", "Pokaż więcej (zostało " + (i2 - offset) + ")"), "ghost-button", "small-btn");
        button.setOnAction(actionEvent -> {
            button.setDisable(true);
            button.setText(this.app.text("Loading...", "Wczytywanie..."));
            this.search(offset);
        });
        HBox hBox = new HBox(button);
        hBox.setAlignment(Pos.CENTER);
        hBox.setPadding(new Insets(10.0, 0.0, 8.0, 0.0));
        hBox.getStyleClass().add("load-more");
        return hBox;
    }

    private Node hitRow(Modrinth.Project project) {
        StackPane stackPane = new StackPane(
            Ui.icon(
                "M222.41,155.16a12,12,0,0,0-11.56-.69A16,16,0,0,1,188,139,16.2,16.2,0,0,1,202.8,124a15.830,15.830,0,0,1,8,1.5A12,12,0,0,0,228,114.7V72a20,20,0,0,0-20-20H176a40.15,40.15,0,0,0-12.62-29.16,39.67,39.67,0,0,0-29.94-10.76,40.08,40.08,0,0,0-37.34,37C96,50.07,96,51,96,52H64A20,20,0,0,0,44,72v28a40.15,40.15,0,0,0-29.16,12.62A40,40,0,0,0,41.1,179.9a28.3,28.3,0,0,0,2.9.1v28a20,20,0,0,0,20,20H208a20,20,0,0,0,20-20V165.31A12,12,0,0,0,222.41,155.16ZM204,204H68V165.31a12,12,0,0,0-17.15-10.84A15.9,15.9,0,0,1,42.8,156,16.2,16.2,0,0,1,28,141.06a16,16,0,0,1,22.82-15.52A12,12,0,0,0,68,114.7V76h42.7a12,12,0,0,0,10.83-17.15A15.9,15.9,0,0,1,120,50.8,16.19,16.19,0,0,1,134.94,36a16,16,0,0,1,15.53,22.81A12,12,0,0,0,161.31,76H204v24c-1,0-1.93,0-2.9.11A40,40,0,0,0,204,180h0Z",
                16.0
            )
        );
        Node node = placeholderIcon(stackPane);
        String iconUrl = project.iconUrl();
        Image image = this.iconCache.get(iconUrl);
        if (image != null) {
            stackPane.getChildren().setAll(modIcon(image));
        } else if (!iconUrl.isBlank()) {
            this.app.async(() -> Modrinth.icon(iconUrl), image2 -> {
                this.iconCache.put(iconUrl, image2);
                if (this.iconCache.size() > ICON_CACHE_SIZE) {
                    this.iconCache.remove(this.iconCache.keySet().iterator().next());
                }

                ImageView imageView = modIcon(image2);
                stackPane.getChildren().setAll(imageView);
                imageView.setOpacity(0.0);
                Ui.spring(imageView, "opacity", imageView.opacityProperty(), 1.0, 0.3).to(1.0);
            }, exception -> {
                System.err.println("[Launcher] Modrinth icon for " + project.id() + ": " + exception);
            });
        }

        Label label = Ui.label(project.title(), "item-name");
        Label label3 = Ui.label(this.app.text("by " + project.author(), "autor: " + project.author()), "item-meta");
        HBox hBox = new HBox(8.0, label, label3);
        hBox.setAlignment(Pos.BASELINE_LEFT);
        Label label4 = Ui.label(project.description(), "item-detail");
        label4.setMaxWidth(420.0);
        VBox vBox = new VBox(3.0, hBox, label4);
        vBox.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(vBox, Priority.ALWAYS);
        Label label5 = Ui.label(Modrinth.compact(project.downloads()), "item-downloads");
        label5.setAlignment(Pos.CENTER_RIGHT);
        label5.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(label5, Priority.ALWAYS);
        HBox hBox2 = new HBox(
            7.0,
            Ui.icon(
                "M224,144a14,14,0,0,0-28,0v48H60V144a14,14,0,0,0-28,0v62a14,14,0,0,0,14,14H210a14,14,0,0,0,14-14ZM114,36v76L94,92a14,14,0,0,0-20,20l44,44a14,14,0,0,0,20,0l44-44a14,14,0,0,0-20-20l-20,20V36a14,14,0,0,0-28,0Z",
                16.0
            ),
            label5
        );
        hBox2.getStyleClass().add("download-column");
        hBox2.setAlignment(Pos.CENTER_LEFT);
        hBox2.setMinWidth(86.0);
        hBox2.setPrefWidth(86.0);
        hBox2.setMaxWidth(86.0);
        Button button = Ui.button("", "small-btn");
        button.setMinWidth(136.0);
        button.setPrefWidth(136.0);
        button.setMaxWidth(136.0);
        this.styleInstallButton(button, project);
        button.setOnAction(actionEvent -> this.install(project, button));
        HBox hBox3 = new HBox(14.0, hBox2, button);
        hBox3.setAlignment(Pos.CENTER_RIGHT);
        HBox target = new HBox(14.0, node, vBox, hBox3);
        target.getStyleClass().add("item-row");
        target.setAlignment(Pos.CENTER_LEFT);
        target.setMaxWidth(Double.MAX_VALUE);
        target.addEventHandler(MouseEvent.MOUSE_ENTERED, mouseEvent -> this.resultsPill.to(target, true));
        return target;
    }

    private void styleInstallButton(Button button, Modrinth.Project project) {
        button.getStyleClass().removeAll("primary-button", "ghost-button", "installed-button");
        boolean flag3 = this.installedProjects != null && this.installedProjects.contains(project.id());
        if (this.installingProjects.contains(project.id())) {
            button.getStyleClass().add("ghost-button");
            button.setText(this.app.text("Installing", "Instalowanie"));
            button.setGraphic(null);
            button.setDisable(true);
        } else if (flag3) {
            button.getStyleClass().addAll("ghost-button", "installed-button");
            button.setText(this.app.text("Installed", "Zainstalowany"));
            button.setGraphic(
                Ui.icon("M232.49,80.49l-128,128a12,12,0,0,1-17,0l-56-56a12,12,0,1,1,17-17L96,183,215.51,63.51a12,12,0,0,1,17,17Z", 12.0)
            );
            button.setDisable(true);
        } else {
            button.getStyleClass().add("primary-button");
            button.setText(this.app.text("Install", "Zainstaluj"));
            button.setGraphic(
                Ui.icon(
                    "M224,144a14,14,0,0,0-28,0v48H60V144a14,14,0,0,0-28,0v62a14,14,0,0,0,14,14H210a14,14,0,0,0,14-14ZM114,36v76L94,92a14,14,0,0,0-20,20l44,44a14,14,0,0,0,20,0l44-44a14,14,0,0,0-20-20l-20,20V36a14,14,0,0,0-28,0Z",
                    12.0
                )
            );
            button.setDisable(false);
        }
    }

    private void install(Modrinth.Project project, Button button) {
        if (this.installingProjects.add(project.id())) {
            this.styleInstallButton(button, project);
            Set<String> installedProjects = this.installedProjects == null ? new HashSet<>() : new HashSet<>(this.installedProjects);
            this.app
                .async(
                    () -> Modrinth.install(project.id(), installedProjects, (text3, d) -> {}),
                    paths -> {
                        this.installingProjects.remove(project.id());
                        this.installedProjects = installedProjects;
                        this.installedProjects.add(project.id());
                        this.styleInstallButton(button, project);
                        Sounds.play(Sounds.Sound.SUCCESS);
                        Ui.pop(button, 0.85);
                        int i = paths.size() - 1;
                        App app = this.app;
                        App app3 = this.app;
                        String text4 = "Installed " + project.title();
                        String text5 = app3.text(text4, "Zainstalowano " + project.title());
                        if (i > 0) {
                            text4 = this.app
                                .text("Also added " + i + " required " + (i == 1 ? "dependency" : "dependencies") + ".", "Dodano też " + i + " wymagane zależności.");
                        } else {
                            text4 = this.app.text("It loads the next time you launch.", "Wczyta się przy następnym uruchomieniu.");
                        }

                        app.toast(text5, text4, false);
                        this.refresh();
                    },
                    exception -> {
                        this.installingProjects.remove(project.id());
                        this.styleInstallButton(button, project);
                        this.app.showProblem(Problems.from(this.app, exception, () -> this.install(project, button)));
                    }
                );
        }
    }
}
