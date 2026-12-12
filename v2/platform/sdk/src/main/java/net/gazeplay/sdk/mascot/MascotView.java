package net.gazeplay.sdk.mascot;

import javafx.animation.Animation;
import javafx.animation.AnimationTimer;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.beans.InvalidationListener;
import javafx.beans.Observable;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.value.WritableValue;
import javafx.geometry.Point2D;
import javafx.scene.AccessibleRole;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Shape;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Scale;
import javafx.scene.transform.Translate;
import javafx.util.Duration;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazeInteractions;
import net.gazeplay.sdk.GazeRegistration;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.SplittableRandom;

/**
 * BlooBloop, the GazePlay mascot, as a JavaFX node: native shapes built from the SVG files of the kit
 * ({@link MascotLibrary}), in a square box of {@link #sizeProperty() size} pixels.
 * <p>
 * Three independent axes:
 * <ul>
 *   <li>{@link #setEmotion(Emotion) emotion}: replaces the face layers (eyes, pupils, brows, mouth) and the default
 *       arm pose, cross-faded in {@value #EMOTION_FADE_MILLIS} ms; a running animation goes on;</li>
 *   <li>{@link #play(MascotAnimation) animations}: transformations of persistent groups (whole body, each arm,
 *       each eye), never a replacement of shapes; an interrupted animation puts its groups back at rest;</li>
 *   <li>{@link #setPalette(MascotPalette) palette}: paints bound to the semantic roles of the shapes, so that a new
 *       body colour never changes the eyes or the tongue. The outline is dark, or light when the body is too dark
 *       for it ({@link MascotContrast#outline}, with the {@link #backdropProperty() backdrop} when known).</li>
 * </ul>
 * <p>
 * Behaviour for players with motor and visual impairments: nothing moves unless asked ({@link #play}, the optional
 * {@link #setAutoBlink(boolean) blinks}); nothing flashes; no sound; {@link #setReducedMotion(boolean) reduced
 * motion} keeps the mascot still. The mascot is decorative by default: transparent to the mouse, never a gaze
 * target, never focused. {@link #bindGaze} makes it interactive through the gaze engine of the platform: its gaze
 * area is a fixed square that animations never move.
 * <p>
 * JavaFX thread only. In a game, create it with {@link #forGame(GameContext, double)}: it is disposed with the
 * game's scope; elsewhere call {@link #dispose()}.
 */
public final class MascotView extends Region {

    /** Default side of the box, in pixels. */
    public static final double DEFAULT_SIZE = 200;
    /** Speech bubble: near-black text on a warm white (contrast about 17:1, WCAG AAA), dark border. */
    static final String BUBBLE_FILL = "#FFFDF5";
    static final String BUBBLE_TEXT = "#1A1A1A";
    static final String BUBBLE_LINE = "#302018";
    /** Font size of the bubble at {@link #DEFAULT_SIZE}; it follows the size, within 20..40 px. */
    public static final double BUBBLE_FONT_SIZE = 24;
    /** Duration of the cross-fade between two emotions. */
    public static final int EMOTION_FADE_MILLIS = 300;
    /** Outline scale of the high-contrast mode. */
    public static final double HIGH_CONTRAST_OUTLINE = EyeGeometry.MAX_OUTLINE_SCALE;

    private static final double VIEW = EmotionModel.VIEW_SIZE;
    /** Middle of the face, and bottom of the feet: pivot of squash and breathing. */
    private static final double FACE_X = VIEW / 2;
    private static final double GROUND_Y = 234;
    private static final double SHOULDER_LEFT_X = 54;
    private static final double SHOULDER_RIGHT_X = 202;
    private static final double SHOULDER_Y = 154;
    /** Directions of the arms at rest (degrees, y downwards), from the shoulder to the hand. */
    private static final double LEFT_ARM_REST = -159;
    private static final double RIGHT_ARM_REST = -21;
    /** Time constant of the pupils following a target. */
    private static final double PUPIL_TIME_CONSTANT_SECONDS = 0.08;
    private static final double PUPIL_PRECISION = 0.05;

    private final DoubleProperty size = new SimpleDoubleProperty(this, "size", DEFAULT_SIZE);
    private final ReadOnlyObjectWrapper<Emotion> emotion = new ReadOnlyObjectWrapper<>(this, "emotion",
        Emotion.NEUTRAL);
    private final ObjectProperty<MascotPalette> palette = new SimpleObjectProperty<>(this, "palette",
        MascotPalette.DEFAULT);
    private final ObjectProperty<Color> backdrop = new SimpleObjectProperty<>(this, "backdrop");
    private final BooleanProperty halo = new SimpleBooleanProperty(this, "halo");
    private final BooleanProperty highContrast = new SimpleBooleanProperty(this, "highContrast");
    private final BooleanProperty reducedMotion = new SimpleBooleanProperty(this, "reducedMotion");
    private final ReadOnlyBooleanWrapper interactive = new ReadOnlyBooleanWrapper(this, "interactive");
    private final ReadOnlyObjectWrapper<Color> outline = new ReadOnlyObjectWrapper<>(this, "outline");
    private final Map<PaintRole, ObjectProperty<Paint>> paints = new EnumMap<>(PaintRole.class);
    private final DoubleProperty outlineScale = new SimpleDoubleProperty(1);

