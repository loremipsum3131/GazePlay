package net.gazeplay.games.goosegame;

import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Pos;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.image.ImageView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;
import net.gazeplay.games.goosegame.logic.BoardPositions;
import net.gazeplay.games.goosegame.logic.DieRoll;
import net.gazeplay.games.goosegame.logic.GooseTrack;
import net.gazeplay.games.goosegame.logic.Pawn;
import net.gazeplay.games.goosegame.logic.Square;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.ProgressButton;

import java.util.ArrayList;
import java.util.List;

/**
 * The game of the goose (v1 {@code goosegame.GooseGame}): 2 to 5 players take turns rolling two 3D dice with a gauge
 * button; their pawn walks along the 63 squares, with the v1 geese, bridge, inn, well, prison and death squares; the
 * first to reach square 63 exactly wins. Gameplay identical to v1.
 */
@GazePlayGame(id = "goosegame", legacyName = "GooseGame", category = {GameCategory.SELECTION, GameCategory.LOGIC_MATHS},
    variants = GooseVariant.class)
public final class GooseGame implements Game<GooseVariant>, Square.Game {

    static final String ROLL_STYLE = "goosegame-roll";
    static final String PAWN_STYLE = "goosegame-pawn";
    static final String MESSAGE_STYLE = "goosegame-message";
    static final String TURN_STYLE = "goosegame-turn";

    /** v1 pawn colours, in the order of the players. */
    private static final String[] COLOURS = {"Blue", "Orange", "green", "Yellow", "Red"};
    /** v1 {@code playWinTransition(200, ...)}. */
    private static final java.time.Duration WIN_DELAY = java.time.Duration.ofMillis(200);

    private GameContext context;
    private int players;
    private double width;
    private double height;
    private double speed;
    private GooseTrack track;
    private final List<Pawn> pawns = new ArrayList<>();
    private final List<ImageView> pawnPictures = new ArrayList<>();
    private int currentPawn;

    private final List<DieView> dice = new ArrayList<>();
    private final int[] rolls = {1, 1};
    private final GridPane diceDisplay = new GridPane();
    private Timeline moveDiceIn;
    private Timeline moveDiceOut;
    private ProgressButton rollButton;
    private final ImageView rollPicture = new ImageView();
    private final ImageView turnIndicator = new ImageView();
    private Timeline showPlayingBiboule;
    private final VBox messages = new VBox();
    private final List<Timeline> messageTimelines = new ArrayList<>();

    @Override
    public void start(GameContext gameContext, GooseVariant variant) {
        this.context = gameContext;
        this.players = variant.players();
        width = context.widthProperty().get();
        height = context.heightProperty().get();
        speed = context.settings().animationSpeedRatio();

        ImageView boardImage = new ImageView(context.assets().image("images/gooseboard.png"));
        if (!context.settings().backgroundEnabled()) {
            ColorAdjust grey = new ColorAdjust();
            grey.setSaturation(-0.7);
            boardImage.setEffect(grey);
        }
        double scale = Math.min(height * 0.9 / BoardPositions.HEIGHT, width * 0.9 / BoardPositions.WIDTH);
        double boardWidth = BoardPositions.WIDTH * scale;
        double boardHeight = BoardPositions.HEIGHT * scale;
        boardImage.setFitWidth(boardWidth);
        boardImage.setFitHeight(boardHeight);
        double xOffset = (width - boardWidth) / 2;
        double yOffset = (height - boardHeight) / 2;
        boardImage.setX(xOffset);
        boardImage.setY(yOffset);
        track = new GooseTrack(xOffset, yOffset, scale, this);

        for (int i = 0; i < players; i++) {
            ImageView picture = new ImageView(context.assets().image("images/" + COLOURS[i] + ".png"));
            picture.setFitHeight(width / 20);
            picture.setFitWidth(width / 20);
            picture.getStyleClass().add(PAWN_STYLE);
            picture.setId(PAWN_STYLE + "-" + (i + 1));
            Pawn pawn = new Pawn(i + 1, track.first());
            pawn.setMover(new PawnMover(picture, i + 1));
            pawns.add(pawn);
            pawnPictures.add(picture);
        }

        createTurnIndicator();
        createDice();

        rollPicture.setImage(context.assets().image("images/roll.png"));
        rollPicture.setFitHeight(height / 6);
        rollPicture.setFitWidth(height / 6);
        rollButton = new ProgressButton(context, rollPicture);
        rollButton.node().setLayoutX(width / 2 - rollPicture.getFitWidth() / 2);
        rollButton.node().setLayoutY(height - 1.2 * rollPicture.getFitHeight());
        rollButton.node().getStyleClass().add(ROLL_STYLE);
        // v1 ProgressButton.assignIndicatorUpdatable: 300 ms, then the fixation length.
        rollButton.arm(this::roll);
        messages.setAlignment(Pos.CENTER);

        Rectangle background = new Rectangle(0, 0, width, height);
        background.setFill(Color.GRAY);
        context.root().getChildren().addAll(background, boardImage);
        for (int i = 0; i < players; i++) {
            pawns.get(i).reset(track.first());
            context.root().getChildren().add(pawnPictures.get(i));
        }
        currentPawn = players - 1;
        context.root().getChildren().addAll(diceDisplay, rollButton.node(), turnIndicator, messages);
        endOfTurn();
    }

