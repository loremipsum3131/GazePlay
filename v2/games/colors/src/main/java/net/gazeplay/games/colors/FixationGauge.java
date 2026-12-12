package net.gazeplay.games.colors;

import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.scene.control.ProgressIndicator;
import javafx.util.Duration;
import net.gazeplay.sdk.GameContext;

/**
 * v1 {@code GazeIndicator}: a gauge that fills in the user's fixation length, without start delay, then runs its
 * action and stays full for one second before hiding. As in v1, {@link #start()} does not cancel that second: a gauge
 * restarted within it is stopped when it elapses; {@link #stop()} cancels it. Its two animations are created once
 * and reused.
 */
final class FixationGauge {

    /** v1 {@code TIME_DISPLAYED_AFTER_FINISHED_MS}. */
    static final Duration TIME_DISPLAYED_AFTER_FINISHED = Duration.millis(1000);

    private final ProgressIndicator indicator = new ProgressIndicator(0);
    private final Timeline fill;
    private final PauseTransition linger;
    private Runnable onFinish = () -> { };

    FixationGauge(GameContext context) {
        indicator.setVisible(false);
        fill = context.scope().animate(new Timeline(new KeyFrame(
            Duration.millis((double) context.settings().fixationLength().toMillis()),
            new KeyValue(indicator.progressProperty(), 1))));
        linger = context.scope().animate(new PauseTransition(TIME_DISPLAYED_AFTER_FINISHED));
        linger.setOnFinished(event -> stop());
        fill.setOnFinished(event -> {
            onFinish.run();
            linger.playFromStart();
        });
    }

    /** The gauge to place in the scene. */
    ProgressIndicator node() {
        return indicator;
    }

    /** v1 {@code setOnFinish}: what a complete fixation does. */
    void setOnFinish(Runnable action) {
        onFinish = action;
    }

    /** v1 {@code start}: shows the gauge empty and fills it from the start. */
    void start() {
        indicator.setVisible(true);
        indicator.setProgress(0);
        fill.playFromStart();
    }

    /** v1 {@code stop}: cancels the fixation and hides the gauge. */
    void stop() {
        linger.stop();
        fill.stop();
        indicator.setVisible(false);
        indicator.setProgress(0);
    }
}
