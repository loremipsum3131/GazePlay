package net.gazeplay.games.ninja;

import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.paint.Paint;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.StrokeLineCap;
import javafx.util.Duration;
import net.gazeplay.games.ninja.logic.Pace;
import net.gazeplay.games.ninja.logic.Position;
import net.gazeplay.games.ninja.logic.RandomPositions;
import net.gazeplay.games.ninja.logic.Trajectory;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.UserImages;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

/**
 * The moving portrait and its ten fragments (v1 {@code ninja.Target}, a {@code ProgressPortrait}). Same geometry
 * as v1: the node is a square of 2 x element size whose whole surface catches the gaze (v1 {@code StackPane}
 * picked on its bounds), its layout position is its top-left corner, random jumps move its translation and the
 * back-and-forth lines its layout position.
 */
final class NinjaTarget {

    private static final int FRAGMENT_COUNT = 10;
    private static final String SLICE_SOUND = "sounds/2009.mp3";
    private static final Duration ONE_SECOND = Duration.millis(1000);
    private static final Duration ONE_MILLI = Duration.millis(1);

    private final GameContext context;
    private final NinjaVariant variant;
    private final int elementSize;
    private final RandomGenerator random;
    /** v1 drew the fragments' destinations with a generator of their own: the game's draws keep their order. */
    private final RandomGenerator fragmentRandom;
    private final UserImages portraits;
    private final Pace pace = new Pace();

    private final StackPane node = new StackPane();
    private final Circle button = new Circle();
    private final Arc gauge = new Arc();
    private final List<Circle> fragments = new ArrayList<>(FRAGMENT_COUNT);

    // Animations are created once and reused: registering a new one in the scope at every move would make the
    // scope grow for the whole game.
    private final TranslateTransition jump = new TranslateTransition();
    private final Timeline towardsFirst = new Timeline();
    private final Timeline towardsSecond = new Timeline();
    private final Timeline fragmentsFlight = new Timeline();
    private final Timeline comeBack = new Timeline();
    private SequentialTransition slice;

    private Position jumpDestination = new Position(0, 0);
    private Trajectory line = new Trajectory(new Position(0, 0), new Position(0, 0));
    /** v1 {@code animationStopped}: false while the slice animation plays, when a fixation does nothing. */
    private boolean ready = true;

    NinjaTarget(GameContext context, NinjaVariant variant) {
        this.context = context;
        this.variant = variant;
        this.elementSize = context.settings().elementSize();
        this.random = context.random();
        this.fragmentRandom = new SplittableRandom(random.nextLong());
        this.portraits = context.userImages("portraits");
    }

    void start() {
        node.getStyleClass().add("ninja-target");
        button.setFill(Color.LIGHTGREY);
        gauge.setType(ArcType.OPEN);
        gauge.setFill(null);
        gauge.setStroke(Color.WHITE);
        gauge.setStrokeLineCap(StrokeLineCap.ROUND);
        gauge.setStrokeWidth(Math.max(6, elementSize * 0.12));
        gauge.setOpacity(0.5);
        gauge.setStartAngle(90);
        gauge.setMouseTransparent(true);
        // Outside the layout: a partial arc must not shift the centring of the portrait.
        gauge.setManaged(false);
        gauge.centerXProperty().bind(button.radiusProperty());
        gauge.centerYProperty().bind(button.radiusProperty());
        gauge.radiusXProperty().bind(button.radiusProperty().multiply(0.8));
        gauge.radiusYProperty().bind(button.radiusProperty().multiply(0.8));
        node.getChildren().addAll(button, gauge);

        createAnimations();

        // v1 order: the fragments (each with its picture) first, under the target, then the target.
        createFragments();
        placeTarget();
        // v1 assignIndicatorUpdatable: no start delay, the user's fixation length.
        DwellRegistration dwell = context.gaze().onDwell(node, DwellSpec.of(context.settings().fixationLength()),
            this::slice);
        gauge.lengthProperty().bind(dwell.progressProperty().multiply(-360));
        gauge.visibleProperty().bind(dwell.progressProperty().greaterThan(0).and(dwell.progressProperty().lessThan(1)));
        move();
        context.root().getChildren().add(node);

        pace.roundStarted(nowMs());
        context.stats().addGoalsToReach(1);
    }

    private void createAnimations() {
        double speed = context.settings().animationSpeedRatio();
        context.scope().animate(jump);
        jump.setNode(node);
        jump.setRate(speed);
        jump.setOnFinished(event -> {
            resetAt(jumpDestination);
            move();
        });

        context.scope().animate(towardsFirst);
        context.scope().animate(towardsSecond);
        towardsFirst.setRate(speed);
        towardsSecond.setRate(speed);
        towardsFirst.setOnFinished(event -> {
            resetAt(line.first());
            towardsSecond.playFromStart();
        });
        towardsSecond.setOnFinished(event -> {
            resetAt(line.second());
            towardsFirst.playFromStart();
        });

        // v1 slice sequence (not affected by the animation speed): half transparent and half size in 100 ms,
        // hidden, the fragments fly away for 1 s, the hidden target goes to its next place in 1 s, shown again.
        FadeTransition halfFade = new FadeTransition(ONE_MILLI, node);
        halfFade.setToValue(0.5);
        Timeline shrink = new Timeline(new KeyFrame(Duration.millis(100),
            new KeyValue(button.radiusProperty(), elementSize / 2)));
        FadeTransition hide = new FadeTransition(ONE_MILLI, node);
        hide.setToValue(0);
        FadeTransition show = new FadeTransition(ONE_MILLI, node);
        show.setToValue(1);
        slice = context.scope().animate(new SequentialTransition(new ParallelTransition(halfFade, shrink), hide,
            fragmentsFlight, comeBack, show));
        slice.setOnFinished(event -> {
            ready = true;
            pace.roundStarted(nowMs());
            context.stats().addGoalsToReach(1);
            move();
        });
    }

