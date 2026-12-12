package net.gazeplay.games.horses;

import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;
import net.gazeplay.games.horses.logic.Boards;
import net.gazeplay.games.horses.logic.DieRoll;
import net.gazeplay.games.horses.logic.Pawn;
import net.gazeplay.games.horses.logic.Square;
import net.gazeplay.games.horses.logic.Team;
import net.gazeplay.games.horses.logic.Track;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.ProgressButton;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The game of little horses (v1 {@code horses.Horses}): the players choose their teams by looking at the big corners
 * of the board, then take turns rolling the 3D die (a gauge button in the middle) and choosing the pawn to move. A 6
 * brings a pawn onto the track and plays again; a pawn landing on an opponent sends it home; the final path needs
 * the exact numbers; the first pawn in the centre wins.
 */
final class HorsesBoard implements Square.Game {

    static final String TEAM_STYLE = "horses-team";
    static final String ROLL_STYLE = "horses-roll";
    static final String SELECTOR_STYLE = "horses-selector";
    static final String PAWN_STYLE = "horses-pawn";
    static final String MESSAGE_STYLE = "horses-message";

    /** v1 {@code playWinTransition(100, ...)}. */
    private static final java.time.Duration WIN_DELAY = java.time.Duration.ofMillis(100);
    private static final Map<Team, Color> FONT_COLOURS = Map.of(Team.BLUE, Color.LIGHTBLUE, Team.YELLOW, Color.GOLD,
        Team.RED, Color.INDIANRED, Team.GREEN, Color.LIGHTGREEN);

    private final GameContext context;
    private final Boards.Board board;
    private final int players;
    private double width;
    private double height;
    private double cell;
    private Track track;

    private final Group backgroundLayer = new Group();
    private final Group foregroundLayer = new Group();
    private final VBox messages = new VBox();
    private final List<Timeline> messageTimelines = new ArrayList<>();

    private DieView die;
    private final StackPane diceContainer = new StackPane();
    private ProgressButton rollButton;
    private final ImageView rollPicture = new ImageView();
    private final Map<Team, Image> rollImages = new EnumMap<>(Team.class);
    private int diceOutcome;

    private final List<ProgressButton> teamChoosers = new ArrayList<>();
    private final List<Team> chosenTeams = new ArrayList<>();
    private int currentTeam;
    private final Map<Team, List<PawnView>> pawns = new EnumMap<>(Team.class);

    HorsesBoard(GameContext context, Boards.Kind kind, int players) {
        this.context = context;
        this.board = Boards.of(kind);
        this.players = players;
    }

    void start() {
        width = context.widthProperty().get();
        height = context.heightProperty().get();
        messages.setAlignment(Pos.CENTER);
        context.root().getChildren().addAll(backgroundLayer, messages, foregroundLayer);

        int perSide = board.elementsPerSide();
        double imageSize = Math.min(height, width);
        cell = imageSize / perSide;
        double xOffset = (width - imageSize) / 2;
        double yOffset = (height - imageSize) / 2;
        ImageView boardImage = new ImageView(context.assets().image(board.image()));
        boardImage.setFitHeight(imageSize);
        boardImage.setFitWidth(imageSize);
        boardImage.setX(xOffset);
        boardImage.setY(yOffset);
        backgroundLayer.getChildren().add(boardImage);

        die = new DieView(context, (float) cell / 2);
        diceContainer.getChildren().add(die.node());
        double diePosition = imageSize / 2 - cell / 2;
        diceContainer.setLayoutX(xOffset + diePosition);
        diceContainer.setLayoutY(yOffset + diePosition);

        rollButton = new ProgressButton(context, rollPicture);
        rollButton.node().getStyleClass().add(ROLL_STYLE);
        rollPicture.setFitHeight(height / 6);
        rollPicture.setFitWidth(height / 6);
        // v1 ProgressButton.assignIndicatorUpdatable: 300 ms, then the fixation length.
        rollButton.arm(() -> {
            roll();
            context.stats().goalReached();
        });

        track = new Track(board, xOffset, yOffset, imageSize, this);
        int elementOffset = (perSide - 3) / 2 + 3;
        Map<Team, double[]> chooserPlaces = Map.of(
            Team.YELLOW, new double[] {xOffset, yOffset},
            Team.BLUE, new double[] {xOffset + elementOffset * cell, yOffset},
            Team.RED, new double[] {xOffset + elementOffset * cell, yOffset + elementOffset * cell},
            Team.GREEN, new double[] {xOffset, yOffset + elementOffset * cell});
        double chooserSize = (perSide - 3d) / 2d * cell;
        for (Team team : Team.values()) {
            ProgressButton chooser = new ProgressButton(context, new ImageView());
            chooser.node().setPrefSize(chooserSize, chooserSize);
            chooser.node().setLayoutX(chooserPlaces.get(team)[0]);
            chooser.node().setLayoutY(chooserPlaces.get(team)[1]);
            chooser.node().getStyleClass().add(TEAM_STYLE);
            chooser.node().setId(TEAM_STYLE + "-" + team);
            chooser.arm(() -> {
                foregroundLayer.getChildren().remove(chooser.node());
                selectTeam(team);
            });
            foregroundLayer.getChildren().add(chooser.node());
            teamChoosers.add(chooser);
            rollImages.put(team, context.assets().image("images/roll" + team + ".png"));
        }
        showMessage(Color.WHITE, text("message.select.teams", null));
    }

