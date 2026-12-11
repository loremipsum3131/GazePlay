package net.gazeplay.games.memory;

import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.scene.Group;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.image.Image;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import net.gazeplay.games.memory.logic.CardLayout;
import net.gazeplay.games.memory.logic.Deal;
import net.gazeplay.games.memory.logic.DynamicDifficulty;
import net.gazeplay.games.memory.logic.Grid;
import net.gazeplay.games.memory.logic.MemoryRound;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazeRegistration;
import net.gazeplay.sdk.UserImages;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The table of cards (v1 {@code Memory} and {@code MemoryCard}), shared by the six Memory games. Each card is a
 * rectangle filled with its back (hidden variants) or its picture (open variants) and a gauge; the rules are in
 * {@link MemoryRound}. When the last pair is found, the win transition plays and a new round starts, forever.
 */
final class MemoryBoard implements MemoryRound.View {

    /** v1 colour of the gauge: {@code PROGRESS_BAR_COLOR} default (not among the v2 settings). */
    static final String GAUGE_STYLE = " -fx-progress-color: YELLOW";
    /** Style class of the card rectangles (the gaze targets); their user data is the pair number. */
    static final String CARD_STYLE = "memory-card";
    /** v1 {@code red-card-game.png} of magiccards. */
    private static final String CARD_BACK = "images/red-card-game.png";
    /** v1 {@code Utils.getImagesSubdirectory("magiccards")}: the user's pictures. */
    private static final String USER_PICTURES = "magiccards";
    /**
     * v1 completed the user's pictures with GazePlay's default pictures, then with {@code <images>/default}; the
     * SDK only reaches the default pictures through a folder of the user, so this one (missing or empty: default
     * pictures).
     */
    private static final String DEFAULT_PICTURES = "default";
    /** v1 {@code timelineCard}: how long the two cards of a try stay face up (hidden variants). */
    private static final java.time.Duration PAIR_SHOWN = java.time.Duration.ofSeconds(1);
    /** v1 {@code onGameStarted(3000)} at each round. */
    private static final java.time.Duration MOUSE_GUARD = java.time.Duration.ofSeconds(3);
    /** v1 {@code playWinTransition(500, ...)}. */
    private static final java.time.Duration BEFORE_CELEBRATION = java.time.Duration.ofMillis(500);

    private final GameContext context;
    private final CardFaces faces;
    private final boolean open;
    private final DynamicDifficulty difficulty;
    /** One gauge animation per place on the table, created once and reused by every round. */
    private final List<Timeline> gauges = new ArrayList<>();
    private final List<Card> cards = new ArrayList<>();
    private Grid grid;
    /**
     * v1 {@code minHeight} was static: 30, then 10 for good once a grid of more than 2 lines was laid out. Kept
     * for the rest of the game, no longer for the following games.
     */
    private double gap = CardLayout.GAP;
    private Image back;
    private MemoryRound round;

    private MemoryBoard(GameContext context, MemoryVariant variant, CardFaces faces, boolean open) {
        this.context = context;
        this.faces = faces;
        this.open = open;
        this.grid = variant.grid();
        this.difficulty = variant.dynamic() ? new DynamicDifficulty(faces.maxPairs()) : null;
    }

    /** Starts one of the Memory games. */
    static void play(GameContext context, MemoryVariant variant, CardFaces faces, boolean open) {
        new MemoryBoard(context, variant, faces, open).newRound();
    }

    /** v1 {@code Memory.launch()}: a new table of cards. */
    private void newRound() {
        // v1 onGameStarted(3000): JavaFX does not pick inside a disabled subtree, so only the mouse is held back;
        // the eye tracker reads each node's own flag and is never blocked (same as v1).
        context.root().setDisable(true);
        context.scope().after(MOUSE_GUARD, () -> context.root().setDisable(false));

        if (grid.lines() > 2) {
            gap = CardLayout.SMALL_GAP;
        }
        CardLayout layout = CardLayout.of(context.widthProperty().get(), context.heightProperty().get(), grid, gap);
        List<Image> pictures = pictures(grid.pairs(), layout.cardWidth(), layout.cardHeight());
        int[] pairs = Deal.cards(context.random(), grid.pairs());
        if (!open && back == null) {
            back = context.assets().image(CARD_BACK);
        }

        cards.clear();
        round = new MemoryRound(pairs, open, this);
        MemoryRound current = round;
        for (int line = 0; line < grid.lines(); line++) {
            for (int column = 0; column < grid.columns(); column++) {
                int index = cards.size();
                Card card = new Card(index, pairs[index], pictures.get(pairs[index]), layout.x(column),
                    layout.y(line), layout.cardWidth(), layout.cardHeight());
                cards.add(card);
                context.root().getChildren().add(card.node);
                card.registration = context.gaze().onGaze(card.rectangle, (type, x, y) -> {
                    if (type == GazeEventType.ENTERED) {
                        current.entered(index);
                    } else if (type == GazeEventType.EXITED) {
                        current.exited(index);
                    }
                });
            }
        }
    }

    /** Pictures of the pairs, all different (v1 {@code ImageLibrary.pickMultipleRandomDistinctImages}). */
    private List<Image> pictures(int count, double width, double height) {
        if (faces == CardFaces.PICTURES) {
            return userPictures(count, width, height);
        }
        List<Image> pictures = new ArrayList<>();
        for (int index : Deal.distinct(context.random(), count, faces.maxPairs())) {
            pictures.add(context.assets().image(faces.resource(index)));
        }
        return pictures;
    }

