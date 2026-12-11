package net.gazeplay.games.rushhour;

import javafx.scene.effect.Light;
import javafx.scene.effect.Lighting;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import net.gazeplay.games.rushhour.logic.CarSpec;
import net.gazeplay.games.rushhour.logic.GarageLayout;

/**
 * A car on screen (v1 {@code Car}): a picture of a car stretched over its cells, tinted brown (the taxi keeps its
 * own colours), translucent until selected. Its selection state is the v1 one; the gaze rules are in
 * {@link RushHourBoard}.
 */
final class CarView {

    /** v1: opacity of a car that is not selected. */
    static final double IDLE_OPACITY = 0.7;

    private final int index;
    private final CarSpec spec;
    private final Rectangle node = new Rectangle();
    private boolean selected;
    /** v1 {@code timerRunning}: the gauge was started by this car and the gaze has not left it since. */
    private boolean timerRunning;

    CarView(int index, CarSpec spec, Image picture, Color tint) {
        this.index = index;
        this.spec = spec;
        node.setFill(new ImagePattern(picture));
        if (tint != null) {
            // v1 Car: same lighting, with a brown light (the taxi had it removed in v1 launch()).
            Lighting lighting = new Lighting();
            lighting.setDiffuseConstant(100.0);
            lighting.setSpecularConstant(0.0);
            lighting.setSpecularExponent(0.0);
            lighting.setSurfaceScale(0.0);
            lighting.setLight(new Light.Distant(30, 30, tint));
            node.setEffect(lighting);
        }
        node.setOpacity(IDLE_OPACITY);
        node.getStyleClass().add(RushHourBoard.CAR_STYLE_CLASS);
        node.setUserData(index);
    }

    Rectangle node() {
        return node;
    }

    int index() {
        return index;
    }

    boolean horizontal() {
        return spec.horizontal();
    }

    boolean selected() {
        return selected;
    }

    /** v1 {@code setSelected}: a selected car is opaque. */
    void setSelected(boolean selected) {
        this.selected = selected;
        node.setOpacity(selected ? 1 : IDLE_OPACITY);
    }

    boolean timerRunning() {
        return timerRunning;
    }

    void setTimerRunning(boolean timerRunning) {
        this.timerRunning = timerRunning;
    }

    /** Puts the car at ({@code column}, {@code row}) of the garage (v1 {@code update}, {@code setToX/Y}). */
    void place(GarageLayout layout, int column, int row) {
        node.setWidth(spec.width() * (double) layout.cell());
        node.setHeight(spec.height() * (double) layout.cell());
        node.setX(layout.position(column));
        node.setY(layout.position(row));
    }
}
