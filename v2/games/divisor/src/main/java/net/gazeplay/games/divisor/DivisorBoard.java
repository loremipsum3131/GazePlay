package net.gazeplay.games.divisor;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.util.Duration;
import net.gazeplay.games.divisor.logic.Bounce;
import net.gazeplay.games.divisor.logic.Division;
import net.gazeplay.games.divisor.logic.Fragments;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazeRegistration;
import net.gazeplay.sdk.UserImages;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

/**
 * The Divisor game board (v1 {@code Divisor} and {@code Target}): a round picture bounces across the screen;
 * as soon as the gaze touches it, it explodes and splits into two smaller pictures, down to the fourth level.
 * When the fifteen pictures have been hit, the time taken is shown, the win transition plays and the round ends.
 */
final class DivisorBoard {

    /** Style class of the targets (for tests). */
    static final String TARGET_STYLE = "divisor-target";
    /** Style class of the final time label (for tests). */
    static final String SCORE_STYLE = "divisor-score";

    /** v1: one move of every target per 10 ms key frame, at the user's animation speed. */
    private static final Duration TICK = Duration.millis(10);
    /** v1: a new (split) target only reacts to the gaze after 0.6 s. */
    private static final java.time.Duration CHILD_ARMING = java.time.Duration.ofMillis(600);
    private static final Duration EXPLOSION = Duration.millis(1000);
    private static final int RABBIT_PICTURES = 7;
    private static final String BACKGROUND = "images/Background.png";

    private final GameContext context;
    private final boolean rabbits;
    private final double width;
    private final double height;
    /** v1 used a separate, unseeded generator per target for the particles: they never affect the game. */
    private final RandomGenerator fragmentsRandom = new SplittableRandom();
    private final List<Target> moving = new ArrayList<>();
    private UserImages portraits;
    private long startMillis;

    private DivisorBoard(GameContext context, boolean rabbits) {
        this.context = context;
        this.rabbits = rabbits;
        this.width = context.widthProperty().get();
        this.height = context.heightProperty().get();
    }

    /**
     * Builds and starts the game.
     *
     * @param rabbits {@code true}: rabbits on a meadow (v1 {@code Rabbits}); {@code false}: the user's portraits
     *                (v1 {@code Divisor})
     */
    static void play(GameContext context, boolean rabbits) {
        new DivisorBoard(context, rabbits).start();
    }

    private void start() {
        if (rabbits) {
            if (context.settings().backgroundEnabled()) {
                addBackground();
            }
        } else {
            // v1: ImageUtils.createImageLibrary(<images>/portraits), default images as fallback.
            portraits = context.userImages("portraits");
        }
        context.stats().addGoalsToReach(Division.TOTAL_TARGETS);

        // A single ticker moves every target (v1: one 10 ms timeline per target, same rate).
        Timeline ticker = context.scope().animate(new Timeline(new KeyFrame(TICK, event -> tick())));
        ticker.setCycleCount(Timeline.INDEFINITE);
        ticker.setRate(context.settings().animationSpeedRatio());

        startMillis = System.currentTimeMillis();
        double[] centre = Division.firstCentre(width, height, Division.radius(0, width, height), context.random());
        spawn(0, centre[0], centre[1]);
        ticker.play();
    }

    /** v1 {@code initBackground}: the meadow over the whole area, half transparent with the light style. */
    private void addBackground() {
        Rectangle background = new Rectangle(0, 0, width, height);
        background.setFill(new ImagePattern(context.assets().image(BACKGROUND, width, height)));
        background.setOpacity(context.settings().backgroundStyle() == BackgroundStyle.LIGHT ? 0.5 : 1);
        context.root().getChildren().add(background);
    }

    /** Creates a target of {@code level} centred on {@code (x, y)}; v1 order of the random draws. */
    private void spawn(int level, double x, double y) {
        double radius = Division.radius(level, width, height);
        Circle circle = new Circle(radius);
        circle.setFill(new ImagePattern(picture(radius), 0, 0, 1, 1, true));
        circle.getStyleClass().add(TARGET_STYLE);
        circle.setLayoutX(x);
        circle.setLayoutY(y);
        int dx = Division.randomDirection(context.random());
        int dy = Division.randomDirection(context.random());
        Target target = new Target(level, circle, new Bounce(x, y, dx, dy, radius, width, height));
        context.root().getChildren().add(circle);
        moving.add(target);
        if (level == 0) {
            arm(target);
        } else {
            context.scope().after(CHILD_ARMING, () -> arm(target));
        }
    }

