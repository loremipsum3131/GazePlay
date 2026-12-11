package net.gazeplay.games.moles;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.image.Image;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import net.gazeplay.games.moles.logic.MoleCycle;
import net.gazeplay.games.moles.logic.MoleTiming;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.GameContext;

import java.util.ArrayList;
import java.util.List;

/**
 * One hole and its mole (v1 {@code MolesChar}). The moving mole ({@link #burrow()}) rises behind the
 * transparent ground; once out, it is replaced by a still copy above everything ({@code target}, v1
 * {@code moleMoved}), the only gaze target, present in the scene and enabled only while the mole is out.
 */
final class Mole {

    /** Style class of the gaze target. */
    static final String TARGET_STYLE = "mole-target";
    /** v1 colour of the gauge: {@code PROGRESS_BAR_COLOR} default (not among the v2 settings). */
    private static final String GAUGE_STYLE = " -fx-progress-color: YELLOW";
    /** v1 opacity of the moving mole. */
    private static final double MOVING_OPACITY = 0.5;

    private final GameContext context;
    private final MoleCycle cycle = new MoleCycle();
    private final Runnable onWhack;
    private final double rise;
    /** v1 {@code MolesChar} itself: the group that moves up and down. */
    private final Group burrow = new Group();
    /** v1 {@code mole}: visible (half transparent) only while moving. */
    private final Rectangle moving;
    /** v1 {@code moleMoved}. */
    private final Rectangle target;
    private final ProgressIndicator gauge = new ProgressIndicator(0);
    private final BooleanProperty accepting = new SimpleBooleanProperty(false);
    private final TranslateTransition move;
    /**
     * Stay-out delays. v1 never cancels them: a delay drawn during a stay ended by a whack keeps running and may
     * send the mole back early during its next stay. Pooled: a new timeline is only created when all are running
     * (at most a few per mole, as each lasts 4.5 s at most).
     */
    private final List<Timeline> stayOutDelays = new ArrayList<>();

    Mole(GameContext context, int hole, double x, double y, double width, double height, double rise, Image picture,
         Runnable onWhack) {
        this.context = context;
        this.rise = rise;
        this.onWhack = onWhack;

        // v1 ImagePattern(image, 5, 5, 1, 1, true): proportional, so the anchor is a whole number of tiles.
        moving = new Rectangle(x, y, width, height);
        moving.setFill(new ImagePattern(picture, 5, 5, 1, 1, true));
        moving.setOpacity(0);
        burrow.getChildren().add(moving);

        target = new Rectangle(x, y - rise, width, height);
        target.setFill(new ImagePattern(picture, 5, 5, 1, 1, true));
        target.getStyleClass().add(TARGET_STYLE);
        target.setId(TARGET_STYLE + "-" + hole);
        target.setDisable(true);

        gauge.setMinSize(width / 2, height / 2);
        gauge.setTranslateX(x + rise / 3);
        gauge.setTranslateY(y - rise);
        gauge.setMouseTransparent(true);
        gauge.setStyle(GAUGE_STYLE);
        gauge.getStyleClass().add("mole-gauge");
        gauge.setId("mole-gauge-" + hole);
        // v1: the gauge is added to the game area when the mole is created, under the moles.
        context.root().getChildren().add(gauge);

        move = context.scope().animate(new TranslateTransition(Duration.ZERO, burrow));
        move.setOnFinished(event -> moveFinished());

        // v1: a Timeline of FIXATION_LENGTH started at each entry while the mole is out (no start delay),
        // stopped at the exit; a fixation counts once per stay.
        DwellRegistration dwell = context.gaze().onDwell(target,
            DwellSpec.of(context.settings().fixationLength()), this::fixated);
        gauge.progressProperty().bind(dwell.progressProperty());
        // v1: shown from the entry while the mole is out, hidden at the exit and when it goes back in.
        gauge.visibleProperty().bind(dwell.progressProperty().greaterThan(0).and(accepting));
        // v1: the gauge comes to the front at each entry.
        context.scope().listen(dwell.progressProperty(), (o, before, now) -> {
            if (before.doubleValue() == 0 && now.doubleValue() > 0) {
                gauge.toFront();
            }
        });
    }

    /** The moving part, to add to the moles group (between the ground and the transparent ground). */
    Node burrow() {
        return burrow;
    }

    MoleCycle cycle() {
        return cycle;
    }

    /** v1 {@code getOut}: the mole rises for 1.5 s, then can be whacked. */
    void getOut() {
        cycle.rise();
        moving.setOpacity(MOVING_OPACITY);
        move.setDuration(Duration.millis(MoleTiming.RISE_MILLIS));
        move.setByY(-rise);
        move.playFromStart();
    }

    private void moveFinished() {
        if (cycle.phase() == MoleCycle.Phase.RISING) {
            risen();
        } else {
            // v1: back in its hole, the mole may come out again.
            moving.setOpacity(0);
            cycle.sunk();
        }
    }

    private void risen() {
        cycle.risen();
        // v1: moleMoved appended to the game area, above everything added before.
        target.setDisable(false);
        context.root().getChildren().add(target);
        moving.setOpacity(0);
        accepting.set(true);
        startStayOutDelay();
    }

    private void startStayOutDelay() {
        // Drawn when the mole is out, as in v1 (same order of the random draws).
        int stay = MoleTiming.stayOutMillis(context.random());
        Timeline delay = null;
        for (Timeline candidate : stayOutDelays) {
            if (candidate.getStatus() == Animation.Status.STOPPED) {
                delay = candidate;
                break;
            }
        }
        if (delay == null) {
            delay = context.scope().animate(new Timeline());
            delay.setOnFinished(event -> {
                if (cycle.timeOut()) {
                    goIn();
                }
            });
            stayOutDelays.add(delay);
        }
        delay.getKeyFrames().setAll(new KeyFrame(Duration.millis(stay)));
        // v1: rate bound to the animation speed ratio.
        delay.setRate(context.settings().animationSpeedRatio());
        delay.playFromStart();
    }

    private void fixated() {
        if (!cycle.whack()) {
            return;
        }
        context.audio().play("sounds/bonk" + cycle.nextBonk() + ".wav");
        onWhack.run();
        goIn();
    }

    /** v1 {@code goIn}: the still mole disappears, the moving one goes back in (0.5 s if whacked, else 1.5 s). */
    private void goIn() {
        accepting.set(false);
        moving.setOpacity(MOVING_OPACITY);
        target.setDisable(true);
        context.root().getChildren().remove(target);
        move.setDuration(Duration.millis(MoleTiming.sinkMillis(cycle.whacked())));
        move.setByY(rise);
        move.playFromStart();
    }
}
