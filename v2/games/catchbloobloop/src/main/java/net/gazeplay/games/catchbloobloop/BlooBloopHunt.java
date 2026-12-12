package net.gazeplay.games.catchbloobloop;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.paint.Color;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeLineCap;
import javafx.util.Duration;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.games.catchbloobloop.logic.CatchCycle;
import net.gazeplay.games.catchbloobloop.logic.Moods;
import net.gazeplay.games.catchbloobloop.logic.Spots;
import net.gazeplay.games.catchbloobloop.logic.TickleNotes;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazeChannel;
import net.gazeplay.sdk.mascot.Emotion;
import net.gazeplay.sdk.mascot.MascotAnimation;
import net.gazeplay.sdk.mascot.MascotView;

/**
 * One game of Catch BlooBloop: a single mascot, reused from one appearance to the next (one gaze registration and
 * one fixation for the whole game, so nothing accumulates), and its sequence of phases ({@link CatchCycle}).
 * <p>
 * Gaze rules (GAZE-COMPAT §2 bis): the gaze area is the fixed box of the mascot, never moved while a fixation may be
 * in progress (the tickle squashes the drawing inside the box); BlooBloop moves only while hidden, far from where he
 * was caught, and a BlooBloop that appears under a resting gaze is armed only once that gaze has left him.
 */
final class BlooBloopHunt {

    /** Style class of the group holding BlooBloop and his gauge (tests). */
    static final String HOLDER_STYLE = "catchbloobloop-holder";
    /** Property of the holder giving the current {@link CatchCycle.Phase} (tests). */
    static final String PHASE_KEY = "catchbloobloop.phase";
    /** Largest box, as a fraction of the short side of the area, whatever the size preference. */
    static final double MAX_RATIO = 0.72;
    /** Radius of the gauge around the box, as a fraction of the side of the box. */
    static final double GAUGE_RADIUS = 0.6;

    private static final Duration FIRST_APPEARANCE = Duration.millis(400);
    private static final Duration CELEBRATION = Duration.millis(900);
    private static final Duration VANISH = Duration.millis(350);
    private static final Duration SHOW = Duration.millis(300);
    private static final int MIN_HIDDEN_MILLIS = 800;
    private static final int MAX_HIDDEN_MILLIS = 1500;
    private static final Color DARK_BACKDROP = Color.web("#1E2B45");
    private static final Color LIGHT_BACKDROP = Color.web("#EAF2FA");

    private final GameContext context;
    private final CatchBlooBloopVariant variant;
    private final CatchCycle cycle = new CatchCycle();
    private final TickleNotes notes = new TickleNotes();
    private final Group holder = new Group();
    private final Arc gauge = new Arc();
    private final PauseTransition step = new PauseTransition();
    private final PauseTransition gesture = new PauseTransition();
    private final Timeline vanish = new Timeline();
    private final Timeline show = new Timeline();
    private final Timeline fanfare = new Timeline();
    private MascotView mascot;
    private double side;
    private Spots.Spot place;
    private Emotion mood;
    private boolean reducedMotion;

    BlooBloopHunt(GameContext context, CatchBlooBloopVariant variant) {
        this.context = context;
        this.variant = variant;
    }

    void start() {
        double width = context.widthProperty().get();
        double height = context.heightProperty().get();
        Color backdrop = context.settings().backgroundStyle() == BackgroundStyle.LIGHT ? LIGHT_BACKDROP
            : DARK_BACKDROP;
        Rectangle background = new Rectangle();
        background.widthProperty().bind(context.widthProperty());
        background.heightProperty().bind(context.heightProperty());
        background.setFill(backdrop);
        background.setMouseTransparent(true);

        double shortSide = Math.min(width, height);
        mascot = MascotView.forGame(context, variant.ratio() * shortSide);
        side = Math.min(mascot.getSize(), MAX_RATIO * shortSide);
        mascot.setSize(side);
        // He is the game itself: shown even when the profile hides the decorative mascot of the other games
        // (until the engine offers a "game target" role that ignores MASCOT_ENABLED).
        mascot.setVisible(true);
        mascot.setManaged(true);
        mascot.setBackdrop(backdrop);
        // Interactive through the engine's API; the game registers the gaze area itself because it needs the
        // progress of the fixation for its gauge and its notes (bindGaze does not expose it).
        mascot.setInteractive(true);
        mascot.setAutoBlink(true);
        reducedMotion = mascot.isReducedMotion();

        buildGauge();
        holder.getChildren().addAll(mascot, gauge);
        holder.getStyleClass().add(HOLDER_STYLE);
        holder.setOpacity(0);
        context.root().getChildren().addAll(background, holder);

        Node area = mascot.gazeArea();
        context.gaze().onGaze(area, this::onGaze);
        DwellRegistration dwell = context.gaze().onDwell(area, DwellSpec.of(context.settings().fixationLength()),
            this::onFixation);
        context.scope().listen(dwell.progressProperty(), (observable, before, now) -> onProgress(now.doubleValue()));

        buildAnimations();
        mood = Moods.next(context.random(), null);
        mascot.setEmotion(mood);
        moveTo(Spots.next(context.random(), width, height, extent(), null));
        setPhase();
        step.setDuration(FIRST_APPEARANCE);
        step.setOnFinished(event -> appear());
        step.playFromStart();
    }

