package net.gazeplay.games.rockpaperscissors;

import javafx.beans.property.DoubleProperty;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Circle;
import net.gazeplay.games.rockpaperscissors.logic.HandSign;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.ProgressButton;

import java.util.Locale;
import java.util.function.Consumer;

/**
 * A sign the player can choose: the v1 {@code ProgressButton(false)} with an invisible circle, the picture (a sixth
 * of the width, at three quarters of the height) and the gauge. Looking at it for 300 ms, then the fixation
 * length (v1 {@code ProgressButton.assignIndicatorUpdatable}) chooses the sign. Registered once: the button is
 * reused at every round, as in v1.
 */
final class HandButton {

    /** Style class of the three buttons (their id is the sign, in lower case). */
    static final String STYLE_CLASS = "rps-hand";
    /** Style class of the gauges. */
    static final String GAUGE_STYLE_CLASS = "rps-gauge";

    private final HandSign sign;
    private final ProgressButton button;
    private final StackPane node;

    HandButton(GameContext context, HandSign sign, Consumer<HandSign> chosen) {
        this.sign = sign;
        Image image = context.assets().image(sign.picture());
        ImageView view = new ImageView(image);
        view.fitWidthProperty().bind(context.widthProperty().divide(6));
        view.fitHeightProperty().bind(context.widthProperty().divide(6).multiply(image.getHeight()).divide(image.getWidth()));

        button = new ProgressButton(context, view);
        // v1: an invisible circle of radius a third of the smaller side of the picture.
        Circle circle = button.disc();
        circle.setVisible(false);
        DoubleProperty smallerSide = image.getWidth() <= image.getHeight() ? view.fitWidthProperty() : view.fitHeightProperty();
        circle.radiusProperty().bind(smallerSide.divide(3));
        button.gauge().getStyleClass().add(GAUGE_STYLE_CLASS);

        node = button.node();
        node.getStyleClass().add(STYLE_CLASS);
        node.setId(sign.name().toLowerCase(Locale.ROOT));
        node.layoutXProperty().bind(context.widthProperty().multiply(sign.buttonCentreX()).subtract(view.fitWidthProperty().divide(2)));
        node.layoutYProperty().bind(context.heightProperty().multiply(3.0 / 4.0).subtract(view.fitHeightProperty().divide(2)));

        // v1 ProgressButton.assignIndicatorUpdatable: 300 ms, then the fixation length; a disabled button receives
        // nothing.
        button.arm(() -> chosen.accept(sign));
    }

    StackPane node() {
        return node;
    }

    HandSign sign() {
        return sign;
    }

    /** v1 {@code active()}: shown, gauge hidden, reacts to the gaze. */
    void activate() {
        node.setOpacity(1);
        button.gauge().setOpacity(0);
        node.setDisable(false);
    }

    /** v1 {@code disable()}: hidden and inactive. */
    void remove() {
        node.setOpacity(0);
        node.setDisable(true);
    }

    /**
     * The chosen sign while the result shows (hidden opponent): still shown, but inactive. v1 made it
     * mouse-transparent, which only stopped the mouse; see {@link RockPaperScissorsBoard}.
     */
    void freeze() {
        node.setDisable(true);
    }
}
