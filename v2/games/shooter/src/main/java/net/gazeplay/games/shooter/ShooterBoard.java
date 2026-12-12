package net.gazeplay.games.shooter;

import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.geometry.Bounds;
import javafx.scene.Group;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.util.Duration;
import net.gazeplay.games.shooter.logic.Aim;
import net.gazeplay.games.shooter.logic.CageMove;
import net.gazeplay.games.shooter.logic.Flight;
import net.gazeplay.games.shooter.logic.Scoreboard;
import net.gazeplay.games.shooter.logic.Theme;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.GameContext;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * The board of v1 {@code ShooterGame}: five targets keep flying out of a moving cage towards the border of the
 * screen, growing and changing colour; the gaze (or the mouse) shoots a target as soon as it touches it, without
 * fixation. A hand at the bottom of the screen points at the mouse and recoils at each shot. The game never ends.
 *
 * <p>There are always five targets (a target is replaced as soon as it leaves the screen or has been shot), so
 * each of them is a reused slot whose nodes, animations and gaze registration are created once: the game scope
 * stays bounded however long the game lasts.
 */
final class ShooterBoard {

    /** Style class of the targets (for tests). */
    static final String TARGET_STYLE = "shooter-target";
    /** Style class of the cage (for tests). */
    static final String CAGE_STYLE = "shooter-cage";
    /** Style class of the hand (for tests). */
    static final String HAND_STYLE = "shooter-hand";
    /** Style class of the score label (for tests). */
    static final String SCORE_STYLE = "shooter-score";
    /** Style class of the background (for tests). */
    static final String BACKGROUND_STYLE = "shooter-background";

    /** v1: five targets in flight. */
    static final int TARGETS = 5;
    /** v1 {@code waitbeforestart}: the targets appear after 1 s. */
    private static final java.time.Duration START_DELAY = java.time.Duration.ofSeconds(1);
    /** v1 {@code MIN_RADIUS}: height of a new target (its width is 5/4 of it). */
    private static final double TARGET_HEIGHT = 30;
    /** v1 target frames: five colours then the flash shown when shot. */
    private static final String[] FRAMES = {"Blue", "Green", "Yellow", "Orange", "Red", "Flash"};
    private static final int FLASH = 5;
    private static final Duration SHOT_FADE = Duration.millis(500);
    private static final Duration RECOIL = Duration.millis(100);
    /**
     * Delay of the "pointer already over the new target" check: one frame. JavaFX updates {@code hover} only at the
     * pulse after a node moves; checked at once, a pointer resting where the previous target was shot would shoot
     * the next one, which leaves the cage elsewhere.
     */
    private static final java.time.Duration NEXT_FRAME = java.time.Duration.ofMillis(1);
    private static final double RECOILED_SCALE = 0.7;

    private final GameContext context;
    private final Theme theme;
    private final Group layer = new Group();
    private final Scoreboard scoreboard = new Scoreboard();
    private final String date;
    private final Image[] frames = new Image[FRAMES.length];
    private final List<Slot> slots = new ArrayList<>();

    private Rectangle background;
    private ImageView cage;
    private StackPane hand;
    private ImageView handShot;
    private Label score;
    private Label title;

    private final Timeline bobOut = new Timeline();
    private final Timeline slide = new Timeline();
    private final Timeline bobBack = new Timeline();
    private SequentialTransition cageMoves;
    private SequentialTransition recoil;
    private boolean onLeftSide = true;

    private ShooterBoard(GameContext context, Theme theme) {
        this.context = context;
        this.theme = theme;
        // v1: "d MMMM uuuu ", computed when the game is created; in the user's language (v1: the JVM's).
        this.date = DateTimeFormatter.ofPattern("d MMMM uuuu ", context.settings().locale())
            .format(LocalDate.now(ZoneId.systemDefault()));
    }

    /** Builds and starts the game with the looks of {@code theme}. */
    static void play(GameContext context, Theme theme) {
        new ShooterBoard(context, theme).start();
    }