    /**
     * The user's {@code magiccards} pictures, or GazePlay's default pictures when the folder is empty; when it has
     * fewer pictures than pairs, the default pictures complete them, as in v1. The SDK only draws one picture at a
     * time: pictures are drawn until enough different files are found.
     */
    private List<Image> userPictures(int count, double width, double height) {
        Map<String, Image> picked = new LinkedHashMap<>();
        draw(context.userImages(USER_PICTURES), count, width, height, picked);
        if (picked.size() < count) {
            draw(context.userImages(DEFAULT_PICTURES), count, width, height, picked);
        }
        List<Image> pictures = new ArrayList<>(picked.values());
        if (pictures.size() < count) {
            // Never reached in practice (GazePlay has 20 default pictures, a table at most 11 pairs): rather a
            // picture shared by two pairs than no game (v1 failed with an exception).
            UserImages images = context.userImages(USER_PICTURES);
            while (pictures.size() < count) {
                pictures.add(images.random(width, height));
            }
        }
        return pictures;
    }

    private static void draw(UserImages images, int count, double width, double height, Map<String, Image> picked) {
        int wanted = Math.min(count, picked.size() + images.count());
        // Unusable files are replaced by default pictures: the bound stops the draws when files keep failing.
        int attempts = 30 * (count + images.count());
        while (picked.size() < wanted && attempts-- > 0) {
            Image image = images.random(width, height);
            picked.putIfAbsent(Objects.requireNonNullElseGet(image.getUrl(),
                () -> "image@" + System.identityHashCode(image)), image);
        }
    }

    private Timeline gauge(int index) {
        while (gauges.size() <= index) {
            int place = gauges.size();
            Timeline timeline = context.scope().animate(new Timeline());
            timeline.setOnFinished(event -> round.fixationCompleted(place));
            gauges.add(timeline);
        }
        return gauges.get(index);
    }

    @Override
    public void startGauge(int index) {
        Card card = cards.get(index);
        Timeline timeline = gauge(index);
        timeline.stop();
        card.gauge.setOpacity(1);
        card.gauge.setProgress(0);
        // v1: a Timeline of FIXATION_LENGTH from the entry, without start delay (as GazeIndicator).
        Duration fixation = Duration.millis((double) context.settings().fixationLength().toMillis());
        timeline.getKeyFrames().setAll(new KeyFrame(fixation, new KeyValue(card.gauge.progressProperty(), 1)));
        timeline.playFromStart();
    }

    @Override
    public void stopGauge(int index) {
        Card card = cards.get(index);
        gauge(index).stop();
        card.gauge.setOpacity(0);
        card.gauge.setProgress(0);
    }

    @Override
    public void firstCardChosen(int index) {
        Card card = cards.get(index);
        card.showFace();
        card.gauge.setProgress(1);
        card.gauge.setOpacity(open ? 0.5 : 0);
    }

    @Override
    public void secondCardChosen(int index) {
        Card card = cards.get(index);
        card.showFace();
        card.gauge.setOpacity(0);
    }

    @Override
    public void showPair(int secondCard) {
        MemoryRound current = round;
        context.scope().after(PAIR_SHOWN, () -> current.pairShown(secondCard));
    }

    @Override
    public void cardReleased(int index) {
        Card card = cards.get(index);
        card.gauge.setOpacity(0);
        if (!open) {
            card.rectangle.setFill(card.backFill);
        }
    }

    @Override
    public void pairFound(int first, int second) {
        context.stats().goalReached();
        for (int index : new int[] {first, second}) {
            if (index >= 0) {
                Card card = cards.get(index);
                card.registration.close();
                context.root().getChildren().remove(card.node);
            }
        }
    }

    @Override
    public void roundWon() {
        if (difficulty != null) {
            grid = difficulty.roundFinished(round.tries(), grid);
        }
        // v1 updateScore (score and time limiters) is not ported.
        context.celebrate(BEFORE_CELEBRATION, () -> {
            for (Timeline timeline : gauges) {
                timeline.stop();
            }
            newRound();
        });
    }

    /** One card (v1 {@code MemoryCard}): the rectangle receives the gaze, the gauge is drawn over it. */
    private final class Card {
        private final Rectangle rectangle;
        private final ProgressIndicator gauge = new ProgressIndicator(0);
        private final Group node;
        private final ImagePattern faceFill;
        private final ImagePattern backFill;
        private GazeRegistration registration;

        Card(int index, int pair, Image picture, double x, double y, double width, double height) {
            rectangle = new Rectangle(x, y, width, height);
            rectangle.getStyleClass().addAll(CARD_STYLE, CARD_STYLE + "-" + index);
            rectangle.setUserData(pair);
            faceFill = new ImagePattern(picture, 0, 0, 1, 1, true);
            backFill = open ? faceFill : new ImagePattern(back, 0, 0, 1, 1, true);
            rectangle.setFill(backFill);

            gauge.setTranslateX(x + width * 0.05);
            gauge.setTranslateY(y + height * 0.2);
            gauge.setMinWidth(width * 0.9);
            gauge.setMinHeight(width * 0.9);
            gauge.setOpacity(0);
            gauge.setStyle(GAUGE_STYLE);
            // v1 listened to the mouse on the whole card (picture and gauge, which lies inside the picture).
            gauge.setMouseTransparent(true);
            gauge.getStyleClass().add("memory-gauge");
            node = new Group(rectangle, gauge);
        }

        void showFace() {
            rectangle.setFill(faceFill);
        }
    }
}
