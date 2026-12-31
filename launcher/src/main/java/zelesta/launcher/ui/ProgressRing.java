package zelesta.launcher.ui;

import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.css.PseudoClass;
import javafx.scene.effect.DropShadow;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.StrokeLineCap;

final class ProgressRing extends StackPane {
    private static final PseudoClass BUSY = PseudoClass.getPseudoClass("busy");
    private static final PseudoClass RUNNING = PseudoClass.getPseudoClass("running");
    private static final PseudoClass LIT = PseudoClass.getPseudoClass("lit");
    private final Arc arc;
    private final DoubleProperty progress = new SimpleDoubleProperty();
    private final Spring progressSpring = new Spring(this.progress, 1.0, 0.5);
    private final DoubleProperty glow = new SimpleDoubleProperty(0.0);
    private final Spring glowSpring = new Spring(this.glow, 1.0, 0.45);
    private final ImageView logo;

    ProgressRing(double d, double d2) {
        double d3 = 22.0;
        double d4 = d + d3 * 2.0;
        double d5 = d4 / 2.0;
        double d6 = d / 2.0;
        Circle circle = new Circle(d5, d5, d6 - 10.0);
        circle.getStyleClass().add("ring-disc");
        Circle circle2 = new Circle(d5, d5, d6);
        circle2.getStyleClass().add("ring-track");
        Circle circle3 = new Circle(d5, d5, d6 - 10.0);
        circle3.getStyleClass().add("ring-inner");
        this.arc = new Arc(d5, d5, d6, d6, 90.0, 0.0);
        this.arc.setType(ArcType.OPEN);
        this.arc.setStrokeLineCap(StrokeLineCap.ROUND);
        this.arc.getStyleClass().add("ring-arc");
        DropShadow dropShadow = new DropShadow(18.0, Color.grayRgb(226, 0.55));
        this.arc.setEffect(dropShadow);
        this.progress.addListener((observableValue, number, number2) -> this.arc.setLength(-360.0 * Math.clamp(number2.doubleValue(), 0.0, 1.0)));
        Pane pane = new Pane(circle, circle3, circle2, this.arc);
        pane.setMinSize(d4, d4);
        pane.setPrefSize(d4, d4);
        pane.setMaxSize(d4, d4);
        pane.setMouseTransparent(true);
        this.logo = Ui.logo(d2);
        DropShadow effect = new DropShadow(28.0, 0.0, 6.0, Color.grayRgb(234, 0.14));
        this.logo.setEffect(effect);
        this.glow.addListener((observableValue2, number3, number4) -> {
            double doubleValue = number4.doubleValue();
            effect.setRadius(28.0 + 18.0 * doubleValue);
            effect.setColor(Color.grayRgb(234, 0.14 + 0.2 * doubleValue));
        });
        this.getChildren().addAll(pane, this.logo);
        this.setCache(true);
        this.getStyleClass().add("ring");
        this.setMinSize(d4, d4);
        this.setPrefSize(d4, d4);
        this.setMaxSize(d4, d4);
    }

    ImageView logo() {
        return this.logo;
    }

    void progress(double target) {
        if (target <= 0.0) {
            this.progressSpring.snap(0.0);
        } else {
            this.progressSpring.to(target);
        }
    }

    void lit(boolean flag) {
        this.pseudoClassStateChanged(LIT, flag);
        this.glowSpring.to(flag ? 1.0 : 0.0);
    }

    void pulse() {
        this.glowSpring.snap(2.2);
        this.glowSpring.to(1.0);
        Ui.pop(this, 0.95);
    }

    void state(boolean flag, boolean flag2) {
        this.pseudoClassStateChanged(BUSY, flag);
        this.pseudoClassStateChanged(RUNNING, flag2);
        if (flag2) {
            this.progress(1.0);
        }

        this.glowSpring.to(flag2 ? 1.0 : 0.0);
    }
}