    private final Scale rigScale = new Scale(1, 1, 0, 0);
    private final Group rig = new Group();
    private final Group figure = new Group();
    /**
     * Holds the figure, never the gaze area: the clip of {@link MascotAnimation#PEEK} is set here, so that it never
     * cuts the gaze area of an interactive mascot (a gaze on its bottom band would leave it).
     */
    private final Group clipped = new Group();
    private final Translate shift = new Translate();
    private final Scale squash = new Scale(1, 1, FACE_X, GROUND_Y);
    private final Scale breath = new Scale(1, 1, FACE_X, GROUND_Y);
    private final Group armLeft = new Group();
    private final Group armRight = new Group();
    private final Rotate armLeftTurn = new Rotate(0, SHOULDER_LEFT_X, SHOULDER_Y);
    private final Rotate armRightTurn = new Rotate(0, SHOULDER_RIGHT_X, SHOULDER_Y);
    private final Group eyeLeft = new Group();
    private final Group eyeRight = new Group();
    private final Scale lidLeft;
    private final Scale lidRight;
    private final Group brows = new Group();
    private final Group mouth = new Group();
    /** Gaze area of an interactive mascot: the fixed box, never moved by an animation. */
    private final Rectangle gazeArea = new Rectangle(0, 0, VIEW, VIEW);
    private final Rectangle peekClip = new Rectangle(-VIEW, -VIEW, 3 * VIEW, VIEW + 242);
    private final List<Shape> rigShapes = new ArrayList<>();
    /** Mouth of the babble ({@link #say}): the round open mouth, shown in turn with the mouth of the emotion. */
    private final Group talkMouth = new Group();
    private final javafx.scene.control.Label bubbleText = new javafx.scene.control.Label();
    private final javafx.scene.layout.StackPane bubble = new javafx.scene.layout.StackPane(bubbleText);
    private final javafx.scene.shape.Polygon bubbleTail = new javafx.scene.shape.Polygon();
    /** The speech bubble and its tail: decorative, outside the box, never a target. */
    private final Group speechBubble = new Group(bubbleTail, bubble);
    private final Timeline speech = new Timeline();
    private Runnable speechThen;
    /**
     * Static halo: a blurred silhouette (feet and body) behind the figure, rendered once and
     * cached as a bitmap that follows the hops of the body (an effect on the animated figure itself would be
     * rendered again at every frame: about 4 times slower with 20 mascots in software rendering).
     */
    private final Group haloGroup = new Group();

    private Face face;
    private Face leaving;
    private final Timeline fade = new Timeline();
    private final Channel bodyChannel;
    private final Channel armsChannel;
    private final Channel eyesChannel;
    private final Channel breathChannel;
    private final PauseTransition blinkPause = new PauseTransition();
    private final SplittableRandom random = new SplittableRandom();
    private boolean autoBlink;
    /** Where the pupils look, in the coordinates of the figure (SVG units), or null: at rest. */
    private Point2D lookTarget;
    private final AnimationTimer pupilMotor = new AnimationTimer() {
        @Override
        public void handle(long now) {
            movePupils(now);
        }
    };
    private boolean motorRunning;
    private long motorLast = -1;
    private final InvalidationListener paintsListener = this::onPaintsChanged;
    private final InvalidationListener sizeListener = observable -> applySize();
    private final InvalidationListener motionListener = observable -> onReducedMotion();
    private boolean disposed;
    /** Turned off by the profile ({@code MASCOT_ENABLED=false}) as a companion: never a gaze target. */
    private boolean turnedOff;

    /** A neutral mascot of {@link #DEFAULT_SIZE} with the kit palette (Mango). */
    public MascotView() {
        EmotionModel neutral = MascotLibrary.model(Emotion.NEUTRAL);
        EyeGeometry leftEye = neutral.left().geometry().orElseThrow();
        EyeGeometry rightEye = neutral.right().geometry().orElseThrow();
        lidLeft = new Scale(1, 1, leftEye.eyeX(), leftEye.eyeY());
        lidRight = new Scale(1, 1, rightEye.eyeX(), rightEye.eyeY());
        for (PaintRole role : PaintRole.values()) {
            paints.put(role, new SimpleObjectProperty<>(this, role.svgName()));
        }
        bodyChannel = new Channel(() -> {
            shift.setX(0);
            shift.setY(0);
            squash.setX(1);
            squash.setY(1);
            clipped.setClip(null);
        });
        armsChannel = new Channel(() -> {
            armLeftTurn.setAngle(0);
            armRightTurn.setAngle(0);
        });
        eyesChannel = new Channel(() -> {
            lidLeft.setY(1);
            lidRight.setY(1);
        });
        breathChannel = new Channel(() -> breath.setY(1));

        // Feet and body only: the arms move (wave, point, raised arms of some emotions), a static halo would not.
        for (List<SvgShape> part : List.of(neutral.feet(), neutral.body())) {
            for (SvgShape definition : part) {
                Shape shape = definition.toNode();
                shape.setId(null);
                shape.setStrokeWidth(18);
                shape.setStrokeLineJoin(javafx.scene.shape.StrokeLineJoin.ROUND);
                haloGroup.getChildren().add(shape);
            }
        }
        haloGroup.setEffect(new javafx.scene.effect.GaussianBlur(14));
        haloGroup.setCache(true);
        haloGroup.setCacheHint(javafx.scene.CacheHint.SPEED);
        haloGroup.setMouseTransparent(true);
        haloGroup.setVisible(false);
        Group feet = new Group(shapes(neutral.feet(), rigShapes));
        Group body = new Group(shapes(neutral.body(), rigShapes));
        armLeft.getTransforms().add(armLeftTurn);
        armRight.getTransforms().add(armRightTurn);
        eyeLeft.getTransforms().add(lidLeft);
        eyeRight.getTransforms().add(lidRight);
        figure.getTransforms().addAll(shift, squash, breath);
        figure.getChildren().addAll(haloGroup, feet, armLeft, armRight, body, eyeLeft, eyeRight, brows, mouth);
        rig.getTransforms().add(rigScale);
        // Only the gaze area takes the pointer: the hair goes past the box during a hop and must never hide a
        // target next to the mascot.
        figure.setMouseTransparent(true);
        clipped.getChildren().add(figure);
        rig.getChildren().add(clipped);
        gazeArea.setFill(Color.TRANSPARENT);
        gazeArea.getStyleClass().add("mascot-gaze-area");
        getChildren().add(rig);
        talkMouth.getChildren().addAll(shapes(MascotLibrary.model(Emotion.SURPRISED).mouth(), rigShapes));
        talkMouth.setVisible(false);
        mouth.getChildren().add(talkMouth);
        bubble.setStyle("-fx-background-color: " + BUBBLE_FILL + "; -fx-background-radius: 18; -fx-border-color: "
            + BUBBLE_LINE + "; -fx-border-width: 3; -fx-border-radius: 18; -fx-padding: 10 18 10 18;");
        bubble.getStyleClass().add("mascot-bubble");
        bubbleText.setWrapText(true);
        bubbleText.getStyleClass().add("mascot-bubble-text");
        bubbleTail.setFill(Color.web(BUBBLE_FILL));
        bubbleTail.setStroke(Color.web(BUBBLE_LINE));
        bubbleTail.setStrokeWidth(3);
        bubbleTail.setStrokeLineJoin(javafx.scene.shape.StrokeLineJoin.ROUND);
        speechBubble.setManaged(false);
        speechBubble.setVisible(false);
        speechBubble.setMouseTransparent(true);
        speechBubble.setId("mascot-speech-bubble");
        getChildren().add(speechBubble);
        speech.setOnFinished(event -> stopSpeech(true));
        getStyleClass().add("mascot");
        setMinSize(USE_PREF_SIZE, USE_PREF_SIZE);
        setMaxSize(USE_PREF_SIZE, USE_PREF_SIZE);
        setPickOnBounds(false);
        setMouseTransparent(true);
        setFocusTraversable(false);
        setAccessibleRole(AccessibleRole.IMAGE_VIEW);

        face = new Face(neutral);
        face.attach();
        face.setOpacity(1);
        palette.addListener(paintsListener);
        backdrop.addListener(paintsListener);
        highContrast.addListener(paintsListener);
        halo.addListener(paintsListener);
        size.addListener(sizeListener);
        reducedMotion.addListener(motionListener);
        blinkPause.setOnFinished(event -> autoBlinkNow());
        onPaintsChanged(palette);
        applySize();
        updateAccessibleText();
    }

