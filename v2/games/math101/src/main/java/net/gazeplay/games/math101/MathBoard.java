package net.gazeplay.games.math101;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.scene.Group;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.effect.DropShadow;
import javafx.scene.image.Image;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.util.Duration;
import net.gazeplay.games.math101.logic.MathGameType;
import net.gazeplay.games.math101.logic.MathLayout;
import net.gazeplay.games.math101.logic.Question;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazeRegistration;

import java.util.ArrayList;
import java.util.List;

/**
 * The five Math101 games (v1 {@code math101.Math101} and {@code Card}): a formula on the blackboard, three cards
 * below; looking at the card with the answer turns it into a green tick that grows, then the win transition and a
 * new question. A wrong card shows a red cross and fades out.
 */
final class MathBoard {

    static final String CARD_STYLE = "math101-card";
    static final String GAUGE_STYLE = "math101-gauge";
    static final String FORMULA_STYLE = "math101-formula";

    /** v1 {@code onGameStarted(2000)}: the game area ignores the mouse for 2 s (not the eye tracker). */
    private static final java.time.Duration START_DELAY = java.time.Duration.ofSeconds(2);
    /** v1 {@code playWinTransition(500, ...)}. */
    private static final java.time.Duration WIN_DELAY = java.time.Duration.ofMillis(500);
    /** v1 font, missing on most systems (JavaFX then uses its default font at that size). */
    private static final String FONT = "Tsukushi A Round Gothic Bold";
    /** v1: a looked-at card grows by 5 %; the right card then by 15 % in 1 s. */
    private static final double HOVER_ZOOM = 1.05f;
    private static final double WIN_ZOOM = 1.15;

    private final GameContext context;
    private final MathGameType type;
    private final int max;
    private final MathLayout layout;
    private final List<GazeRegistration> registrations = new ArrayList<>();
    private final List<Card> cards = new ArrayList<>();
    private Timeline winZoom;
    private final List<Timeline> fades = new ArrayList<>();

    MathBoard(GameContext context, MathGameType type, int max) {
        this.context = context;
        this.type = type;
        this.max = max;
        this.layout = new MathLayout(context.widthProperty().get(), context.heightProperty().get());
    }

    void start() {
        winZoom = context.scope().animate(new Timeline());
        // v1 counted a mistake when the game was created.
        context.stats().mistake();
        launch();
    }