    /** v1 {@code showPlayingBiboule}: the pawn of the player to play grows in the middle, then goes to a corner. */
    private void createTurnIndicator() {
        turnIndicator.setImage(context.assets().image("images/" + COLOURS[0] + ".png"));
        turnIndicator.setFitHeight(width / 12);
        turnIndicator.setFitWidth(width / 12);
        turnIndicator.getStyleClass().add(TURN_STYLE);
        double centreX = width / 2 - turnIndicator.getFitWidth() / 2;
        double centreY = height / 2 - turnIndicator.getFitHeight() / 2;
        showPlayingBiboule = context.scope().animate(new Timeline(
            new KeyFrame(Duration.ZERO,
                new KeyValue(turnIndicator.layoutXProperty(), centreX),
                new KeyValue(turnIndicator.layoutYProperty(), centreY),
                new KeyValue(turnIndicator.scaleXProperty(), 2),
                new KeyValue(turnIndicator.scaleYProperty(), 2),
                new KeyValue(turnIndicator.opacityProperty(), 0)),
            new KeyFrame(Duration.seconds(2),
                new KeyValue(turnIndicator.opacityProperty(), 1, Interpolator.EASE_OUT),
                new KeyValue(turnIndicator.layoutXProperty(), centreX),
                new KeyValue(turnIndicator.layoutYProperty(), centreY),
                new KeyValue(turnIndicator.scaleXProperty(), 2),
                new KeyValue(turnIndicator.scaleYProperty(), 2)),
            new KeyFrame(Duration.seconds(3),
                new KeyValue(turnIndicator.layoutXProperty(), 11 * width / 12 - width / 25),
                new KeyValue(turnIndicator.layoutYProperty(), width / 25),
                new KeyValue(turnIndicator.scaleXProperty(), 1),
                new KeyValue(turnIndicator.scaleYProperty(), 1))));
        showPlayingBiboule.setRate(speed);
        // v1: the roll button comes back once the player to play is shown.
        showPlayingBiboule.setOnFinished(event ->
            rollButton.node().setLayoutY(height - 1.2 * rollPicture.getFitHeight()));
    }

