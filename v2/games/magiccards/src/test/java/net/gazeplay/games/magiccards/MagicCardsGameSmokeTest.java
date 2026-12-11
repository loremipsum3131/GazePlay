package net.gazeplay.games.magiccards;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import net.gazeplay.games.magiccards.logic.CardLayout;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Plays magic cards for real with a simulated gaze, for every variant, then checks that nothing leaks. The winning
 * card is found as a player would: by turning the cards one after the other. The display's pointer (a gaze
 * channel, as in v1) is parked outside the window.
 */
@Tag("fx")
class MagicCardsGameSmokeTest {

    /** The wrong-answer path depends on the drawn layout: at least one variant must have gone through it. */
    private static final java.util.concurrent.atomic.AtomicBoolean WRONG_ANSWER_CHECKED =
        new java.util.concurrent.atomic.AtomicBoolean();

    @org.junit.jupiter.api.AfterAll
    static void theWrongAnswerPathWasChecked() {
        assertThat(WRONG_ANSWER_CHECKED).as("no variant drew a wrong answer: the check never ran").isTrue();
    }


    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);
    private static final Duration FIXATION = Duration.ofMillis(700);
    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    @ParameterizedTest
    @EnumSource(MagicCardsVariant.class)
    void wrongCardsTurnAndFadeThenTheWinnerGrowsAndCounts(MagicCardsVariant variant) {
        int count = variant.lines() * variant.columns();
        try (GameHarness harness = GameHarness.launch(MagicCardsGame.class, variant, FAST)) {
            assertThat(cardCount(harness)).isEqualTo(count);
            assertThat(faceDownCards(harness)).isEqualTo(count);
            // v1 onGameStarted(3000): the game area ignores the mouse at the start of a round.
            assertThat(rootDisabled(harness)).isTrue();
            harness.waitUntil(() -> !rootDisabled(harness), TIMEOUT, "the game area to be enabled");

            boolean checkedAWrongCard = false;
            int winner = -1;
            for (int card = 0; card < count && winner < 0; card++) {
                int index = card;
                harness.fixate(node -> isCard(node, index), FIXATION);
                harness.lookAway();
                if (harness.goalsReached() == 1) {
                    winner = index;
                } else {
                    assertThat(harness.goalsReached()).isZero();
                    assertThat(picture(harness, index)).endsWith("error.png");
                    if (!checkedAWrongCard) {
                        checkedAWrongCard = true;
                        WRONG_ANSWER_CHECKED.set(true);
                        checkTurnedWrongCard(harness, index, variant);
                    }
                }
            }
            assertThat(winner).as("a winning card").isNotNegative();
            int found = winner;
            // The other cards left the game; the picture is shown and the card grows to the middle in 1 s.
            assertThat(cardCount(harness)).isEqualTo(1);
            assertThat(picture(harness, found)).doesNotEndWith("error.png").doesNotEndWith("red-card-game.png");
            CardLayout layout = new CardLayout(1280, 800, variant.lines(), variant.columns());
            double grown = layout.cardWidth() * CardLayout.HOVER_ZOOM * CardLayout.REVEAL_ZOOM;
            harness.waitUntil(() -> Math.abs(bounds(harness, found)[2] - grown) < 0.5, TIMEOUT, "the winner to grow");
            double[] box = bounds(harness, found);
            assertThat(box[0] + box[2] / 2).isCloseTo(640, within(0.5));
            assertThat(box[1] + box[3] / 2).isCloseTo(400, within(0.5));

            // Turned for good: looking at it again during the win transition counts nothing.
            harness.fixate(node -> isCard(node, found), FIXATION);
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(1);
            assertThat(gaugeShown(harness, found)).isFalse();
        }
    }

    /** v1: a turned card ignores the gaze: it stays zoomed after the exit, shows no gauge, and fades out in 2 s. */
    private static void checkTurnedWrongCard(GameHarness harness, int index, MagicCardsVariant variant) {
        CardLayout layout = new CardLayout(1280, 800, variant.lines(), variant.columns());
        assertThat(bounds(harness, index)[2]).isCloseTo(layout.cardWidth() * CardLayout.HOVER_ZOOM, within(0.01));
        assertThat(gaugeShown(harness, index)).isFalse();
        harness.fixate(node -> isCard(node, index), Duration.ofMillis(200));
        assertThat(gaugeShown(harness, index)).isFalse();
        harness.lookAway();
        assertThat(harness.goalsReached()).isZero();
        harness.waitUntil(() -> opacity(harness, index) == 0, TIMEOUT, "the wrong card to fade out");
    }

    @Test
    void aShortGlanceZoomsAndShowsTheGaugeButTurnsNothing() {
        try (GameHarness harness = GameHarness.launch(MagicCardsGame.class, MagicCardsVariant.GRID_2X2, FAST)) {
            double[] home = bounds(harness, 0);
            harness.fixate(node -> isCard(node, 0), Duration.ofMillis(200));
            assertThat(gaugeShown(harness, 0)).isTrue();
            assertThat(bounds(harness, 0)[2]).isCloseTo(home[2] * CardLayout.HOVER_ZOOM, within(0.01));
            harness.lookAway();
            harness.waitFor(Duration.ofMillis(400));

            assertThat(gaugeShown(harness, 0)).isFalse();
            assertThat(bounds(harness, 0)).containsExactly(home, within(1e-9));
            assertThat(harness.goalsReached()).isZero();
            assertThat(faceDownCards(harness)).isEqualTo(4);
        }
    }

    @Test
    void aNewRoundStartsAfterTheWinTransition() {
        try (GameHarness harness = GameHarness.launch(MagicCardsGame.class, MagicCardsVariant.GRID_2X2, FAST)) {
            findWinner(harness, 4);
            assertThat(harness.goalsReached()).isEqualTo(1);

            harness.waitUntil(() -> cardCount(harness) == 4, TIMEOUT, "a new round");
            assertThat(harness.ended()).isFalse();
            assertThat(faceDownCards(harness)).isEqualTo(4);
            assertThat(rootDisabled(harness)).isTrue();
            for (int card = 0; card < 4; card++) {
                assertThat(opacity(harness, card)).isEqualTo(1);
            }

            findWinner(harness, 4);
            assertThat(harness.goalsReached()).isEqualTo(2);
            assertThat(harness.ended()).isFalse();
        }
    }

    private static void findWinner(GameHarness harness, int count) {
        int goals = harness.goalsReached();
        for (int card = 0; card < count && harness.goalsReached() == goals; card++) {
            int index = card;
            harness.fixate(node -> isCard(node, index), FIXATION);
            harness.lookAway();
        }
        assertThat(harness.goalsReached()).isEqualTo(goals + 1);
    }

    private static boolean isCard(Node node, int index) {
        return (MagicCardsBoard.CARD_STYLE + "-" + index).equals(node.getId());
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.

    private static int cardCount(GameHarness harness) {
        return FxToolkit.call(() -> count(harness.context().root(), false));
    }

    private static int faceDownCards(GameHarness harness) {
        return FxToolkit.call(() -> count(harness.context().root(), true));
    }

    private static int count(Node node, boolean faceDownOnly) {
        int found = 0;
        if (node.getStyleClass().contains(MagicCardsBoard.CARD_STYLE)) {
            found = !faceDownOnly || url((Rectangle) node).endsWith("red-card-game.png") ? 1 : 0;
        }
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                found += count(child, faceDownOnly);
            }
        }
        return found;
    }

    private static String url(Rectangle card) {
        String url = ((ImagePattern) card.getFill()).getImage().getUrl();
        return url == null ? "" : url;
    }

    private static String picture(GameHarness harness, int index) {
        return FxToolkit.call(() -> url(card(harness, index)));
    }

    private static Rectangle card(GameHarness harness, int index) {
        return (Rectangle) harness.context().root().lookup("#" + MagicCardsBoard.CARD_STYLE + "-" + index);
    }

    /** x, y, width, height of a card. */
    private static double[] bounds(GameHarness harness, int index) {
        return FxToolkit.call(() -> {
            Rectangle card = card(harness, index);
            return new double[] {card.getX(), card.getY(), card.getWidth(), card.getHeight()};
        });
    }

    private static double opacity(GameHarness harness, int index) {
        return FxToolkit.call(() -> card(harness, index).getOpacity());
    }

    private static boolean gaugeShown(GameHarness harness, int index) {
        return FxToolkit.call(() -> harness.context().root().lookup("#" + MagicCardsBoard.GAUGE_STYLE + "-" + index)
            .isVisible());
    }

    private static boolean rootDisabled(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().isDisable());
    }
}