    /**
     * A {@link MascotRole#COMPANION} for a game, with the preferences of the player's profile
     * ({@code ctx.settings().mascot()}): colour, halo, outline, reduced motion, and a size of {@code baseSize} pixels
     * times the size preference. Hidden (and not managed) when the profile turned the mascot off; {@link #bindGaze}
     * then registers nothing. Disposed when the game ends.
     */
    public static MascotView forGame(GameContext ctx, double baseSize) {
        return forGame(ctx, baseSize, MascotRole.COMPANION);
    }

    /**
     * A mascot for a game in {@code role}. {@link MascotRole#GAME_TARGET}: BlooBloop is the gameplay itself (the
     * player must look at it), so it is shown even when the profile turned the mascot off ({@code MASCOT_ENABLED}),
     * with the other preferences of the profile. Disposed when the game ends.
     */
    public static MascotView forGame(GameContext ctx, double baseSize, MascotRole role) {
        MascotView view = new MascotView();
        view.apply(ctx.settings().mascot(), baseSize, role);
        ctx.scope().onClose(view::dispose);
        return view;
    }

    /**
     * Applies the preferences of a profile to a {@link MascotRole#COMPANION}; the size is {@code baseSize} times
     * {@link MascotPreferences#sizePercent()}. Never during a fixation on an interactive mascot: a new size moves
     * the edges of its gaze area.
     */
    public void apply(MascotPreferences preferences, double baseSize) {
        apply(preferences, baseSize, MascotRole.COMPANION);
    }

    /**
     * Applies the preferences of a profile for {@code role}: a companion turned off by the profile is hidden, not
     * managed, and {@link #bindGaze} registers nothing for it; a game target is always shown. Never during a
     * fixation on an interactive mascot.
     */
    public void apply(MascotPreferences preferences, double baseSize, MascotRole role) {
        Objects.requireNonNull(role, "role");
        setPalette(preferences.palette());
        setSize(baseSize * preferences.sizePercent() / 100.0);
        setHalo(preferences.halo());
        setHighContrast(preferences.highContrast());
        setReducedMotion(preferences.reducedMotion());
        boolean shown = preferences.enabled() || role == MascotRole.GAME_TARGET;
        turnedOff = !shown;
        setVisible(shown);
        setManaged(shown);
    }

    /** Whether the profile turned this companion off ({@link #apply}): it is hidden and never a gaze target. */
    public boolean isTurnedOff() {
        return turnedOff;
    }

    // ----------------------------------------------------------------------------------------------- properties

    /**
     * Side of the square box, in pixels. Never change it (nor {@link #apply}) during a fixation on an interactive
     * mascot: the edges of its gaze area would move under the gaze.
     */
    public DoubleProperty sizeProperty() {
        return size;
    }

    public double getSize() {
        return size.get();
    }

    public void setSize(double value) {
        size.set(value);
    }

    public ReadOnlyObjectProperty<Emotion> emotionProperty() {
        return emotion.getReadOnlyProperty();
    }

    public Emotion getEmotion() {
        return emotion.get();
    }

    public ObjectProperty<MascotPalette> paletteProperty() {
        return palette;
    }

    public MascotPalette getPalette() {
        return palette.get();
    }

    public void setPalette(MascotPalette value) {
        palette.set(Objects.requireNonNull(value, "palette"));
    }

    /** The colour behind the mascot, if known: used to choose the outline and the halo. */
    public ObjectProperty<Color> backdropProperty() {
        return backdrop;
    }

    public void setBackdrop(Color value) {
        backdrop.set(value);
    }

    /** The outline in use (dark or light, chosen from the body and the backdrop). */
    public ReadOnlyObjectProperty<Color> outlineProperty() {
        return outline.getReadOnlyProperty();
    }

    /** Static halo around the mascot, separating it from the backdrop. */
    public BooleanProperty haloProperty() {
        return halo;
    }

    public void setHalo(boolean value) {
        halo.set(value);
    }

    /** Thicker outline ({@link #HIGH_CONTRAST_OUTLINE} times). */
    public BooleanProperty highContrastProperty() {
        return highContrast;
    }

    public void setHighContrast(boolean value) {
        highContrast.set(value);
    }

    /** No movement: animations leave the mascot still (their {@code then} runs at once), emotions change at once. */
    public BooleanProperty reducedMotionProperty() {
        return reducedMotion;
    }

    public boolean isReducedMotion() {
        return reducedMotion.get();
    }

    public void setReducedMotion(boolean value) {
        reducedMotion.set(value);
    }

    /** Whether the mascot receives the pointer and may be a gaze target ({@link #bindGaze}). */
    public ReadOnlyBooleanProperty interactiveProperty() {
        return interactive.getReadOnlyProperty();
    }

    /**
     * Decorative (false, the default: transparent to the mouse, never a target) or interactive (its fixed gaze
     * area takes the pointer). Gaze registrations are made by {@link #bindGaze}.
     */
    public void setInteractive(boolean value) {
        if (disposed || value == interactive.get()) {
            return;
        }
        interactive.set(value);
        setMouseTransparent(!value);
        if (value) {
            rig.getChildren().add(gazeArea);
        } else {
            rig.getChildren().remove(gazeArea);
        }
    }

    /** The gaze area of an interactive mascot (the fixed box): the node to register with the gaze engine. */
    public Node gazeArea() {
        return gazeArea;
    }

    // ----------------------------------------------------------------------------------------------- emotion

    /** Shows {@code value} with a soft cross-fade (at once with reduced motion); animations and colours are kept. */
    public void setEmotion(Emotion value) {
        setEmotion(value, !reducedMotion.get());
    }

