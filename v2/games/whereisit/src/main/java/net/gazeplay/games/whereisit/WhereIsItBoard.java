package net.gazeplay.games.whereisit;

import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Bounds;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;
import net.gazeplay.games.whereisit.logic.CardGrid;
import net.gazeplay.games.whereisit.logic.GameType;
import net.gazeplay.games.whereisit.logic.LevelAdapter;
import net.gazeplay.games.whereisit.logic.Round;
import net.gazeplay.games.whereisit.logic.RoundPlanner;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.GameContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A WhereIsIt game (v1 {@code WhereIsIt}): the question is shown in the middle and spoken, then it moves under
 * the cards; the player looks at the card that answers it. A wrong card fades under a cross (the question is
 * spoken again); the right one grows to fill the screen, then the win transition and a new round.
 *
 * <p>Animations are created once and reused by every round; the cards are new nodes at each round (as in v1),
 * their gaze registrations closed when the round ends.
 */
final class WhereIsItBoard {

    /** Style class of the question. */
    static final String QUESTION_STYLE = "whereisit-question";
    /** v1 {@code QUESTION_LENGTH} default (not among the v2 settings): the question stays this long, then moves. */
    static final double QUESTION_MILLIS = 5000;
    /** v1 {@code QUESTION_REASKED_ON_FAIL} default (not among the v2 settings). */
    private static final boolean QUESTION_REASKED_ON_FAIL = true;
    /** v1 {@code onGameStarted(2000)}: the mouse is ignored for 2 s once the cards appear (not the eye tracker). */
    private static final java.time.Duration MOUSE_PAUSE = java.time.Duration.ofSeconds(2);
    /** v1 {@code playWinTransition(500, ...)}. */
    private static final java.time.Duration WIN_DELAY = java.time.Duration.ofMillis(500);
    private static final double ZOOM_MILLIS = 1000;
    private static final double WRONG_FADE_MILLIS = 1500;
    private static final double CROSS_FADE_MILLIS = 650;
    /** v1 style {@code #titleB} / {@code #titleW}: 60 px, family of the v1 root style. */
    private static final Font QUESTION_FONT = Font.font("sans-serif", 60);

    private final GameContext context;
    private final WhereIsItVariant variant;
    private final LevelAdapter levels = new LevelAdapter();
    private final Optional<String> voiceLanguage;
    private final TranslateTransition questionMove;
    private final TranslateTransition zoomMove;
    private final ScaleTransition zoomScale;
    private final ParallelTransition zoom;
    /** One per card position: the picture fades, the cross appears. */
    private final List<ParallelTransition> wrongFades = new ArrayList<>();

    private List<PictureCard> cards = List.of();
    private Text question;
    private Round round;
    private boolean found;

    WhereIsItBoard(GameContext context, WhereIsItVariant variant) {
        this.context = context;
        this.variant = variant;
        this.voiceLanguage = RoundPlanner.voiceLanguage(context.settings().locale());
        this.questionMove = context.scope().animate(new TranslateTransition(Duration.millis(QUESTION_MILLIS / 2)));
        this.questionMove.setDelay(Duration.millis(QUESTION_MILLIS));
        this.zoomMove = new TranslateTransition(Duration.millis(ZOOM_MILLIS));
        this.zoomScale = new ScaleTransition(Duration.millis(ZOOM_MILLIS));
        this.zoom = context.scope().animate(new ParallelTransition(zoomMove, zoomScale));
        for (int card = 0; card < variant.rows() * variant.columns(); card++) {
            FadeTransition picture = new FadeTransition(Duration.millis(WRONG_FADE_MILLIS));
            picture.setFromValue(1);
            // Not zero: the picture stays visible under its cross.
            picture.setToValue(0.2);
            FadeTransition cross = new FadeTransition(Duration.millis(CROSS_FADE_MILLIS));
            cross.setFromValue(0);
            cross.setToValue(1);
            wrongFades.add(context.scope().animate(new ParallelTransition(picture, cross)));
        }
    }

    void start() {
        questionMove.setOnFinished(event -> showCards());
        context.scope().onClose(() -> context.root().setDisable(false));
        newRound();
    }

