package zelesta.launcher.ui;

import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeType;

final class JellyPill {
    static final double DAMPING = 0.9;
    static final double LEAD = 0.26;
    static final double TRAIL = 0.38;
    static final double MAX_STRETCH = 16.0;
    private final Rectangle pill;
    private final Node container;
    private final boolean vertical;
    private final DoubleProperty position = new SimpleDoubleProperty();
    private final DoubleProperty trailingEdge = new SimpleDoubleProperty();
    private final DoubleProperty crossPosition = new SimpleDoubleProperty();
    private final Spring positionSpring = new Spring(this.position, 0.9, 0.38);
    private final Spring trailingSpring = new Spring(this.trailingEdge, 0.9, 0.38);
    private final Spring crossSpring = new Spring(this.crossPosition, 0.9, 0.4);
    private final Spring fadeSpring;
    private double width;
    private double height;
    private double radius = -1.0;
    private Node target;

    JellyPill(Rectangle rectangle, Node node) {
        this(rectangle, node, false);
    }

    JellyPill(Rectangle rectangle, Node node, boolean vertical) {
        this.pill = rectangle;
        this.container = node;
        this.vertical = vertical;
        rectangle.setManaged(false);
        rectangle.setMouseTransparent(true);
        rectangle.setStrokeType(StrokeType.INSIDE);
        rectangle.setLayoutX(0.0);
        rectangle.setLayoutY(0.0);
        rectangle.setVisible(false);
        this.fadeSpring = new Spring(rectangle.opacityProperty(), 1.0, 0.25);
        this.position.addListener((observableValue, number, number2) -> this.layoutPill());
        this.trailingEdge.addListener((observableValue2, number3, number4) -> this.layoutPill());
        this.crossPosition.addListener((observableValue3, number5, number6) -> this.layoutPill());
    }

    JellyPill radius(double radius) {
        this.radius = radius;
        return this;
    }

    Node target() {
        return this.target;
    }

    void to(Node target, boolean flag2) {
        if (target != null) {
            Bounds bounds = this.container.sceneToLocal(target.localToScene(target.getBoundsInLocal()));
            if (bounds != null && !(bounds.getWidth() <= 0.0) && !(bounds.getHeight() <= 0.0)) {
                this.target = target;
                double target2 = this.vertical ? bounds.getMinY() : bounds.getMinX();
                double target3 = this.vertical ? bounds.getMinX() : bounds.getMinY();
                this.width = this.vertical ? bounds.getHeight() : bounds.getWidth();
                this.height = this.vertical ? bounds.getWidth() : bounds.getHeight();
                boolean flag3 = !this.pill.isVisible() || this.pill.getOpacity() < 0.05;
                if (flag2 && !flag3) {
                    boolean flag4 = target2 > this.position.get();
                    this.positionSpring.tune(0.9, flag4 ? 0.38 : 0.26).to(target2);
                    this.trailingSpring.tune(0.9, flag4 ? 0.26 : 0.38).to(target2 + this.width);
                    this.crossSpring.to(target3);
                } else {
                    this.positionSpring.snap(target2);
                    this.trailingSpring.snap(target2 + this.width);
                    this.crossSpring.snap(target3);
                }

                this.layoutPill();
                this.pill.setVisible(true);
                this.fadeSpring.onRest(null);
                if (flag3 && flag2) {
                    this.pill.setOpacity(0.0);
                    this.fadeSpring.to(1.0);
                } else if (!this.fadeSpring.moving()) {
                    this.pill.setOpacity(1.0);
                } else {
                    this.fadeSpring.to(1.0);
                }
            }
        }
    }

    void hide() {
        this.target = null;
        this.fadeSpring.onRest(() -> this.pill.setVisible(false));
        this.fadeSpring.to(0.0);
    }

    private void layoutPill() {
        double d = this.trailingEdge.get() - this.position.get();
        double d2 = Math.clamp(d, this.width, this.width + MAX_STRETCH);
        double d3 = (this.position.get() + this.trailingEdge.get()) * 0.5 - d2 * 0.5;
        double d4 = Math.clamp((d - this.width) * 0.05, 0.0, Math.min(5.0, this.height * 0.16));
        double d5 = this.height - d4;
        double d6 = this.radius < 0.0 ? d5 : this.radius * 2.0;
        if (this.vertical) {
            this.pill.setTranslateX(this.crossPosition.get() + d4 / 2.0);
            this.pill.setTranslateY(d3);
            this.pill.setWidth(d5);
            this.pill.setHeight(d2);
        } else {
            this.pill.setTranslateX(d3);
            this.pill.setTranslateY(this.crossPosition.get() + d4 / 2.0);
            this.pill.setWidth(d2);
            this.pill.setHeight(d5);
        }

        this.pill.setArcWidth(d6);
        this.pill.setArcHeight(d6);
    }
}