    private void setEmotion(Emotion value, boolean animated) {
        Objects.requireNonNull(value, "emotion");
        if (disposed || value == face.model.emotion()) {
            return;
        }
        stopSpeech(true);
        finishFade();
        Face next = new Face(MascotLibrary.model(value));
        next.attach();
        next.placePupils(lookTarget);
        leaving = face;
        face = next;
        emotion.set(value);
        updateAccessibleText();
        if (!animated) {
            finishFade();
            return;
        }
        next.setOpacity(0);
        List<KeyValue> start = new ArrayList<>();
        List<KeyValue> end = new ArrayList<>();
        for (Node node : next.groups()) {
            start.add(new KeyValue(node.opacityProperty(), 0));
            end.add(new KeyValue(node.opacityProperty(), 1, Interpolator.EASE_BOTH));
        }
        for (Node node : leaving.groups()) {
            start.add(new KeyValue(node.opacityProperty(), 1));
            end.add(new KeyValue(node.opacityProperty(), 0, Interpolator.EASE_BOTH));
        }
        fade.getKeyFrames().setAll(new KeyFrame(Duration.ZERO, start.toArray(KeyValue[]::new)),
            new KeyFrame(Duration.millis(EMOTION_FADE_MILLIS), end.toArray(KeyValue[]::new)));
        fade.setOnFinished(event -> finishFade());
        fade.playFromStart();
    }

    /** Ends a cross-fade in progress: the new face fully shown, the old one removed. */
    private void finishFade() {
        fade.stop();
        if (leaving != null) {
            leaving.detach();
            leaving = null;
        }
        face.setOpacity(1);
    }

    // ----------------------------------------------------------------------------------------------- gaze

    /** The pupils look at ({@code sceneX}, {@code sceneY}), coordinates of the scene; open eyes only. */
    public void lookAt(double sceneX, double sceneY) {
        Point2D local = figure.sceneToLocal(sceneX, sceneY);
        lookAtLocal(local);
    }

    /** The pupils look at a point of the screen (gaze samples). */
    public void lookAtScreen(double screenX, double screenY) {
        lookAtLocal(figure.screenToLocal(screenX, screenY));
    }

    /** The pupils come back to rest (the pose of the emotion). Use it when there is no gaze: it is not an emotion. */
    public void lookAtCentre() {
        lookAtLocal(null);
    }

    /** Look target in the coordinates of the figure (SVG units), or null for rest. */
    void lookAtLocal(Point2D target) {
        if (disposed) {
            return;
        }
        lookTarget = target;
        if (!motorRunning) {
            motorRunning = true;
            motorLast = -1;
            pupilMotor.start();
        }
    }

    private void movePupils(long now) {
        double seconds = motorLast < 0 ? 1 / 60.0 : (now - motorLast) / 1e9;
        motorLast = now;
        double alpha = 1 - Math.exp(-seconds / PUPIL_TIME_CONSTANT_SECONDS);
        if (face.movePupils(lookTarget, alpha)) {
            pupilMotor.stop();
            motorRunning = false;
        }
    }

    /** Puts the pupils where they are going, the cross-fade at its end (tests, screenshots). */
    void settle() {
        finishFade();
        face.placePupils(lookTarget);
        pupilMotor.stop();
        motorRunning = false;
    }

    /** Current move of a pupil from its rest position, or empty for an eye without a movable pupil (tests). */
    Optional<Point2D> pupilOffset(boolean left) {
        Translate look = left ? face.lookLeft : face.lookRight;
        Optional<EyeGeometry> geometry = left ? face.model.left().geometry() : face.model.right().geometry();
        return geometry.map(g -> new Point2D(look.getX(), look.getY()));
    }

    /**
     * Makes the mascot interactive and registers its fixed gaze area (one {@code onGaze}, one {@code onDwell}):
     * hovering (gaze or pointer) makes the pupils look at the point, leaving brings them back; a complete fixation
     * of {@code spec} runs {@code onActivate}. The gaze area is never moved nor cut by an animation ({@code PEEK}
     * included), and only it takes the pointer. Do not resize the mascot during a fixation.
     * <p>
     * Closing the returned registration removes both and makes the mascot decorative again (transparent to the
     * mouse, eyes back to rest); in a game, the registrations are also removed when it ends.
     * <p>
     * A companion turned off by the profile ({@link #isTurnedOff()}, {@code MASCOT_ENABLED=false}) registers
     * nothing: hidden, it must not be a target (the eye tracker would see it, the mouse would not). A game whose
     * target IS the mascot creates it with {@link #forGame(GameContext, double, MascotRole)} and
     * {@link MascotRole#GAME_TARGET}, or offers another target.
     */
    public GazeRegistration bindGaze(GazeInteractions gaze, DwellSpec spec, Runnable onActivate) {
        Objects.requireNonNull(onActivate, "onActivate");
        if (disposed || turnedOff) {
            return () -> { };
        }
        setInteractive(true);
        GazeRegistration hover = gaze.onGaze(gazeArea, (type, x, y) -> {
            if (type == GazeEventType.EXITED) {
                lookAtCentre();
            } else {
                lookAtLocal(figure.sceneToLocal(gazeArea.localToScene(x, y)));
            }
        });
        DwellRegistration dwell = gaze.onDwell(gazeArea, spec, onActivate);
        boolean[] closed = {false};
        return () -> {
            if (closed[0]) {
                return;
            }
            closed[0] = true;
            hover.close();
            dwell.close();
            setInteractive(false);
            lookAtCentre();
        };
    }

    // ----------------------------------------------------------------------------------------------- speech