    /** v1: two dice side by side, small in the top left corner, brought to the middle to be thrown. */
    private void createDice() {
        float dieWidth = (float) (width / 20);
        diceDisplay.setHgap(width / 20);
        for (int i = 0; i < 2; i++) {
            DieView die = new DieView(context, dieWidth);
            dice.add(die);
            diceDisplay.add(die.node(), i, 0);
        }
        moveDiceIn = context.scope().animate(new Timeline(new KeyFrame(Duration.seconds(1),
            new KeyValue(diceDisplay.layoutXProperty(), width / 2 - 3 * dieWidth, Interpolator.EASE_OUT),
            new KeyValue(diceDisplay.layoutYProperty(), height / 2 - dieWidth, Interpolator.EASE_OUT),
            new KeyValue(diceDisplay.scaleXProperty(), 1), new KeyValue(diceDisplay.scaleYProperty(), 1))));
        moveDiceOut = context.scope().animate(new Timeline(new KeyFrame(Duration.seconds(1),
            new KeyValue(diceDisplay.layoutXProperty(), -dieWidth, Interpolator.EASE_OUT),
            new KeyValue(diceDisplay.layoutYProperty(), 0, Interpolator.EASE_OUT),
            new KeyValue(diceDisplay.scaleXProperty(), 0.5), new KeyValue(diceDisplay.scaleYProperty(), 0.5))));
        moveDiceIn.setRate(speed);
        moveDiceOut.setRate(speed);
        diceDisplay.setScaleX(0.5);
        diceDisplay.setScaleY(0.5);
        diceDisplay.setLayoutX(-dieWidth);
    }

    /** v1 {@code roll}: the button goes away, the dice come to the middle and are thrown. */
    private void roll() {
        rollButton.node().setLayoutY(height * 2);
        moveDiceIn.setOnFinished(event -> {
            for (int i = 0; i < dice.size(); i++) {
                DieRoll roll = DieRoll.roll(context.random());
                rolls[i] = roll.face();
                dice.get(i).play(roll, i == 0 ? this::playTurn : null);
            }
        });
        moveDiceIn.play();
    }

    /** v1 {@code playTurn}: the dice go back and the pawn moves by their sum, which counts as goals. */
    private void playTurn() {
        moveDiceOut.play();
        int result = rolls[0] + rolls[1];
        pawns.get(currentPawn).move(result);
        for (int i = 0; i < result; i++) {
            context.stats().goalReached();
        }
    }

    private boolean isGameStuck() {
        return pawns.stream().allMatch(Pawn::isStuck);
    }

    /** v1 {@code endOfTurn}: the next player who is neither asleep nor stuck plays. */
    @Override
    public void endOfTurn() {
        if (isGameStuck()) {
            message("message.stuck");
            // v1 tried to start again here and failed (its nodes were added twice), leaving the game still: the
            // pawns are freed and put back on the first square instead, and the game goes on.
            for (Pawn pawn : pawns) {
                pawn.free();
                pawn.reset(track.first());
            }
            currentPawn = players - 1;
            endOfTurn();
            return;
        }
        Pawn pawn;
        do {
            currentPawn = (currentPawn + 1) % players;
            pawn = pawns.get(currentPawn);
            if (pawn.isStuck()) {
                message("message.stuck.player", pawn.number());
            } else if (pawn.isSleeping()) {
                message("message.asleep", pawn.number(), pawn.turnsLeftToSkip());
            }
            // v1 asked isSleeping() twice per player (here and in the body), each time one turn less: kept as is.
        } while (pawn.isSleeping() || pawn.isStuck());
        turnIndicator.setImage(context.assets().image("images/" + COLOURS[currentPawn] + ".png"));
        showPlayingBiboule.play();
        message("message.turn", pawn.number());
    }

    @Override
    public void winner(Pawn pawn) {
        message("message.wins", pawn.number());
        context.celebrate(WIN_DELAY, this::newGame);
    }

    /**
     * v1 {@code dispose} after the win transition: the pawns go back to the first square, player 1 plays next. (v1
     * also removed the message queue, so that no message showed for the rest of the game; kept here.)
     */
    private void newGame() {
        for (Pawn pawn : pawns) {
            pawn.reset(track.first());
        }
        currentPawn = 0;
        turnIndicator.setImage(context.assets().image("images/" + COLOURS[currentPawn] + ".png"));
        rollButton.node().setLayoutY(height - 1.2 * rollPicture.getFitHeight());
    }

