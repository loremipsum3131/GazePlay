package net.gazeplay.games.bubbles;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.scene.Group;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.paint.Paint;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeLineCap;
import javafx.util.Duration;
import net.gazeplay.games.bubbles.logic.BubbleMotion;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.UserImages;

import java.util.ArrayList;
import java.util.List;

/** One bubble: moves, pops under the gaze, explodes into fragments, comes back elsewhere. */
final class Bubble {

    private static final int FRAGMENT_COUNT = 10;
    /** v1: a fixed bubble is moved elsewhere after 15 s (divided by the animation speed ratio). */
    private static final double FIX_RELOCATION_MS = 15_000;
    private static final String[] POP_SOUNDS = {"sounds/large-bubble.mp3", "sounds/blop.mp3"};

    private final GameContext context;
    private final BubblesVariant variant;
    private final BubbleLook look;
    private final List<Rectangle> blocks;
    private final Group node = new Group();
    private final Circle circle = new Circle();
    private final Arc progress = new Arc();
    private final List<Circle> fragments = new ArrayList<>();
    // Animations are created once and reused: registering a new one in the scope at every move would make
    // the scope grow for the whole game.
    private final Timeline travel = new Timeline();
    private final Timeline burst = new Timeline();
    private Timeline grow;
    private PauseTransition relocation;
    private double radius;

    Bubble(GameContext context, BubblesVariant variant, BubbleLook look, List<Rectangle> blocks) {
        this.context = context;
        this.variant = variant;
        this.look = look;
        this.blocks = blocks;
        node.getStyleClass().add("bubble");
        progress.setType(ArcType.OPEN);
        progress.setFill(null);
        progress.setStroke(Color.WHITE);
        progress.setStrokeLineCap(StrokeLineCap.ROUND);
        progress.setOpacity(0.5);
        progress.setStartAngle(90);
        progress.setMouseTransparent(true);
        // The gauge follows the circle, also while it grows.
        progress.radiusXProperty().bind(circle.radiusProperty().multiply(0.8));
        progress.radiusYProperty().bind(circle.radiusProperty().multiply(0.8));
        node.getChildren().addAll(circle, progress);
        for (int i = 0; i < FRAGMENT_COUNT; i++) {
            Circle fragment = new Circle(-100, -100, 20);
            fragment.setMouseTransparent(true);
            fragments.add(fragment);
        }
    }

    void addTo(Pane root) {
        context.scope().animate(travel);
        context.scope().animate(burst);
        travel.setOnFinished(event -> move());
        root.getChildren().addAll(fragments);
        root.getChildren().add(node);
        if (variant == BubblesVariant.FIX) {
            // v1 assignIndicatorUpdatable: no start delay, the user's fixation length.
            DwellRegistration dwell = context.gaze().onDwell(circle, DwellSpec.of(context.settings().fixationLength()),
                this::pop);
            progress.lengthProperty().bind(dwell.progressProperty().multiply(-360));
            progress.visibleProperty().bind(dwell.progressProperty().greaterThan(0));
            setUpFixedBubble();
        } else {
            // v1 assignIndicator(enterEvent, 0): a zero-length JavaFX timeline ignores its 300 ms delay and
            // finishes at once, so moving bubbles pop as soon as the gaze enters them.
            progress.setVisible(false);
            context.gaze().onGaze(circle, (type, x, y) -> {
                if (type == GazeEventType.ENTERED) {
                    pop();
                }
            });
        }
        move();
    }

    private void setUpFixedBubble() {
        grow = context.scope().animate(new Timeline());
        grow.setOnFinished(event -> node.setOpacity(0));
        context.gaze().onGaze(circle, (type, x, y) -> {
            if (type == GazeEventType.ENTERED) {
                startGrowing();
            } else if (type == GazeEventType.EXITED) {
                grow.stop();
                setRadius(radius);
            }
        });
        relocation = context.scope().animate(new PauseTransition(relocationDelay()));
        relocation.setOnFinished(event -> {
            node.setOpacity(0);
            explode();
            move();
            node.setOpacity(1);
            relocation.setDuration(relocationDelay());
            relocation.playFromStart();
        });
        relocation.play();
    }