    private void createFragments() {
        int radius = elementSize / 2;
        for (int i = 0; i < FRAGMENT_COUNT; i++) {
            Circle fragment = new Circle(radius);
            fragment.getStyleClass().add("ninja-fragment");
            fragment.setMouseTransparent(true);
            fragment.setVisible(false);
            fragment.setFill(portrait(2 * radius));
            fragments.add(fragment);
        }
        context.root().getChildren().addAll(fragments);
    }

    private void placeTarget() {
        Position position = RandomPositions.bounded(width(), height(), elementSize, 0, 1, 0, 0.8, random);
        button.setRadius(elementSize);
        node.setLayoutX(position.x());
        node.setLayoutY(position.y());
        button.setFill(portrait(2 * elementSize));
    }

    /** v1 {@code ImagePattern(image, 0, 0, 1, 1, true)}: the picture is stretched over the circle's square. */
    private Paint portrait(double size) {
        return new ImagePattern(portraits.random(size, size), 0, 0, 1, 1, true);
    }

    private void move() {
        int randomLength = Trajectory.randomLength(random);
        long adaptiveLength = variant.isDynamic() ? pace.adaptLength() : pace.length();
        long duration = Trajectory.baseDuration(variant, randomLength, adaptiveLength);
        if (variant.isRandom()) {
            jump(duration);
        } else {
            backAndForth(Trajectory.backAndForth(variant, node.getLayoutX(), node.getLayoutY(), width(), height(),
                elementSize), duration);
        }
    }

    private void jump(long length) {
        Position current = new Position((int) node.getLayoutX(), (int) node.getLayoutY());
        Position next = RandomPositions.anywhere(width(), height(), elementSize, random);
        resetAt(current);
        long duration = variant == NinjaVariant.DYNAMIC_RANDOM
            ? Trajectory.dynamicRandomDuration(length, height(), current.distanceTo(next)) : length;
        jumpDestination = next;
        jump.stop();
        jump.setDuration(Duration.millis((double) duration));
        jump.setByX(next.x() - node.getLayoutX());
        jump.setByY(next.y() - node.getLayoutY());
        jump.playFromStart();
    }

    private void backAndForth(Trajectory trajectory, long length) {
        line = trajectory;
        Duration duration = Duration.millis((double) length);
        towardsFirst.stop();
        towardsSecond.stop();
        towardsFirst.getKeyFrames().setAll(new KeyFrame(duration,
            new KeyValue(node.layoutXProperty(), trajectory.first().x()),
            new KeyValue(node.layoutYProperty(), trajectory.first().y())));
        towardsSecond.getKeyFrames().setAll(new KeyFrame(duration,
            new KeyValue(node.layoutXProperty(), trajectory.second().x()),
            new KeyValue(node.layoutYProperty(), trajectory.second().y())));
        node.setLayoutX(trajectory.second().x());
        node.setLayoutY(trajectory.second().y());
        // v1: starts at a random point of the first way.
        towardsFirst.playFrom(duration.multiply(random.nextDouble()));
    }

    private void resetAt(Position position) {
        node.setScaleX(1);
        node.setScaleY(1);
        node.setScaleZ(1);
        node.setLayoutX(position.x());
        node.setLayoutY(position.y());
        node.setTranslateX(0);
        node.setTranslateY(0);
        node.setTranslateZ(0);
    }

    private void slice() {
        if (!ready) {
            return;
        }
        ready = false;
        if (pace.hit(nowMs())) {
            context.stats().goalReached();
        }
        stopMoving();

        // v1 getCurrentCenterPositionWithTranslation: truncated position and translation, plus the radius.
        double centreX = (int) node.getLayoutX() + (int) node.getTranslateX() + button.getRadius();
        double centreY = (int) node.getLayoutY() + (int) node.getTranslateY() + button.getRadius();
        fragmentsFlight.getKeyFrames().clear();
        for (Circle fragment : fragments) {
            fragment.setCenterX(centreX);
            fragment.setCenterY(centreY);
            fragment.setOpacity(1);
            fragment.setVisible(true);
            Position destination = RandomPositions.anywhere(width(), height(), elementSize, fragmentRandom);
            fragmentsFlight.getKeyFrames().addAll(
                new KeyFrame(ONE_SECOND, new KeyValue(fragment.centerXProperty(), destination.x(), Interpolator.EASE_OUT)),
                new KeyFrame(ONE_SECOND, new KeyValue(fragment.centerYProperty(), destination.y(), Interpolator.EASE_OUT)),
                new KeyFrame(ONE_SECOND, new KeyValue(fragment.opacityProperty(), 0)));
        }

        Position next = RandomPositions.anywhere(width(), height(), elementSize, random);
        // The new picture appears at the end of the second (a picture is not interpolated).
        comeBack.getKeyFrames().setAll(new KeyFrame(ONE_SECOND,
            new KeyValue(button.radiusProperty(), elementSize),
            new KeyValue(node.layoutXProperty(), next.x()),
            new KeyValue(node.layoutYProperty(), next.y()),
            new KeyValue(button.fillProperty(), portrait(2 * elementSize))));

        slice.playFromStart();
        context.audio().play(SLICE_SOUND);
    }

    private void stopMoving() {
        jump.stop();
        towardsFirst.stop();
        towardsSecond.stop();
    }

    private double width() {
        return context.widthProperty().get();
    }

    private double height() {
        return context.heightProperty().get();
    }

    private static long nowMs() {
        return System.nanoTime() / 1_000_000;
    }
}
