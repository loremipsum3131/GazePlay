package net.gazeplay.games.catchbloobloop;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.SnapshotParameters;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeLineCap;
import javafx.util.Duration;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.games.catchbloobloop.logic.CatchCycle;
import net.gazeplay.games.catchbloobloop.logic.Easing;
import net.gazeplay.games.catchbloobloop.logic.FlightPath;
import net.gazeplay.games.catchbloobloop.logic.Hideouts;
import net.gazeplay.games.catchbloobloop.logic.Moods;
import net.gazeplay.games.catchbloobloop.logic.Spots;
import net.gazeplay.games.catchbloobloop.logic.TickleNotes;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.FrameLoop;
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
 * Gaze rules (GAZE-COMPAT §2 bis): the gaze target is a fixed, transparent rectangle of the game (the visible part of
 * BlooBloop's box), never moved while a fixation may be in progress. The mascot itself stays decorative (transparent
 * to the mouse): it can shake, lean, squash and hop without ever moving the target. BlooBloop moves only while hidden
 * or flying (not catchable then), and a BlooBloop that appears under a resting gaze is armed only once that gaze has
 * left him.
 */
final class BlooBloopHunt {

    /** Style class of the group holding BlooBloop, his gaze target and his gauge (tests). */
    static final String HOLDER_STYLE = "catchbloobloop-holder";
    /** Style class of the gaze target. */
    static final String TARGET_STYLE = "catchbloobloop-target";
    /** Style class of the trail of ghosts of a flight. */
    static final String GHOST_STYLE = "catchbloobloop-ghost";
    /** Property of the holder giving the current {@link CatchCycle.Phase} (tests). */
    static final String PHASE_KEY = "catchbloobloop.phase";
    /** Property of the holder giving the {@link Hideouts.Kind} of the current hiding place, absent otherwise. */
    static final String HIDEOUT_KEY = "catchbloobloop.hideout";
    /** Largest box, as a fraction of the short side of the area, whatever the size preference. */
    static final double MAX_RATIO = 0.72;
    /** Radius of the gauge around the box, as a fraction of the side of the box. */
    static final double GAUGE_RADIUS = 0.6;
    /**
     * Top right corner kept clear: the application draws its Menu button there, above the game (a tile of about
     * 160 x 120 pixels 12 pixels from the corner; the SDK does not give its bounds).
     */
    static final double MENU_WIDTH = 210;
    static final double MENU_HEIGHT = 160;

    private static final Duration FIRST_APPEARANCE = Duration.millis(400);
    private static final Duration CELEBRATION = Duration.millis(900);
    private static final int MIN_HIDDEN_MILLIS = 800;
    private static final int MAX_HIDDEN_MILLIS = 1500;
    /** Anticipation before the flight (squash backwards). */
    private static final Duration WIND_UP = Duration.millis(130);
    /** Flight across the screen, every {@value CatchCycle#FLIGHT_EVERY} catches, after the wind-up. */
    static final Duration FLIGHT = Duration.millis(1100);
    /** Landing: big bounce and wobble. */
    private static final Duration LANDING = Duration.millis(650);
    /** Crazy wriggle after the landing. */
    static final Duration FRISK = Duration.millis(1300);
    private static final int GHOSTS = 4;
    /** Delay between two ghosts of the trail, as a fraction of the flight. */
    private static final double GHOST_LAG = 0.04;
    private static final int STARS = 7;

