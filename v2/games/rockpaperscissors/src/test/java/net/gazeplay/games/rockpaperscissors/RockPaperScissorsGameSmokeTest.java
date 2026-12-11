package net.gazeplay.games.rockpaperscissors;

import javafx.scene.Node;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.text.Text;
import net.gazeplay.games.rockpaperscissors.logic.HandSign;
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
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;

/** Plays each variant for real with a simulated gaze on the signs, then checks that nothing leaks. */
@Tag("fx")
class RockPaperScissorsGameSmokeTest {

    /** Fixation of 400 ms: a sign is chosen after 300 + 400 ms (v1 {@code ProgressButton}). */
    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);
    private static final Duration CHOOSE = Duration.ofMillis(900);
    /** Win transition (about 7 s) and thumb animation (3 s), with margin for a loaded machine. */
    private static final Duration RESULT = Duration.ofSeconds(20);

    private static Predicate<Node> button(HandSign sign) {
        return node -> node.getStyleClass().contains(HandButton.STYLE_CLASS)
            && sign.name().toLowerCase(Locale.ROOT).equals(node.getId());
    }

    /** The sign that beats {@code sign}. */
    private static HandSign winnerAgainst(HandSign sign) {
        for (HandSign candidate : HandSign.playable()) {
            if (candidate.fight(sign) == 1) {
                return candidate;
            }
        }
        throw new AssertionError("Nothing beats " + sign);
    }

    @ParameterizedTest
    @EnumSource(value = RockPaperScissorsVariant.class, names = "VISIBLE_.*", mode = EnumSource.Mode.MATCH_ALL)
    void visibleOpponentAWrongSignGoesAwayAndTheWinningOneScores(RockPaperScissorsVariant variant) {
        try (GameHarness harness = GameHarness.launch(RockPaperScissorsGame.class, variant, FAST)) {
            HandSign opponent = opponentSign(harness);
            assertThat(opponent).isNotEqualTo(HandSign.UNKNOWN);
            assertThat(scoreTexts(harness)).isEqualTo("0/" + variant.roundsToWin());

            // The same sign is a draw: it does not win, only this button goes away.
            harness.fixate(button(opponent), CHOOSE);
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(1);
            assertThat(state(harness, opponent)).isEqualTo("removed");
            assertThat(state(harness, winnerAgainst(opponent))).isEqualTo("active");
            assertThat(scoreTexts(harness)).isEqualTo("0/" + variant.roundsToWin());

            harness.fixate(button(winnerAgainst(opponent)), CHOOSE);
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(2);
            assertThat(scoreTexts(harness)).isEqualTo("1/" + variant.roundsToWin());
            for (HandSign sign : HandSign.playable()) {
                assertThat(state(harness, sign)).isEqualTo("removed");
            }
        }
    }

    @Test
    void visibleOpponentTheNextRoundStartsAfterTheWinTransition() {
        try (GameHarness harness = GameHarness.launch(RockPaperScissorsGame.class, RockPaperScissorsVariant.VISIBLE_3,
            FAST)) {
            harness.fixate(button(winnerAgainst(opponentSign(harness))), CHOOSE);
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(1);
            // During the transition, looking at the removed signs does nothing.
            harness.fixate(button(HandSign.PAPER), CHOOSE);
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(1);

            harness.waitUntil(() -> allActive(harness), RESULT, "the next round");
            assertThat(opponentSign(harness)).isNotEqualTo(HandSign.UNKNOWN);
            assertThat(scoreTexts(harness)).isEqualTo("1/3");
            harness.fixate(button(winnerAgainst(opponentSign(harness))), CHOOSE);
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(2);
            assertThat(scoreTexts(harness)).isEqualTo("2/3");
        }
    }

    @ParameterizedTest
    @EnumSource(value = RockPaperScissorsVariant.class, names = "HIDE_.*", mode = EnumSource.Mode.MATCH_ALL)
    void hiddenOpponentRevealsItsSignAndTheChosenOneStaysInactiveUntilTheNextRound(RockPaperScissorsVariant variant) {
        try (GameHarness harness = GameHarness.launch(RockPaperScissorsGame.class, variant, FAST)) {
            assertThat(opponentSign(harness)).isEqualTo(HandSign.UNKNOWN);
            assertThat(scoreTexts(harness)).isEqualTo("0/0");

            harness.fixate(button(HandSign.ROCK), CHOOSE);
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(1);
            HandSign opponent = opponentSign(harness);
            assertThat(opponent).isNotEqualTo(HandSign.UNKNOWN);
            int result = HandSign.ROCK.fight(opponent);
            assertThat(scoreTexts(harness)).isEqualTo((result == 1 ? 1 : 0) + "/" + (result == -1 ? 1 : 0));
            assertThat(state(harness, HandSign.ROCK)).isEqualTo("frozen");
            assertThat(state(harness, HandSign.PAPER)).isEqualTo("removed");
            assertThat(state(harness, HandSign.SCISSORS)).isEqualTo("removed");
            assertThat(thumb(harness)).isEqualTo(result == 0 ? "hidden" : result == 1 ? "up" : "down");

            // While the result shows, coming back to the chosen sign chooses nothing.
            harness.fixate(button(HandSign.ROCK), CHOOSE);
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(1);

            harness.waitUntil(() -> allActive(harness), RESULT, "the next round");
            assertThat(opponentSign(harness)).isEqualTo(HandSign.UNKNOWN);
            assertThat(thumb(harness)).isEqualTo("hidden");
            harness.fixate(button(HandSign.PAPER), CHOOSE);
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(2);
        }
    }

    @Test
    void hiddenOpponentTheGameEndsWhenOneSideHasWonItsRounds() {
        try (GameHarness harness = GameHarness.launch(RockPaperScissorsGame.class, RockPaperScissorsVariant.HIDE_BO3,
            FAST)) {
            for (int round = 0; round < 40 && !harness.ended(); round++) {
                harness.waitUntil(() -> allActive(harness) || harness.ended(), RESULT, "a round");
                if (harness.ended()) {
                    break;
                }
                harness.fixate(button(HandSign.SCISSORS), CHOOSE);
                harness.lookAway();
                harness.waitUntil(() -> !allActive(harness) || harness.ended(), RESULT, "the result");
            }
            harness.waitUntil(harness::ended, RESULT, "the end of the game");
            assertThat(harness.goalsReached()).isBetween(2, 40);
        }
    }

    @Test
    void aSignIsChosenAfter300MsAndTheFixationWithTheGaugeShownFromTheEntry() {
        try (GameHarness harness = GameHarness.launch(RockPaperScissorsGame.class, RockPaperScissorsVariant.HIDE_BO5,
            FAST)) {
            harness.fixate(button(HandSign.PAPER), Duration.ofMillis(150));
            assertThat(gaugeOpacity(harness, HandSign.PAPER)).isEqualTo(0.5);
            harness.lookAway();
            assertThat(gaugeOpacity(harness, HandSign.PAPER)).isZero();

            // 300 + 400 ms are needed: 400 ms are not enough (margin for a loaded machine).
            harness.fixate(button(HandSign.PAPER), Duration.ofMillis(400));
            harness.lookAway();
            harness.waitFor(Duration.ofMillis(300));
            assertThat(harness.goalsReached()).isZero();
            assertThat(allActive(harness)).isTrue();

            harness.fixate(button(HandSign.PAPER), CHOOSE);
            assertThat(harness.goalsReached()).isEqualTo(1);
            assertThat(gaugeOpacity(harness, HandSign.PAPER)).isZero();
            harness.lookAway();
        }
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.

    private static HandSign opponentSign(GameHarness harness) {
        Node opponent = harness.find(node -> node.getStyleClass().contains(RockPaperScissorsBoard.OPPONENT_STYLE_CLASS));
        return FxToolkit.call(() -> (HandSign) opponent.getUserData());
    }

    private static String state(GameHarness harness, HandSign sign) {
        Node button = harness.find(button(sign));
        return FxToolkit.call(() -> {
            if (!button.isDisable() && button.getOpacity() == 1) {
                return "active";
            }
            if (button.isDisable() && button.getOpacity() == 1) {
                return "frozen";
            }
            return button.isDisable() && button.getOpacity() == 0 ? "removed" : "inconsistent";
        });
    }

    private static boolean allActive(GameHarness harness) {
        for (HandSign sign : HandSign.playable()) {
            if (!"active".equals(state(harness, sign))) {
                return false;
            }
        }
        return true;
    }

    private static String scoreTexts(GameHarness harness) {
        Node player = harness.find(node -> node.getStyleClass().contains(RockPaperScissorsBoard.PLAYER_SCORE_STYLE_CLASS));
        Node other = harness.find(node -> node.getStyleClass().contains(RockPaperScissorsBoard.OPPONENT_SCORE_STYLE_CLASS));
        return FxToolkit.call(() -> ((Text) player).getText() + "/" + ((Text) other).getText());
    }

    private static String thumb(GameHarness harness) {
        Node thumb = harness.find(node -> node.getStyleClass().contains(RockPaperScissorsBoard.THUMB_STYLE_CLASS));
        return FxToolkit.call(() -> {
            if (!thumb.isVisible()) {
                return "hidden";
            }
            return Boolean.TRUE.equals(thumb.getUserData()) ? "up" : "down";
        });
    }

    private static double gaugeOpacity(GameHarness harness, HandSign sign) {
        Node gauge = harness.find(node -> node instanceof ProgressIndicator
            && node.getStyleClass().contains(HandButton.GAUGE_STYLE_CLASS)
            && node.getParent() != null && sign.name().toLowerCase(Locale.ROOT).equals(node.getParent().getId()));
        return FxToolkit.call(gauge::getOpacity);
    }
}
