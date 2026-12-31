package zelesta.launcher.ui;

import java.io.PrintStream;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import zelesta.launcher.core.GameAccounts;
import zelesta.launcher.core.MicrosoftAuth;
import zelesta.launcher.core.Nickname;

final class AccountsDialog {
    private static final double AVATAR_SIZE = 40.0;
    private final App app;
    private final Runnable onChanged;
    private final VBox card = new VBox(12.0);
    private AtomicBoolean cancelled;

    private AccountsDialog(App app, Runnable onChanged) {
        this.app = app;
        this.onChanged = onChanged;
        this.card.getStyleClass().addAll("dialog-card", "accounts-card");
        this.card.setAlignment(Pos.TOP_CENTER);
        this.card.setPrefWidth(440.0);
        this.card.setMaxWidth(Double.NEGATIVE_INFINITY);
        this.card.setMaxHeight(Double.NEGATIVE_INFINITY);
    }

    static void open(App app, Runnable onChanged) {
        app.accounts.reloadFrom(GameAccounts.load(app.authScope()));
        AccountsDialog accountsDialog = new AccountsDialog(app, onChanged);
        if (app.accounts.accounts.isEmpty()) {
            accountsDialog.choose();
        } else {
            accountsDialog.pick();
        }

        app.dialog(accountsDialog.card, true);
    }

    private void showContent(String content, String text2, String text3, Node... nodes) {
        this.cancelLogin();
        StackPane stackPane = new StackPane(Ui.icon(content, 22.0));
        stackPane.getStyleClass().add("dialog-badge");
        stackPane.setMinSize(52.0, 52.0);
        stackPane.setMaxSize(52.0, 52.0);
        this.card.getChildren().setAll(stackPane, Ui.wrap(Ui.centered(Ui.label(text2, "dialog-title"))));
        if (text3 != null) {
            this.card.getChildren().add(Ui.wrap(Ui.centered(Ui.label(text3, "dialog-text"))));
        }

        this.card.getChildren().addAll(nodes);
    }

    private static HBox buttonRow(Node... nodes) {
        HBox hBox = new HBox(10.0, nodes);
        hBox.setAlignment(Pos.CENTER);

        for (Node node : nodes) {
            HBox.setHgrow(node, Priority.ALWAYS);
            if (node instanceof Region region) {
                region.setMinWidth(Double.NEGATIVE_INFINITY);
                region.setMaxWidth(Double.MAX_VALUE);
            }
        }

        VBox.setMargin(hBox, new Insets(6.0, 0.0, 0.0, 0.0));
        return hBox;
    }

    private void pick() {
        VBox vBox = new VBox(2.0);
        vBox.getStyleClass().add("item-list");

        for (GameAccounts.Account account : this.app.accounts.accounts) {
            vBox.getChildren().add(this.row(account));
        }

        Button button = Ui.action(
            this.app.text("Add account", "Dodaj konto"),
            "M228,128a12,12,0,0,1-12,12H140v76a12,12,0,0,1-24,0V140H40a12,12,0,0,1,0-24h76V40a12,12,0,0,1,24,0v76h76A12,12,0,0,1,228,128Z",
            "ghost-button"
        );
        button.setOnAction(actionEvent -> this.choose());
        Button button2 = Ui.button(this.app.text("Done", "Gotowe"), "primary-button");
        button2.setOnAction(actionEvent2 -> this.app.closeDialog());
        this.showContent(
            "M234.38,210a123.36,123.36,0,0,0-60.78-53.23,76,76,0,1,0-91.2,0A123.36,123.36,0,0,0,21.62,210a12,12,0,1,0,20.77,12c18.12-31.32,50.12-50,85.61-50s67.49,18.69,85.61,50a12,12,0,0,0,20.77-12ZM76,96a52,52,0,1,1,52,52A52.06,52.06,0,0,1,76,96Z",
            this.app.text("Who's playing?", "Kto gra?"),
            this.app.text("Pick the Minecraft account for this session.", "Wybierz konto Minecraft na tę sesję."),
            vBox,
            buttonRow(button, button2)
        );
    }