    /** v1 {@code selectTeam}: the team's pawns appear at their places off the track. */
    private void selectTeam(Team team) {
        chosenTeams.add(team);
        List<PawnView> views = new ArrayList<>();
        Image picture = context.assets().image("images/" + team + ".png");
        Image selector = context.assets().image("images/selector.png");
        for (double[] place : track.spawnPoints(team)) {
            views.add(new PawnView(team, picture, selector, place, views.size()));
        }
        pawns.put(team, views);
        if (chosenTeams.size() >= players) {
            teamChoosers.forEach(chooser -> {
                chooser.disarm();
                foregroundLayer.getChildren().remove(chooser.node());
            });
            foregroundLayer.getChildren().add(rollButton.node());
            currentTeam = -1;
            endOfTurn();
        } else {
            showMessage(Color.WHITE, text("message.more.teams", players - chosenTeams.size()));
        }
    }

    /** v1 {@code roll}: the roll button goes away and the die is thrown. */
    private void roll() {
        foregroundLayer.getChildren().remove(rollButton.node());
        foregroundLayer.getChildren().add(diceContainer);
        rollButton.node().setLayoutX(-1000);
        rollButton.node().setLayoutY(-1000);
        DieRoll roll = DieRoll.roll(context.random());
        diceOutcome = roll.face();
        die.play(roll, this::showMovablePawns);
    }

    /** v1 {@code showMovablePawns}: the pawns that may move get their gauge button. */
    private void showMovablePawns() {
        Team team = chosenTeams.get(currentTeam);
        List<PawnView> current = pawns.get(team);
        int blocked = 0;
        for (PawnView view : current) {
            Pawn pawn = view.pawn;
            if (!pawn.isOnTrack() && diceOutcome == 6 && !track.startSquare(team).isOccupied()) {
                view.activate(() -> {
                    deactivatePawns();
                    pawn.spawn();
                });
            } else if (pawn.isOnTrack() && pawn.canMove(diceOutcome)) {
                int outcome = diceOutcome;
                view.activate(() -> {
                    deactivatePawns();
                    pawn.move(outcome);
                });
            } else {
                blocked++;
            }
        }
        if (blocked == current.size()) {
            showMessage(currentColour(), text("message.no.move", null));
            endOfTurn();
        } else {
            showMessage(currentColour(), text("message.select.pawn", null));
        }
    }

    private void deactivatePawns() {
        pawns.get(chosenTeams.get(currentTeam)).forEach(PawnView::deactivate);
    }

    private Color currentColour() {
        return FONT_COLOURS.get(chosenTeams.get(currentTeam));
    }

    /** v1 {@code endOfTurn}: the next team plays, unless a 6 was rolled. */
    @Override
    public void endOfTurn() {
        if (diceOutcome != 6) {
            currentTeam = (currentTeam + 1) % players;
            showMessage(currentColour(), text("message.turn", teamName(chosenTeams.get(currentTeam))));
        } else {
            showMessage(currentColour(), text("message.play.again", null));
        }
        rollPicture.setImage(rollImages.get(chosenTeams.get(currentTeam)));
        rollButton.node().setLayoutX(width / 2 - rollPicture.getFitWidth() / 2);
        rollButton.node().setLayoutY(height / 2 - rollPicture.getFitHeight() / 2);
        foregroundLayer.getChildren().remove(diceContainer);
        if (!foregroundLayer.getChildren().contains(rollButton.node())) {
            foregroundLayer.getChildren().add(rollButton.node());
        }
    }

    /** v1 {@code win}: a message, the win transition, then the end of the round. */
    @Override
    public void win(Pawn pawn) {
        showMessage(currentColour(), text("message.wins", teamName(chosenTeams.get(currentTeam))));
        context.celebrate(WIN_DELAY, context::endRound);
    }

    private String teamName(Team team) {
        return context.translations().text("team." + team);
    }