    /**
     * BlooBloop says {@code text}: a speech bubble above it, or beside it when there is no room above (never over its
     * eyes), and for each syllable a soft high note on {@code audio} ({@link MascotSpeech}: no voice, a musical babble
     * rising then falling, about 7 syllables per second) while its mouth opens in rhythm (the emotion does not
     * change). The bubble stays {@value MascotSpeech#READING_MILLIS} ms after the last syllable to be read, then
     * {@code then} runs.
     * <p>
     * {@code audio} null: the bubble only (pass null when the effects volume is 0). Reduced motion: bubble and notes,
     * the mouth stays still. Another {@code say}, a new emotion or {@link #stopSpeaking()} ends it at once (its
     * {@code then} runs); {@link #dispose()} too (without {@code then}). The bubble is decorative: transparent to the
     * mouse, never a gaze target.
     */
    public void say(String text, net.gazeplay.sdk.Audio audio, Runnable then) {
        Objects.requireNonNull(text, "text");
        if (disposed) {
            return;
        }
        stopSpeech(true);
        bubbleText.setText(text);
        speechBubble.setVisible(true);
        placeBubble();
        int[] keys = MascotSpeech.melody(MascotSpeech.syllables(text));
        List<KeyFrame> frames = new ArrayList<>();
        for (int i = 0; i < keys.length; i++) {
            int key = keys[i];
            double start = (double) i * MascotSpeech.SYLLABLE_MILLIS;
            frames.add(new KeyFrame(Duration.millis(start), event -> {
                if (audio != null) {
                    audio.note(MascotSpeech.PROGRAM, key);
                }
                openMouth(true);
            }));
            frames.add(new KeyFrame(Duration.millis(start + MascotSpeech.SYLLABLE_MILLIS * 0.55),
                event -> openMouth(false)));
        }
        frames.add(new KeyFrame(Duration.millis((double) keys.length * MascotSpeech.SYLLABLE_MILLIS
            + MascotSpeech.READING_MILLIS)));
        speech.getKeyFrames().setAll(frames);
        speechThen = then;
        speech.playFromStart();
    }

    /**
     * Greets the player at the start of a game when the profile asked for it ({@link MascotPreferences#greeting()}):
     * "Hello Alex!" with the {@code MASCOT_GREETING_NAME} of the profile, else its {@code USER_NAME}, else
     * "Hello!" ({@code mascot.greeting} texts in the player's language). Silent at effects volume 0. Otherwise (or for
     * a companion turned off by the profile) {@code then} runs at once.
     *
     * @return whether BlooBloop greets
     */
    public boolean greet(GameContext ctx, Runnable then) {
        MascotPreferences preferences = ctx.settings().mascot();
        if (disposed || turnedOff || !preferences.greeting()) {
            if (then != null) {
                then.run();
            }
            return false;
        }
        String name = preferences.nameToGreet(ctx.settings().userName());
        say(greeting(ctx.translations(), name), ctx.settings().effectsVolume() > 0 ? ctx.audio() : null, then);
        return true;
    }

    /** "Hello {name}!", or "Hello!" without a name, in the language of {@code texts}. */
    public static String greeting(net.gazeplay.sdk.Translations texts, String name) {
        return name == null || name.isBlank() ? texts.text("mascot.greeting.noName")
            : texts.text("mascot.greeting", name.strip());
    }

    /** Ends what BlooBloop says: bubble removed, mouth of the emotion back, its {@code then} runs. */
    public void stopSpeaking() {
        stopSpeech(true);
    }

    /** Whether the speech bubble is shown. */
    public boolean isSpeaking() {
        return speechBubble.isVisible();
    }

    /** The speech bubble (tests, screenshots). */
    Node speechBubble() {
        return speechBubble;
    }

    /** Whether the babble's open mouth is shown (tests). */
    boolean mouthOpen() {
        return talkMouth.isVisible();
    }

    private void stopSpeech(boolean runThen) {
        boolean speaking = speechBubble.isVisible() || speech.getStatus() != Animation.Status.STOPPED;
        speech.stop();
        openMouth(false);
        speechBubble.setVisible(false);
        Runnable after = speechThen;
        speechThen = null;
        if (speaking && runThen && after != null) {
            after.run();
        }
    }

    private void openMouth(boolean open) {
        boolean shown = open && !reducedMotion.get() && !disposed;
        talkMouth.setVisible(shown);
        face.mouthGroup.setVisible(!shown);
    }

    /**
     * Above the mascot when its parent has room there, else beside it at mouth height (right, else left): never over
     * the face. The tail points towards the mouth.
     */
    private void placeBubble() {
        double side = Math.max(1, size.get());
        double font = Math.clamp(BUBBLE_FONT_SIZE * side / DEFAULT_SIZE, 20, 40);
        bubbleText.setStyle("-fx-text-fill: " + BUBBLE_TEXT + "; -fx-font-size: " + font + "px;");
        bubble.setMaxWidth(Math.max(260, 1.6 * side));
        bubble.applyCss();
        bubble.autosize();
        double width = bubble.getWidth();
        double height = bubble.getHeight();
        double gap = 18;
        double mouthX = side / 2;
        double mouthY = side * 0.7;
        javafx.geometry.Bounds box = localToParent(new javafx.geometry.BoundingBox(0, 0, side, side));
        double roomAbove = Double.MAX_VALUE;
        double roomRight = Double.MAX_VALUE;
        if (getParent() instanceof Region region) {
            roomAbove = box.getMinY();
            roomRight = region.getWidth() - box.getMaxX();
        }
        double x;
        double y;
        if (roomAbove >= height + gap) {
            x = mouthX - width / 2;
            y = -height - gap;
            bubbleTail.getPoints().setAll(mouthX - 14, y + height - 2, mouthX + 14, y + height - 2, mouthX, -2.0);
        } else if (roomRight >= width + gap) {
            x = side + gap;
            y = mouthY - height / 2;
            bubbleTail.getPoints().setAll(x + 2, mouthY - 12, x + 2, mouthY + 12, side * 0.86, mouthY);
        } else {
            x = -width - gap;
            y = mouthY - height / 2;
            bubbleTail.getPoints().setAll(x + width - 2, mouthY - 12, x + width - 2, mouthY + 12, side * 0.14, mouthY);
        }
        bubble.relocate(x, y);
    }

    // ----------------------------------------------------------------------------------------------- animations

    /** Plays {@code animation} (see {@link MascotAnimation}). With reduced motion, nothing moves. */
    public void play(MascotAnimation animation) {
        play(animation, null);
    }