    private void start() {
        for (int i = 0; i < FRAMES.length; i++) {
            frames[i] = context.assets().image("images/" + FRAMES[i] + ".png");
        }
        addBackground();
        context.root().getChildren().add(layer);
        addHandAndScore();
        aimWithTheGaze();
        addCage();
        createAnimations();
        for (int i = 0; i < TARGETS; i++) {
            slots.add(new Slot());
        }

        context.scope().listen(context.widthProperty(), (observable, before, after) -> relayout());
        context.scope().listen(context.heightProperty(), (observable, before, after) -> relayout());

        // v1: a java.util.Timer moved the cage at once then every 8 s (not affected by the animation speed).
        Timeline cageTimer = context.scope().animate(
            new Timeline(new KeyFrame(Duration.millis(CageMove.PERIOD_MILLIS), event -> moveCage())));
        cageTimer.setCycleCount(Timeline.INDEFINITE);
        context.scope().after(START_DELAY, () -> {
            for (Slot slot : slots) {
                spawn(slot);
            }
            moveCage();
            cageTimer.play();
        });
    }

    private double width() {
        return context.widthProperty().get();
    }

    private double height() {
        return context.heightProperty().get();
    }

    /**
     * v1 {@code createBackground}: the picture over the whole area, half transparent with the light style,
     * invisible (but still there) when the background is disabled. The hand points at the gaze or the mouse on it.
     */
    private void addBackground() {
        background = new Rectangle(0, 0, width(), height());
        background.widthProperty().bind(context.widthProperty());
        background.heightProperty().bind(context.heightProperty());
        background.setFill(new ImagePattern(context.assets().image("images/Background.jpg")));
        double opacity = context.settings().backgroundStyle() == BackgroundStyle.LIGHT ? 0.5 : 1;
        background.setOpacity(context.settings().backgroundEnabled() ? opacity : 0);
        background.getStyleClass().add(BACKGROUND_STYLE);
        context.root().getChildren().add(background);
    }

    /**
     * v1: the hand turns towards the mouse when it moves over the background. Here the gaze on the background
     * turns it too (v1 turned it with the gaze only on a target, towards the target's local coordinates).
     */
    private void aimWithTheGaze() {
        context.gaze().onGaze(background, (type, x, y) -> {
            if (type != GazeEventType.EXITED) {
                hand.setRotate(Aim.angle(x, y, width(), height()));
            }
        });
    }

    /** v1 {@code launch}: the hand (with its "shot" picture over it) and the score labels. */
    private void addHandAndScore() {
        ImageView handPicture = new ImageView(context.assets().image("images/hand.png"));
        handShot = new ImageView(context.assets().image("images/handShot.png"));
        handPicture.setPreserveRatio(true);
        handShot.setPreserveRatio(true);
        handShot.setOpacity(0);
        hand = new StackPane(handPicture, handShot);
        hand.setMouseTransparent(true);
        hand.getStyleClass().add(HAND_STYLE);
        layer.getChildren().add(hand);
        hand.toFront();

        score = new Label(theme.scoreText(date, context.translations().text("score"), scoreboard.initial()));
        score.setTextFill(Color.WHITE);
        score.getStyleClass().add(SCORE_STYLE);
        if (!theme.dated()) {
            title = new Label(context.translations().text("score") + ":");
            title.setTextFill(Color.WHITE);
            title.setLineSpacing(10);
            score.setLineSpacing(10);
            layer.getChildren().add(title);
        }
        layer.getChildren().add(score);
        relayout();
    }

    /** v1 {@code updateScore} and {@code updateHand}, also called when the area is resized. */
    private void relayout() {
        double width = width();
        double height = height();
        for (var child : hand.getChildren()) {
            ((ImageView) child).setFitHeight(height);
        }
        hand.setLayoutX(3 * (width / 7));
        hand.setLayoutY(theme.handY(height));
        if (theme.dated()) {
            score.setFont(Font.font("AR BLANCA", height / 18));
            score.setLayoutX(8.9 * width / 29.7);
            score.setLayoutY(1.8 * height / 21);
        } else {
            score.setFont(Font.font(height / 20));
            score.setLayoutX(16 * width / 29.7);
            score.setLayoutY(15.2 * height / 21);
            title.setFont(Font.font(height / 20));
            title.setLayoutX(15 * width / 29.7);
            title.setLayoutY(14 * height / 21);
        }
    }

