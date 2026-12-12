package net.gazeplay.games.colors;

import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.Pane;
import javafx.scene.shape.Polygon;
import net.gazeplay.sdk.GameContext;

/**
 * v1 {@code GazeFollowerIndicator}: a {@link FixationGauge} of 100 px at 0.7 opacity whose top left corner, marked by
 * a small black triangle, follows the gaze. v1 moved it at every move over its pane; it is only visible while its
 * target is looked at, so it is moved here by the events of that target, which give the same position.
 */
final class FollowerGauge {

    /** v1 {@code GAZE_PROGRESS_INDICATOR_SIZE}. */
    static final double SIZE = 100;
    /** v1 opacity of the gauge. */
    static final double OPACITY = 0.7;

    private final FixationGauge gauge;
    private final Polygon triangle = new Polygon(0.0, 0.0, 10.0, 20.0, 20.0, 10.0);
    private final Pane pane;

    /**
     * @param pane where the gauge and its triangle are drawn (v1: the game area, or the custom colour panel)
     */
    FollowerGauge(GameContext context, Pane pane) {
        this.pane = pane;
        gauge = new FixationGauge(context);
        ProgressIndicator indicator = gauge.node();
        indicator.setOpacity(OPACITY);
        indicator.setMouseTransparent(true);
        indicator.setMinWidth(SIZE);
        indicator.setMinHeight(SIZE);
        triangle.visibleProperty().bind(indicator.visibleProperty());
        // v1 left it pickable; under the pointer it would hide the target from the mouse.
        triangle.setMouseTransparent(true);
        pane.getChildren().addAll(triangle, indicator);
    }

    FixationGauge gauge() {
        return gauge;
    }

    /** v1 {@code moveGazeIndicator}: puts the gauge at ({@code x}, {@code y}) of {@code source}, in front. */
    void moveTo(Node source, double x, double y) {
        Point2D point = pane.sceneToLocal(source.localToScene(x, y));
        if (point == null) {
            return;
        }
        ProgressIndicator indicator = gauge.node();
        indicator.toFront();
        triangle.toFront();
        triangle.setTranslateX(point.getX());
        triangle.setTranslateY(point.getY());
        indicator.setTranslateX(point.getX());
        indicator.setTranslateY(point.getY());
    }
}
