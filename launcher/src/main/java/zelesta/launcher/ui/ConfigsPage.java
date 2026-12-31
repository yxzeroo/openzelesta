package zelesta.launcher.ui;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.stage.FileChooser;
import javafx.stage.FileChooser.ExtensionFilter;
import zelesta.launcher.core.Configs;
import zelesta.launcher.core.I18n;

final class ConfigsPage {
    private static final Pattern CONFIG_NAME_HEADER = Pattern.compile("^#\\s*Zelesta config:\\s*(.+?)\\s*$", 8);
    private static final DateTimeFormatter SAVED_DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy  HH:mm")
        .withZone(ZoneId.systemDefault());
    private final App app;
    private final StackPane root;
    private final VBox configList = new VBox(0.0);
    private final Rectangle hoverPill = new Rectangle();
    private final StackPane listPane = new StackPane(this.hoverPill, this.configList);
    private final JellyPill jellyPill = new JellyPill(this.hoverPill, this.listPane).radius(12.0);

    ConfigsPage(App app) {
        this.app = app;
        Button button = Ui.action(
            app.text("Paste", "Wklej"),
            "M216,28H88A12,12,0,0,0,76,40V76H40A12,12,0,0,0,28,88V216a12,12,0,0,0,12,12H168a12,12,0,0,0,12-12V180h36a12,12,0,0,0,12-12V40A12,12,0,0,0,216,28ZM156,204H52V100H156Zm48-48H180V88a12,12,0,0,0-12-12H100V52H204Z",
            "ghost-button",
            "small-btn"
        );
        button.setTooltip(new Tooltip(I18n.t("configs.paste")));
        button.setOnAction(actionEvent -> this.pasteFromClipboard());
        Button button2 = Ui.action(
            app.text("Open folder", "Otwórz folder"),
            "M216,68H132L105.33,48a20.12,20.12,0,0,0-12-4H40A20,20,0,0,0,20,64V200a20,20,0,0,0,20,20H216.89A19.13,19.13,0,0,0,236,200.89V88A20,20,0,0,0,216,68Zm-4,128H44V68H92l28.8,21.6A12,12,0,0,0,128,92h84Z",
            "ghost-button",
            "small-btn"
        );
        button2.setOnAction(actionEvent2 -> app.openFolder(Configs.DIR));
        Button button3 = Ui.action(
            app.text("Import", "Importuj"),
            "M228,128a12,12,0,0,1-12,12H140v76a12,12,0,0,1-24,0V140H40a12,12,0,0,1,0-24h76V40a12,12,0,0,1,24,0v76h76A12,12,0,0,1,228,128Z",
            "primary-button",
            "small-btn"
        );
        button3.setOnAction(actionEvent3 -> this.chooseImportFiles());
        HBox hBox = Ui.pageHeader(
            I18n.t("configs.title"),
            app.text(
                "Saved in game. Copy one to share, or import a .txt file.",
                "Zapisane w grze. Skopiuj, by udostępnić, albo zaimportuj plik .txt."
            ),
            button,
            button2,
            button3
        );
        this.hoverPill.getStyleClass().add("list-hover-pill");
        this.listPane.getStyleClass().add("item-list");
        this.listPane.setAlignment(Pos.TOP_LEFT);
        this.listPane.addEventHandler(MouseEvent.MOUSE_EXITED, mouseEvent -> this.jellyPill.hide());
        ScrollPane scrollPane = Ui.scroll(this.listPane);
        Ui.barInGutter(scrollPane);
        VBox.setVgrow(scrollPane, Priority.ALWAYS);
        VBox vBox = new VBox(20.0, hBox, scrollPane);
        vBox.setMaxWidth(720.0);
        StackPane node = new StackPane(vBox);
        node.setAlignment(Pos.TOP_CENTER);
        node.setPadding(new Insets(40.0, 40.0, 28.0, 40.0));
        this.root = Ui.dropTarget(
            node, app.text("Drop to import these configs", "Upuść, aby zaimportować configi"), ConfigsPage::isConfigFile, this::importFiles
        );
        this.root.getStyleClass().add("page");
        this.refresh();
    }

    Node root() {
        return this.root;
    }

    private static boolean isConfigFile(File file) {
        return file.getName().toLowerCase(Locale.ROOT).endsWith(".txt");
    }