    private void startGrowing() {
        // v1: grows during the fixation length minus 100 ms (bounded: a negative duration would throw).
        double millis = context.settings().fixationLength().toNanos() / 1_000_000.0 - 100;
        Duration length = Duration.millis(Math.max(1, millis));
        grow.stop();
        // Grows around its centre (v1: the StackPane re-centred the circle), so the gaze never slips off it.
        grow.getKeyFrames().setAll(new KeyFrame(length, new KeyValue(circle.radiusProperty(), radius * 2)));
        grow.playFromStart();
    }

    private Duration relocationDelay() {
        return Duration.millis(FIX_RELOCATION_MS / context.settings().animationSpeedRatio());
    }

    private void pop() {
        if (relocation != null) {
            relocation.stop();
            relocation.setDuration(relocationDelay());
            relocation.playFromStart();
        }
        context.stats().goalReached();
        explode();
        move();
        node.setOpacity(1);
    }

    private void explode() {
        double centreX = node.getLayoutX() + circle.getCenterX();
        double centreY = node.getLayoutY() + circle.getCenterY();
        double width = context.widthProperty().get();
        double height = context.heightProperty().get();
        burst.stop();
        burst.getKeyFrames().clear();
        Duration oneSecond = Duration.seconds(1);
        Paint picture = circle.getFill();
        for (Circle fragment : fragments) {
            // Portraits: the fragments show the popped picture (v1 decoded ten more pictures per bubble).
            fragment.setFill(look == BubbleLook.PORTRAIT ? picture : new Color(context.random().nextDouble(),
                context.random().nextDouble(), context.random().nextDouble(), 1));
            fragment.setCenterX(centreX);
            fragment.setCenterY(centreY);
            fragment.setOpacity(1);
            burst.getKeyFrames().add(new KeyFrame(oneSecond,
                new KeyValue(fragment.centerXProperty(), context.random().nextDouble() * width, Interpolator.LINEAR),
                new KeyValue(fragment.centerYProperty(), context.random().nextDouble() * height, Interpolator.EASE_OUT),
                new KeyValue(fragment.opacityProperty(), 0)));
        }
        burst.playFromStart();
        context.audio().play(POP_SOUNDS[context.random().nextDouble() > 0.5 ? 0 : 1]);
        if (!blocks.isEmpty()) {
            Rectangle block = blocks.remove(context.random().nextInt(blocks.size()));
            block.setOpacity(0);
        }
    }

    private void move() {
        travel.stop();
        if (grow != null) {
            grow.stop();
        }
        // v1 order of random draws: colour or picture, then duration, radius and position.
        circle.setFill(nextFill());
        BubbleMotion motion = BubbleMotion.next(variant, context.widthProperty().get(), context.heightProperty().get(),
            context.settings().animationSpeedRatio(), context.random());
        radius = motion.radius();
        setRadius(radius);
        node.setLayoutX(motion.startX());
        node.setLayoutY(motion.startY());
        if (motion.moves()) {
            travel.getKeyFrames().setAll(new KeyFrame(Duration.millis(motion.durationMs()),
                new KeyValue(node.layoutXProperty(), motion.endX(), Interpolator.EASE_IN),
                new KeyValue(node.layoutYProperty(), motion.endY(), Interpolator.EASE_IN)));
            travel.playFromStart();
        }
    }

    private Paint nextFill() {
        if (look == BubbleLook.PORTRAIT) {
            // v1 ImagePattern(image, 0, 0, 1, 1, true): the picture is stretched over the bubble's square.
            // Decoded at the largest diameter a bubble reaches (largest radius min(w, h) / 12, doubled by the
            // FIX variant's growth); the same size for every bubble lets the session cache reuse pictures.
            UserImages portraits = context.userImages("portraits");
            double largestDiameter = Math.min(context.widthProperty().get(), context.heightProperty().get()) / 6;
            double size = Math.ceil(variant == BubblesVariant.FIX ? 2 * largestDiameter : largestDiameter);
            return new ImagePattern(portraits.random(size, size), 0, 0, 1, 1, true);
        }
        return new Color(context.random().nextDouble(), context.random().nextDouble(), context.random().nextDouble(),
            0.9);
    }

    /** Base size of the bubble; the centre stays at (value, value) even while the circle grows. */
    private void setRadius(double value) {
        circle.setRadius(value);
        circle.setCenterX(value);
        circle.setCenterY(value);
        progress.setCenterX(value);
        progress.setCenterY(value);
        progress.setStrokeWidth(Math.max(4, value * 0.15));
    }
}
