package net.gazeplay.games.ladder;

import javafx.animation.Interpolator;
import javafx.animation.TranslateTransition;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import net.gazeplay.games.ladder.logic.LadderLayout;
import net.gazeplay.games.ladder.logic.LadderMap;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.NoVariant;
import net.gazeplay.sdk.ProgressButton;
import net.gazeplay.sdk.UserImages;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Ladder (v1 {@code ladder.Ladder}): five uprights joined by random rungs, a picture under each one. The player
 * chooses an upright with one of the red buttons above them; the character goes down, takes every rung it meets
 * and ends under one of the pictures. Gameplay identical to v1.
 */
@GazePlayGame(id = "ladder", legacyName = "Ladder", category = {GameCategory.SELECTION, GameCategory.LOGIC_MATHS})
public final class LadderGame implements Game<NoVariant> {

    static final String BUTTON_STYLE = "ladder-button";
    static final String PLAYER_STYLE = "ladder-player";
    static final String SEGMENT_STYLE = "ladder-segment";
    static final String PICTURE_STYLE = "ladder-picture";

    /** v1 {@code playWinTransition(500, ...)}. */
    private static final java.time.Duration WIN_DELAY = java.time.Duration.ofMillis(500);
    private static final double STROKE_WIDTH = 5;

    private GameContext context;
    private LadderLayout layout;
    private final Map<LadderMap.Segment, Line> lines = new HashMap<>();
    private final Rectangle player = new Rectangle();
    private TranslateTransition walk;
    private List<LadderMap.Move> path;
    private int step;

    @Override
    public void start(GameContext gameContext, NoVariant variant) {
        this.context = gameContext;
        layout = new LadderLayout(context.widthProperty().get(), context.heightProperty().get());

        Rectangle background = new Rectangle(0, 0, layout.width(), layout.height());
        background.setFill(Color.WHITE);
        context.root().getChildren().add(background);

        // v1 order of the draws: the rungs, then the pictures.
        LadderMap map = LadderMap.generate(context.random());
        for (LadderMap.Segment segment : map.uprights()) {
            draw(segment);
        }
        for (LadderMap.Segment segment : map.rungs()) {
            draw(segment);
        }
        UserImages portraits = context.userImages("portraits");
        double size = layout.pictureSize();
        for (int column = 0; column < LadderMap.COLUMNS; column++) {
            Rectangle picture = new Rectangle(layout.pictureX(column), layout.pictureY(), size, size);
            // v1 ImagePattern over the square: the picture is stretched.
            picture.setFill(new ImagePattern(portraits.random(size, size)));
            picture.getStyleClass().add(PICTURE_STYLE);
            context.root().getChildren().add(picture);
        }

        ProgressButton[] buttons = new ProgressButton[LadderMap.COLUMNS];
        for (int column = 0; column < LadderMap.COLUMNS; column++) {
            ProgressButton button = new ProgressButton(context, new ImageView());
            StackPane node = button.node();
            node.setLayoutX(layout.buttonX(column));
            node.setLayoutY(layout.buttonY());
            button.disc().setRadius(layout.buttonRadius());
            button.disc().setFill(Color.RED);
            node.getStyleClass().add(BUTTON_STYLE);
            node.setId(BUTTON_STYLE + "-" + column);
            int chosen = column;
            // v1 ProgressButton.assignIndicatorUpdatable: 300 ms, then the fixation length.
            button.arm(() -> {
                // v1 disable(): every button vanishes and ignores the gaze; the chosen one stays visible.
                for (ProgressButton each : buttons) {
                    each.node().setOpacity(0);
                    each.node().setDisable(true);
                }
                buttons[chosen].node().setOpacity(1);
                drop(map.path(chosen));
            });
            buttons[column] = button;
            context.root().getChildren().add(node);
        }

        player.setWidth(layout.playerSize());
        player.setHeight(layout.playerSize());
        player.setFill(new ImagePattern(context.assets().image("images/Biboule.png")));
        player.getStyleClass().add(PLAYER_STYLE);

        // v1: each segment lasts ANIMATION_SPEED_RATIO / 2 seconds (sic: a higher speed is slower), linearly.
        walk = context.scope().animate(new TranslateTransition(
            Duration.seconds(context.settings().animationSpeedRatio() / 2), player));
        walk.setInterpolator(Interpolator.LINEAR);
        walk.setOnFinished(event -> nextStep());
    }

    private void draw(LadderMap.Segment segment) {
        Line line = new Line(layout.x(segment.x1()), layout.y(segment.y1()), layout.x(segment.x2()),
            layout.y(segment.y2()));
        line.setStrokeWidth(STROKE_WIDTH);
        line.getStyleClass().add(SEGMENT_STYLE);
        lines.put(segment, line);
        context.root().getChildren().add(line);
    }

    private void drop(List<LadderMap.Move> moves) {
        context.root().getChildren().add(player);
        path = moves;
        step = 0;
        play(path.getFirst());
    }

    /** v1 {@code move}: the segment turns red and the player walks along it. */
    private void play(LadderMap.Move move) {
        LadderMap.Segment segment = move.segment();
        lines.get(segment).setStroke(Color.RED);
        int fromX = move.forward() ? segment.x1() : segment.x2();
        int fromY = move.forward() ? segment.y1() : segment.y2();
        walk.setFromX(layout.playerX(fromX));
        walk.setFromY(layout.playerY(fromY));
        walk.setToX(layout.playerX(move.toX()));
        walk.setToY(layout.playerY(move.toY()));
        walk.playFromStart();
    }

    private void nextStep() {
        step++;
        if (step < path.size()) {
            play(path.get(step));
        } else {
            // v1 win: the win transition, then the round's statistics.
            context.celebrate(WIN_DELAY, context::endRound);
        }
    }
}
