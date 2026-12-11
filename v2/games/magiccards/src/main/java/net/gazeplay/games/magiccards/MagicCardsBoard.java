package net.gazeplay.games.magiccards;

import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.scene.Group;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.image.Image;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import net.gazeplay.games.magiccards.logic.Box;
import net.gazeplay.games.magiccards.logic.CardLayout;
import net.gazeplay.games.magiccards.logic.Round;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazeRegistration;
import net.gazeplay.sdk.UserImages;

import java.util.ArrayList;
import java.util.List;

/**
 * The cards (v1 {@code MagicCards} and {@code Card}). The nodes and animations are created once and reused by
 * every round; the gaze registrations are made again at each round, because v1 created new cards (a gaze resting
 * on the place of a new card enters it).
 */
final class MagicCardsBoard {

    /** Style class of the cards (the gaze targets); their ids are {@code magic-card-<index>}. */
    static final String CARD_STYLE = "magic-card";
    /** Style class of the gauges; their ids are {@code magic-card-gauge-<index>}. */
    static final String GAUGE_STYLE = "magic-card-gauge";
    /** v1 user folder of the pictures ({@code Utils.getImagesSubdirectory("magiccards")}). */
    static final String IMAGES_FOLDER = "magiccards";
    /** v1 colour of the gauge: {@code PROGRESS_BAR_COLOR} default (not among the v2 settings). */
    private static final String GAUGE_COLOR = " -fx-progress-color: YELLOW";

    private final GameContext context;
    private final int lines;
    private final int columns;
    private final List<Card> cards = new ArrayList<>();
    /** v1 {@code onGameStarted(3000)}, at each round. */
    private final PauseTransition startDelay;
    private UserImages pictures;
    private ImagePattern back;
    private ImagePattern cross;
    private Round round;

    MagicCardsBoard(GameContext context, int lines, int columns) {
        this.context = context;
        this.lines = lines;
        this.columns = columns;
        this.startDelay = context.scope().animate(new PauseTransition(Duration.millis(Round.START_DELAY_MILLIS)));
    }

    void start() {
        pictures = context.userImages(IMAGES_FOLDER);
        back = new ImagePattern(context.assets().image("images/red-card-game.png"), 0, 0, 1, 1, true);
        cross = new ImagePattern(context.assets().image("images/error.png"), 0, 0, 1, 1, true);
        for (int index = 0; index < lines * columns; index++) {
            cards.add(new Card(index));
        }
        // v1: the game area is disabled for 3 s. JavaFX does not pick inside a disabled subtree, so only the
        // mouse is held back; the eye tracker reads each node's own flag and is never blocked (same as v1).
        startDelay.setOnFinished(event -> context.root().setDisable(false));
        newRound();
    }

    /** v1 {@code launch}: a new grid of face-down cards. */
    private void newRound() {
        context.root().setDisable(true);
        startDelay.playFromStart();

        CardLayout layout = new CardLayout(context.widthProperty().get(), context.heightProperty().get(), lines,
            columns);
        // v1 order of the draws: the winning card, then its picture.
        round = Round.deal(cards.size(), context.random());
        Box largest = layout.revealed(layout.cardWidth() * CardLayout.HOVER_ZOOM,
            layout.cardHeight() * CardLayout.HOVER_ZOOM);
        Image picture = pictures.random(largest.width(), largest.height());

        List<Group> nodes = new ArrayList<>();
        for (Card card : cards) {
            int line = card.index / columns;
            int column = card.index % columns;
            boolean winner = card.index == round.winner();
            card.deal(layout.home(line, column), winner ? new ImagePattern(picture, 0, 0, 1, 1, true) : cross);
            nodes.add(card.group);
        }
        context.root().getChildren().setAll(nodes);
        // v1: the winning card in front of the others.
        cards.get(round.winner()).group.toFront();
        for (Card card : cards) {
            card.listen();
        }
    }

    private void turned(Card card) {
        switch (round.turn(card.index)) {
            case RIGHT -> {
                card.showFace();
                context.stats().goalReached();
                // v1 removeAllIncorrectCards.
                for (Card other : cards) {
                    if (other != card) {
                        other.release();
                        context.root().getChildren().remove(other.group);
                    }
                }
                card.grow(new CardLayout(context.widthProperty().get(), context.heightProperty().get(), lines,
                    columns), () -> context.celebrate(java.time.Duration.ofMillis(Round.WIN_TRANSITION_DELAY_MILLIS),
                    this::newRound));
            }
            case WRONG -> {
                card.showFace();
                card.fade();
            }
            case IGNORED -> {
                // A card already turned, or the round is won: v1 ignored the gaze.
            }
        }
    }