    /**
     * A v1 message: its text with its {@code %d} or {@code %s} replaced by {@code value}. Formatted here because some
     * v1 translations use {@code %d} for a team name, which made v1 fail in those languages.
     */
    private String text(String key, Object value) {
        String message = context.translations().text(key);
        if (value == null) {
            return message;
        }
        int at = message.indexOf("%d");
        if (at < 0) {
            at = message.indexOf("%s");
        }
        return at < 0 ? message : message.substring(0, at) + value + message.substring(at + 2);
    }

    /** v1 {@code showMessage}: a line that fades in, stays 4 s and fades out, under the previous ones. */
    private void showMessage(Color colour, String message) {
        Text line = new Text(0, height / 3, message);
        line.setTextAlignment(TextAlignment.CENTER);
        line.setFill(colour);
        line.setFont(new Font(height / 10));
        line.setStyle("-fx-stroke: black; -fx-stroke-width: 3;");
        line.setWrappingWidth(width);
        line.setOpacity(0);
        line.getStyleClass().add(MESSAGE_STYLE);
        messages.getChildren().add(line);
        Timeline show = idleMessageTimeline();
        show.getKeyFrames().setAll(
            new KeyFrame(Duration.seconds(0.3), new KeyValue(line.opacityProperty(), 1)),
            new KeyFrame(Duration.seconds(4), new KeyValue(line.opacityProperty(), 1)),
            new KeyFrame(Duration.seconds(4.3), new KeyValue(line.opacityProperty(), 0)));
        show.setOnFinished(event -> messages.getChildren().remove(line));
        show.playFromStart();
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

    /** A pawn on the screen: its picture (behind) and its selection button (in front, away when not selectable). */
    private final class PawnView implements Pawn.Mover {
        private final Pawn pawn;
        private final ImageView picture;
        private final ProgressButton button;
        private final double homeX;
        private final double homeY;
        private final Timeline walk = context.scope().animate(new Timeline());

        PawnView(Team team, Image image, Image selector, double[] place, int index) {
            pawn = new Pawn(team, track.startSquare(team));
            pawn.setMover(this);
            homeX = place[0];
            homeY = place[1];
            picture = new ImageView(image);
            picture.setFitHeight(cell);
            picture.setFitWidth(cell);
            picture.setLayoutX(homeX);
            picture.setLayoutY(homeY);
            picture.getStyleClass().add(PAWN_STYLE);
            picture.setId(PAWN_STYLE + "-" + team + "-" + index);
            ImageView ring = new ImageView(selector);
            ring.setFitHeight(cell);
            ring.setFitWidth(cell);
            button = new ProgressButton(context, ring);
            button.node().setLayoutX(homeX);
            button.node().setLayoutY(homeY);
            button.node().getStyleClass().add(SELECTOR_STYLE);
            button.node().setId(SELECTOR_STYLE + "-" + team + "-" + index);
            // v1 disable(): invisible and ignoring the gaze until the pawn can first be chosen.
            button.node().setOpacity(0);
            button.node().setDisable(true);
            backgroundLayer.getChildren().add(picture);
            foregroundLayer.getChildren().add(button.node());
        }

        /** v1 {@code Pawn.activate}: the gauge button comes over the pawn. */
        void activate(Runnable action) {
            button.arm(action);
            button.node().setOpacity(1);
            button.gauge().setOpacity(0);
            button.node().setDisable(false);
            button.node().setLayoutX(picture.getLayoutX());
            button.node().setLayoutY(picture.getLayoutY());
        }

        /** v1 {@code Pawn.deactivate}: the button is moved away (it stays armed). */
        void deactivate() {
            button.node().setLayoutX(-1000);
            button.node().setLayoutY(-1000);
        }

        @Override
        public void moveTo(double x, double y, Runnable then) {
            walk.stop();
            walk.getKeyFrames().setAll(new KeyFrame(Duration.seconds(0.5),
                new KeyValue(picture.layoutXProperty(), x - picture.getFitWidth() / 2, Interpolator.EASE_BOTH),
                new KeyValue(picture.layoutYProperty(), y - picture.getFitHeight() / 2, Interpolator.EASE_BOTH)));
            walk.setOnFinished(event -> then.run());
            walk.playFromStart();
        }

        @Override
        public void backToStart() {
            walk.stop();
            walk.getKeyFrames().setAll(new KeyFrame(Duration.seconds(0.5),
                new KeyValue(picture.layoutXProperty(), homeX, Interpolator.EASE_BOTH),
                new KeyValue(picture.layoutYProperty(), homeY, Interpolator.EASE_BOTH)));
            walk.setOnFinished(null);
            walk.playFromStart();
        }
    }
}
