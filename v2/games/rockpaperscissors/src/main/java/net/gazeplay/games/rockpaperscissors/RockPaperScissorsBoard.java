package net.gazeplay.games.rockpaperscissors;

import javafx.animation.PauseTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.SequentialTransition;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundImage;
import javafx.scene.layout.BackgroundPosition;
import javafx.scene.layout.BackgroundRepeat;
import javafx.scene.layout.BackgroundSize;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Pane;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.util.Duration;
import net.gazeplay.games.rockpaperscissors.logic.HandSign;
import net.gazeplay.games.rockpaperscissors.logic.Match;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.Translations;

import java.util.ArrayList;
import java.util.List;

/**
 * The v1 screen ({@code RockPaperScissorsGame}): the park, the scores at the top left, the opponent's sign at
 * the top, the three signs of the player at the bottom, and the thumb (up or down) of a hidden-opponent round.
 *
 * <p>Phases where the buttons do not react, as in v1:
 * <ul>
 *   <li>visible opponent: a sign that does not win goes away; a winning sign removes all three until the win
 *       transition has played and the next round starts;</li>
 *   <li>hidden opponent: the two other signs go away and the chosen one stays shown but inactive while the
 *       thumb animation (3 s) or the draw pause (1.5 s) plays. v1 made the chosen sign mouse-transparent, which
 *       stopped the mouse only: an eye tracker leaving and coming back during the animation could choose it
 *       again and count the round twice. It is disabled instead, for both channels.</li>
 * </ul>
 */
final class RockPaperScissorsBoard {

    /** Style class of the opponent's sign; its user data is the {@link HandSign} shown. */
    static final String OPPONENT_STYLE_CLASS = "rps-opponent";
    /** Style class of the thumb of a hidden-opponent round; its user data is {@code true} for a won round. */
    static final String THUMB_STYLE_CLASS = "rps-thumb";
    /** Style class of the player's score. */
    static final String PLAYER_SCORE_STYLE_CLASS = "rps-player-score";
    /** Style class of the opponent's score (hidden opponent) or of the rounds to win (visible opponent). */
    static final String OPPONENT_SCORE_STYLE_CLASS = "rps-opponent-score";

    private static final String BACKGROUND = "images/park.jpg";
    private static final String THUMBS_UP = "images/thumbs-up.png";
    private static final String THUMBS_DOWN = "images/thumbs-down.png";
    private static final Duration SCALE_STEP = Duration.millis(1000);
    private static final Duration DRAW_PAUSE = Duration.millis(1500);
    /** v1: the font size is the height of the game area / 25. */
    private static final double FONT_DIVISOR = 25;

    private final GameContext context;
    private final RockPaperScissorsVariant variant;
    private final Match match;
    private final IntegerProperty playerScore = new SimpleIntegerProperty(0);
    private final IntegerProperty opponentScore = new SimpleIntegerProperty(0);
    private final List<HandButton> buttons = new ArrayList<>();
    private final ImageView opponent = new ImageView();
    private final ImageView thumb = new ImageView();
    private final SequentialTransition winLossAnimation;
    private final PauseTransition drawPause;
    private Image opponentUnknown;

    RockPaperScissorsBoard(GameContext context, RockPaperScissorsVariant variant) {
        this.context = context;
        this.variant = variant;
        this.match = new Match(variant.opponentVisible(), variant.roundsToWin(), context.random());
        this.winLossAnimation = context.scope().animate(new SequentialTransition(
            scale(0, 1.2), scale(1.2, 0.3), scale(0.3, 1)));
        winLossAnimation.setOnFinished(event -> {
            if (match.opponentScore() == match.roundsToWin()) {
                context.endRound();
            } else {
                newRound();
            }
        });
        this.drawPause = context.scope().animate(new PauseTransition(DRAW_PAUSE));
        drawPause.setOnFinished(event -> newRound());
    }

    private ScaleTransition scale(double from, double to) {
        ScaleTransition transition = new ScaleTransition(SCALE_STEP, thumb);
        transition.setFromX(from);
        transition.setFromY(from);
        transition.setToX(to);
        transition.setToY(to);
        return transition;
    }

    void start() {
        Pane root = context.root();
        root.getChildren().add(background());
        root.getChildren().add(scores());
        root.getChildren().add(opponent());
        for (HandSign sign : HandSign.playable()) {
            HandButton button = new HandButton(context, sign, this::chosen);
            buttons.add(button);
            root.getChildren().add(button.node());
        }
        root.getChildren().add(thumb());
        newRound();
    }

    /** v1 {@code createBackground}: the park, centred, covering the game area (whatever the background setting). */
    private Pane background() {
        Pane background = new Pane();
        background.setMouseTransparent(true);
        background.prefWidthProperty().bind(context.widthProperty());
        background.prefHeightProperty().bind(context.heightProperty());
        background.setBackground(new Background(new BackgroundImage(context.assets().image(BACKGROUND),
            BackgroundRepeat.NO_REPEAT, BackgroundRepeat.NO_REPEAT, BackgroundPosition.CENTER,
            new BackgroundSize(BackgroundSize.AUTO, BackgroundSize.AUTO, false, false, false, true))));
        return background;
    }