    private final GameContext context;
    private final CatchBlooBloopVariant variant;
    private final CatchCycle cycle = new CatchCycle();
    private final TickleNotes notes = new TickleNotes();
    private final Group holder = new Group();
    private final Rectangle target = new Rectangle();
    private final Arc gauge = new Arc();
    private final Group trail = new Group();
    private final Group dust = new Group();
    private final ImageView[] ghosts = new ImageView[GHOSTS];
    private final PauseTransition step = new PauseTransition();
    private final PauseTransition gesture = new PauseTransition();
    private final Timeline vanish = new Timeline();
    private final Timeline show = new Timeline();
    private final Timeline fanfare = new Timeline();
    private final DoubleProperty flightProgress = new SimpleDoubleProperty(this, "flightProgress");
    private final DoubleProperty landingProgress = new SimpleDoubleProperty(this, "landingProgress");
    private final DoubleProperty friskProgress = new SimpleDoubleProperty(this, "friskProgress");
    private final DoubleProperty dustProgress = new SimpleDoubleProperty(this, "dustProgress");
    private final Timeline flight = new Timeline();
    private final Timeline landing = new Timeline();
    private final Timeline frisk = new Timeline();
    private final Timeline dustBurst = new Timeline();
    private FrameLoop shake;
    private long shakeStart = -1;
    private double fixation;
    private FlightPath path;
    private int glidePlayed;
    private boolean greeted;
    private MascotView mascot;
    private Curves curves;
    private double side;
    private Spots.Spot place;
    private Hideouts.Hideout hideout;
    private boolean profileHalo;
    private double ghostDx;
    private double ghostDy;
    private Emotion mood;
    private boolean reducedMotion;

    BlooBloopHunt(GameContext context, CatchBlooBloopVariant variant) {
        this.context = context;
        this.variant = variant;
    }

    void start() {
        double width = context.widthProperty().get();
        double height = context.heightProperty().get();

        double shortSide = Math.min(width, height);
        // He is the game itself: shown even when the profile turned the companion mascot off.
        mascot = MascotView.forGame(context, variant.ratio() * shortSide, MascotRole.GAME_TARGET);
        // Sized once, before any gaze registration (never resized during a fixation).
        side = Math.min(mascot.getSize(), MAX_RATIO * shortSide);
        mascot.setSize(side);
        // The dominant colour of the backdrop (sky): the engine chooses a dark or light outline from it.
        mascot.setBackdrop(Scenery.backdrop(context));
        mascot.setAutoBlink(true);
        // Decorative: the game's own target takes the gaze, so that the drawing can move freely.
        reducedMotion = mascot.isReducedMotion();
        profileHalo = mascot.haloProperty().get();
        curves = new Curves(reducedMotion);

        target.setFill(Color.TRANSPARENT);
        target.getStyleClass().add(TARGET_STYLE);
        buildGauge();
        holder.getChildren().addAll(mascot, target, gauge);
        holder.getStyleClass().add(HOLDER_STYLE);
        holder.setOpacity(0);
        buildTrailAndDust();
        context.root().getChildren().addAll(trail, dust, holder);
        Scenery.addTo(context);

        context.gaze().onGaze(target, this::onGaze);
        DwellRegistration dwell = context.gaze().onDwell(target, DwellSpec.of(context.settings().fixationLength()),
            this::onFixation);
        context.scope().listen(dwell.progressProperty(), (observable, before, now) -> onProgress(now.doubleValue()));
        shake = context.scope().everyFrame(this::shakeFrame);
        shake.pause();

        buildAnimations();
        mood = Moods.next(context.random(), null);
        mascot.setEmotion(mood);
        moveTo(Spots.next(context.random(), width, height, extent(), null, menu()));
        setPhase();
        step.setDuration(FIRST_APPEARANCE);
        step.setOnFinished(event -> appear());
        step.playFromStart();
    }

    // ------------------------------------------------------------------------------------------------ building