    @Override
    public void movementSound() {
        context.audio().play("sounds/mvmt" + context.random().nextInt(6) + ".mp3");
    }

    /** v1 {@code showMessage}: a line that fades in, stays and fades out (at the animation speed). */
    @Override
    public void message(String key, Object... values) {
        Text line = new Text(0, height / 3, fill(context.translations().text(key), values));
        line.setTextAlignment(TextAlignment.CENTER);
        line.setFill(Color.WHITE);
        line.setFont(new Font(height / 10));
        line.setWrappingWidth(width);
        line.setOpacity(0);
        line.getStyleClass().add(MESSAGE_STYLE);
        messages.getChildren().add(line);
        Timeline show = idleMessageTimeline();
        show.getKeyFrames().setAll(
            new KeyFrame(Duration.seconds(0.3), new KeyValue(line.opacityProperty(), 1)),
            new KeyFrame(Duration.seconds(4), new KeyValue(line.opacityProperty(), 1)),
            new KeyFrame(Duration.seconds(4.3), new KeyValue(line.opacityProperty(), 0)));
        show.setRate(speed);
        show.setOnFinished(event -> messages.getChildren().remove(line));
        show.playFromStart();
    }

    /** The v1 {@code String.format} of the messages: each {@code %d} (or {@code %s}) in turn takes a value. */
    static String fill(String text, Object... values) {
        StringBuilder result = new StringBuilder();
        int from = 0;
        for (Object value : values) {
            int d = text.indexOf("%d", from);
            int s = text.indexOf("%s", from);
            int at = d < 0 ? s : s < 0 ? d : Math.min(d, s);
            if (at < 0) {
                break;
            }
            result.append(text, from, at).append(value);
            from = at + 2;
        }
        return result.append(text.substring(from)).toString();
    }

    private Timeline idleMessageTimeline() {
        for (Timeline timeline : messageTimelines) {
            if (timeline.getStatus() != Animation.Status.RUNNING) {
                return timeline;
            }
        }
        Timeline timeline = context.scope().animate(new Timeline());
        messageTimelines.add(timeline);
        return timeline;
    }

    /** Moves a pawn's picture: a pause before the first step of a throw, 0.5 s per square, at the animation speed. */
    private final class PawnMover implements Pawn.Mover {
        private final ImageView picture;
        private final double offsetX;
        private final double offsetY;
        private final Timeline walk = context.scope().animate(new Timeline());

        PawnMover(ImageView picture, int number) {
            this.picture = picture;
            // v1: each pawn stands a little aside, so that pawns on the same square stay visible.
            offsetX = Math.cos(number * 2 * Math.PI / 5) * 10;
            offsetY = Math.sin(number * 2 * Math.PI / 5) * 10;
        }

        @Override
        public void moveTo(Square square, boolean first, Runnable then) {
            double x = square.x() - picture.getFitWidth() / 2 + offsetX;
            double y = square.y() - picture.getFitHeight() / 2 + offsetY;
            walk.stop();
            KeyFrame arrive = new KeyFrame(Duration.seconds(first ? 1 : 0.5),
                new KeyValue(picture.xProperty(), x, Interpolator.EASE_BOTH),
                new KeyValue(picture.yProperty(), y, Interpolator.EASE_BOTH));
            if (first) {
                walk.getKeyFrames().setAll(new KeyFrame(Duration.seconds(0.5),
                    new KeyValue(picture.xProperty(), picture.getX()),
                    new KeyValue(picture.yProperty(), picture.getY())), arrive);
            } else {
                walk.getKeyFrames().setAll(arrive);
            }
            walk.setRate(speed);
            walk.setOnFinished(event -> then.run());
            walk.playFromStart();
        }

        @Override
        public void place(Square square) {
            walk.stop();
            picture.setX(square.x() - picture.getFitWidth() / 2);
            picture.setY(square.y() - picture.getFitHeight() / 2);
        }
    }
}