    /** v1 {@code launch}: a new question; the mouse is ignored for 2 s. */
    private void launch() {
        registrations.forEach(GazeRegistration::close);
        registrations.clear();
        cards.clear();
        context.root().getChildren().clear();

        Question question = Question.draw(type, max, context.random());
        Text formula = new Text(question.formula());
        formula.setX(100);
        formula.setY(200);
        formula.setFont(new Font(FONT, 120));
        formula.setFill(Color.WHITE);
        formula.getStyleClass().add(FORMULA_STYLE);

        if (context.settings().backgroundEnabled()) {
            Rectangle background = new Rectangle(0, 0, layout.width(), layout.height());
            background.widthProperty().bind(context.widthProperty());
            background.heightProperty().bind(context.heightProperty());
            int rgb = type.background();
            background.setFill(Color.rgb((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF));
            background.setOpacity(context.settings().backgroundStyle() == BackgroundStyle.LIGHT ? 0.5 : 1);
            context.root().getChildren().add(background);
        }

        Rectangle biboule = new Rectangle(layout.bibouleX(), layout.bibouleY(), layout.bibouleWidth(),
            layout.bibouleHeight());
        biboule.setFill(new ImagePattern(context.assets().image("images/biboule_hand.png"), 0, 0, 1, 1, true));
        context.root().getChildren().add(biboule);

        double boardWidth = layout.boardWidth(formula.getLayoutBounds().getWidth());
        double boardX = layout.boardX(boardWidth);
        StackPane board = new StackPane();
        board.setLayoutX(boardX);
        board.setLayoutY(layout.boardY());
        Rectangle blackboard = new Rectangle(boardX, layout.boardY(), boardWidth, layout.boardHeight());
        blackboard.setFill(new ImagePattern(context.assets().image("images/blackboard.png"), 0, 0, 1, 1, true));

        Image right = context.assets().image("images/correct2.png");
        Image wrong = context.assets().image("images/error.png");
        for (int index = 0; index < Question.CARDS; index++) {
            boolean winner = index == question.winner();
            cards.add(new Card(index, layout.cardX(index), layout.cardY(), question.values().get(index), winner,
                winner ? right : wrong));
        }
        cards.forEach(card -> context.root().getChildren().add(card.node));
        board.getChildren().addAll(blackboard, formula);
        context.root().getChildren().add(board);
        cards.get(question.winner()).node.toFront();

        context.stats().addGoalsToReach(1);
        context.root().setDisable(true);
        context.scope().after(START_DELAY, () -> context.root().setDisable(false));
    }

    /** v1 {@code Card}: a note with a number, which turns into a tick or a cross after a fixation. */
    private final class Card {
        private final Group node = new Group();
        private final Rectangle card;
        private final Text text;
        private final ProgressIndicator gauge = new ProgressIndicator(0);
        private final double initWidth;
        private final double initHeight;
        private final boolean winner;
        private final Image face;
        private final List<GazeRegistration> own = new ArrayList<>();

        Card(int index, double x, double y, int value, boolean winner, Image face) {
            this.winner = winner;
            this.face = face;
            double width = layout.cardWidth();
            double height = layout.cardHeight();
            this.initWidth = width;
            this.initHeight = height;
            card = new Rectangle(x, y, width, height);
            card.setFill(new ImagePattern(context.assets().image("images/note2.png"), 0, 0, 1, 1, true));
            DropShadow shadow = new DropShadow();
            shadow.setColor(Color.GRAY);
            shadow.setWidth(10);
            shadow.setHeight(10);
            shadow.setOffsetX(5);
            shadow.setOffsetY(5);
            shadow.setRadius(3);
            card.setEffect(shadow);
            text = new Text(Integer.toString(value));
            text.setFont(new Font(FONT, 200));
            StackPane stack = new StackPane(card, text);
            stack.setLayoutX(x);
            stack.setLayoutY(y);

            // v1 verifyProgressBarValue: a square gauge of 90 % of the card width (x PROGRESS_BAR_SIZE %).
            double size = initWidth * 0.9 * context.settings().progressBarSize() / 100;
            gauge.setTranslateX(x + (initWidth - size) * 1.15 / 2);
            gauge.setTranslateY(y + (initHeight - size) * 1.15 / 2);
            gauge.setMinSize(size, size);
            gauge.setStyle(context.settings().progressBarStyle());
            gauge.setOpacity(0);
            gauge.getStyleClass().add(GAUGE_STYLE);
            node.getChildren().addAll(stack, gauge);
            node.getStyleClass().add(CARD_STYLE);
            node.setId(CARD_STYLE + "-" + index);

            // v1: a Timeline of FIXATION_LENGTH started at each entry (no start delay); the card grows by 5 %
            // while looked at.
            DwellRegistration dwell = context.gaze().onDwell(node, DwellSpec.of(context.settings().fixationLength()),
                this::turn);
            gauge.progressProperty().bind(dwell.progressProperty());
            GazeRegistration visits = context.gaze().onGaze(node, (type, localX, localY) -> {
                if (type == GazeEventType.ENTERED) {
                    gauge.setOpacity(0.4);
                    card.setWidth(initWidth * HOVER_ZOOM);
                    card.setHeight(initHeight * HOVER_ZOOM);
                } else if (type == GazeEventType.EXITED) {
                    card.setWidth(initWidth);
                    card.setHeight(initHeight);
                    gauge.setOpacity(0);
                }
            });
            own.add(dwell);
            own.add(visits);
            registrations.addAll(own);
        }

        /** v1: the card turns (once); it then ignores the gaze and stays as it is. */
        private void turn() {
            own.forEach(GazeRegistration::close);
            card.setFill(new ImagePattern(face, 0, 100, 1, 1, true));
            gauge.setOpacity(0);
            text.setOpacity(0);
            if (winner) {
                context.stats().goalReached();
                for (Card other : cards) {
                    if (other != this) {
                        other.own.forEach(GazeRegistration::close);
                        context.root().getChildren().remove(other.node);
                    }
                }
                winZoom.stop();
                winZoom.getKeyFrames().setAll(new KeyFrame(Duration.seconds(1),
                    new KeyValue(card.widthProperty(), card.getWidth() * WIN_ZOOM),
                    new KeyValue(card.heightProperty(), card.getHeight() * WIN_ZOOM),
                    new KeyValue(card.xProperty(), 0), new KeyValue(card.yProperty(), 0)));
                winZoom.setOnFinished(event -> context.celebrate(WIN_DELAY, MathBoard.this::launch));
                winZoom.playFromStart();
            } else {
                context.stats().mistake();
                Timeline fade = idleFade();
                fade.getKeyFrames().setAll(new KeyFrame(Duration.seconds(2), new KeyValue(card.opacityProperty(), 0)));
                fade.playFromStart();
            }
        }
    }

    private Timeline idleFade() {
        for (Timeline fade : fades) {
            if (fade.getStatus() != Animation.Status.RUNNING) {
                return fade;
            }
        }
        Timeline fade = context.scope().animate(new Timeline());
        fades.add(fade);
        return fade;
    }
}
