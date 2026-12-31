package zelesta.launcher.ui;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

final class LanguagePicker {
    private static final Duration SWITCH_DELAY = Duration.millis(230.0);

    private LanguagePicker() {
    }

    static Node create(App app) {
        ToggleGroup toggleGroup = new ToggleGroup();
        HBox hBox = new HBox(2.0);
        hBox.setAlignment(Pos.CENTER);
        Rectangle rectangle = new Rectangle();
        rectangle.getStyleClass().add("segment-pill");
        StackPane stackPane = new StackPane(rectangle, hBox);
        stackPane.setAlignment(Pos.CENTER);
        stackPane.getStyleClass().add("segmented");
        stackPane.setMaxSize(Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY);
        JellyPill jellyPill = new JellyPill(rectangle, stackPane).radius(9.0);
        ToggleButton toggleButton = null;

        for (String language : new String[]{"en", "pl"}) {
            ToggleButton node = new ToggleButton(language.toUpperCase());
            node.setToggleGroup(toggleGroup);
            node.setSelected(language.equals(app.settings.language));
            if (node.isSelected()) {
                toggleButton = node;
            }

            Ui.pressEffect(node, false);
            node.setOnAction(actionEvent -> {
                node.setSelected(true);
                if (!language.equals(app.settings.language)) {
                    jellyPill.to(node, true);
                    app.settings.language = language;
                    PauseTransition pauseTransition = new PauseTransition(SWITCH_DELAY);
                    pauseTransition.setOnFinished(actionEvent2 -> app.rebuildForLanguage());
                    pauseTransition.play();
                }
            });
            hBox.getChildren().add(node);
        }

        ToggleButton target = toggleButton;
        stackPane.sceneProperty().addListener((observableValue, scene, scene2) -> {
            if (scene2 != null && target != null) {
                Platform.runLater(() -> {
                    stackPane.applyCss();
                    stackPane.layout();
                    jellyPill.to(target, false);
                });
            }
        });
        return stackPane;
    }
}
