package net.gazeplay.games.cassebrique;

import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import net.gazeplay.games.cassebrique.logic.Breakout;
import net.gazeplay.games.cassebrique.logic.Brick;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * Breakout (v1 {@code CasseBrique}): the bar follows the gaze (or the mouse) horizontally and sends the ball back
 * to the bricks; each brick touched breaks and counts as a goal; the round ends when every brick is broken. The
 * rules are in {@link Breakout}; this class draws them and feeds them the gaze and the frames. Gameplay identical
 * to v1.
 */
@GazePlayGame(id = "cassebrique", legacyName = "CasseBrique", category = GameCategory.ACTION_REACTION,
    variants = CasseBriqueVariant.class)
public final class CasseBriqueGame implements Game<CasseBriqueVariant> {

    static final String AREA_STYLE = "cassebrique-area";
    static final String PICTURE_STYLE = "cassebrique-picture";
    static final String BAR_STYLE = "cassebrique-bar";
    static final String BALL_STYLE = "cassebrique-ball";
    static final String BRICK_STYLE = "cassebrique-brick";

    /** v1 {@code startafterdelay(5000)} at the start. */
    private static final Duration FIRST_SERVE = Duration.ofSeconds(5);
    /** v1 {@code startafterdelay(1500)} after a fall. */
    private static final Duration NEXT_SERVE = Duration.ofMillis(1500);
    /** v1 {@code playWinTransition(500, ...)}. */
    private static final Duration WIN_DELAY = Duration.ofMillis(500);

    private GameContext context;
    private Breakout breakout;
    private final Rectangle bar = new Rectangle();
    private final Circle ball = new Circle();
    private final Map<Brick, Rectangle> bricks = new HashMap<>();
    private boolean won;

    @Override
    public void start(GameContext gameContext, CasseBriqueVariant variant) {
        this.context = gameContext;
        double width = context.widthProperty().get();
        double height = context.heightProperty().get();
        breakout = new Breakout(variant.layout(), width, height);

        // The whole area receives the gaze and the mouse, even where the picture leaves it empty.
        Rectangle area = new Rectangle(0, 0, width, height);
        area.setFill(Color.TRANSPARENT);
        area.getStyleClass().add(AREA_STYLE);
        // v1 initbackground: a picture of the user's "opinions" folder, fitting the area, centred.
        ImageView picture = new ImageView(context.userImages("opinions").randomFitting(width, height));
        picture.fitWidthProperty().bind(context.widthProperty());
        picture.fitHeightProperty().bind(context.heightProperty());
        picture.setPreserveRatio(true);
        picture.getStyleClass().add(PICTURE_STYLE);
        BorderPane centred = new BorderPane(picture);
        centred.prefWidthProperty().bind(context.widthProperty());
        centred.prefHeightProperty().bind(context.heightProperty());

        // v1 order: the picture, the bar, the ball, then the bricks.
        bar.setX(breakout.barX());
        bar.setY(breakout.barY());
        bar.setWidth(breakout.barWidth());
        bar.setHeight(breakout.barHeight());
        bar.setFill(Color.BROWN);
        bar.getStyleClass().add(BAR_STYLE);
        ball.setRadius(breakout.ballSize());
        ball.getStyleClass().add(BALL_STYLE);
        drawBall();
        context.root().getChildren().addAll(area, centred, bar, ball);
        for (Brick brick : breakout.bricks()) {
            add(brick);
        }
        for (Brick brick : breakout.hardBricks()) {
            add(brick);
        }

        // v1: GAZE_MOVED and MOUSE_MOVED filters on the scene root move the bar at once; the tracker reached them
        // through the root that addStats registers (GAZE-COMPAT §2 bis). The game area receives both: parity.
        context.gaze().onGaze(context.root(), (type, x, y) -> {
            if (type == GazeEventType.MOVED) {
                breakout.lookAt(x, y);
                bar.setX(breakout.barX());
            }
        });
        // v1: a 15 ms pause started again at each frame, i.e. one step per frame.
        context.scope().everyFrame(now -> frame());
        context.scope().after(FIRST_SERVE, breakout::serve);
    }

    private void frame() {
        Breakout.Step step = breakout.step();
        if (step.fell()) {
            // v1 ballfall: a new ball, above the bricks, served 1.5 s later.
            context.root().getChildren().remove(ball);
            context.root().getChildren().add(ball);
            context.scope().after(NEXT_SERVE, breakout::serve);
        }
        for (Brick brick : step.broken()) {
            context.root().getChildren().remove(bricks.remove(brick));
            context.stats().goalReached();
        }
        drawBall();
        if (step.won() && !won) {
            // v1 testwin: the win transition, then the round statistics; the ball keeps bouncing meanwhile.
            won = true;
            context.celebrate(WIN_DELAY, context::endRound);
        }
    }

    private void drawBall() {
        ball.setCenterX(breakout.ballX());
        ball.setCenterY(breakout.ballY());
        ball.setFill(switch (breakout.ballState()) {
            case NEW -> Color.BLACK;
            case WAITING -> Color.GRAY;
            case MOVING -> Color.RED;
        });
    }

    private void add(Brick brick) {
        Rectangle shape = new Rectangle(brick.x(), brick.y(), brick.width(), brick.height());
        shape.setFill(switch (brick.colour()) {
            case PURPLE -> Color.PURPLE;
            case BLUE -> Color.BLUE;
            case CYAN -> Color.CYAN;
            case GREEN -> Color.GREEN;
            case YELLOW -> Color.YELLOW;
            case ORANGE -> Color.ORANGE;
            case RED -> Color.RED;
            case GRAY -> Color.GRAY;
        });
        shape.getStyleClass().add(BRICK_STYLE);
        bricks.put(brick, shape);
        context.root().getChildren().add(shape);
    }
}
