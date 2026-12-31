package zelesta.launcher.ui;

import com.google.gson.JsonObject;
import java.util.List;
import java.util.Map;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import zelesta.launcher.core.Api;
import zelesta.launcher.core.BuildInfo;
import zelesta.launcher.core.DeviceId;
import zelesta.launcher.core.I18n;
import zelesta.launcher.core.InstallerStamp;

final class LoginView {
    private static final double FORM_WIDTH = 344.0;
    private static final double MIN_PADDING = 28.0;
    private static final double HEADING_SPACING = 6.0;
    private final App app;
    private final StackPane root = new StackPane();
    private final TextField usernameField = new TextField();
    private final PasswordField passwordField = new PasswordField();
    private final CheckBox rememberCheckBox = new CheckBox();
    private final StackPane problemPane = new StackPane();
    private final StackPane formPane = new StackPane();
    private Label subtitleLabel;
    private final Button submitButton;
    private final VBox formBox;

    LoginView(App app, Problems.Problem problem) {
        this.app = app;
        this.usernameField.setPromptText(I18n.t("login.user"));
        this.usernameField.setText(app.authPrefs.lastLogin);
        this.passwordField.setPromptText(I18n.t("login.password"));
        this.rememberCheckBox.setText(I18n.t("login.remember"));
        this.rememberCheckBox.setSelected(app.authPrefs.rememberMe);
        Hyperlink hyperlink = new Hyperlink(I18n.t("login.forgot"));
        hyperlink.setOnAction(actionEvent -> {
            app.openUrl(BuildInfo.WEBSITE + "/forgot-password");
        });
        HBox hBox = new HBox(this.rememberCheckBox, Ui.grow(), hyperlink);
        hBox.setAlignment(Pos.CENTER_LEFT);
        this.submitButton = Ui.button(I18n.t("login.submit"), "primary-button", "wide");
        this.submitButton.setDefaultButton(true);
        this.submitButton.setMaxWidth(Double.MAX_VALUE);
        this.submitButton.setOnAction(actionEvent2 -> this.submit());
        Label centered = Ui.centered(Ui.label(app.text("Sign in", "Zaloguj się"), "login-title"));
        this.subtitleLabel = Ui.wrap(
            Ui.centered(
                Ui.label(
                    app.text(
                        "Use your Zelesta account. Your plan unlocks the client on this computer.",
                        "Użyj konta Zelesta. Twój plan odblokuje klienta na tym komputerze."
                    ),
                    "login-subtitle"
                )
            )
        );
        VBox vBox = new VBox(6.0, centered, this.subtitleLabel);
        vBox.setAlignment(Pos.CENTER);
        this.problemPane.setManaged(false);
        this.problemPane.setVisible(false);
        this.formBox = new VBox(
            12.0,
            vBox,
            spacer(10.0),
            this.problemPane,
            field(
                "M234.38,210a123.36,123.36,0,0,0-60.78-53.23,76,76,0,1,0-91.2,0A123.36,123.36,0,0,0,21.62,210a12,12,0,1,0,20.77,12c18.12-31.32,50.12-50,85.61-50s67.49,18.69,85.61,50a12,12,0,0,0,20.77-12ZM76,96a52,52,0,1,1,52,52A52.06,52.06,0,0,1,76,96Z",
                this.usernameField
            ),
            field(
                "M208,76H180V56A52,52,0,0,0,76,56V76H48A20,20,0,0,0,28,96V208a20,20,0,0,0,20,20H208a20,20,0,0,0,20-20V96A20,20,0,0,0,208,76ZM100,56a28,28,0,0,1,56,0V76H100ZM204,204H52V100H204Z",
                this.passwordField
            )
        );
        this.formBox.getChildren().addAll(hBox, spacer(4.0), this.submitButton);
        this.formBox.setAlignment(Pos.CENTER);
        this.formBox.setFillWidth(true);
        this.formBox.setMinWidth(FORM_WIDTH);
        this.formBox.setMaxWidth(FORM_WIDTH);
        this.formBox.setMaxHeight(Double.NEGATIVE_INFINITY);
        Ui.stagger(this.formBox.getChildren(), 14.0);
        if (problem != null) {
            this.showProblem(problem, false);
        }

        ProgressRing progressRing = new ProgressRing(280.0, 210.0);
        VBox node = new VBox(progressRing);
        node.setAlignment(Pos.CENTER);
        node.setTranslateY(-8.0);
        StackPane stackPane = new StackPane(node);
        stackPane.getStyleClass().add("login-art");
        stackPane.setMinWidth(500.0);
        stackPane.setPrefWidth(500.0);
        Ui.enter(node, 10.0);
        this.formPane.getChildren().add(this.formBox);
        this.formPane.setAlignment(Pos.TOP_CENTER);
        this.formBox.heightProperty().addListener((observableValue, number, number2) -> this.centerForm());
        this.formPane.heightProperty().addListener((observableValue2, number3, number4) -> this.centerForm());
        StackPane stackPane4 = new StackPane(this.formPane, this.buildFooter());
        StackPane.setAlignment(stackPane4.getChildren().get(1), Pos.BOTTOM_RIGHT);
        stackPane4.getStyleClass().add("login-panel");
        HBox.setHgrow(stackPane4, Priority.ALWAYS);
        this.root.getChildren().add(new HBox(stackPane, stackPane4));
        this.root.getStyleClass().add("login-root");
    }