    private Node row(GameAccounts.Account account) {
        boolean flag = account == this.app.accounts.selectedAccount();
        StackPane stackPane = new StackPane(Ui.avatar(account.name, 40.0));
        Runnable action = () -> {
            Image image = SkinHeads.cached(account);
            if (image != null) {
                stackPane.getChildren().setAll(SkinHeads.view(image, 40.0));
            }
        };
        action.run();
        if (SkinHeads.cached(account) == null) {
            this.app.async(() -> SkinHeads.load(account), image2 -> action.run(), exception -> {
                System.err.println("[Launcher] Skin: " + exception.getClass().getSimpleName());
            });
        }

        Label label = Ui.label(account.name, "row-title");
        Label label2 = Ui.label(account.isMicrosoft() ? "Microsoft" : this.app.text("Offline", "Offline"), "row-detail");
        VBox vBox = new VBox(1.0, label, label2);
        vBox.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(vBox, Priority.ALWAYS);
        vBox.setMaxWidth(Double.MAX_VALUE);
        Button button = Ui.iconButton(
            "M216,48H180V36A28,28,0,0,0,152,8H104A28,28,0,0,0,76,36V48H40a12,12,0,0,0,0,24h4V208a20,20,0,0,0,20,20H192a20,20,0,0,0,20-20V72h4a12,12,0,0,0,0-24ZM100,36a4,4,0,0,1,4-4h48a4,4,0,0,1,4,4V48H100Zm88,168H68V72H188ZM116,104v64a12,12,0,0,1-24,0V104a12,12,0,0,1,24,0Zm48,0v64a12,12,0,0,1-24,0V104a12,12,0,0,1,24,0Z",
            this.app.text("Remove account", "Usuń konto")
        );
        button.setOnAction(actionEvent -> {
            this.app.accounts.remove(account);
            this.app.accounts.save(this.app.authScope());
            this.onChanged.run();
            if (this.app.accounts.accounts.isEmpty()) {
                this.choose();
            } else {
                this.pick();
            }
        });
        HBox hBox = new HBox(12.0, stackPane, vBox);
        if (flag) {
            StackPane stackPane2 = Ui.icon(
                "M232.49,80.49l-128,128a12,12,0,0,1-17,0l-56-56a12,12,0,1,1,17-17L96,183,215.51,63.51a12,12,0,0,1,17,17Z", 14.0
            );
            stackPane2.getStyleClass().add("account-check");
            hBox.getChildren().add(stackPane2);
        }

        hBox.getChildren().add(button);
        hBox.setAlignment(Pos.CENTER_LEFT);
        hBox.getStyleClass().addAll("account-row", "clickable-tile");
        hBox.pseudoClassStateChanged(PseudoClass.getPseudoClass("selected"), flag);
        hBox.setCursor(Cursor.HAND);
        hBox.setOnMouseClicked(mouseEvent -> {
            if (!(mouseEvent.getTarget() instanceof Node node && isWithin(node, button))) {
                this.app.accounts.selected = account.uuid;
                this.app.accounts.save(this.app.authScope());
                this.onChanged.run();
                this.app.closeDialog();
            }
        });
        Ui.fluidButton(hBox, 1.0, 0.98, false);
        return hBox;
    }

    private static boolean isWithin(Node node, Node node2) {
        for (Node parent = node; parent != null; parent = parent.getParent()) {
            if (parent == node2) {
                return true;
            }
        }

        return false;
    }

