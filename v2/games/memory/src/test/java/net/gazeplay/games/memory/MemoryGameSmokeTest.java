package net.gazeplay.games.memory;

import javafx.scene.Node;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Plays the six Memory games for real with a simulated gaze, then checks that nothing leaks. The display's
 * pointer (a gaze channel, as in v1) is parked outside the window by the harness.
 */
@Tag("fx")
class MemoryGameSmokeTest {

    private static final Settings SETTINGS =
        new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100, Locale.ENGLISH);
    /** Long enough for the 400 ms gauge, on a loaded machine. */
    private static final Duration CHOOSE = Duration.ofMillis(800);
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    @ParameterizedTest
    @EnumSource(MemoryVariant.class)
    void hiddenMemoryShowsATryForOneSecondAndRemovesThePairs(MemoryVariant variant) {
        try (GameHarness harness = GameHarness.launch(MemoryGame.class, variant, SETTINGS)) {
            List<Integer> pairs = pairs(harness);
            assertThat(pairs).hasSize(variant.grid().cards());
            for (int card = 0; card < pairs.size(); card++) {
                assertThat(faceUrl(harness, card)).endsWith("red-card-game.png");
            }

            // A mismatch: both cards face up, then face down after 1 s.
            int first = 0;
            int other = indexWhere(pairs, pair -> !pair.equals(pairs.get(first)));
            harness.fixate(card(first), CHOOSE);
            assertThat(faceUrl(harness, first)).doesNotEndWith("red-card-game.png");
            harness.fixate(card(other), CHOOSE);
            harness.lookAway();
            assertThat(faceUrl(harness, other)).doesNotEndWith("red-card-game.png");
            harness.waitUntil(() -> faceUrl(harness, first).endsWith("red-card-game.png")
                && faceUrl(harness, other).endsWith("red-card-game.png"), TIMEOUT, "the mismatch to turn back");
            assertThat(harness.goalsReached()).isZero();

            // A match: one goal, both cards leave the table.
            int twin = twinOf(pairs, first);
            harness.fixate(card(first), CHOOSE);
            harness.fixate(card(twin), CHOOSE);
            harness.lookAway();
            harness.waitUntil(() -> !present(harness, first) && !present(harness, twin), TIMEOUT, "the pair to leave");
            assertThat(harness.goalsReached()).isEqualTo(1);
        }
    }

    /** v1: no other card can be chosen while a try is shown, nor afterwards until the gaze comes back. */
    @Test
    void aCardLookedAtWhileATryIsShownWaitsForTheGazeToComeBack() {
        try (GameHarness harness = GameHarness.launch(MemoryGame.class, MemoryVariant.NORMAL_2X3, SETTINGS)) {
            List<Integer> pairs = pairs(harness);
            int first = 0;
            int other = indexWhere(pairs, pair -> !pair.equals(pairs.get(first)));
            int third = indexWhere(pairs, pair -> !pair.equals(pairs.get(first)) && !pair.equals(pairs.get(other)));
            harness.fixate(card(first), CHOOSE);
            harness.fixate(card(other), Duration.ofMillis(700));
            // Looked at during the 1 s display and well after it: the card stays face down, its gauge hidden.
            harness.fixate(card(third), Duration.ofSeconds(2));
            assertThat(faceUrl(harness, third)).endsWith("red-card-game.png");
            assertThat(gaugeOpacity(harness, third)).isZero();
            // Leaving and coming back turns it over.
            harness.lookAway();
            harness.fixate(card(third), CHOOSE);
            assertThat(faceUrl(harness, third)).doesNotEndWith("red-card-game.png");
            harness.lookAway();
        }
    }

    /** v1: after a mismatch, the second card still looked at starts a new gauge and becomes the first card. */
    @Test
    void theSecondCardOfAMismatchStillLookedAtIsChosenAgain() {
        try (GameHarness harness = GameHarness.launch(MemoryGame.class, MemoryVariant.NORMAL_2X2, SETTINGS)) {
            List<Integer> pairs = pairs(harness);
            int first = 0;
            int other = indexWhere(pairs, pair -> !pair.equals(pairs.get(first)));
            harness.fixate(card(first), CHOOSE);
            // 400 ms gauge + 1 s display + 400 ms gauge again.
            harness.fixate(card(other), Duration.ofMillis(2600));
            harness.lookAway();
            assertThat(faceUrl(harness, first)).endsWith("red-card-game.png");
            assertThat(faceUrl(harness, other)).doesNotEndWith("red-card-game.png");
            // It is the first card of the next try: its twin finds the pair.
            harness.fixate(card(twinOf(pairs, other)), CHOOSE);
            harness.lookAway();
            harness.waitUntil(() -> !present(harness, other), TIMEOUT, "the pair to leave");
            assertThat(harness.goalsReached()).isEqualTo(1);
        }
    }

    @ParameterizedTest
    @EnumSource(MemoryVariant.class)
    void openMemoryShowsEveryPictureAndComparesAtOnce(MemoryVariant variant) {
        try (GameHarness harness = GameHarness.launch(OpenMemoryGame.class, variant, SETTINGS)) {
            List<Integer> pairs = pairs(harness);
            assertThat(pairs).hasSize(variant.grid().cards());
            assertThat(faceUrl(harness, 0)).doesNotEndWith("red-card-game.png");

            int first = 0;
            int other = indexWhere(pairs, pair -> !pair.equals(pairs.get(first)));
            // The first card is marked by its full gauge, half transparent.
            harness.fixate(card(first), CHOOSE);
            harness.lookAway();
            assertThat(gaugeOpacity(harness, first)).isEqualTo(0.5);
            // A mismatch releases it at once; the gaze still on the second card chooses it again after a new
            // gauge (400 ms + 400 ms), as the first card of the next try.
            harness.fixate(card(other), Duration.ofMillis(1600));
            harness.lookAway();
            assertThat(gaugeOpacity(harness, first)).isZero();
            assertThat(gaugeOpacity(harness, other)).isEqualTo(0.5);
            assertThat(harness.goalsReached()).isZero();

            int twin = twinOf(pairs, other);
            harness.fixate(card(twin), CHOOSE);
            harness.lookAway();
            assertThat(present(harness, other)).isFalse();
            assertThat(present(harness, twin)).isFalse();
            assertThat(harness.goalsReached()).isEqualTo(1);
        }
    }

    @Test
    void lettersAndNumbersGamesShowTheirPictures() {
        checkFaces(MemoryLettersGame.class, false, "/images/letters/");
        checkFaces(MemoryNumbersGame.class, false, "/images/numbers/");
        checkFaces(OpenMemoryLettersGame.class, true, "/images/letters/");
        checkFaces(OpenMemoryNumbersGame.class, true, "/images/numbers/");
    }

    private static void checkFaces(Class<? extends Game<MemoryVariant>> game, boolean open, String folder) {
        try (GameHarness harness = GameHarness.launch(game, MemoryVariant.NORMAL_3X4, SETTINGS)) {
            List<Integer> pairs = pairs(harness);
            int twin = twinOf(pairs, 0);
            if (!open) {
                assertThat(faceUrl(harness, 0)).endsWith("red-card-game.png");
            }
            harness.fixate(card(0), CHOOSE);
            assertThat(faceUrl(harness, 0)).contains(folder);
            harness.fixate(card(twin), CHOOSE);
            harness.lookAway();
            harness.waitUntil(() -> !present(harness, 0), TIMEOUT, "the pair to leave");
            assertThat(harness.goalsReached()).isEqualTo(1);
        }
    }

    @Test
    void findingEveryPairPlaysTheWinTransitionThenDealsANewTable() {
        try (GameHarness harness = GameHarness.launch(OpenMemoryGame.class, MemoryVariant.NORMAL_2X2, SETTINGS)) {
            List<Integer> pairs = pairs(harness);
            List<Integer> done = new ArrayList<>();
            for (int card = 0; card < pairs.size(); card++) {
                if (!done.contains(card)) {
                    int twin = twinOf(pairs, card);
                    harness.fixate(card(card), CHOOSE);
                    harness.fixate(card(twin), CHOOSE);
                    harness.lookAway();
                    done.add(card);
                    done.add(twin);
                }
            }
            assertThat(harness.goalsReached()).isEqualTo(2);
            assertThat(cardCount(harness)).isZero();
            // The win transition lasts about 7 s, then a new table.
            harness.waitUntil(() -> cardCount(harness) == 4, Duration.ofSeconds(20), "a new table");
            assertThat(harness.goalsReached()).isEqualTo(2);
        }
    }

    /** v1 onGameStarted(3000): the mouse is held back for 3 s after each table, the eye tracker is not. */
    @Test
    void theGameAreaIgnoresTheMouseForThreeSecondsAfterEachTable() {
        try (GameHarness harness = GameHarness.launch(MemoryGame.class, MemoryVariant.NORMAL_2X2, SETTINGS)) {
            assertThat(rootDisabled(harness)).isTrue();
            // The eye tracker is not held back.
            harness.fixate(card(0), CHOOSE);
            assertThat(faceUrl(harness, 0)).doesNotEndWith("red-card-game.png");
            harness.lookAway();
            harness.waitUntil(() -> !rootDisabled(harness), TIMEOUT, "the end of the guard");
        }
    }

    private static java.util.function.Predicate<Node> card(int index) {
        return node -> node.getStyleClass().contains(MemoryBoard.CARD_STYLE + "-" + index);
    }

    private static int indexWhere(List<Integer> pairs, java.util.function.Predicate<Integer> condition) {
        for (int i = 0; i < pairs.size(); i++) {
            if (condition.test(pairs.get(i))) {
                return i;
            }
        }
        throw new AssertionError("No card matches in " + pairs);
    }

    private static int twinOf(List<Integer> pairs, int card) {
        for (int i = 0; i < pairs.size(); i++) {
            if (i != card && pairs.get(i).equals(pairs.get(card))) {
                return i;
            }
        }
        throw new AssertionError("No twin for card " + card + " in " + pairs);
    }

    /** Pair number of each card on the table, by place. */
    private static List<Integer> pairs(GameHarness harness) {
        return FxToolkit.call(() -> cards(harness).stream().map(card -> (Integer) card.getUserData()).toList());
    }

    private static int cardCount(GameHarness harness) {
        return FxToolkit.call(() -> cards(harness).size());
    }

    /** Card rectangles on the table, by place. JavaFX thread. */
    private static List<Rectangle> cards(GameHarness harness) {
        List<Rectangle> cards = new ArrayList<>();
        collect(harness.context().root(), cards);
        cards.sort(java.util.Comparator.comparingInt(MemoryGameSmokeTest::place));
        return cards;
    }

    private static void collect(Node node, List<Rectangle> cards) {
        if (node instanceof Rectangle rectangle && node.getStyleClass().contains(MemoryBoard.CARD_STYLE)) {
            cards.add(rectangle);
        }
        if (node instanceof javafx.scene.Parent parent) {
            parent.getChildrenUnmodifiable().forEach(child -> collect(child, cards));
        }
    }

    private static int place(Node card) {
        return card.getStyleClass().stream().filter(style -> style.startsWith(MemoryBoard.CARD_STYLE + "-"))
            .mapToInt(style -> Integer.parseInt(style.substring(MemoryBoard.CARD_STYLE.length() + 1)))
            .findFirst().orElseThrow();
    }

    private static boolean present(GameHarness harness, int index) {
        return FxToolkit.call(() -> cards(harness).stream().anyMatch(card -> place(card) == index));
    }

    /** URL of the picture shown by a card (its back or its face). */
    private static String faceUrl(GameHarness harness, int index) {
        return FxToolkit.call(() -> {
            Rectangle card = cards(harness).stream().filter(c -> place(c) == index).findFirst().orElseThrow();
            return ((ImagePattern) card.getFill()).getImage().getUrl();
        });
    }

    private static double gaugeOpacity(GameHarness harness, int index) {
        return FxToolkit.call(() -> {
            Rectangle card = cards(harness).stream().filter(c -> place(c) == index).findFirst().orElseThrow();
            return card.getParent().getChildrenUnmodifiable().stream()
                .filter(ProgressIndicator.class::isInstance).findFirst().orElseThrow().getOpacity();
        });
    }

    private static boolean rootDisabled(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().isDisable());
    }
}