    Node root() {
        return this.root;
    }

    private Node buildFooter() {
        HBox hBox = new HBox(LanguagePicker.create(this.app));
        hBox.setAlignment(Pos.CENTER_RIGHT);
        hBox.getStyleClass().add("login-footer");
        hBox.setMaxSize(Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY);
        return hBox;
    }

    private static Node field(String content, TextField textField) {
        StackPane stackPane = new StackPane(Ui.icon(content, 16.0));
        stackPane.setMinWidth(18.0);
        HBox hBox = new HBox(10.0, stackPane, textField);
        hBox.setAlignment(Pos.CENTER_LEFT);
        hBox.getStyleClass().add("input-box");
        HBox.setHgrow(textField, Priority.ALWAYS);
        textField.focusedProperty()
            .addListener((observableValue, flag, flag2) -> hBox.pseudoClassStateChanged(PseudoClass.getPseudoClass("focused"), flag2));
        return hBox;
    }

    private void centerForm() {
        double prefHeight = this.formBox.prefHeight(FORM_WIDTH);
        double d2 = this.problemPane.isManaged() ? this.problemPane.prefHeight(FORM_WIDTH) + this.formBox.getSpacing() : 0.0;
        double d3 = this.subtitleLabel.isManaged() ? 0.0 : this.subtitleLabel.prefHeight(FORM_WIDTH) + 6.0;
        double height = this.formPane.getHeight();
        double d4 = Math.max(28.0, (height - (prefHeight - d2 + d3)) / 2.0);
        d4 = Math.max(28.0, Math.min(d4, height - 28.0 - prefHeight));
        this.formPane.setPadding(new Insets(d4, 0.0, 0.0, 0.0));
    }

    private static Node spacer(double minHeight) {
        Region region = new Region();
        region.setMinHeight(minHeight);
        return region;
    }

    private void showProblem(Problems.Problem problem, boolean flag) {
        this.problemPane.getChildren().setAll(Ui.problemCard(problem));
        this.problemPane.setManaged(true);
        this.problemPane.setVisible(true);
        this.subtitleLabel.setManaged(false);
        this.subtitleLabel.setVisible(false);
        this.centerForm();
        Ui.enter(this.problemPane, -6.0);
        if (flag) {
            Sounds.play(problem.tone() == Problems.Tone.INFO ? Sounds.Sound.NOTIFY : Sounds.Sound.ERROR);
            Ui.spring(this.formBox, "shake", this.formBox.translateXProperty(), 0.22, 0.28).kick(-1100.0).to(0.0);
        }
    }

    private void showWarning(String title) {
        this.showProblem(
            new Problems.Problem(
                Problems.Tone.WARNING,
                "M240.26,186.1,152.81,34.23h0a28.74,28.74,0,0,0-49.62,0L15.74,186.1a27.45,27.45,0,0,0,0,27.71A28.31,28.31,0,0,0,40.55,228h174.9a28.31,28.31,0,0,0,24.79-14.19A27.45,27.45,0,0,0,240.26,186.1Zm-20.8,15.7a4.46,4.46,0,0,1-4,2.2H40.55a4.46,4.46,0,0,1-4-2.2,3.56,3.56,0,0,1,0-3.73L124,46.2a4.77,4.77,0,0,1,8,0l87.44,151.87A3.56,3.56,0,0,1,219.46,201.8ZM116,136V104a12,12,0,0,1,24,0v32a12,12,0,0,1-24,0Zm28,40a16,16,0,1,1-16-16A16,16,0,0,1,144,176Z",
                title,
                null,
                List.of(),
                Problems.Outcome.STAY
            ),
            true
        );
    }