    private void choose() {
        Node node = this.option(
            "M208,36H48A20,20,0,0,0,28,56v56c0,54.29,26.32,87.22,48.4,105.29,23.71,19.39,47.44,26,48.44,26.29a12.1,12.1,0,0,0,6.32,0c1-.28,24.73-6.9,48.44-26.29,22.08-18.07,48.4-51,48.4-105.29V56A20,20,0,0,0,208,36Zm-4,76c0,35.71-13.09,64.69-38.91,86.15A126.28,126.28,0,0,1,128,219.38a126.14,126.14,0,0,1-37.09-21.23C65.09,176.69,52,147.71,52,112V60H204ZM79.51,144.49a12,12,0,1,1,17-17L112,143l47.51-47.52a12,12,0,0,1,17,17l-56,56a12,12,0,0,1-17,0Z",
            "Microsoft",
            this.app.text("Your own Minecraft account. Works on every server.", "Twoje konto Minecraft. Działa na każdym serwerze."),
            this::microsoft
        );
        Node node2 = this.option(
            "M234.38,210a123.36,123.36,0,0,0-60.78-53.23,76,76,0,1,0-91.2,0A123.36,123.36,0,0,0,21.62,210a12,12,0,1,0,20.77,12c18.12-31.32,50.12-50,85.61-50s67.49,18.69,85.61,50a12,12,0,0,0,20.77-12ZM76,96a52,52,0,1,1,52,52A52.06,52.06,0,0,1,76,96Z",
            this.app.text("Offline", "Offline"),
            this.app.text("Just a nickname. Offline-mode servers only.", "Sam nick. Tylko serwery offline-mode."),
            this::offline
        );
        VBox nodes = new VBox(8.0, node, node2);
        if (this.app.accounts.accounts.isEmpty()) {
            this.showContent(
                "M234.38,210a123.36,123.36,0,0,0-60.78-53.23,76,76,0,1,0-91.2,0A123.36,123.36,0,0,0,21.62,210a12,12,0,1,0,20.77,12c18.12-31.32,50.12-50,85.61-50s67.49,18.69,85.61,50a12,12,0,0,0,20.77-12ZM76,96a52,52,0,1,1,52,52A52.06,52.06,0,0,1,76,96Z",
                this.app.text("How do you want to play?", "Jak chcesz grać?"),
                null,
                nodes
            );
        } else {
            Button button = Ui.button(this.app.text("Back", "Wstecz"), "ghost-button");
            button.setOnAction(actionEvent -> this.pick());
            this.showContent(
                "M228,128a12,12,0,0,1-12,12H140v76a12,12,0,0,1-24,0V140H40a12,12,0,0,1,0-24h76V40a12,12,0,0,1,24,0v76h76A12,12,0,0,1,228,128Z",
                this.app.text("Add account", "Dodaj konto"),
                null,
                nodes,
                buttonRow(button)
            );
        }
    }

    private Node option(String content, String text2, String text3, Runnable action) {
        StackPane stackPane = new StackPane(Ui.icon(content, 18.0));
        stackPane.getStyleClass().add("account-option-icon");
        stackPane.setMinSize(40.0, 40.0);
        stackPane.setMaxSize(40.0, 40.0);
        VBox vBox = new VBox(2.0, Ui.label(text2, "row-title"), Ui.wrap(Ui.label(text3, "row-detail")));
        vBox.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(vBox, Priority.ALWAYS);
        StackPane stackPane2 = Ui.icon(
            "M184.49,136.49l-80,80a12,12,0,0,1-17-17L159,128,87.51,56.49a12,12,0,1,1,17-17l80,80A12,12,0,0,1,184.49,136.49Z", 12.0
        );
        stackPane2.getStyleClass().add("user-chevron");
        HBox hBox = new HBox(14.0, stackPane, vBox, stackPane2);
        hBox.setAlignment(Pos.CENTER_LEFT);
        hBox.getStyleClass().addAll("account-option", "clickable-tile");
        hBox.setCursor(Cursor.HAND);
        hBox.setOnMouseClicked(mouseEvent -> action.run());
        Ui.fluidButton(hBox, 1.0, 0.98, false);
        return hBox;
    }