    /**
     * Plays {@code animation}, then runs {@code then} (if not null) once it ends or is interrupted by another
     * animation of the same group, by {@link #stopAnimations()} or by reduced motion; never after {@link #dispose()}.
     * With reduced motion, nothing moves and {@code then} runs at once. Animations of different groups (body,
     * arms, eyes, breathing) combine.
     */
    public void play(MascotAnimation animation, Runnable then) {
        Objects.requireNonNull(animation, "animation");
        if (disposed) {
            return;
        }
        if (reducedMotion.get()) {
            if (then != null) {
                then.run();
            }
            return;
        }
        switch (animation) {
            case IDLE -> breathChannel.play(then, Animation.INDEFINITE, true,
                at(0, breath.yProperty(), 1, Interpolator.LINEAR),
                at(1600, breath.yProperty(), 1.025, Interpolator.EASE_BOTH));
            case BLINK -> eyesChannel.play(then, 1, false,
                frame(0, value(lidLeft.yProperty(), 1, Interpolator.LINEAR), value(lidRight.yProperty(), 1,
                    Interpolator.LINEAR)),
                frame(90, value(lidLeft.yProperty(), 0.1, Interpolator.EASE_IN),
                    value(lidRight.yProperty(), 0.1, Interpolator.EASE_IN)),
                frame(180, value(lidLeft.yProperty(), 1, Interpolator.EASE_OUT),
                    value(lidRight.yProperty(), 1, Interpolator.EASE_OUT)));
            case WINK -> eyesChannel.play(then, 1, false,
                at(0, lidRight.yProperty(), 1, Interpolator.LINEAR),
                at(120, lidRight.yProperty(), 0.1, Interpolator.EASE_IN),
                at(380, lidRight.yProperty(), 0.1, Interpolator.LINEAR),
                at(500, lidRight.yProperty(), 1, Interpolator.EASE_OUT));
            case CELEBRATE -> bodyChannel.play(then, 1, false,
                frame(0, value(shift.yProperty(), 0, Interpolator.LINEAR), value(squash.yProperty(), 1,
                    Interpolator.LINEAR), value(squash.xProperty(), 1, Interpolator.LINEAR)),
                at(220, shift.yProperty(), -26, Interpolator.EASE_OUT),
                frame(420, value(shift.yProperty(), 0, Interpolator.EASE_IN), value(squash.yProperty(), 1,
                    Interpolator.LINEAR), value(squash.xProperty(), 1, Interpolator.LINEAR)),
                frame(470, value(squash.yProperty(), 0.95, Interpolator.EASE_OUT), value(squash.xProperty(), 1.04,
                    Interpolator.EASE_OUT)),
                frame(540, value(squash.yProperty(), 1, Interpolator.EASE_IN), value(squash.xProperty(), 1,
                    Interpolator.EASE_IN)),
                at(650, shift.yProperty(), -12, Interpolator.EASE_OUT),
                at(800, shift.yProperty(), 0, Interpolator.EASE_IN));
            case SQUASH_STRETCH -> bodyChannel.play(then, 1, false,
                frame(0, value(squash.xProperty(), 1, Interpolator.LINEAR), value(squash.yProperty(), 1,
                    Interpolator.LINEAR)),
                frame(150, value(squash.xProperty(), 1.08, Interpolator.EASE_OUT), value(squash.yProperty(), 0.92,
                    Interpolator.EASE_OUT)),
                frame(330, value(squash.xProperty(), 0.96, Interpolator.EASE_BOTH), value(squash.yProperty(), 1.05,
                    Interpolator.EASE_BOTH)),
                frame(500, value(squash.xProperty(), 1, Interpolator.EASE_IN), value(squash.yProperty(), 1,
                    Interpolator.EASE_IN)));
            case PEEK -> {
                bodyChannel.play(then, 1, false,
                    at(0, shift.yProperty(), 170, Interpolator.LINEAR),
                    at(700, shift.yProperty(), 0, Interpolator.EASE_OUT));
                clipped.setClip(peekClip);
            }
            case WAVE -> armsChannel.play(then, 1, false,
                at(0, armRightTurn.angleProperty(), 0, Interpolator.LINEAR),
                at(250, armRightTurn.angleProperty(), -40, Interpolator.EASE_BOTH),
                at(500, armRightTurn.angleProperty(), -15, Interpolator.EASE_BOTH),
                at(750, armRightTurn.angleProperty(), -40, Interpolator.EASE_BOTH),
                at(1000, armRightTurn.angleProperty(), -15, Interpolator.EASE_BOTH),
                at(1250, armRightTurn.angleProperty(), 0, Interpolator.EASE_BOTH));
            case POINT -> point(lookTarget, then);
        }
    }

    /** Points an arm and the eyes at ({@code sceneX}, {@code sceneY}), coordinates of the scene ({@link MascotAnimation#POINT}). */
    public void pointAt(double sceneX, double sceneY) {
        if (disposed || reducedMotion.get()) {
            if (!disposed) {
                lookAt(sceneX, sceneY);
            }
            return;
        }
        point(figure.sceneToLocal(sceneX, sceneY), null);
    }

    private void point(Point2D requested, Runnable then) {
        Point2D target = requested != null ? requested : new Point2D(VIEW, 40);
        boolean left = target.getX() < FACE_X;
        double shoulderX = left ? SHOULDER_LEFT_X : SHOULDER_RIGHT_X;
        double direction = Math.toDegrees(Math.atan2(target.getY() - SHOULDER_Y, target.getX() - shoulderX));
        double turn = normalise(direction - (left ? LEFT_ARM_REST : RIGHT_ARM_REST));
        turn = left ? Math.clamp(turn, -60, 100) : Math.clamp(turn, -100, 60);
        Rotate arm = left ? armLeftTurn : armRightTurn;
        lookAtLocal(target);
        armsChannel.play(then, 1, false,
            at(0, arm.angleProperty(), 0, Interpolator.LINEAR),
            at(300, arm.angleProperty(), turn, Interpolator.EASE_OUT),
            at(1500, arm.angleProperty(), turn, Interpolator.LINEAR),
            at(1800, arm.angleProperty(), 0, Interpolator.EASE_BOTH));
    }

    private static double normalise(double degrees) {
        double value = degrees % 360;
        if (value > 180) {
            value -= 360;
        } else if (value < -180) {
            value += 360;
        }
        return value;
    }

    /** Stops every animation (breathing included); each group is put back at rest. */
    public void stopAnimations() {
        bodyChannel.interrupt();
        armsChannel.interrupt();
        eyesChannel.interrupt();
        breathChannel.interrupt();
    }

    /**
     * An occasional natural blink (every 3.5 to 6.5 s, never with reduced motion or closed eyes), off by default:
     * the component never imposes a permanent movement.
     */
    public void setAutoBlink(boolean value) {
        autoBlink = value;
        if (value && !disposed) {
            scheduleBlink();
        } else {
            blinkPause.stop();
        }
    }

    public boolean isAutoBlink() {
        return autoBlink;
    }

    private void scheduleBlink() {
        blinkPause.setDuration(Duration.millis(3500 + random.nextInt(3000)));
        blinkPause.playFromStart();
    }

    private void autoBlinkNow() {
        if (disposed || !autoBlink) {
            return;
        }
        if (!reducedMotion.get() && eyesOpen() && !eyesChannel.running()) {
            play(MascotAnimation.BLINK);
        }
        scheduleBlink();
    }