    // ------------------------------------------------------------------------------------------------ building

    private void buildGauge() {
        double radius = side * GAUGE_RADIUS;
        gauge.setCenterX(side / 2);
        gauge.setCenterY(side / 2);
        gauge.setRadiusX(radius);
        gauge.setRadiusY(radius);
        gauge.setStartAngle(90);
        gauge.setLength(0);
        gauge.setType(ArcType.OPEN);
        gauge.setFill(null);
        gauge.setStroke(gaugeColour());
        gauge.setStrokeWidth(gaugeWidth());
        gauge.setStrokeLineCap(StrokeLineCap.ROUND);
        gauge.setMouseTransparent(true);
        gauge.setVisible(false);
        gauge.getStyleClass().add("catchbloobloop-gauge");
    }

    /** The user's gauge colour ({@code PROGRESS_BAR_COLOR}), yellow when JavaFX cannot read it. */
    private Color gaugeColour() {
        try {
            return Color.web(context.settings().progressBarColor());
        } catch (IllegalArgumentException unreadable) {
            return Color.YELLOW;
        }
    }

    /** Thickness of the gauge, scaled by the user's {@code PROGRESS_BAR_SIZE}. */
    private double gaugeWidth() {
        return Math.max(6, side * 0.035) * context.settings().progressBarSize() / 100.0;
    }

    /** Half the space BlooBloop and his gauge take around the centre of his box. */
    private double extent() {
        return side * GAUGE_RADIUS + gaugeWidth() / 2;
    }

    private void buildAnimations() {
        context.scope().animate(step);
        context.scope().animate(gesture);
        gesture.setOnFinished(event -> playGesture());

        double shrink = reducedMotion ? 1 : 0.3;
        vanish.getKeyFrames().setAll(
            new KeyFrame(Duration.ZERO, new KeyValue(holder.opacityProperty(), 1),
                new KeyValue(holder.scaleXProperty(), 1), new KeyValue(holder.scaleYProperty(), 1)),
            new KeyFrame(VANISH, new KeyValue(holder.opacityProperty(), 0, Interpolator.EASE_IN),
                new KeyValue(holder.scaleXProperty(), shrink, Interpolator.EASE_IN),
                new KeyValue(holder.scaleYProperty(), shrink, Interpolator.EASE_IN)));
        vanish.setOnFinished(event -> hidden());
        context.scope().animate(vanish);

        show.getKeyFrames().setAll(
            new KeyFrame(Duration.ZERO, new KeyValue(holder.opacityProperty(), 0)),
            new KeyFrame(SHOW, new KeyValue(holder.opacityProperty(), 1, Interpolator.EASE_OUT)));
        context.scope().animate(show);

        for (int i = 0; i < TickleNotes.FANFARE_KEYS.size(); i++) {
            int key = TickleNotes.FANFARE_KEYS.get(i);
            fanfare.getKeyFrames().add(new KeyFrame(Duration.millis(1 + i * TickleNotes.FANFARE_STEP_MILLIS),
                event -> context.audio().note(TickleNotes.FANFARE_PROGRAM, key)));
        }
        context.scope().animate(fanfare);
    }

    // ------------------------------------------------------------------------------------------------ gaze

    private void onGaze(GazeChannel channel, GazeEventType type, double x, double y) {
        if (type == GazeEventType.EXITED) {
            cycle.gazeOff(channel);
            if (!cycle.looked()) {
                mascot.lookAtCentre();
            }
            return;
        }
        cycle.gazeOn(channel);
        if (shown() && !Double.isNaN(x) && !Double.isNaN(y)) {
            Point2D scene = mascot.gazeArea().localToScene(x, y);
            mascot.lookAt(scene.getX(), scene.getY());
        }
    }

