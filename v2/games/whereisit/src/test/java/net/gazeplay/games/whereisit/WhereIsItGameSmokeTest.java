package net.gazeplay.games.whereisit;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.image.ImageView;
import javafx.scene.text.Text;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Plays each of the eight games for real with a simulated gaze: the question first (no card), then the cards; a
 * wrong card gets its cross and stays out of play, the right one scores, the others go. Then checks that nothing
 * leaks. The display's pointer (a gaze channel, as in v1) is parked outside the window.
 */
@Tag("fx")
class WhereIsItGameSmokeTest {

    /** Short fixation; the question still lasts 7.5 s (v1 QUESTION_LENGTH, not among the settings). */
    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK,
        100, Locale.ENGLISH);
    private static final Duration FIXATION = Duration.ofMillis(700);
    private static final Duration QUESTION = Duration.ofSeconds(20);

    @Test
    void whereIsTheAnimal() {
        play(WhereIsTheAnimalGame.class, AnimalVariant.FARM_2X2, "Where is the ");
    }

    @Test
    void whereIsTheAnimalDynamic() {
        play(WhereIsTheAnimalGame.class, AnimalVariant.DYNAMIC_1X2, "Where is the cat?");
    }

    @Test
    void whereIsTheColor() {
        play(WhereIsTheColorGame.class, ColorVariant.EASY_2X3, "Where is the ");
    }

    @Test
    void whereIsTheFlag() {
        play(WhereIsTheFlagGame.class, FlagVariant.EUROPE_3X3, "");
    }

    @Test
    void whereIsTheLetter() {
        play(WhereIsTheLetterGame.class, LetterVariant.VOWELS_1X2, "Where is the ");
    }

    @Test
    void whereIsTheNumber() {
        play(WhereIsTheNumberGame.class, NumberVariant.GRID_3X2, "Where is the ");
    }

    @Test
    void whereIsTheShape() {
        play(WhereIsTheShapeGame.class, ShapeVariant.HARD_2X2, "Where is the ");
    }

    @Test
    void whereIsTheSound() {
        play(WhereIsTheSoundGame.class, SoundVariant.INSTRUMENTS_2X3, "Listen to the sound");
    }

    @Test
    void findTheOddOneOut() {
        play(FindTheOddOneOutGame.class, OddOneOutVariant.GRID_2X2, "Find the odd one out");
    }

    @Test
    void aShortGlanceDoesNothing() {
        try (GameHarness harness = GameHarness.launch(WhereIsTheNumberGame.class, NumberVariant.GRID_1X2, FAST)) {
            harness.waitUntil(() -> cards(harness).size() == 2, QUESTION, "the cards");
            // v1 onGameStarted(2000): the mouse is ignored for 2 s (the game area is disabled, not the cards).
            assertThat(rootDisabled(harness)).isTrue();
            harness.waitUntil(() -> !rootDisabled(harness), Duration.ofSeconds(5), "the end of the mouse pause");
            harness.fixate(WhereIsItGameSmokeTest::isWinner, Duration.ofMillis(200));
            assertThat(gaugesShown(harness)).isEqualTo(1);
            harness.lookAway();
            harness.waitUntil(() -> gaugesShown(harness) == 0, Duration.ofSeconds(2), "the gauge to hide");
            harness.waitFor(Duration.ofMillis(400));
            assertThat(harness.goalsReached()).isZero();
            assertThat(cards(harness)).hasSize(2);
        }
    }

    @Test
    void aNewRoundFollowsTheWinTransition() {
        try (GameHarness harness = GameHarness.launch(WhereIsTheLetterGame.class, LetterVariant.ALL_LETTERS_1X2,
            FAST)) {
            harness.waitUntil(() -> cards(harness).size() == 2, QUESTION, "the cards");
            String first = question(harness);
            assertThat(questionMoved(harness)).isTrue();
            harness.fixate(WhereIsItGameSmokeTest::isWinner, FIXATION);
            // Looks away during the zoom and the win transition (about 8.5 s).
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(1);
            harness.waitUntil(() -> cards(harness).isEmpty(), Duration.ofSeconds(20), "a new question");
            assertThat(questionMoved(harness)).isFalse();
            assertThat(question(harness)).startsWith("Where is the ");
            harness.waitUntil(() -> cards(harness).size() == 2, QUESTION, "the new cards");
            harness.fixate(WhereIsItGameSmokeTest::isWinner, FIXATION);
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(2);
            assertThat(harness.ended()).isFalse();
            assertThat(first).startsWith("Where is the ");
        }
    }

    private static <V extends Enum<V>> void play(Class<? extends Game<V>> game, V variant, String question) {
        int count = ((WhereIsItVariant) variant).rows() * ((WhereIsItVariant) variant).columns();
        try (GameHarness harness = GameHarness.launch(game, variant, FAST)) {
            // The question alone, in the middle; it moves under the cards, then they appear.
            assertThat(cards(harness)).isEmpty();
            assertThat(question(harness)).startsWith(question).doesNotContain("!");
            assertThat(questionMoved(harness)).isFalse();
            harness.waitUntil(() -> cards(harness).size() == count, QUESTION, "the cards");
            assertThat(questionMoved(harness)).isTrue();
            assertThat(picturesLoaded(harness)).isEqualTo(count);
            assertThat(winners(harness)).isEqualTo(1);

            // A wrong card: no point, its cross appears, and it cannot be chosen again.
            int wrong = firstWrongCard(harness);
            harness.fixate(node -> isCard(node, wrong), FIXATION);
            harness.lookAway();
            assertThat(harness.goalsReached()).isZero();
            harness.waitUntil(() -> crossOpacity(harness, wrong) == 1, Duration.ofSeconds(5), "the cross");
            harness.fixate(node -> isCard(node, wrong), FIXATION);
            assertThat(gaugesShown(harness)).isZero();
            harness.lookAway();
            assertThat(harness.goalsReached()).isZero();
            assertThat(cards(harness)).hasSize(count);

            // The right card: one point, the other cards go.
            harness.fixate(WhereIsItGameSmokeTest::isWinner, FIXATION);
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(1);
            assertThat(cards(harness)).hasSize(1);
        }
    }

    private static boolean isCard(Node node, int index) {
        return (PictureCard.STYLE + "-" + index).equals(node.getId());
    }

    private static boolean isWinner(Node node) {
        return node.getStyleClass().contains(PictureCard.WINNER_STYLE);
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.

    private static List<String> cards(GameHarness harness) {
        return FxToolkit.call(() -> {
            List<String> ids = new ArrayList<>();
            for (Node node : harness.context().root().getChildren()) {
                if (node.getStyleClass().contains(PictureCard.STYLE)) {
                    ids.add(node.getId());
                }
            }
            return ids;
        });
    }

    private static int winners(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().lookupAll("." + PictureCard.WINNER_STYLE).size());
    }

    private static int firstWrongCard(GameHarness harness) {
        return FxToolkit.call(() -> {
            for (Node node : harness.context().root().getChildren()) {
                if (node instanceof PictureCard card && !card.winner()) {
                    return card.index();
                }
            }
            throw new AssertionError("no wrong card");
        });
    }

    private static int picturesLoaded(GameHarness harness) {
        return FxToolkit.call(() -> {
            int loaded = 0;
            for (Node node : harness.context().root().getChildren()) {
                if (node instanceof PictureCard card) {
                    ImageView view = card.picture();
                    if (view.getImage() != null && !view.getImage().isError() && view.getImage().getWidth() > 0) {
                        loaded++;
                    }
                }
            }
            return loaded;
        });
    }

    private static double crossOpacity(GameHarness harness, int index) {
        return FxToolkit.call(() -> {
            PictureCard card = (PictureCard) harness.context().root().lookup("#" + PictureCard.STYLE + "-" + index);
            return card.error().isVisible() ? card.error().getOpacity() : -1;
        });
    }

    private static int gaugesShown(GameHarness harness) {
        return FxToolkit.call(() -> count(harness.context().root()));
    }

    private static int count(Node node) {
        int found = node.getStyleClass().contains(PictureCard.GAUGE_STYLE) && node.isVisible() ? 1 : 0;
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                found += count(child);
            }
        }
        return found;
    }

    private static boolean rootDisabled(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().isDisable());
    }

    private static String question(GameHarness harness) {
        return FxToolkit.call(() -> ((Text) harness.context().root().lookup("." + WhereIsItBoard.QUESTION_STYLE))
            .getText());
    }

    private static boolean questionMoved(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().lookup("." + WhereIsItBoard.QUESTION_STYLE)
            .getTranslateY() > 0);
    }
}