    /** Whether at least one eye of the current emotion is open. */
    public boolean eyesOpen() {
        return face.model.left().open() || face.model.right().open();
    }

    /** Neutral state: animations stopped, pupils at rest, {@link Emotion#NEUTRAL} at once; colours and size kept. */
    public void reset() {
        if (disposed) {
            return;
        }
        stopAnimations();
        lookTarget = null;
        setEmotion(Emotion.NEUTRAL, false);
        settle();
    }

    /**
     * Releases everything: animations and timers stopped (no {@code then} runs), bindings and listeners removed,
     * nodes emptied. The view shows nothing afterwards and ignores every call. Idempotent.
     */
    public void dispose() {
        if (disposed) {
            return;
        }
        disposed = true;
        bodyChannel.cancel();
        armsChannel.cancel();
        eyesChannel.cancel();
        breathChannel.cancel();
        fade.stop();
        fade.setOnFinished(null);
        speechThen = null;
        speech.stop();
        speech.setOnFinished(null);
        speechBubble.setVisible(false);
        blinkPause.stop();
        blinkPause.setOnFinished(null);
        pupilMotor.stop();
        motorRunning = false;
        palette.removeListener(paintsListener);
        backdrop.removeListener(paintsListener);
        highContrast.removeListener(paintsListener);
        halo.removeListener(paintsListener);
        size.removeListener(sizeListener);
        reducedMotion.removeListener(motionListener);
        if (leaving != null) {
            leaving.detach();
            leaving = null;
        }
        face.detach();
        rigShapes.forEach(MascotView::unbind);
        rigShapes.clear();
        haloGroup.getChildren().clear();
        clipped.setClip(null);
        clipped.getChildren().clear();
        rig.getChildren().clear();
        getChildren().clear();
    }

    public boolean isDisposed() {
        return disposed;
    }

    /** Whether an animation ({@link #play}) is playing; emotion cross-fades and the pupils do not count. */
    public boolean isPlaying() {
        return bodyChannel.running() || armsChannel.running() || eyesChannel.running() || breathChannel.running();
    }

    /**
     * Animations, transitions and timers currently running (leak checks: 0 once everything has ended, always 0
     * after {@link #dispose()}).
     */
    public int activeAnimationCount() {
        int count = 0;
        for (Channel channel : List.of(bodyChannel, armsChannel, eyesChannel, breathChannel)) {
            count += channel.running() ? 1 : 0;
        }
        count += fade.getStatus() == Animation.Status.STOPPED ? 0 : 1;
        count += blinkPause.getStatus() == Animation.Status.STOPPED ? 0 : 1;
        count += motorRunning ? 1 : 0;
        count += speech.getStatus() == Animation.Status.STOPPED ? 0 : 1;
        return count;
    }

    /** Whether every animated group is at rest: no move, no scale, no turn, no clip (tests). */
    boolean atRest() {
        return shift.getX() == 0 && shift.getY() == 0 && squash.getX() == 1 && squash.getY() == 1
            && breath.getX() == 1 && breath.getY() == 1 && armLeftTurn.getAngle() == 0 && armRightTurn.getAngle() == 0
            && lidLeft.getY() == 1 && lidRight.getY() == 1 && clipped.getClip() == null;
    }

    /** Turn of the right arm, in degrees (tests). */
    double rightArmAngle() {
        return armRightTurn.getAngle();
    }

    /** Vertical move of the whole body, in SVG units (tests). */
    double bodyShiftY() {
        return shift.getY();
    }

    /** Every shape shown, with its definition (tests). */
    Map<Shape, SvgShape> shownShapes() {
        Map<Shape, SvgShape> shown = new java.util.LinkedHashMap<>();
        collect(figure, shown);
        return shown;
    }

    private static void collect(Node node, Map<Shape, SvgShape> shown) {
        if (node instanceof Shape shape && shape.getProperties().get(SvgShape.class) instanceof SvgShape definition) {
            shown.put(shape, definition);
        } else if (node instanceof javafx.scene.Parent parent) {
            parent.getChildrenUnmodifiable().forEach(child -> collect(child, shown));
        }
    }

    // ----------------------------------------------------------------------------------------------- internals

    private void onReducedMotion() {
        if (reducedMotion.get()) {
            openMouth(false);
            stopAnimations();
            finishFade();
        }
    }

    private void onPaintsChanged(Observable ignored) {
        MascotPalette colours = palette.get();
        for (PaintRole role : PaintRole.values()) {
            paints.get(role).set(colours.color(role));
        }
        Color chosen = MascotContrast.outline(colours.body(), colours.outline(), MascotPalette.LIGHT_OUTLINE,
            backdrop.get());
        outline.set(chosen);
        paints.get(PaintRole.OUTLINE).set(chosen);
        outlineScale.set(highContrast.get() ? HIGH_CONTRAST_OUTLINE : 1);
        Color haloColour = MascotContrast.halo(backdrop.get());
        for (Node node : haloGroup.getChildren()) {
            ((Shape) node).setFill(haloColour);
            ((Shape) node).setStroke(haloColour);
        }
        haloGroup.setVisible(halo.get());
    }

    private void applySize() {
        double side = Math.max(0, size.get());
        rigScale.setX(side / VIEW);
        rigScale.setY(side / VIEW);
        requestLayout();
    }

    private void updateAccessibleText() {
        setAccessibleText("BlooBloop " + emotion.get().name().toLowerCase(java.util.Locale.ROOT));
    }

    @Override
    protected double computePrefWidth(double height) {
        return size.get();
    }

    @Override
    protected double computePrefHeight(double width) {
        return size.get();
    }

    @Override
    protected void layoutChildren() {
        // The rig stays at the origin of the box: its scale gives the size.
    }

    /** Nodes of {@code definitions}, painted by role; each is added to {@code owned} (to unbind it later). */
    private Node[] shapes(List<SvgShape> definitions, List<Shape> owned) {
        Node[] nodes = new Node[definitions.size()];
        for (int i = 0; i < nodes.length; i++) {
            SvgShape definition = definitions.get(i);
            Shape shape = definition.toNode();
            if (definition.fillRole() != null) {
                shape.fillProperty().bind(paints.get(definition.fillRole()));
            }
            if (definition.strokeRole() != null) {
                shape.strokeProperty().bind(paints.get(definition.strokeRole()));
            }
            if (definition.strokeRole() == PaintRole.OUTLINE) {
                shape.strokeWidthProperty().bind(outlineScale.multiply(definition.strokeWidth()));
            }
            shape.getProperties().put(SvgShape.class, definition);
            owned.add(shape);
            nodes[i] = shape;
        }
        return nodes;
    }