    private void onProgress(double progress) {
        if (!cycle.catchable()) {
            gauge.setVisible(false);
            return;
        }
        if (progress > 0) {
            if (cycle.tickle()) {
                startTickling();
            }
            gauge.setLength(-360 * Math.min(1, progress));
            gauge.setVisible(true);
            for (int key : notes.reached(progress)) {
                context.audio().note(TickleNotes.TICKLE_PROGRAM, key);
            }
        } else {
            gauge.setVisible(false);
            if (cycle.stopTickling()) {
                stopTickling();
            }
        }
    }

    private void onFixation() {
        if (cycle.complete()) {
            caught();
        }
    }

    // ------------------------------------------------------------------------------------------------ phases

    private boolean shown() {
        return cycle.phase() == CatchCycle.Phase.WAITING || cycle.phase() == CatchCycle.Phase.TICKLED;
    }

    private void setPhase() {
        holder.getProperties().put(PHASE_KEY, cycle.phase());
    }

    private void appear() {
        cycle.appear();
        setPhase();
        context.stats().addGoalsToReach(1);
        context.audio().play("sounds/boing.mp3");
        show.playFromStart();
        mascot.play(context.random().nextBoolean() ? MascotAnimation.PEEK : MascotAnimation.CELEBRATE);
        mascot.play(MascotAnimation.IDLE);
        scheduleGesture(1200 + context.random().nextInt(800));
    }

    /** A fixation started on an armed BlooBloop: he laughs and wriggles inside his box. */
    private void startTickling() {
        setPhase();
        gesture.stop();
        notes.reset();
        mascot.setEmotion(Moods.TICKLED);
        wriggle();
    }

    private void wriggle() {
        if (cycle.phase() == CatchCycle.Phase.TICKLED) {
            mascot.play(MascotAnimation.SQUASH_STRETCH, this::wriggle);
        }
    }

    /** The gaze left before the end: back to his cheeky face, nothing negative. */
    private void stopTickling() {
        setPhase();
        notes.reset();
        mascot.setEmotion(mood);
        scheduleGesture(2500 + context.random().nextInt(1500));
    }

    private void caught() {
        setPhase();
        gesture.stop();
        gauge.setVisible(false);
        context.stats().goalReached();
        mascot.lookAtCentre();
        mascot.setEmotion(Moods.CAUGHT);
        mascot.play(MascotAnimation.CELEBRATE);
        fanfare.playFromStart();
        step.setDuration(CELEBRATION);
        step.setOnFinished(event -> leave());
        step.playFromStart();
    }

    private void leave() {
        cycle.leave();
        setPhase();
        context.audio().play("sounds/blop.mp3");
        vanish.playFromStart();
    }

    /** Vanished: he moves far away and changes his face while nobody sees him, then reappears. */
    private void hidden() {
        cycle.hide();
        setPhase();
        mascot.stopAnimations();
        mascot.lookAtCentre();
        // Full size again before the move: the gaze area must be its real size to know whether a gaze rests there.
        holder.setOpacity(0);
        holder.setScaleX(1);
        holder.setScaleY(1);
        mood = Moods.next(context.random(), mood);
        mascot.setEmotion(mood);
        moveTo(Spots.next(context.random(), context.widthProperty().get(), context.heightProperty().get(), extent(),
            place));
        step.setDuration(Duration.millis(MIN_HIDDEN_MILLIS
            + context.random().nextInt(MAX_HIDDEN_MILLIS - MIN_HIDDEN_MILLIS + 1)));
        step.setOnFinished(event -> appear());
        step.playFromStart();
    }

    private void moveTo(Spots.Spot spot) {
        place = spot;
        holder.setLayoutX(spot.x() - side / 2);
        holder.setLayoutY(spot.y() - side / 2);
    }

    // ------------------------------------------------------------------------------------------------ waiting

    /** A single gesture now and then while he waits (never a permanent movement, none with reduced motion). */
    private void scheduleGesture(int millis) {
        if (reducedMotion) {
            return;
        }
        gesture.setDuration(Duration.millis(millis));
        gesture.playFromStart();
    }

    private void playGesture() {
        if (cycle.phase() != CatchCycle.Phase.WAITING) {
            return;
        }
        boolean wink = mascot.eyesOpen() && context.random().nextBoolean();
        mascot.play(wink ? MascotAnimation.WINK : MascotAnimation.WAVE);
        scheduleGesture(6000 + context.random().nextInt(3000));
    }
}