    private void buildGauge() {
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

    /** The top right corner kept clear for the Menu button. */
    private Hideouts.Box menu() {
        return new Hideouts.Box(context.widthProperty().get() - MENU_WIDTH, 0, MENU_WIDTH, MENU_HEIGHT);
    }

    private void buildTrailAndDust() {
        for (int i = 0; i < GHOSTS; i++) {
            ImageView ghost = new ImageView();
            ghost.setMouseTransparent(true);
            ghost.setVisible(false);
            ghost.getStyleClass().add(GHOST_STYLE);
            ghosts[i] = ghost;
            trail.getChildren().add(ghost);
        }
        trail.setMouseTransparent(true);
        double radius = Math.max(8, side * 0.05);
        for (int i = 0; i < STARS; i++) {
            Polygon star = new Polygon();
            for (int k = 0; k < 10; k++) {
                double r = k % 2 == 0 ? radius : radius * 0.45;
                double angle = Math.PI / 5 * k - Math.PI / 2;
                star.getPoints().addAll(r * Math.cos(angle), r * Math.sin(angle));
            }
            star.setFill(i % 2 == 0 ? Color.web("#FFD54A") : Color.web("#FFF3B0"));
            star.setStroke(Color.web("#302018"));
            star.setStrokeWidth(Math.max(1.5, radius * 0.12));
            dust.getChildren().add(star);
        }
        dust.setMouseTransparent(true);
        dust.setVisible(false);
    }

    private void buildAnimations() {
        context.scope().animate(step);
        context.scope().animate(gesture);
        gesture.setOnFinished(event -> playGesture());
        context.scope().animate(vanish);
        vanish.setOnFinished(event -> hidden());
        context.scope().animate(show);

        for (int i = 0; i < TickleNotes.FANFARE_KEYS.size(); i++) {
            int key = TickleNotes.FANFARE_KEYS.get(i);
            fanfare.getKeyFrames().add(new KeyFrame(Duration.millis(1 + i * TickleNotes.FANFARE_STEP_MILLIS),
                event -> context.audio().note(TickleNotes.FANFARE_PROGRAM, key)));
        }
        context.scope().animate(fanfare);

        // Wind-up (squash backwards), then the crossing: fast start, gentle arrival.
        Interpolator windUp = curves.outCubic();
        flight.getKeyFrames().setAll(
            new KeyFrame(Duration.ZERO, new KeyValue(flightProgress, 0), new KeyValue(mascot.scaleXProperty(), 1),
                new KeyValue(mascot.scaleYProperty(), 1)),
            new KeyFrame(WIND_UP, new KeyValue(flightProgress, 0), new KeyValue(mascot.scaleXProperty(), 1.2, windUp),
                new KeyValue(mascot.scaleYProperty(), 0.78, windUp)),
            new KeyFrame(WIND_UP.add(FLIGHT), new KeyValue(flightProgress, 1, curves.outCubic())));
        flight.setOnFinished(event -> land());
        context.scope().animate(flight);
        context.scope().listen(flightProgress, (observable, before, now) -> fly(now.doubleValue()));

        landing.getKeyFrames().setAll(new KeyFrame(Duration.ZERO, new KeyValue(landingProgress, 0)),
            new KeyFrame(LANDING, new KeyValue(landingProgress, 1, Interpolator.LINEAR)));
        landing.setOnFinished(event -> startFrisk());
        context.scope().animate(landing);
        context.scope().listen(landingProgress, (observable, before, now) -> landingFrame(now.doubleValue()));

        List<KeyFrame> friskFrames = new ArrayList<>();
        friskFrames.add(new KeyFrame(Duration.ZERO, new KeyValue(friskProgress, 0)));
        friskFrames.add(new KeyFrame(FRISK, new KeyValue(friskProgress, 1, Interpolator.LINEAR)));
        for (int i = 0; i < TickleNotes.TICKLE_KEYS.size(); i++) {
            int key = TickleNotes.TICKLE_KEYS.get(i);
            friskFrames.add(new KeyFrame(Duration.millis(150 + i * 250.0),
                event -> context.audio().note(TickleNotes.TICKLE_PROGRAM, key)));
        }
        frisk.getKeyFrames().setAll(friskFrames);
        frisk.setOnFinished(event -> endFrisk());
        context.scope().animate(frisk);
        context.scope().listen(friskProgress, (observable, before, now) -> friskFrame(now.doubleValue()));

        dustBurst.getKeyFrames().setAll(new KeyFrame(Duration.ZERO, new KeyValue(dustProgress, 0)),
            new KeyFrame(Duration.millis(550), new KeyValue(dustProgress, 1, Interpolator.LINEAR)));
        dustBurst.setOnFinished(event -> dust.setVisible(false));
        context.scope().animate(dustBurst);
        context.scope().listen(dustProgress, (observable, before, now) -> dustFrame(now.doubleValue()));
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
            Point2D scene = target.localToScene(x, y);
            mascot.lookAt(scene.getX(), scene.getY());
        }
    }