    private void chooseImportFiles() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle(I18n.t("configs.import"));
        fileChooser.getExtensionFilters().add(new ExtensionFilter("Zelesta config (*.txt)", "*.txt"));
        List<File> files = fileChooser.showOpenMultipleDialog(this.app.stage());
        if (files != null) {
            this.importFiles(files);
        }
    }

    private void importFiles(List<File> files) {
        List<Path> paths = files.stream().filter(ConfigsPage::isConfigFile).map(File::toPath).toList();
        if (!paths.isEmpty()) {
            this.app.async(() -> {
                List<String> imported = new ArrayList<>();
                List<String> failed = new ArrayList<>();

                for (Path path : paths) {
                    try {
                        imported.add(displayName(Configs.importFile(Configs.DIR, path)));
                    } catch (Exception exception) {
                        failed.add(path.getFileName() + ": " + exception.getMessage());
                    }
                }

                return new ImportResult(imported, failed);
            }, importResult -> {
                if (!importResult.imported().isEmpty()) {
                    this.app.toast(I18n.t("toast.info"), I18n.t("configs.imported", String.join("', '", importResult.imported())), false);
                }

                if (!importResult.failed().isEmpty()) {
                    this.app.toast(I18n.t("configs.importFailed"), String.join("\n", importResult.failed()), true);
                }

                this.refresh();
            }, exception2 -> this.app.toast(I18n.t("configs.importFailed"), exception2.getMessage(), true));
        }
    }

    private void pasteFromClipboard() {
        Clipboard systemClipboard = Clipboard.getSystemClipboard();
        String text = systemClipboard.hasString() ? systemClipboard.getString() : null;
        if (text != null && !text.isBlank()) {
            Matcher matcher = CONFIG_NAME_HEADER.matcher(text);
            String text2 = matcher.find() ? matcher.group(1) : I18n.t("configs.pasteName");
            this.app.async(() -> {
                String name;
                try {
                    name = Configs.cleanName(text2);
                } catch (IllegalArgumentException exception) {
                    name = Configs.cleanName(I18n.t("configs.pasteName"));
                }

                return displayName(Configs.save(Configs.DIR, name, text.getBytes(StandardCharsets.UTF_8), false));
            }, text4 -> {
                this.app.toast(I18n.t("toast.info"), I18n.t("configs.imported", text4), false);
                this.refresh();
            }, exception2 -> this.app.toast(I18n.t("configs.importFailed"), exception2.getMessage(), true));
        } else {
            this.app.toast(I18n.t("configs.importFailed"), I18n.t("configs.clipboardEmpty"), true);
        }
    }

    private static String displayName(Path path) {
        String toString = path.getFileName().toString();
        return toString.substring(0, toString.length() - ".txt".length());
    }

    void refresh() {
        this.app.async(() -> {
            List<Row> rows = new ArrayList<>();

            for (Configs.ConfigEntry entry : Configs.list(Configs.DIR)) {
                int settings = 0;

                for (String text : Configs.read(entry.file()).split("\n")) {
                    String text2 = text.strip();
                    if (!text2.isEmpty() && !text2.startsWith("#") && text2.indexOf(61) > 0) {
                        settings++;
                    }
                }

                rows.add(new Row(entry, settings));
            }

            return rows;
        }, this::showRows, exception -> this.app.toast(I18n.t("toast.error"), exception.getMessage(), true));
    }

    private void showRows(List<Row> rows) {
        this.jellyPill.hide();
        this.configList.getChildren().clear();
        if (rows.isEmpty()) {
            StackPane stackPane = Ui.icon(
                "M216.49,79.52l-56-56A12,12,0,0,0,152,20H56A20,20,0,0,0,36,40V216a20,20,0,0,0,20,20H200a20,20,0,0,0,20-20V88A12,12,0,0,0,216.49,79.52ZM160,57l23,23H160ZM60,212V44h76V92a12,12,0,0,0,12,12h48V212Zm112-80a12,12,0,0,1-12,12H96a12,12,0,0,1,0-24h64A12,12,0,0,1,172,132Zm0,40a12,12,0,0,1-12,12H96a12,12,0,0,1,0-24h64A12,12,0,0,1,172,172Z",
                30.0
            );
            stackPane.getStyleClass().add("muted-icon");
            VBox vBox = new VBox(12.0, stackPane, Ui.label(I18n.t("configs.empty"), "empty-text"));
            vBox.setAlignment(Pos.CENTER);
            vBox.setPadding(new Insets(46.0, 0.0, 46.0, 0.0));
            this.configList.getChildren().add(vBox);
        } else {
            for (Row row : rows) {
                this.configList.getChildren().add(this.row(row));
            }

            Ui.stagger(this.configList.getChildren(), 10.0);
        }
    }

    private Node row(Row row) {
        Configs.ConfigEntry configEntry = row.entry();
        StackPane stackPane = new StackPane(
            Ui.icon(
                "M216.49,79.52l-56-56A12,12,0,0,0,152,20H56A20,20,0,0,0,36,40V216a20,20,0,0,0,20,20H200a20,20,0,0,0,20-20V88A12,12,0,0,0,216.49,79.52ZM160,57l23,23H160ZM60,212V44h76V92a12,12,0,0,0,12,12h48V212Zm112-80a12,12,0,0,1-12,12H96a12,12,0,0,1,0-24h64A12,12,0,0,1,172,132Zm0,40a12,12,0,0,1-12,12H96a12,12,0,0,1,0-24h64A12,12,0,0,1,172,172Z",
                16.0
            )
        );
        stackPane.getStyleClass().add("item-icon-placeholder");
        stackPane.setMinSize(40.0, 40.0);
        stackPane.setMaxSize(40.0, 40.0);
        Label label = Ui.label(configEntry.name(), "item-name");
        String text;
        if (configEntry.builtIn()) {
            text = I18n.t("configs.default");
        } else {
            App app = this.app;
            String text2 = SAVED_DATE_FORMAT.format(configEntry.modified());
            text2 = "Saved " + text2 + ", " + row.settings() + " settings";
            text = app.text(text2, "Zapisano " + SAVED_DATE_FORMAT.format(configEntry.modified()) + ", ustawień: " + row.settings());
        }

        Label label2 = Ui.label(text, "item-detail");
        VBox vBox = new VBox(3.0, label, label2);
        vBox.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(vBox, Priority.ALWAYS);
        Button button = Ui.iconButton(
            "M216,28H88A12,12,0,0,0,76,40V76H40A12,12,0,0,0,28,88V216a12,12,0,0,0,12,12H168a12,12,0,0,0,12-12V180h36a12,12,0,0,0,12-12V40A12,12,0,0,0,216,28ZM156,204H52V100H156Zm48-48H180V88a12,12,0,0,0-12-12H100V52H204Z",
            I18n.t("configs.copy")
        );
        button.setOnAction(actionEvent -> this.copy(configEntry));
        Button button2 = Ui.iconButton(
            "M216,48H180V36A28,28,0,0,0,152,8H104A28,28,0,0,0,76,36V48H40a12,12,0,0,0,0,24h4V208a20,20,0,0,0,20,20H192a20,20,0,0,0,20-20V72h4a12,12,0,0,0,0-24ZM100,36a4,4,0,0,1,4-4h48a4,4,0,0,1,4,4V48H100Zm88,168H68V72H188ZM116,104v64a12,12,0,0,1-24,0V104a12,12,0,0,1,24,0Zm48,0v64a12,12,0,0,1-24,0V104a12,12,0,0,1,24,0Z",
            this.app.text("Delete", "Usuń")
        );
        if (configEntry.builtIn()) {
            button2.setDisable(true);
            button2.setOpacity(0.3);
        } else {
            button2.getStyleClass().add("delete-btn");
            button2.setOnAction(
                actionEvent2 -> this.app
                    .confirm(
                        "M216,48H180V36A28,28,0,0,0,152,8H104A28,28,0,0,0,76,36V48H40a12,12,0,0,0,0,24h4V208a20,20,0,0,0,20,20H192a20,20,0,0,0,20-20V72h4a12,12,0,0,0,0-24ZM100,36a4,4,0,0,1,4-4h48a4,4,0,0,1,4,4V48H100Zm88,168H68V72H188ZM116,104v64a12,12,0,0,1-24,0V104a12,12,0,0,1,24,0Zm48,0v64a12,12,0,0,1-24,0V104a12,12,0,0,1,24,0Z",
                        I18n.t("configs.deleteTitle", configEntry.name()),
                        I18n.t("configs.deleteBody"),
                        this.app.text("Delete", "Usuń"),
                        () -> this.app.async(() -> {
                            Configs.delete(configEntry);
                            return configEntry.name();
                        }, text7 -> {
                            this.app.toast(I18n.t("toast.info"), I18n.t("configs.deleted", text7), false);
                            this.refresh();
                        }, exception -> this.app.toast(I18n.t("toast.error"), exception.getMessage(), true))
                    )
            );
        }

        HBox hBox = new HBox(4.0, button, button2);
        hBox.setAlignment(Pos.CENTER_RIGHT);
        HBox target = new HBox(14.0, stackPane, vBox, hBox);
        target.getStyleClass().add("item-row");
        target.setAlignment(Pos.CENTER_LEFT);
        target.setMaxWidth(Double.MAX_VALUE);
        target.addEventHandler(MouseEvent.MOUSE_ENTERED, mouseEvent -> this.jellyPill.to(target, true));
        return target;
    }

    private void copy(Configs.ConfigEntry configEntry) {
        this.app.async(() -> Configs.read(configEntry.file()), text -> {
            ClipboardContent clipboardContent = new ClipboardContent();
            clipboardContent.putString(text);
            Clipboard.getSystemClipboard().setContent(clipboardContent);
            this.app.toast(I18n.t("toast.info"), I18n.t("configs.copied", configEntry.name()), false);
        }, exception -> this.app.toast(I18n.t("toast.error"), exception.getMessage(), true));
    }

    private record ImportResult(List<String> imported, List<String> failed) {
    }

    private record Row(Configs.ConfigEntry entry, int settings) {
    }
}