    private void clearProblem() {
        this.problemPane.getChildren().clear();
        this.problemPane.setManaged(false);
        this.problemPane.setVisible(false);
        this.subtitleLabel.setManaged(true);
        this.subtitleLabel.setVisible(true);
        this.centerForm();
    }

    private void submit() {
        // Vendor auth/challenge/HWID disabled: sign in directly with a local profile (original vendor flow kept below).
        String lastLogin = this.usernameField.getText().trim();
        if (lastLogin.isEmpty()) {
            lastLogin = "Player";
        }
        this.app.authPrefs.lastLogin = lastLogin;
        this.app.authPrefs.rememberMe = this.rememberCheckBox.isSelected();
        this.app.authPrefs.save(this.app.authScope());
        this.clearProblem();
        this.app.token = "local";
        this.app.profile = new zelesta.launcher.core.Profile(lastLogin, "user", "LIFETIME", true, null, true);
        this.app.showMain();
    }

    @SuppressWarnings("unused")
    private void submitVendor() {
        String lastLogin = this.usernameField.getText().trim();
        String text = this.passwordField.getText();
        if (!lastLogin.isEmpty() && !text.isEmpty()) {
            String text2 = this.app.stamp != null ? this.app.stamp.buildSignatureId() : null;
            if (!InstallerStamp.isUuid(text2)) {
                this.showWarning(I18n.t("login.installerRequired"));
            } else {
                boolean selected = this.rememberCheckBox.isSelected();
                this.app.authPrefs.lastLogin = lastLogin;
                this.app.authPrefs.rememberMe = selected;
                this.app.authPrefs.save(this.app.authScope());
                this.clearProblem();
                this.setBusy(true);
                this.app
                    .async(
                        () -> {
                            String deviceId = DeviceId.deviceId();
                            JsonObject json = Api.postJson("/launcher/challenge", Map.of(), null);
                            String challengeId = json.get("challengeId").getAsString();
                            String nonce = json.get("nonce").getAsString();
                            DeviceId.DeviceProof deviceProof = DeviceId.signChallenge(challengeId, nonce, deviceId, text2);
                            return Api.postJson(
                                "/launcher/auth",
                                Map.of(
                                    "login",
                                    lastLogin,
                                    "password",
                                    text,
                                    "deviceId",
                                    deviceId,
                                    "buildSignatureId",
                                    text2,
                                    "challengeId",
                                    challengeId,
                                    "devicePublicKey",
                                    deviceProof.publicKey(),
                                    "deviceSignature",
                                    deviceProof.signature(),
                                    "deviceKeyProvider",
                                    deviceProof.provider()
                                ),
                                null
                            );
                        },
                        json2 -> this.app.onLoggedIn(json2, selected),
                        exception -> {
                            this.setBusy(false);
                            this.passwordField.clear();
                            this.onLoginFailed(exception);
                        }
                    );
            }
        } else {
            this.showWarning(I18n.t("login.empty"));
            (lastLogin.isEmpty() ? this.usernameField : this.passwordField).requestFocus();
        }
    }

    private void setBusy(boolean busy) {
        this.submitButton.setDisable(busy);
        this.submitButton.setText(I18n.t(busy ? "login.busy" : "login.submit"));
        this.usernameField.setDisable(busy);
        this.passwordField.setDisable(busy);
    }

    private void onLoginFailed(Exception exception) {
        if (exception instanceof Api.ApiException exception2 && "INSTALLER_MISMATCH".equals(exception2.code)) {
            if (this.app.stamp != null) {
                InstallerStamp.block(this.app.stamp.buildSignatureId());
                this.app.showFatal(Problems.from(this.app, exception, null));
            } else {
                this.showWarning(I18n.t("login.installerRequired"));
            }
        } else {
            Problems.Problem problem = Problems.from(this.app, exception, null);
            if (problem.outcome() == Problems.Outcome.FATAL) {
                this.app.showFatal(problem);
            } else {
                this.showProblem(problem, true);
                this.passwordField.requestFocus();
            }
        }
    }
}