    private void onProgress(double progress) {
        fixation = progress;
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

    /** The resting lean of the drawing (a hiding place leans inwards). */
    private double baseTilt() {
        return hideout == null ? 0 : hideout.tilt();
    }

    private void restDrawing() {
        mascot.setTranslateX(0);
        mascot.setTranslateY(0);
        mascot.setScaleX(1);
        mascot.setScaleY(1);
        mascot.setRotate(baseTilt());
    }

    private void appear() {
        context.audio().play("sounds/boing.mp3");
        holder.setOpacity(0);
        List<KeyFrame> frames = new ArrayList<>();
        Duration fadeIn = Duration.millis(reducedMotion ? 300 : 160);
        frames.add(new KeyFrame(Duration.ZERO, new KeyValue(holder.opacityProperty(), 0)));
        frames.add(new KeyFrame(fadeIn, new KeyValue(holder.opacityProperty(), 1, curves.outCubic())));
        if (hideout != null) {
            if (!reducedMotion) {
                // Comes out from behind the edge, leaning inwards, past his place then back (back-out).
                double out = side * 0.45;
                Duration slide = Duration.millis(520);
                frames.add(new KeyFrame(Duration.ZERO,
                    new KeyValue(mascot.translateXProperty(), hideout.kind().outX * out),
                    new KeyValue(mascot.translateYProperty(), hideout.kind().outY * out),
                    new KeyValue(mascot.rotateProperty(), 0)));
                frames.add(new KeyFrame(slide,
                    new KeyValue(mascot.translateXProperty(), 0, curves.backOut()),
                    new KeyValue(mascot.translateYProperty(), 0, curves.backOut()),
                    new KeyValue(mascot.rotateProperty(), hideout.tilt(), curves.backOut())));
            }
        } else if (!reducedMotion) {
            // Pops up: elastic "boing", two or three damped bounces.
            Duration pop = Duration.millis(700);
            frames.add(new KeyFrame(Duration.ZERO, new KeyValue(mascot.scaleXProperty(), 0.25),
                new KeyValue(mascot.scaleYProperty(), 0.25)));
            frames.add(new KeyFrame(pop, new KeyValue(mascot.scaleXProperty(), 1, curves.elasticOut()),
                new KeyValue(mascot.scaleYProperty(), 1, curves.elasticOut())));
        }
        show.getKeyFrames().setAll(frames);
        show.playFromStart();
        ready();
        if (hideout != null) {
            // Cheeky: a wink from his hiding place.
            mascot.play(MascotAnimation.WINK);
        }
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

    /** A fixation started on an armed BlooBloop: he laughs, wriggles, and shakes more and more. */
    private void startTickling() {
        setPhase();
        gesture.stop();
        if (show.getStatus() != javafx.animation.Animation.Status.STOPPED) {
            // Ends the appearance at once (fully shown) before shaking.
            show.jumpTo(show.getCycleDuration());
            show.stop();
            holder.setOpacity(1);
        }
        restDrawing();
        notes.reset();
        if (!mascot.isSpeaking()) {
            // A new emotion would end the greeting: he laughs once it is over (or once caught).
            mascot.setEmotion(Moods.TICKLED);
        }
        wriggle();
        if (!reducedMotion) {
            shakeStart = -1;
            shake.resume();
        }
    }

    private void wriggle() {
        if (cycle.phase() == CatchCycle.Phase.TICKLED) {
            mascot.play(MascotAnimation.SQUASH_STRETCH, this::wriggle);
        }
    }

    /**
     * The shake of a tickle: a fast tremor of the drawing (never of the gaze target), its amplitude growing with the
     * progress of the fixation (small at first, strong near the end); a movement, never a change of brightness.
     */
    private void shakeFrame(long now) {
        if (cycle.phase() != CatchCycle.Phase.TICKLED) {
            stopShake();
            return;
        }
        if (shakeStart < 0) {
            shakeStart = now;
        }
        double seconds = (now - shakeStart) / 1e9;
        double strength = fixation * fixation;
        double amplitude = side * (0.006 + 0.05 * strength);
        double wobble = 0.75 + 0.25 * Math.sin(2 * Math.PI * 1.7 * seconds);
        mascot.setTranslateX(amplitude * wobble * Math.sin(2 * Math.PI * 12 * seconds));
        mascot.setTranslateY(amplitude * 0.6 * Math.sin(2 * Math.PI * 17 * seconds + 1.3));
        mascot.setRotate(baseTilt() + (1 + 8 * strength) * Math.sin(2 * Math.PI * 9 * seconds));
    }

    private void stopShake() {
        shake.pause();
        shakeStart = -1;
        restDrawing();
    }

    /** The gaze left before the end: back to his cheeky face, nothing negative. */
    private void stopTickling() {
        setPhase();
        stopShake();
        notes.reset();
        mascot.setEmotion(mood);
        scheduleGesture(2500 + context.random().nextInt(1500));
    }

    private void caught() {
        setPhase();
        stopShake();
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
     * Flies from where he was caught to a new place, zigzagging across the whole screen, arms up, leaving a trail of
     * fading ghosts. His whole node moves (his gaze target with it): he is not catchable until he has landed and
     * wriggled.
     */
    private void flyAway() {
        cycle.fly();
        setPhase();
        Spots.Spot from = place;
        double width = context.widthProperty().get();
        double height = context.heightProperty().get();
        Spots.Spot to = Spots.next(context.random(), width, height, extent(), from, menu());
        path = new FlightPath(from, to, width, height, side * 0.45, context.random().nextBoolean());
        mascot.stopAnimations();
        mascot.lookAtCentre();
        setHideout(null);
        restDrawing();
        mascot.setEmotion(Emotion.AWAKE); // arms up
        takeGhostPicture();
        setTarget(new Hideouts.Box(0, 0, side, side));
        moveTo(to);
        glidePlayed = -1;
        fly(0);
        flight.playFromStart();
    }

    /** The trail: pictures of BlooBloop as he takes off, drawn behind him along the path. */
    private void takeGhostPicture() {
        SnapshotParameters parameters = new SnapshotParameters();
        parameters.setFill(Color.TRANSPARENT);
        javafx.scene.image.WritableImage picture = mascot.snapshot(parameters, null);
        Bounds bounds = mascot.getBoundsInParent();
        ghostDx = bounds.getMinX();
        ghostDy = bounds.getMinY();
        for (ImageView ghost : ghosts) {
            ghost.setImage(picture);
        }
    }

    private void fly(double t) {
        if (path == null || cycle.phase() != CatchCycle.Phase.FLYING) {
            return;
        }
        Spots.Spot at = path.at(t);
        holder.setTranslateX(at.x() - place.x());
        holder.setTranslateY(at.y() - place.y());
        if (t > 0) {
            mascot.setRotate(path.tilt(t));
            // Squashed and stretched in the turns; grows on arrival (back-out), the landing brings him back.
            double turn = path.turn(t);
            double grow = t > 0.8 ? 1 + 0.3 * Easing.backOut((t - 0.8) / 0.2) : 1;
            mascot.setScaleX((1 + 0.3 * turn) * grow);
            mascot.setScaleY((1 - 0.24 * turn) * grow);
        }
        for (int i = 0; i < GHOSTS; i++) {
            double lagged = t - (i + 1) * GHOST_LAG;
            ImageView ghost = ghosts[i];
            boolean shown = t > 0 && lagged > 0 && t < 1;
            ghost.setVisible(shown);
            if (shown) {
                Spots.Spot behind = path.at(lagged);
                ghost.setLayoutX(behind.x() - side / 2 + ghostDx);
                ghost.setLayoutY(behind.y() - side / 2 + ghostDy);
                ghost.setRotate(path.tilt(lagged));
                double fadeOut = 1 - Easing.smooth((t - 0.85) / 0.15);
                ghost.setOpacity(0.42 * (1 - 0.22 * i) * Math.min(1, t * 8) * fadeOut);
            }
        }
        int glide = FlightPath.glideStep(t);
        if (glide > glidePlayed && t > 0 && t < 1) {
            glidePlayed = glide;
            context.audio().note(FlightPath.GLIDE_PROGRAM, FlightPath.GLIDE_KEYS.get(glide));
        }
    }

    /** Landed: a big bounce with a wobble (from his arrival size), a puff of stars, then a crazy wriggle. */
    private void land() {
        holder.setTranslateX(0);
        holder.setTranslateY(0);
        for (ImageView ghost : ghosts) {
            ghost.setVisible(false);
            ghost.setImage(null);
        }
        mascot.setRotate(0);
        context.audio().play("sounds/boing.mp3");
        mascot.setEmotion(Moods.TICKLED);
        dust.setLayoutX(place.x());
        dust.setLayoutY(place.y() + side * 0.42);
        dust.setVisible(true);
        dustBurst.playFromStart();
        landing.playFromStart();
    }

    private void landingFrame(double t) {
        if (cycle.phase() != CatchCycle.Phase.FLYING) {
            return;
        }
        // Drops from a little above with a bounce-out, the arrival size settling with an elastic wobble.
        double size = 1 + 0.3 * (1 - Easing.elasticOut(t));
        double squash = 0.14 * Easing.damped(t * LANDING.toSeconds(), 4, 3, LANDING.toSeconds());
        mascot.setScaleX(size * (1 + squash));
        mascot.setScaleY(size * (1 - squash));
        mascot.setTranslateY(-side * 0.25 * (1 - Easing.bounceOut(t)));
    }

    private void dustFrame(double t) {
        double spread = Easing.easeOutQuint(t);
        for (int i = 0; i < STARS; i++) {
            javafx.scene.Node star = dust.getChildren().get(i);
            double angle = Math.toRadians(-170 + 160.0 * i / (STARS - 1));
            star.setTranslateX(Math.cos(angle) * side * 0.5 * spread);
            star.setTranslateY(Math.sin(angle) * side * 0.3 * spread);
            star.setScaleX(0.5 + 0.6 * spread);
            star.setScaleY(0.5 + 0.6 * spread);
            star.setRotate(90 * spread * (i % 2 == 0 ? 1 : -1));
            star.setOpacity(1 - t * t);
        }
    }

    /** The crazy wriggle: strong sway, squash, little hops, waving arms, laughing; still not catchable. */
    private void startFrisk() {
        mascot.play(MascotAnimation.WAVE);
        frisk.playFromStart();
    }

    private void friskFrame(double t) {
        if (cycle.phase() != CatchCycle.Phase.FLYING) {
            return;
        }
        double seconds = t * FRISK.toSeconds();
        double duration = FRISK.toSeconds();
        mascot.setRotate(18 * Easing.damped(seconds, 2.5, 0.5, duration));
        mascot.setTranslateY(-side * 0.12 * Math.abs(Easing.damped(seconds + 0.1, 2.5, 0.4, duration + 0.1)));
        double squash = 0.18 * Easing.damped(seconds, 5, 0.6, duration);
        mascot.setScaleX(1 + squash);
        mascot.setScaleY(1 - squash);
    }

    private void endFrisk() {
        restDrawing();
        mascot.stopAnimations();
        mood = Moods.next(context.random(), mood);
        mascot.setEmotion(mood);
        ready();
    }

    // ------------------------------------------------------------------------------------------------ leaving

    /** Caught: a little swell (back-in), then a quick "pop" and a "plop". */
    private void leave() {
        cycle.leave();
        setPhase();
        context.audio().play("sounds/plop.wav");
        List<KeyFrame> frames = new ArrayList<>();
        frames.add(new KeyFrame(Duration.ZERO, new KeyValue(holder.opacityProperty(), 1)));
        if (reducedMotion) {
            frames.add(new KeyFrame(Duration.millis(300), new KeyValue(holder.opacityProperty(), 0, curves.smooth())));
        } else {
            double swell = 1.2;
            frames.add(new KeyFrame(Duration.ZERO, new KeyValue(mascot.scaleXProperty(), 1),
                new KeyValue(mascot.scaleYProperty(), 1)));
            frames.add(new KeyFrame(Duration.millis(150), new KeyValue(mascot.scaleXProperty(), swell,
                curves.outCubic()), new KeyValue(mascot.scaleYProperty(), swell, curves.outCubic())));
            frames.add(new KeyFrame(Duration.millis(220), new KeyValue(holder.opacityProperty(), 1)));
            frames.add(new KeyFrame(Duration.millis(300), new KeyValue(mascot.scaleXProperty(), 0, curves.backIn()),
                new KeyValue(mascot.scaleYProperty(), 0, curves.backIn()),
                new KeyValue(holder.opacityProperty(), 0, curves.outCubic())));
        }
        vanish.getKeyFrames().setAll(frames);
        vanish.playFromStart();
    }

    /** Vanished: he moves far away (sometimes to a hiding place) and changes his face, then reappears. */
    private void hidden() {
        cycle.hide();
        setPhase();
        mascot.stopAnimations();
        mascot.lookAtCentre();
        holder.setOpacity(0);
        double width = context.widthProperty().get();
        double height = context.heightProperty().get();
        boolean flightDue = cycle.flightDue();
        if (!flightDue && Hideouts.chooses(context.random(), hideout != null)) {
            Hideouts.Hideout next = Hideouts.next(context.random(), width, height, side, menu(), place);
            setHideout(next);
            moveTo(next.centre());
            Hideouts.Box visible = next.visible();
            double left = next.centre().x() - side / 2;
            double top = next.centre().y() - side / 2;
            setTarget(new Hideouts.Box(visible.x() - left, visible.y() - top, visible.width(), visible.height()));
            mood = mood == Emotion.MISCHIEVOUS ? Moods.next(context.random(), mood) : Emotion.MISCHIEVOUS;
        } else {
            setHideout(null);
            setTarget(new Hideouts.Box(0, 0, side, side));
            moveTo(Spots.next(context.random(), width, height, extent(), place, menu()));
            // A flight due with reduced motion: a normal (faded) reappearance, amazed.
            boolean amazed = flightDue && mood != Emotion.AMAZED;
            mood = amazed ? Emotion.AMAZED : Moods.next(context.random(), mood);
        }
        // At rest (full size, leaning if hiding) before the next appearance: the target is already where he will be.
        restDrawing();
        mascot.setEmotion(mood);
        step.setDuration(Duration.millis(MIN_HIDDEN_MILLIS
            + context.random().nextInt(MAX_HIDDEN_MILLIS - MIN_HIDDEN_MILLIS + 1)));
        step.setOnFinished(event -> appear());
        step.playFromStart();
    }

    /**
     * Enters or leaves a hiding place: there the backdrop is a busy edge, so the engine gets that colour (for the
     * outline) and the static halo is on; elsewhere the sky and the profile's halo.
     */
    private void setHideout(Hideouts.Hideout value) {
        hideout = value;
        if (value == null) {
            holder.getProperties().remove(HIDEOUT_KEY);
            mascot.setBackdrop(Scenery.backdrop(context));
            mascot.setHalo(profileHalo);
        } else {
            holder.getProperties().put(HIDEOUT_KEY, value.kind());
            mascot.setBackdrop(Scenery.backdrop(context, value.kind()));
            mascot.setHalo(true);
        }
    }

    /** The gaze target (and the gauge around it): a part of the box, in the coordinates of the holder. */
    private void setTarget(Hideouts.Box box) {
        target.setX(box.x());
        target.setY(box.y());
        target.setWidth(box.width());
        target.setHeight(box.height());
        double radius = GAUGE_RADIUS * Math.max(box.width(), box.height());
        gauge.setCenterX(box.x() + box.width() / 2);
        gauge.setCenterY(box.y() + box.height() / 2);
        gauge.setRadiusX(radius);
        gauge.setRadiusY(radius);
    }

    private void moveTo(Spots.Spot spot) {
        place = spot;
        holder.setLayoutX(spot.x() - side / 2);
        holder.setLayoutY(spot.y() - side / 2);
        if (target.getWidth() == 0) {
            setTarget(new Hideouts.Box(0, 0, side, side));
        }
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