    /** v1 {@code createScoreTexts}. */
    private GridPane scores() {
        Translations texts = context.translations();
        ObjectProperty<Font> font = new SimpleObjectProperty<>(Font.font(context.heightProperty().get() / FONT_DIVISOR));
        context.scope().listen(context.heightProperty(),
            (observable, before, height) -> font.set(Font.font(height.doubleValue() / FONT_DIVISOR)));

        GridPane grid = new GridPane();
        grid.setPadding(new Insets(5, 0, 0, 10));
        grid.setHgap(15);
        boolean visible = variant.opponentVisible();
        int scoreRow = visible ? 0 : 2;

        grid.add(text(texts.text("scores") + texts.text("colon"), font), 0, scoreRow);
        Text player = text("", font);
        player.textProperty().bind(playerScore.asString());
        player.getStyleClass().add(PLAYER_SCORE_STYLE_CLASS);
        GridPane.setHalignment(player, visible ? HPos.LEFT : HPos.RIGHT);
        grid.add(player, 1, scoreRow);
        grid.add(text("/", font), 2, scoreRow);
        Text other = text(Integer.toString(variant.roundsToWin()), font);
        other.getStyleClass().add(OPPONENT_SCORE_STYLE_CLASS);
        grid.add(other, 3, scoreRow);

        if (!visible) {
            other.textProperty().bind(opponentScore.asString());
            grid.add(text(texts.text("playoff." + variant.name()), font), 0, 0, 5, 1);
            // v1: the user name of the profile, or "Player" without one.
            String userName = context.settings().userName();
            grid.add(text(userName.isEmpty() ? texts.text("player") : userName, font), 1, 1);
            grid.add(text(texts.text("opponent"), font), 3, 1);
            grid.add(text("/", font), 2, 1);
        }
        return grid;
    }

    private static Text text(String content, ObjectProperty<Font> font) {
        Text text = new Text(content);
        text.fontProperty().bind(font);
        return text;
    }

    /** v1 {@code createOpponentHandSign}: a sixth of the width, centred at a quarter of the height. */
    private ImageView opponent() {
        opponentUnknown = context.assets().image(HandSign.UNKNOWN.picture());
        opponent.setMouseTransparent(true);
        opponent.getStyleClass().add(OPPONENT_STYLE_CLASS);
        opponent.fitWidthProperty().bind(context.widthProperty().divide(6));
        opponent.fitHeightProperty().bind(context.widthProperty().divide(6)
            .multiply(opponentUnknown.getHeight()).divide(opponentUnknown.getWidth()));
        opponent.layoutXProperty().bind(context.widthProperty().divide(2).subtract(opponent.fitWidthProperty().divide(2)));
        opponent.layoutYProperty().bind(context.heightProperty().divide(4).subtract(opponent.fitHeightProperty().divide(2)));
        showOpponent(HandSign.UNKNOWN);
        return opponent;
    }

    private void showOpponent(HandSign sign) {
        opponent.setImage(sign == HandSign.UNKNOWN ? opponentUnknown : context.assets().image(sign.picture()));
        opponent.setUserData(sign);
    }

    /** v1 {@code createThumbSignal}: half the height, centred, hidden until a hidden-opponent round ends. */
    private ImageView thumb() {
        Image up = context.assets().image(THUMBS_UP);
        thumb.setImage(up);
        thumb.setMouseTransparent(true);
        thumb.setVisible(false);
        thumb.getStyleClass().add(THUMB_STYLE_CLASS);
        thumb.fitHeightProperty().bind(context.heightProperty().divide(2));
        thumb.fitWidthProperty().bind(context.heightProperty().divide(2).multiply(up.getWidth()).divide(up.getHeight()));
        thumb.layoutXProperty().bind(context.widthProperty().divide(2).subtract(thumb.fitWidthProperty().divide(2)));
        thumb.layoutYProperty().bind(context.heightProperty().divide(2).subtract(thumb.fitHeightProperty().divide(2)));
        return thumb;
    }

    /** v1 {@code launch}: the opponent draws (visible) or hides its sign, every button is active again. */
    private void newRound() {
        thumb.setVisible(false);
        showOpponent(match.newRound());
        for (HandButton button : buttons) {
            button.activate();
        }
    }

    /** v1 handler of the buttons. */
    private void chosen(HandSign sign) {
        Match.Outcome outcome = match.choose(sign);
        playerScore.set(match.playerScore());
        opponentScore.set(match.opponentScore());
        if (!match.opponentVisible()) {
            showOpponent(match.opponentSign());
        }
        for (HandButton button : buttons) {
            boolean isChosen = button.sign() == sign;
            if (!match.opponentVisible()) {
                if (isChosen) {
                    button.freeze();
                } else {
                    button.remove();
                }
            } else if (isChosen || outcome.endsRound()) {
                button.remove();
            }
        }
        switch (outcome) {
            case GAME_WON -> context.celebrate(context::endRound);
            case ROUND_WON -> {
                if (match.opponentVisible()) {
                    context.celebrate(this::newRound);
                } else {
                    showThumb(true);
                }
            }
            case ROUND_LOST, GAME_LOST -> showThumb(false);
            case DRAW -> drawPause.playFromStart();
            case NOT_A_WIN -> {
                // Visible opponent: the player tries another sign.
            }
        }
        context.stats().goalReached();
    }

    private void showThumb(boolean won) {
        thumb.setImage(context.assets().image(won ? THUMBS_UP : THUMBS_DOWN));
        thumb.setUserData(won);
        thumb.setVisible(true);
        winLossAnimation.playFromStart();
    }
}
