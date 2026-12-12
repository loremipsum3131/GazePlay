package net.gazeplay.games.catchbloobloop;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.paint.Color;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.StrokeLineCap;
import javafx.util.Duration;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.games.catchbloobloop.logic.CatchCycle;
import net.gazeplay.games.catchbloobloop.logic.FlightPath;
import net.gazeplay.games.catchbloobloop.logic.Moods;
import net.gazeplay.games.catchbloobloop.logic.Spots;
import net.gazeplay.games.catchbloobloop.logic.TickleNotes;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazeChannel;
import net.gazeplay.sdk.mascot.Emotion;
import net.gazeplay.sdk.mascot.MascotAnimation;
import net.gazeplay.sdk.mascot.MascotRole;
import net.gazeplay.sdk.mascot.MascotView;

import java.util.ArrayList;
import java.util.List;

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
    /** Flight across the screen, every {@value CatchCycle#FLIGHT_EVERY} catches. */
    static final Duration FLIGHT = Duration.millis(1300);
    /** Crazy wriggle after the landing. */
    static final Duration FRISK = Duration.millis(1300);
    /** Sway of the wriggle: one side to the other every 200 ms (2.5 swings a second, a movement, never a flash). */
    private static final int SWAY_STEP_MILLIS = 200;
    private static final double SWAY_DEGREES = 7;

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
    private final DoubleProperty flightProgress = new SimpleDoubleProperty(this, "flightProgress");
    private final Timeline flight = new Timeline();
    private final Timeline frisk = new Timeline();
    private FlightPath path;
    private int glidePlayed;
    private boolean frisking;
    private boolean greeted;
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
        Color backdrop = Scenery.backdrop(context);

        double shortSide = Math.min(width, height);
        // He is the game itself: shown even when the profile turned the companion mascot off.
        mascot = MascotView.forGame(context, variant.ratio() * shortSide, MascotRole.GAME_TARGET);
        // Sized once, before any gaze registration (never resized during a fixation).
        side = Math.min(mascot.getSize(), MAX_RATIO * shortSide);
        mascot.setSize(side);
        // The dominant colour of the backdrop (sky): the engine chooses a dark or light outline from it.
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
        context.root().getChildren().add(holder);
        Scenery.addTo(context);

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

        flight.getKeyFrames().setAll(
            new KeyFrame(Duration.ZERO, new KeyValue(flightProgress, 0)),
            new KeyFrame(FLIGHT, new KeyValue(flightProgress, 1, Interpolator.EASE_BOTH)));
        flight.setOnFinished(event -> land());
        context.scope().animate(flight);
        context.scope().listen(flightProgress, (observable, before, now) -> fly(now.doubleValue()));

        List<KeyFrame> sway = new ArrayList<>();
        int swings = (int) (FRISK.toMillis() / SWAY_STEP_MILLIS);
        sway.add(new KeyFrame(Duration.ZERO, new KeyValue(holder.rotateProperty(), 0)));
        for (int i = 1; i < swings; i++) {
            sway.add(new KeyFrame(Duration.millis(i * SWAY_STEP_MILLIS),
                new KeyValue(holder.rotateProperty(), i % 2 == 0 ? SWAY_DEGREES : -SWAY_DEGREES,
                    Interpolator.EASE_BOTH)));
        }
        sway.add(new KeyFrame(FRISK, new KeyValue(holder.rotateProperty(), 0, Interpolator.EASE_BOTH)));
        for (int i = 0; i < TickleNotes.TICKLE_KEYS.size(); i++) {
            int key = TickleNotes.TICKLE_KEYS.get(i);
            sway.add(new KeyFrame(Duration.millis(150 + i * 250.0),
                event -> context.audio().note(TickleNotes.TICKLE_PROGRAM, key)));
        }
        frisk.getKeyFrames().setAll(sway);
        frisk.setOnFinished(event -> endFrisk());
        context.scope().animate(frisk);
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
        context.audio().play("sounds/boing.mp3");
        show.playFromStart();
        mascot.play(context.random().nextBoolean() ? MascotAnimation.PEEK : MascotAnimation.CELEBRATE);
        ready();
        if (!greeted) {
            // First appearance only (never during a flight): "Hello Alex!" when the profile asked for it. Not
            // blocking: he can be tickled and caught meanwhile; a catch ends the greeting.
            greeted = true;
            mascot.greet(context, null);
        }
    }

    /** Shown at his place and waiting: armed at once only if no gaze rests on him. */
    private void ready() {
        cycle.appear();
        setPhase();
        context.stats().addGoalsToReach(1);
        mascot.play(MascotAnimation.IDLE);
        scheduleGesture(1200 + context.random().nextInt(800));
    }

    /** A fixation started on an armed BlooBloop: he laughs and wriggles inside his box. */
    private void startTickling() {
        setPhase();
        gesture.stop();
        notes.reset();
        if (!mascot.isSpeaking()) {
            // A new emotion would end the greeting: he laughs once it is over (or once caught).
            mascot.setEmotion(Moods.TICKLED);
        }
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
        mascot.stopSpeaking();
        context.stats().goalReached();
        mascot.lookAtCentre();
        mascot.setEmotion(Moods.CAUGHT);
        mascot.play(MascotAnimation.CELEBRATE);
        fanfare.playFromStart();
        step.setDuration(CELEBRATION);
        // Every third catch he flies to his new place (with reduced motion: a soft fade, amazed).
        step.setOnFinished(event -> {
            if (cycle.flightDue() && !reducedMotion) {
                flyAway();
            } else {
                leave();
            }
        });
        step.playFromStart();
    }

    // ------------------------------------------------------------------------------------------------ flight

    /**
     * Flies from where he was caught to a new place far away, arms up, along a joyful wave. His whole node moves
     * (his gaze area with it): he is not catchable until he has landed and wriggled.
     */
    private void flyAway() {
        cycle.fly();
        setPhase();
        Spots.Spot from = place;
        Spots.Spot to = Spots.next(context.random(), context.widthProperty().get(), context.heightProperty().get(),
            extent(), from);
        path = new FlightPath(from, to, context.widthProperty().get(), context.heightProperty().get(), side * 0.4,
            context.random().nextBoolean());
        mascot.stopAnimations();
        mascot.lookAtCentre();
        mascot.setEmotion(Emotion.AWAKE); // arms up
        moveTo(to);
        glidePlayed = -1;
        fly(0);
        flight.playFromStart();
    }

    private void fly(double t) {
        if (path == null || cycle.phase() != CatchCycle.Phase.FLYING) {
            return;
        }
        Spots.Spot at = path.at(t);
        holder.setTranslateX(at.x() - place.x());
        holder.setTranslateY(at.y() - place.y());
        holder.setRotate(path.tilt(t));
        int glide = FlightPath.glideStep(t);
        if (glide > glidePlayed && t < 1) {
            glidePlayed = glide;
            context.audio().note(FlightPath.GLIDE_PROGRAM, FlightPath.GLIDE_KEYS.get(glide));
        }
    }

    /** Landed: a little bounce, then a crazy wriggle (laughs, squashes, waves, sways), still not catchable. */
    private void land() {
        holder.setTranslateX(0);
        holder.setTranslateY(0);
        holder.setRotate(0);
        context.audio().play("sounds/boing.mp3");
        mascot.setEmotion(Moods.TICKLED);
        frisking = true;
        friskBody();
        mascot.play(MascotAnimation.WAVE);
        frisk.playFromStart();
    }

    private void friskBody() {
        if (frisking) {
            mascot.play(MascotAnimation.SQUASH_STRETCH, this::friskBody);
        }
    }

    private void endFrisk() {
        frisking = false;
        holder.setRotate(0);
        mascot.stopAnimations();
        mood = Moods.next(context.random(), mood);
        mascot.setEmotion(mood);
        ready();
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
        // A flight due with reduced motion: a normal (faded) reappearance, amazed.
        boolean amazed = cycle.flightDue() && mood != Emotion.AMAZED;
        mood = amazed ? Emotion.AMAZED : Moods.next(context.random(), mood);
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