    /** v1: the cage, a third of the width from the left, behind everything. */
    private void addCage() {
        cage = new ImageView(context.assets().image("images/Cage.png"));
        cage.getStyleClass().add(CAGE_STYLE);
        cage.layoutXProperty().bind(background.widthProperty().multiply(8.5 / 29.7)
            .subtract(cage.fitWidthProperty().divide(2)));
        if (theme.dated()) {
            cage.layoutYProperty().bind(background.heightProperty().multiply(8.5 / 21));
        }
        cage.fitHeightProperty().bind(background.heightProperty().divide(theme.cageHeightDivisor()));
        cage.setPreserveRatio(true);
        cage.toBack();
        layer.getChildren().add(cage);
    }

    private void createAnimations() {
        cageMoves = context.scope().animate(new SequentialTransition(bobOut, slide, bobBack));

        // v1 sets the "from" of the first step twice (1, then 0.7), so the hand jumps to 0.7, stays there for
        // 100 ms, then grows back to 1 in 100 ms. Kept as is.
        ScaleTransition shrink = new ScaleTransition(RECOIL, hand);
        shrink.setFromX(RECOILED_SCALE);
        shrink.setFromY(RECOILED_SCALE);
        shrink.setToX(RECOILED_SCALE);
        shrink.setToY(RECOILED_SCALE);
        ScaleTransition grow = new ScaleTransition(RECOIL, hand);
        grow.setToX(1);
        grow.setToY(1);
        recoil = context.scope().animate(new SequentialTransition(shrink, grow));
    }

    /** v1 {@code moveBox}: bob, slide or both; the side changes when the cage slides. */
    private void moveCage() {
        cageMoves.stop();
        CageMove move = CageMove.draw(context.random());
        bobOut.getKeyFrames().clear();
        slide.getKeyFrames().clear();
        bobBack.getKeyFrames().clear();
        if (move.bobs()) {
            bobOut.getKeyFrames().add(new KeyFrame(Duration.millis(CageMove.BOB_OUT_MILLIS),
                new KeyValue(cage.translateYProperty(), theme.dropOffset(height()), Interpolator.LINEAR)));
            bobBack.getKeyFrames().add(new KeyFrame(Duration.millis(CageMove.BOB_BACK_MILLIS),
                new KeyValue(cage.translateYProperty(), 0, Interpolator.EASE_OUT)));
        }
        if (move.slides()) {
            slide.getKeyFrames().add(new KeyFrame(Duration.millis(CageMove.SLIDE_MILLIS),
                new KeyValue(cage.translateXProperty(), CageMove.slideTarget(theme, onLeftSide, width()),
                    Interpolator.LINEAR)));
        }
        cageMoves.getChildren().setAll(bobOut, slide, bobBack);
        cageMoves.play();
        if (move.slides()) {
            onLeftSide = !onLeftSide;
        }
    }

    /** v1 {@code newCircle}: a new target leaves the middle of the left edge of the cage. */
    private void spawn(Slot slot) {
        slot.reset();
        if (!layer.getChildren().contains(slot.node)) {
            layer.getChildren().add(slot.node);
        }
        Bounds box = cage.getBoundsInParent();
        double x = box.getMinX();
        double y = (box.getMinY() + box.getMaxY()) / 2;
        slot.node.setLayoutX(x);
        slot.node.setLayoutY(y);
        context.stats().addGoalsToReach(1);
        fly(slot, x, y);
        slot.arm();
    }

    /** v1 {@code moveTarget}. */
    private void fly(Slot slot, double startX, double startY) {
        Flight flight = Flight.draw(context.random(), width(), height());
        Duration duration = Duration.millis(flight.durationMillis());
        slot.travel.setDuration(duration);
        slot.travel.setToX(-startX + flight.exitX());
        slot.travel.setToY(-startY + flight.exitY());
        for (FadeTransition colour : slot.colours) {
            colour.setDuration(duration.divide(4));
        }
        slot.growth.setDuration(duration);

        // v1 order: the new target behind the older ones, the score and the cage behind it.
        slot.node.toBack();
        score.toBack();
        cage.toBack();

        slot.flight.getChildren().setAll(slot.colourChange, slot.travel, slot.growth);
        slot.flight.playFromStart();
    }