    /** One card: its rectangle, its gauge, and the animation of its turn. */
    private final class Card {

        private final int index;
        private final Rectangle rectangle = new Rectangle();
        private final ProgressIndicator gauge = new ProgressIndicator(0);
        private final Group group = new Group(rectangle, gauge);
        /** Growth of the winning card or fading of a wrong card. */
        private final Timeline animation;
        private final BooleanProperty turned = new SimpleBooleanProperty(false);
        private Box home;
        private ImagePattern face;
        private GazeRegistration hover;
        private DwellRegistration dwell;

        Card(int index) {
            this.index = index;
            rectangle.getStyleClass().add(CARD_STYLE);
            rectangle.setId(CARD_STYLE + "-" + index);
            gauge.getStyleClass().add(GAUGE_STYLE);
            gauge.setId(GAUGE_STYLE + "-" + index);
            gauge.setStyle(GAUGE_COLOR);
            // v1 listened on the card's group; the gauge lies inside the card and lets the gaze through to it.
            gauge.setMouseTransparent(true);
            this.animation = context.scope().animate(new Timeline());
        }

        /** Face down at {@code home}, showing {@code face} once turned. */
        void deal(Box home, ImagePattern face) {
            release();
            animation.stop();
            animation.setOnFinished(null);
            this.home = home;
            this.face = face;
            turned.set(false);
            place(home);
            rectangle.setFill(back);
            rectangle.setOpacity(1);
            Box gaugeBox = CardLayout.gauge(home);
            gauge.setTranslateX(gaugeBox.x());
            gauge.setTranslateY(gaugeBox.y());
            gauge.setMinSize(gaugeBox.width(), gaugeBox.height());
        }

        /** Gaze registrations of the round. */
        void listen() {
            // v1 Card: zoom at the entry, back at the exit, until the card is turned.
            hover = context.gaze().onGaze(rectangle, (type, x, y) -> {
                if (turned.get()) {
                    // The closing of the registration sends EXITED: a turned card stays as it is (v1).
                    return;
                }
                if (type == GazeEventType.ENTERED) {
                    place(CardLayout.hovered(home));
                } else if (type == GazeEventType.EXITED) {
                    place(home);
                }
            });
            // v1 Card: a Timeline of FIXATION_LENGTH started at each entry (no start delay), stopped at the exit.
            dwell = context.gaze().onDwell(rectangle, DwellSpec.of(context.settings().fixationLength()),
                () -> turned(this));
            gauge.progressProperty().bind(dwell.progressProperty());
            gauge.visibleProperty().bind(dwell.progressProperty().greaterThan(0).and(turned.not()));
        }

        /** v1: turned for good, the card ignores the gaze (and stays as it is, zoomed if it was). */
        void showFace() {
            turned.set(true);
            release();
            rectangle.setFill(face);
        }

        /** v1 {@code onCorrectCardSelected}: twice as large, in the middle of the area, in 1 s. */
        void grow(CardLayout layout, Runnable then) {
            Box target = layout.revealed(rectangle.getWidth(), rectangle.getHeight());
            Duration length = Duration.millis(CardLayout.REVEAL_MILLIS);
            animation.stop();
            animation.getKeyFrames().setAll(new KeyFrame(length,
                new KeyValue(rectangle.widthProperty(), target.width()),
                new KeyValue(rectangle.heightProperty(), target.height()),
                new KeyValue(rectangle.xProperty(), target.x()),
                new KeyValue(rectangle.yProperty(), target.y())));
            animation.setOnFinished(event -> then.run());
            animation.playFromStart();
        }

        /** v1 {@code onWrongCardSelected}: fades out in 2 s. */
        void fade() {
            animation.stop();
            animation.getKeyFrames().setAll(new KeyFrame(Duration.millis(CardLayout.FADE_MILLIS),
                new KeyValue(rectangle.opacityProperty(), 0)));
            animation.setOnFinished(null);
            animation.playFromStart();
        }

        private void place(Box box) {
            rectangle.setX(box.x());
            rectangle.setY(box.y());
            rectangle.setWidth(box.width());
            rectangle.setHeight(box.height());
        }

        /** Closes the gaze registrations of the round, if any. */
        void release() {
            if (hover != null) {
                hover.close();
                hover = null;
            }
            if (dwell != null) {
                gauge.progressProperty().unbind();
                gauge.visibleProperty().unbind();
                gauge.setVisible(false);
                gauge.setProgress(0);
                dwell.close();
                dwell = null;
            }
        }
    }
}