    private void offline() {
        TextField textField = new TextField();
        textField.setPromptText(this.app.text("Nickname", "Nick"));
        if (this.app.accounts.accounts.isEmpty() && !"Player".equals(this.app.settings.nickname)) {
            textField.setText(this.app.settings.nickname);
        }

        StackPane stackPane = new StackPane(
            Ui.icon(
                "M234.38,210a123.36,123.36,0,0,0-60.78-53.23,76,76,0,1,0-91.2,0A123.36,123.36,0,0,0,21.62,210a12,12,0,1,0,20.77,12c18.12-31.32,50.12-50,85.61-50s67.49,18.69,85.61,50a12,12,0,0,0,20.77-12ZM76,96a52,52,0,1,1,52,52A52.06,52.06,0,0,1,76,96Z",
                16.0
            )
        );
        stackPane.setMinWidth(18.0);
        HBox hBox = new HBox(10.0, stackPane, textField);
        hBox.setAlignment(Pos.CENTER_LEFT);
        hBox.getStyleClass().add("input-box");
        HBox.setHgrow(textField, Priority.ALWAYS);
        textField.focusedProperty()
            .addListener((observableValue, flag, flag2) -> hBox.pseudoClassStateChanged(PseudoClass.getPseudoClass("focused"), flag2));
        Label label = Ui.wrap(Ui.label("", "account-error"));
        label.setManaged(false);
        Button button = Ui.button(this.app.text("Back", "Wstecz"), "ghost-button");
        button.setOnAction(actionEvent -> this.choose());
        Button button2 = Ui.button(this.app.text("Save", "Zapisz"), "primary-button");
        button2.setDefaultButton(true);
        button2.setOnAction(
            actionEvent2 -> {
                String name = textField.getText().trim();
                String text2;
                if (!Nickname.isValid(name)) {
                    text2 = this.app.text("3 to 16 letters, digits or underscores.", "3 do 16 liter, cyfr lub podkreślników.");
                } else if (this.app
                    .accounts
                    .accounts
                    .stream()
                    .anyMatch(account -> !account.isMicrosoft() && account.name.equalsIgnoreCase(name))) {
                    text2 = this.app.text(name + " is already saved.", name + " jest już zapisany.");
                } else {
                    text2 = null;
                }

                if (text2 != null) {
                    label.setText(text2);
                    label.setManaged(true);
                } else {
                    GameAccounts.Account offline = GameAccounts.Account.offline(name);
                    this.addAccount(offline);
                }
            }
        );
        this.showContent(
            "M234.38,210a123.36,123.36,0,0,0-60.78-53.23,76,76,0,1,0-91.2,0A123.36,123.36,0,0,0,21.62,210a12,12,0,1,0,20.77,12c18.12-31.32,50.12-50,85.61-50s67.49,18.69,85.61,50a12,12,0,0,0,20.77-12ZM76,96a52,52,0,1,1,52,52A52.06,52.06,0,0,1,76,96Z",
            this.app.text("Offline account", "Konto offline"),
            this.app.text("Pick the name others see in game.", "Wybierz nick widoczny w grze."),
            hBox,
            label,
            buttonRow(button, button2)
        );
        Platform.runLater(textField::requestFocus);
    }