    /** v1 {@code enter}: the target flashes and fades out, the hand fires; then a new target leaves the cage. */
    private void shoot(Slot slot) {
        slot.shot = true;
        slot.flight.stop();
        context.stats().goalReached();
        score.setText(theme.scoreText(date, context.translations().text("score"), scoreboard.shoot()));
        context.audio().play("sounds/hand_sound" + (1 + context.random().nextInt(3)) + ".mp3");
        slot.views[FLASH].setOpacity(1);
        handShot.setOpacity(1);
        recoil.playFromStart();
        slot.vanish.playFromStart();
    }

    /** One of the five targets: its nodes, animations and gaze registration are reused from flight to flight. */
    private final class Slot {
        private final StackPane node = new StackPane();
        private final ImageView[] views = new ImageView[FRAMES.length];
        private final List<FadeTransition> colours = new ArrayList<>();
        private final SequentialTransition colourChange = new SequentialTransition();
        private final TranslateTransition travel = new TranslateTransition();
        private final ScaleTransition growth = new ScaleTransition();
        private final ParallelTransition flight;
        private final ParallelTransition vanish;
        private boolean shot;
        /** Incremented at each flight, so that a hover check scheduled for an earlier flight does nothing. */
        private int flightNumber;
        private net.gazeplay.sdk.GazeRegistration gaze;

        private Slot() {
            for (int i = 0; i < FRAMES.length; i++) {
                views[i] = new ImageView(frames[i]);
                views[i].setFitHeight(TARGET_HEIGHT);
                views[i].setFitWidth(TARGET_HEIGHT * 5.d / 4.d);
                node.getChildren().add(views[i]);
            }
            node.getStyleClass().add(TARGET_STYLE);

            for (int i = 1; i < FLASH; i++) {
                FadeTransition colour = new FadeTransition(Duration.ONE, views[i]);
                colour.setFromValue(0);
                colour.setToValue(1);
                colours.add(colour);
            }
            colourChange.getChildren().setAll(colours);
            travel.setNode(node);
            growth.setNode(node);
            growth.setByX(Flight.GROWTH);
            growth.setByY(Flight.GROWTH);
            flight = context.scope().animate(new ParallelTransition(colourChange, travel, growth));
            flight.setRate(context.settings().animationSpeedRatio());
            flight.setOnFinished(event -> spawn(this));

            FadeTransition fadeTarget = new FadeTransition(SHOT_FADE, node);
            fadeTarget.setFromValue(1);
            fadeTarget.setToValue(0);
            FadeTransition fadeShot = new FadeTransition(SHOT_FADE, handShot);
            fadeShot.setFromValue(1);
            fadeShot.setToValue(0);
            vanish = context.scope().animate(new ParallelTransition(fadeTarget, fadeShot));
            vanish.setOnFinished(event -> spawn(this));

        }

        /**
         * v1 filters on MOUSE_ENTERED / GAZE_ENTERED: a target is shot as soon as it is touched, once. v1 made a
         * new node for each target, so a gaze or a pointer resting at the cage exit shot each target leaving it:
         * the registration is renewed at each flight (the tracker then reports ENTERED for a gaze already
         * there) and a pointer already over the target shoots it, as JavaFX does not re-enter a node it did not
         * leave. That check waits one frame: JavaFX recomputes {@code hover} for the new position only at the next
         * pulse (checked at once, a pointer resting where the previous target was shot would shoot this one).
         */
        private void arm() {
            if (gaze != null) {
                gaze.close();
            }
            gaze = context.gaze().onGaze(node, (type, x, y) -> {
                if (type == GazeEventType.ENTERED && !shot) {
                    shoot(this);
                }
            });
            int flight = ++flightNumber;
            context.scope().after(NEXT_FRAME, () -> {
                if (flight == flightNumber && !shot && node.isHover()) {
                    shoot(this);
                }
            });
        }

        /** A new target: first colour only, original size, at the cage. */
        private void reset() {
            shot = false;
            node.setOpacity(1);
            node.setTranslateX(0);
            node.setTranslateY(0);
            node.setScaleX(1);
            node.setScaleY(1);
            for (int i = 0; i < views.length; i++) {
                views[i].setOpacity(i == 0 ? 1 : 0);
            }
        }
    }
}