    private static void unbind(Shape shape) {
        shape.fillProperty().unbind();
        shape.strokeProperty().unbind();
        shape.strokeWidthProperty().unbind();
    }

    private static KeyFrame at(double millis, WritableValue<Number> target, double value, Interpolator interpolator) {
        return new KeyFrame(Duration.millis(millis), new KeyValue(target, value, interpolator));
    }

    private static KeyFrame frame(double millis, KeyValue... values) {
        return new KeyFrame(Duration.millis(millis), values);
    }

    private static KeyValue value(WritableValue<Number> target, double value, Interpolator interpolator) {
        return new KeyValue(target, value, interpolator);
    }

    /**
     * The shapes of one emotion: one group per container (each arm, each eye with its pupils, brows, mouth), so
     * that the cross-fade and the transformations of the containers stay independent.
     */
    private final class Face {
        final EmotionModel model;
        final Group leftArm = new Group();
        final Group rightArm = new Group();
        final Group leftEye = new Group();
        final Group rightEye = new Group();
        final Group browGroup = new Group();
        final Group mouthGroup = new Group();
        final Group leftPupil = new Group();
        final Group rightPupil = new Group();
        final Translate lookLeft = new Translate();
        final Translate lookRight = new Translate();
        final List<Shape> owned = new ArrayList<>();

        Face(EmotionModel model) {
            this.model = model;
            leftArm.getChildren().addAll(shapes(model.left().arm(), owned));
            rightArm.getChildren().addAll(shapes(model.right().arm(), owned));
            leftEye.getChildren().addAll(shapes(model.left().eye(), owned));
            rightEye.getChildren().addAll(shapes(model.right().eye(), owned));
            leftPupil.getChildren().addAll(shapes(model.left().pupils(), owned));
            rightPupil.getChildren().addAll(shapes(model.right().pupils(), owned));
            leftPupil.getTransforms().add(lookLeft);
            rightPupil.getTransforms().add(lookRight);
            leftPupil.getStyleClass().add("mascot-pupil-left");
            rightPupil.getStyleClass().add("mascot-pupil-right");
            leftEye.getChildren().add(leftPupil);
            rightEye.getChildren().add(rightPupil);
            browGroup.getChildren().addAll(shapes(model.brows(), owned));
            mouthGroup.getChildren().addAll(shapes(model.mouth(), owned));
        }

        List<Node> groups() {
            return List.of(leftArm, rightArm, leftEye, rightEye, browGroup, mouthGroup);
        }

        void attach() {
            armLeft.getChildren().add(leftArm);
            armRight.getChildren().add(rightArm);
            eyeLeft.getChildren().add(leftEye);
            eyeRight.getChildren().add(rightEye);
            brows.getChildren().add(browGroup);
            mouth.getChildren().add(mouthGroup);
        }

        void detach() {
            armLeft.getChildren().remove(leftArm);
            armRight.getChildren().remove(rightArm);
            eyeLeft.getChildren().remove(leftEye);
            eyeRight.getChildren().remove(rightEye);
            brows.getChildren().remove(browGroup);
            mouth.getChildren().remove(mouthGroup);
            owned.forEach(MascotView::unbind);
        }

        void setOpacity(double value) {
            groups().forEach(node -> node.setOpacity(value));
        }

        /** Puts the pupils where they look at {@code target} at once. */
        void placePupils(Point2D target) {
            place(lookLeft, model.left().geometry(), target, 1);
            place(lookRight, model.right().geometry(), target, 1);
        }

        /** Moves the pupils a fraction {@code alpha} of the way; true once both have arrived. */
        boolean movePupils(Point2D target, double alpha) {
            boolean left = place(lookLeft, model.left().geometry(), target, alpha);
            boolean right = place(lookRight, model.right().geometry(), target, alpha);
            return left && right;
        }

        private boolean place(Translate look, Optional<EyeGeometry> geometry, Point2D target, double alpha) {
            if (geometry.isEmpty()) {
                return true;
            }
            EyeGeometry eye = geometry.get();
            Point2D goal = target == null ? Point2D.ZERO : eye.lookAt(FACE_X, target.getX(), target.getY());
            double x = look.getX() + (goal.getX() - look.getX()) * alpha;
            double y = look.getY() + (goal.getY() - look.getY()) * alpha;
            boolean arrived = Math.abs(goal.getX() - x) < PUPIL_PRECISION && Math.abs(goal.getY() - y) < PUPIL_PRECISION;
            if (arrived) {
                x = goal.getX();
                y = goal.getY();
            }
            // Every intermediate position lies between two positions inside the white, still inside it (convex):
            // checked again in case of rounding.
            Point2D safe = eye.clamp(x, y);
            look.setX(safe.getX());
            look.setY(safe.getY());
            return arrived;
        }
    }

    /**
     * One group of transformations (body, arms, eyes, breathing) with its reusable timeline: a new animation of
     * the group interrupts the previous one, and an ended or interrupted animation always leaves the group at
     * rest.
     */
    private static final class Channel {
        private final Timeline timeline = new Timeline();
        private final Runnable rest;
        private Runnable then;

        Channel(Runnable rest) {
            this.rest = rest;
            timeline.setOnFinished(event -> complete());
        }

        void play(Runnable after, int cycles, boolean autoReverse, KeyFrame... frames) {
            interrupt();
            timeline.getKeyFrames().setAll(frames);
            timeline.setCycleCount(cycles);
            timeline.setAutoReverse(autoReverse);
            then = after;
            timeline.playFromStart();
        }

        boolean running() {
            return timeline.getStatus() != Animation.Status.STOPPED;
        }

        /** Stops the animation in progress, puts the group at rest and runs its {@code then}. */
        void interrupt() {
            boolean wasRunning = running();
            timeline.stop();
            rest.run();
            Runnable after = then;
            then = null;
            if (wasRunning && after != null) {
                after.run();
            }
        }

        /** Stops without running {@code then} (dispose). */
        void cancel() {
            timeline.stop();
            rest.run();
            then = null;
            timeline.setOnFinished(null);
        }

        private void complete() {
            rest.run();
            Runnable after = then;
            then = null;
            if (after != null) {
                after.run();
            }
        }
    }
}