    private void microsoft() {
        AtomicBoolean atomicBoolean = new AtomicBoolean();
        Button button = Ui.button(this.app.text("Cancel", "Anuluj"), "ghost-button");
        button.setOnAction(actionEvent -> {
            atomicBoolean.set(true);
            if (this.app.accounts.accounts.isEmpty()) {
                this.choose();
            } else {
                this.pick();
            }
        });

        MicrosoftAuth.BrowserLogin browserLogin;
        try {
            browserLogin = MicrosoftAuth.beginBrowser();
        } catch (Exception exception) {
            this.failed(exception, atomicBoolean);
            return;
        }

        Button button2 = Ui.button(this.app.text("Open page again", "Otwórz stronę ponownie"), "primary-button");
        button2.setOnAction(actionEvent2 -> this.app.openUrl(browserLogin.url()));
        this.showContent(
            "M208,36H48A20,20,0,0,0,28,56v56c0,54.29,26.32,87.22,48.4,105.29,23.71,19.39,47.44,26,48.44,26.29a12.1,12.1,0,0,0,6.32,0c1-.28,24.73-6.9,48.44-26.29,22.08-18.07,48.4-51,48.4-105.29V56A20,20,0,0,0,208,36Zm-4,76c0,35.71-13.09,64.69-38.91,86.15A126.28,126.28,0,0,1,128,219.38a126.14,126.14,0,0,1-37.09-21.23C65.09,176.69,52,147.71,52,112V60H204ZM79.51,144.49a12,12,0,1,1,17-17L112,143l47.51-47.52a12,12,0,0,1,17,17l-56,56a12,12,0,0,1-17,0Z",
            this.app.text("Sign in with Microsoft", "Logowanie Microsoft"),
            this.app
                .text(
                    "Your browser opened the Microsoft sign-in page. Sign in there and Zelesta finishes by itself.",
                    "Przeglądarka otworzyła stronę logowania Microsoft. Zaloguj się tam, a Zelesta dokończy sama."
                ),
            Ui.centered(Ui.label(this.app.text("Waiting for sign-in…", "Czekam na zalogowanie…"), "row-detail")),
            buttonRow(button, button2)
        );
        this.cancelled = atomicBoolean;
        this.app.openUrl(browserLogin.url());
        this.app.async(() -> {
            try (browserLogin) {
                return MicrosoftAuth.signIn(browserLogin.await(atomicBoolean::get));
            }
        }, login -> {
            if (!atomicBoolean.get()) {
                this.addAccount(MicrosoftAuth.account(login, null));
                this.app.toast(this.app.text("Signed in", "Zalogowano"), login.profile().username(), false);
            }
        }, exception2 -> this.failed(exception2, atomicBoolean));
    }

    private void failed(Exception exception, AtomicBoolean atomicBoolean) {
        if (!atomicBoolean.get()) {
            Problems.Problem problem = Problems.from(this.app, exception, this::microsoft);
            Problems.Problem problem2 = new Problems.Problem(problem.tone(), problem.icon(), problem.title(), problem.body(), List.of(), problem.outcome());
            Button button = Ui.button(this.app.text("Back", "Wstecz"), "ghost-button");
            button.setOnAction(actionEvent -> this.choose());
            Button button2 = Ui.button(this.app.text("Try again", "Spróbuj ponownie"), "primary-button");
            button2.setOnAction(actionEvent2 -> this.microsoft());
            this.showContent(
                "M208,36H48A20,20,0,0,0,28,56v56c0,54.29,26.32,87.22,48.4,105.29,23.71,19.39,47.44,26,48.44,26.29a12.1,12.1,0,0,0,6.32,0c1-.28,24.73-6.9,48.44-26.29,22.08-18.07,48.4-51,48.4-105.29V56A20,20,0,0,0,208,36Zm-4,76c0,35.71-13.09,64.69-38.91,86.15A126.28,126.28,0,0,1,128,219.38a126.14,126.14,0,0,1-37.09-21.23C65.09,176.69,52,147.71,52,112V60H204ZM79.51,144.49a12,12,0,1,1,17-17L112,143l47.51-47.52a12,12,0,0,1,17,17l-56,56a12,12,0,0,1-17,0Z",
                this.app.text("Sign in with Microsoft", "Logowanie Microsoft"),
                null,
                Ui.problemCard(problem2),
                buttonRow(button, button2)
            );
        }
    }

    private void addAccount(GameAccounts.Account account) {
        this.app.accounts.put(account);
        this.app.accounts.selected = account.uuid;
        this.app.accounts.save(this.app.authScope());
        this.onChanged.run();
        this.pick();
    }

    private void cancelLogin() {
        if (this.cancelled != null) {
            this.cancelled.set(true);
        }

        this.cancelled = null;
    }
}