    /** v1 {@code launch}. */
    private void newRound() {
        clearRound();
        levels.beforeRound(context.stats().goalsReachedProperty().get());
        CardGrid grid = new CardGrid(variant.rows(), variant.columns(), context.widthProperty().get(),
            context.heightProperty().get());
        GameType type = variant.type();
        round = RoundPlanner.plan(type, grid.cards(), levels.level(), voiceLanguage, context.random());
        found = false;

        Image cross = context.assets().image("images/error.png");
        List<PictureCard> next = new ArrayList<>(grid.cards());
        for (int index = 0; index < grid.cards(); index++) {
            boolean winner = index == round.winner();
            String path = round.pictures().get(index);
            // Decoded at the size shown: the card, or the whole screen for the card to find (it grows at the end).
            double scale = winner ? grid.zoom() : 1;
            Image image = context.assets().image(path, grid.cardWidth() * scale, grid.cardHeight() * scale);
            next.add(new PictureCard(index, winner, image, type.kind() == GameType.Kind.COLORS, cross,
                grid.x(index), grid.y(index), grid.cardWidth(), grid.cardHeight()));
        }
        cards = next;
        showQuestion(grid);
    }

    /** v1 {@code createQuestionTransition}. */
    private void showQuestion(CardGrid grid) {
        Text text = new Text(context.translations().text(round.questionKey()));
        // v1 measured the text before its 60 px style applied: the default font.
        Bounds measured = text.getBoundsInParent();
        text.setX(grid.questionX(measured.getWidth()));
        text.setY(grid.questionY(measured.getHeight()));
        text.setFont(QUESTION_FONT);
        text.setFill(context.settings().backgroundStyle() == BackgroundStyle.LIGHT ? Color.BLACK : Color.WHITE);
        text.setTextAlignment(TextAlignment.CENTER);
        text.getStyleClass().add(QUESTION_STYLE);
        question = text;
        context.root().getChildren().add(text);

        questionMove.setNode(text);
        questionMove.setToY(grid.questionDrop(measured.getHeight()));
        questionMove.playFromStart();
        round.sound().ifPresent(context.audio()::play);
    }

    /** End of the question's move: the cards appear and can be chosen. */
    private void showCards() {
        context.root().getChildren().addAll(cards);
        question.toFront();
        context.root().setDisable(true);
        context.scope().after(MOUSE_PAUSE, () -> context.root().setDisable(false));
        for (PictureCard card : cards) {
            card.arm(context, () -> chosen(card));
        }
    }

    private void chosen(PictureCard card) {
        if (found) {
            return;
        }
        card.disarm();
        if (card.winner()) {
            found(card);
        } else {
            wrong(card);
        }
    }

    /** v1 {@code onCorrectCardSelected}. */
    private void found(PictureCard card) {
        found = true;
        levels.rightChosen();
        context.stats().goalReached();
        List<PictureCard> others = new ArrayList<>();
        for (PictureCard other : cards) {
            if (other != card) {
                other.disarm();
                others.add(other);
            }
        }
        context.root().getChildren().removeAll(others);
        card.toFront();

        CardGrid grid = new CardGrid(variant.rows(), variant.columns(), context.widthProperty().get(),
            context.heightProperty().get());
        zoomMove.setNode(card.picture());
        zoomMove.setByX(grid.zoomShiftX(card.index()));
        zoomMove.setByY(grid.zoomShiftY(card.index()));
        zoomScale.setNode(card.picture());
        zoomScale.setByX(grid.zoom() - 1);
        zoomScale.setByY(grid.zoom() - 1);
        zoom.setOnFinished(event -> context.celebrate(WIN_DELAY, this::newRound));
        zoom.playFromStart();
    }

    /** v1 {@code onWrongCardSelected}. */
    private void wrong(PictureCard card) {
        levels.wrongChosen();
        card.error().toFront();
        card.error().setOpacity(0);
        card.error().setVisible(true);
        ParallelTransition fade = wrongFades.get(card.index());
        fade.stop();
        ((FadeTransition) fade.getChildren().get(0)).setNode(card.picture());
        ((FadeTransition) fade.getChildren().get(1)).setNode(card.error());
        Optional<String> sound = round.sound();
        fade.setOnFinished(event -> {
            if (QUESTION_REASKED_ON_FAIL) {
                sound.ifPresent(context.audio()::play);
            }
        });
        fade.playFromStart();
    }

    /** v1 {@code dispose} and {@code gameContext.clear()} between two rounds. */
    private void clearRound() {
        questionMove.stop();
        zoom.stop();
        zoom.setOnFinished(null);
        for (ParallelTransition fade : wrongFades) {
            fade.stop();
            fade.setOnFinished(null);
            ((FadeTransition) fade.getChildren().get(0)).setNode(null);
            ((FadeTransition) fade.getChildren().get(1)).setNode(null);
        }
        zoomMove.setNode(null);
        zoomScale.setNode(null);
        questionMove.setNode(null);
        for (PictureCard card : cards) {
            card.disarm();
        }
        context.root().getChildren().removeAll(cards);
        if (question != null) {
            context.root().getChildren().remove(question);
            question = null;
        }
        cards = List.of();
    }
}
