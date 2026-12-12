package net.gazeplay.games.bottle;

import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;
import net.gazeplay.games.bottle.logic.BottleLayout;
import net.gazeplay.games.bottle.logic.Shooting;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.ProgressButton;

import java.util.ArrayList;
import java.util.List;

/**
 * Bottle (v1 {@code bottle.BottleGame}): bottles stand on two shelves of a supermarket; looking at one throws a ball
 * that breaks it. The score counts the broken bottles; the game ends when they are all broken, except in the
 * "Infinity" variants where each bottle comes back. Gameplay identical to v1.
 */
@GazePlayGame(id = "bottle", legacyName = "Bottle", category = GameCategory.SELECTION, variants = BottleVariant.class)
public final class BottleGame implements Game<BottleVariant> {

    static final String BOTTLE_STYLE = "bottle-bottle";
    static final String BALL_STYLE = "bottle-ball";
    static final String SCORE_STYLE = "bottle-score";

    /** v1: the disc of the gauge button, invisible, sets the gauge size. */
    private static final double DISC_RADIUS = 35;
    private static final Duration FLIGHT = Duration.seconds(0.5);
    private static final Duration FADE = Duration.seconds(1);
    private static final java.time.Duration COME_BACK = java.time.Duration.ofMillis(2500);
    private static final String GLASS_SOUND = "sounds/verre.mp3";

    private GameContext context;
    private BottleVariant variant;
    private Shooting shooting;
    private final Circle ball = new Circle();
    private final Text score = new Text(0, 50, "0");
    private Image bottleImage;
    private Image brokenImage;
    /** Flights of the ball, reused: one at a time, two when an endless bottle comes back during a flight (v1). */
    private final List<Timeline> flights = new ArrayList<>();

    @Override
    public void start(GameContext gameContext, BottleVariant bottleVariant) {
        this.context = gameContext;
        this.variant = bottleVariant;
        this.shooting = new Shooting(variant.count(), variant.endless());
        double width = context.widthProperty().get();
        double height = context.heightProperty().get();
        BottleLayout layout = new BottleLayout(width, height, variant.count(), variant.size());

        Rectangle background = new Rectangle(0, 0, width, height);
        background.widthProperty().bind(context.widthProperty());
        background.heightProperty().bind(context.heightProperty());
        background.setFill(new ImagePattern(context.assets().image("images/supermarket.jpg")));

        score.setFill(Color.WHITE);
        score.setTextAlignment(TextAlignment.CENTER);
        score.setFont(new Font(50));
        score.setWrappingWidth(width);
        score.getStyleClass().add(SCORE_STYLE);
        context.root().getChildren().addAll(background, score);

        ball.setRadius(layout.ballRadius());
        ball.setFill(new ImagePattern(context.assets().image("images/ball.png")));
        ball.setVisible(false);
        ball.getStyleClass().add(BALL_STYLE);

        bottleImage = context.assets().image("images/bottle.png");
        brokenImage = context.assets().image("images/broken.png");
        for (int index = 0; index < variant.count(); index++) {
            addBottle(layout, index);
        }
        context.root().getChildren().add(ball);

        // v1: the shelves end up over the bottles (they meet at the bottom of the bottles).
        Image shelf = context.assets().image("images/etagere.png");
        for (int index = 0; index < 2; index++) {
            Rectangle bar = new Rectangle(layout.shelfX(), layout.shelfY(index), layout.shelfWidth(),
                layout.shelfHeight());
            bar.setFill(new ImagePattern(shelf));
            context.root().getChildren().add(bar);
        }
    }

    private void addBottle(BottleLayout layout, int index) {
        ImageView picture = new ImageView(bottleImage);
        picture.setFitWidth(layout.bottleWidth());
        picture.setFitHeight(layout.bottleHeight());
        ProgressButton bottle = new ProgressButton(context, picture);
        StackPane node = bottle.node();
        node.setLayoutX(layout.bottleX(index));
        node.setLayoutY(layout.bottleY(index));
        bottle.disc().setRadius(DISC_RADIUS);
        bottle.disc().setVisible(false);
        node.getStyleClass().add(BOTTLE_STYLE);
        node.setId(BOTTLE_STYLE + "-" + index);
        context.root().getChildren().add(node);

        FadeTransition fade = context.scope().animate(new FadeTransition(FADE, node));
        fade.setFromValue(1);
        fade.setToValue(0);
        fade.setInterpolator(Interpolator.LINEAR);
        // v1 disable(): the broken bottle stays invisible and ignores the gaze.
        fade.setOnFinished(event -> node.setDisable(true));

        // v1 ProgressButton.assignIndicatorUpdatable: 300 ms, then the fixation length.
        bottle.arm(() -> {
            if (shooting.tryThrow()) {
                throwAt(node, picture, fade);
                if (variant.endless()) {
                    context.scope().after(COME_BACK, () -> {
                        // v1 active(): visible, gaze accepted again, and another ball may be thrown.
                        fade.stop();
                        node.setOpacity(1);
                        node.setDisable(false);
                        picture.setImage(bottleImage);
                        shooting.bottleBack();
                    });
                }
            }
        });
    }

    /** v1 {@code ballMovement}: the ball spins from the bottom middle of the screen to the bottle in 0.5 s. */
    private void throwAt(StackPane bottle, ImageView picture, FadeTransition fade) {
        ball.toFront();
        ball.setTranslateX(context.widthProperty().get() / 2);
        ball.setTranslateY(context.heightProperty().get());
        ball.setVisible(true);
        bottle.setDisable(true);

        Timeline flight = idleFlight();
        flight.getKeyFrames().setAll(
            new KeyFrame(Duration.ZERO, new KeyValue(ball.rotateProperty(), 0)),
            new KeyFrame(FLIGHT, new KeyValue(ball.rotateProperty(), 360)),
            new KeyFrame(FLIGHT, new KeyValue(ball.translateYProperty(),
                bottle.getLayoutY() + bottle.getHeight() / 2, Interpolator.EASE_OUT)),
            new KeyFrame(FLIGHT, new KeyValue(ball.translateXProperty(),
                bottle.getLayoutX() + bottle.getWidth() / 2, Interpolator.LINEAR)));
        flight.setOnFinished(event -> {
            // v1 bottleBreaker: the bottle breaks and fades out in 1 s.
            picture.setImage(brokenImage);
            fade.playFromStart();
            ball.setVisible(false);
            context.audio().play(GLASS_SOUND);
            context.stats().goalReached();
            boolean won = shooting.landed();
            score.setText(String.valueOf(shooting.score()));
            if (won) {
                context.celebrate(context::endRound);
            }
        });
        flight.playFromStart();
    }

    private Timeline idleFlight() {
        for (Timeline flight : flights) {
            if (flight.getStatus() != Animation.Status.RUNNING) {
                return flight;
            }
        }
        Timeline flight = context.scope().animate(new Timeline());
        flights.add(flight);
        return flight;
    }
}
