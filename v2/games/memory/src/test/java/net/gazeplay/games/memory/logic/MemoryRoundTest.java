package net.gazeplay.games.memory.logic;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MemoryRoundTest {

    /** Cards 0 and 2 are pair 0, cards 1 and 3 are pair 1. */
    private static final int[] PAIRS = {0, 1, 0, 1};

    /** Records the requests of the round, as "name card". */
    private static final class Recorder implements MemoryRound.View {
        final List<String> calls = new ArrayList<>();

        @Override
        public void startGauge(int card) {
            calls.add("start " + card);
        }

        @Override
        public void stopGauge(int card) {
            calls.add("stop " + card);
        }

        @Override
        public void firstCardChosen(int card) {
            calls.add("first " + card);
        }

        @Override
        public void secondCardChosen(int card) {
            calls.add("second " + card);
        }

        @Override
        public void showPair(int secondCard) {
            calls.add("show " + secondCard);
        }

        @Override
        public void cardReleased(int card) {
            calls.add("release " + card);
        }

        @Override
        public void pairFound(int first, int second) {
            calls.add("found " + first + " " + second);
        }

        @Override
        public void roundWon() {
            calls.add("won");
        }
    }

    private final Recorder view = new Recorder();

    private static void choose(MemoryRound round, int card) {
        round.entered(card);
        round.fixationCompleted(card);
        round.exited(card);
    }

    /** Mouse (carer) and eye tracker (child) both active: a third gauge ending while a pair is shown. */
    @Test
    void aThirdCardCannotTurnWhileAPairIsShown() {
        MemoryRound round = new MemoryRound(PAIRS, false, view);
        choose(round, 0);
        round.entered(2);
        round.entered(1);
        round.fixationCompleted(2);
        round.fixationCompleted(1);

        assertThat(round.faceUp(1)).isFalse();
        assertThat(view.calls).endsWith("show 2", "stop 1");
        round.pairShown(2);
        assertThat(round.removed(1)).isFalse();
        assertThat(view.calls).endsWith("found 0 2");

        // The round can still be won.
        round.exited(1);
        round.exited(2);
        choose(round, 1);
        choose(round, 3);
        round.pairShown(3);
        assertThat(view.calls).endsWith("won");
    }

    @Test
    void enteringACardStartsItsGaugeAndLeavingStopsIt() {
        MemoryRound round = new MemoryRound(PAIRS, false, view);
        round.entered(0);
        round.exited(0);
        assertThat(view.calls).containsExactly("start 0", "stop 0");
        assertThat(round.faceUp(0)).isFalse();
    }

    @Test
    void aMatchingPairIsShownThenRemovedAndCountsOneTry() {
        MemoryRound round = new MemoryRound(PAIRS, false, view);
        choose(round, 0);
        choose(round, 2);
        assertThat(view.calls).containsExactly("start 0", "first 0", "start 2", "second 2", "show 2");
        assertThat(round.faceUp(0)).isTrue();
        assertThat(round.faceUp(2)).isTrue();

        round.pairShown(2);
        assertThat(view.calls).endsWith("found 0 2");
        assertThat(round.removed(0)).isTrue();
        assertThat(round.removed(2)).isTrue();
        assertThat(round.remainingPairs()).isEqualTo(1);
        assertThat(round.tries()).isEqualTo(1);
    }

    @Test
    void aMismatchTurnsBothCardsBack() {
        MemoryRound round = new MemoryRound(PAIRS, false, view);
        choose(round, 0);
        choose(round, 1);
        round.pairShown(1);
        assertThat(view.calls).endsWith("show 1", "release 0", "release 1");
        assertThat(round.faceUp(0)).isFalse();
        assertThat(round.faceUp(1)).isFalse();
        assertThat(round.tries()).isEqualTo(1);
        // The next card is a first card again.
        choose(round, 3);
        assertThat(view.calls).endsWith("first 3");
    }

    @Test
    void noCardReactsWhileAPairIsShownNorAfterwardsUntilTheGazeComesBack() {
        MemoryRound round = new MemoryRound(PAIRS, false, view);
        choose(round, 0);
        choose(round, 1);
        int before = view.calls.size();
        round.entered(3);
        round.pairShown(1);
        // The gaze has stayed on card 3: still nothing.
        assertThat(view.calls.subList(before, view.calls.size())).containsExactly("release 0", "release 1");
        round.exited(3);
        round.entered(3);
        assertThat(view.calls).endsWith("start 3");
    }

    @Test
    void exitsAreIgnoredWhileAPairIsShown() {
        MemoryRound round = new MemoryRound(PAIRS, false, view);
        choose(round, 0);
        round.entered(1);
        round.fixationCompleted(1);
        int before = view.calls.size();
        round.exited(3);
        assertThat(view.calls).hasSize(before);
    }

    @Test
    void aFaceUpCardIgnoresTheGaze() {
        MemoryRound round = new MemoryRound(PAIRS, false, view);
        round.entered(0);
        round.fixationCompleted(0);
        round.exited(0);
        round.entered(0);
        assertThat(view.calls).containsExactly("start 0", "first 0");
    }

    @Test
    void afterAMismatchTheSecondCardStillLookedAtRestartsAsAFirstCard() {
        MemoryRound round = new MemoryRound(PAIRS, false, view);
        choose(round, 0);
        round.entered(1);
        round.fixationCompleted(1);
        round.pairShown(1);
        assertThat(view.calls).endsWith("release 0", "release 1", "start 1");
        round.fixationCompleted(1);
        assertThat(view.calls).endsWith("first 1");
        assertThat(round.faceUp(1)).isTrue();
        // Its pair completes the try.
        choose(round, 3);
        assertThat(view.calls).endsWith("second 3", "show 3");
    }

    @Test
    void theSecondCardLeftDuringTheDisplayDoesNotRestart() {
        MemoryRound round = new MemoryRound(PAIRS, false, view);
        choose(round, 0);
        round.entered(1);
        round.fixationCompleted(1);
        round.exited(1);
        // Coming back while the card is face up does not count (v1).
        round.entered(1);
        round.pairShown(1);
        assertThat(view.calls).endsWith("release 0", "release 1");
    }

    @Test
    void theOpenVariantComparesAtOnce() {
        MemoryRound round = new MemoryRound(PAIRS, true, view);
        choose(round, 0);
        round.entered(1);
        round.fixationCompleted(1);
        // Mismatch at once, and the gaze still on card 1 restarts its gauge.
        assertThat(view.calls).endsWith("second 1", "release 0", "release 1", "start 1");
        round.exited(1);
        choose(round, 0);
        choose(round, 2);
        assertThat(view.calls).endsWith("second 2", "found 0 2");
    }

    @Test
    void findingEveryPairWinsTheRound() {
        MemoryRound round = new MemoryRound(PAIRS, true, view);
        choose(round, 0);
        choose(round, 2);
        assertThat(view.calls).doesNotContain("won");
        choose(round, 1);
        choose(round, 3);
        assertThat(view.calls).endsWith("found 1 3", "won");
        assertThat(round.remainingPairs()).isZero();
        assertThat(round.tries()).isEqualTo(2);
        // Removed cards ignore the gaze.
        int before = view.calls.size();
        round.entered(0);
        round.exited(0);
        round.fixationCompleted(0);
        assertThat(view.calls).hasSize(before);
    }
}
