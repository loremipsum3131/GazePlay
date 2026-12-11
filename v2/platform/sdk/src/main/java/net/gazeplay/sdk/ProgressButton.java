package net.gazeplay.sdk;

import javafx.scene.Node;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import net.gazeplay.gaze.GazeEventType;

import java.util.Objects;

/**
 * The v1 gauge button ({@code net.gazeplay.components.ProgressButton} with {@code assignIndicatorUpdatable}): a
 * {@link StackPane} holding a light grey disc, the game's content (usually a picture) and a fixation gauge
 * ({@link ProgressIndicator}). The gaze target is the box of the stack pane, as in v1.
 * <p>
 * Once {@linkplain #arm armed}, with the v1 timing ({@link DwellSpec#button}: 300 ms, then the user's fixation
 * length, once per visit):
 * <ul>
 *   <li>at the entry of the gaze or the pointer, the gauge is sized to {@code disc radius x PROGRESS_BAR_SIZE / 50}
 *       and shown at {@value #GAUGE_OPACITY} opacity, in the user's colour ({@link Settings#progressBarStyle()}),
 *       before the start delay elapses;</li>
 *   <li>it fills with the fixation and hides at the exit;</li>
 *   <li>when the fixation completes, it hides, then the action runs.</li>
 * </ul>
 * As in v1, the gauge takes twice the disc radius whenever the radius changes; a disc without radius (never set by
 * many v1 games) gives a gauge of minimum size 0 at the entry. The disc is visible unless the game hides it.
 * <p>
 * The registrations are released when the game ends; {@link #disarm()} releases them earlier. A disabled node
 * ({@link Node#setDisable}) ignores the gaze, as every target. JavaFX thread only.
 */
public final class ProgressButton {

    /** v1 opacity of the gauge while the button is looked at. */
    public static final double GAUGE_OPACITY = 0.5;

    private final GameContext context;
    private final Circle disc = new Circle();
    private final ProgressIndicator gauge = new ProgressIndicator(0);
    private final StackPane node;
    private DwellRegistration dwell;
    private GazeRegistration gaze;

    /**
     * Creates the button, not armed: the disc (radius 0), {@code content} and the hidden gauge.
     *
     * @param context the game's context (settings, gaze)
     * @param content the picture or any node shown over the disc; made mouse-transparent, as v1 did for its picture
     */
    public ProgressButton(GameContext context, Node content) {
        this.context = Objects.requireNonNull(context, "context");
        Objects.requireNonNull(content, "content");
        disc.setFill(Color.LIGHTGREY);
        content.setMouseTransparent(true);
        gauge.setMouseTransparent(true);
        gauge.setOpacity(0);
        gauge.setStyle(context.settings().progressBarStyle());
        // v1 ProgressButton.init: a listener between the button's own nodes, collected with them.
        disc.radiusProperty().addListener((observable, before, radius) ->
            gauge.setMinSize(2 * radius.doubleValue(), 2 * radius.doubleValue()));
        node = new StackPane(disc, content, gauge);
    }

    /** The button: add it to the scene, place it, give it an id or a style class. */
    public StackPane node() {
        return node;
    }

    /** The v1 disc ({@code getButton()}): light grey, radius 0 until the game sets or binds it. */
    public Circle disc() {
        return disc;
    }

    /** The fixation gauge, to style or to hide ({@code setOpacity(0)}, as v1 {@code active()}). */
    public ProgressIndicator gauge() {
        return gauge;
    }

    /**
     * Calls {@code action} after a v1 button fixation on the button, showing the gauge as described above.
     * Replaces the previous action, if any.
     */
    public void arm(Runnable action) {
        Objects.requireNonNull(action, "action");
        disarm();
        dwell = context.gaze().onDwell(node, DwellSpec.button(context.settings().fixationLength()), () -> {
            gauge.setOpacity(0);
            action.run();
        });
        gauge.progressProperty().bind(dwell.progressProperty());
        double sizeRatio = context.settings().progressBarSize() / 50.0;
        gaze = context.gaze().onGaze(node, (type, x, y) -> {
            if (type == GazeEventType.ENTERED) {
                // v1 sizeProgressIndicator, then the gauge shows before the 300 ms start delay.
                double side = disc.getRadius() * sizeRatio;
                gauge.setMinSize(side, side);
                gauge.setOpacity(GAUGE_OPACITY);
            } else if (type == GazeEventType.EXITED) {
                gauge.setOpacity(0);
            }
        });
    }

    /** Whether the button reacts to the gaze ({@link #arm} called, {@link #disarm} not called since). */
    public boolean isArmed() {
        return dwell != null;
    }

    /** Stops reacting to the gaze (v1 {@code removeEventFilter}) and empties and hides the gauge. */
    public void disarm() {
        if (dwell != null) {
            gauge.progressProperty().unbind();
            gauge.setProgress(0);
            gauge.setOpacity(0);
            dwell.close();
            gaze.close();
            dwell = null;
            gaze = null;
        }
    }
}