    private Image picture(double radius) {
        if (rabbits) {
            // v1: a random picture of data/divisor/rabbit/images.
            return context.assets().image("images/rabbit/" + (context.random().nextInt(RABBIT_PICTURES) + 1) + ".png");
        }
        return portraits.random(2 * radius, 2 * radius);
    }

    /**
     * v1 event filters on {@code MouseEvent.ANY} and {@code GazeEvent.ANY}: any event on the target (entry or
     * move, by the gaze or the mouse) hits it at once, without fixation.
     */
    private void arm(Target target) {
        target.gaze = context.gaze().onGaze(target.circle, (type, x, y) -> {
            if (type != GazeEventType.EXITED) {
                hit(target);
            }
        });
    }

    private void tick() {
        for (Target target : moving) {
            target.bounce.tick();
            target.circle.setLayoutX(target.bounce.x());
            target.circle.setLayoutY(target.bounce.y());
        }
    }

    /** v1 {@code Target.enter}. */
    private void hit(Target target) {
        if (target.hit) {
            return;
        }
        target.hit = true;
        context.stats().goalReached();
        target.gaze.close();
        moving.remove(target);

        double x = target.bounce.x();
        double y = target.bounce.y();
        double radius = target.circle.getRadius();
        explode(x, y, radius);
        context.root().getChildren().remove(target.circle);

        if (Division.splits(target.level)) {
            int level = target.level + 1;
            spawn(level, x, y);
            spawn(level, x, Division.secondChildY(y, Division.radius(level, width, height), height));
        }
    }

    /** v1 {@code explodeAnimation}: 30 coloured particles fly away and fade out in 1 s. */
    private void explode(double x, double y, double radius) {
        List<Node> particles = new ArrayList<>();
        Timeline burst = new Timeline();
        for (int i = 0; i < Fragments.COUNT; i++) {
            Circle particle = new Circle(x, y, Fragments.PARTICLE_RADIUS);
            particle.setFill(Color.color(fragmentsRandom.nextDouble(), fragmentsRandom.nextDouble(),
                fragmentsRandom.nextDouble()));
            particles.add(particle);
            context.root().getChildren().add(particle);
            double[] destination = Fragments.destination(x, y, radius, width, height, fragmentsRandom);
            burst.getKeyFrames().add(new KeyFrame(EXPLOSION,
                new KeyValue(particle.centerXProperty(), destination[0], Interpolator.EASE_OUT),
                new KeyValue(particle.centerYProperty(), destination[1], Interpolator.EASE_OUT),
                new KeyValue(particle.opacityProperty(), 0.0)));
        }
        burst.setOnFinished(event -> context.root().getChildren().removeAll(particles));
        // At most 15 explosions per game: the scope stays bounded.
        context.scope().animate(burst).play();

        if (context.stats().goalsReachedProperty().get() == context.stats().goalsToReach()) {
            showTime();
            context.celebrate(context::endRound);
        }
    }

    /** v1: "Score : <seconds>s" in the top-left corner, with the word translated. */
    private void showTime() {
        long seconds = (System.currentTimeMillis() - startMillis) / 1000;
        Label label = new Label(context.translations().text("score") + " : " + seconds + "s");
        label.setTextFill(context.settings().backgroundStyle() == BackgroundStyle.LIGHT ? Color.BLACK : Color.WHITE);
        label.setFont(Font.font(50));
        label.setLineSpacing(10);
        label.setLayoutX(15);
        label.setLayoutY(14);
        label.getStyleClass().add(SCORE_STYLE);
        context.root().getChildren().add(label);
    }

    /** A moving picture. */
    private static final class Target {
        private final int level;
        private final Circle circle;
        private final Bounce bounce;
        private GazeRegistration gaze;
        private boolean hit;

        private Target(int level, Circle circle, Bounce bounce) {
            this.level = level;
            this.circle = circle;
            this.bounce = bounce;
        }
    }
}
