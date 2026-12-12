package net.gazeplay.games.simon;

import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import net.gazeplay.games.simon.logic.Pad;
import net.gazeplay.sdk.BackgroundStyle;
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
 * Plays Simon for real with a simulated gaze, for every variant, then checks that nothing leaks. The computer's
 * turns keep their v1 timing (3 s before the first note, a note every 3 s), so the tests last a few seconds each.
 */
@Tag("fx")
class SimonGameSmokeTest {

    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);
    private static final Duration FIXATION = Duration.ofMillis(700);
    private static final Duration TURN_TIMEOUT = Duration.ofSeconds(20);

    /** Notes the computer played during a turn, and when the first one lit up. */
    private record Turn(List<Pad> notes, long firstNoteMillis) {
    }

    @ParameterizedTest
    @EnumSource(value = SimonVariant.class, names = {"EASY_CLASSIC", "NORMAL_CLASSIC", "HARD_CLASSIC"})
    void theComputerPlaysOneNoteAfterThreeSecondsThenThePlayerRepeatsIt(SimonVariant variant) {
        try (GameHarness harness = GameHarness.launch(SimonGame.class, variant, FAST)) {
            assertThat(enabledPads(harness)).isZero();

            Turn turn = computerTurn(harness);
            assertThat(turn.notes()).hasSize(1);
            assertThat(turn.firstNoteMillis()).as("lead-in before the first note").isGreaterThanOrEqualTo(2500);
            assertThat(opacity(harness, SimonBoard.PAD_STYLE + "-" + turn.notes().getFirst())).isEqualTo(1);

            harness.fixate(node -> isPad(node, turn.notes().getFirst()), FIXATION);
            assertThat(opacity(harness, SimonBoard.RIGHT_ID)).isEqualTo(1);
            assertThat(opacity(harness, SimonBoard.WRONG_ID)).isZero();
            assertThat(enabledPads(harness)).isZero();
            harness.lookAway();
            assertThat(harness.ended()).isFalse();
            assertThat(harness.goalsReached()).isZero();
            assertThat(picturesLoaded(harness)).isTrue();
        }
    }

    @Test
    void aWrongTurnReplaysTheSequenceAndARightOneAddsANote() {
        try (GameHarness harness = GameHarness.launch(SimonGame.class, SimonVariant.EASY_CLASSIC, FAST)) {
            Pad first = computerTurn(harness).notes().getFirst();

            harness.fixate(node -> isPad(node, other(first)), FIXATION);
            harness.lookAway();
            assertThat(opacity(harness, SimonBoard.WRONG_ID)).isEqualTo(1);
            assertThat(opacity(harness, SimonBoard.RIGHT_ID)).isZero();
            assertThat(computerTurn(harness).notes()).containsExactly(first);
            assertThat(opacity(harness, SimonBoard.WRONG_ID)).as("the picture stays 2 s").isZero();

            harness.fixate(node -> isPad(node, first), FIXATION);
            harness.lookAway();
            assertThat(opacity(harness, SimonBoard.RIGHT_ID)).isEqualTo(1);
            List<Pad> second = computerTurn(harness).notes();
            assertThat(second).hasSize(2).startsWith(first);
            assertThat(harness.ended()).isFalse();
        }
    }

    @Test
    void inCopyModeThePlayerStartsAndTheComputerRepeatsThePlayersNote() {
        try (GameHarness harness = GameHarness.launch(SimonGame.class, SimonVariant.MODE2, FAST)) {
            assertThat(enabledPads(harness)).isEqualTo(4);

            // A glance: the gauge shows and the pad dims, then both come back; nothing is played.
            harness.fixate(node -> isPad(node, Pad.BLUE), Duration.ofMillis(150));
            assertThat(opacity(harness, SimonBoard.GAUGE_STYLE + "-" + Pad.BLUE)).isEqualTo(1);
            assertThat(opacity(harness, SimonBoard.PAD_STYLE + "-" + Pad.BLUE)).isEqualTo(SimonBoard.LOOKED_OPACITY);
            harness.lookAway();
            assertThat(opacity(harness, SimonBoard.GAUGE_STYLE + "-" + Pad.BLUE)).isZero();
            assertThat(opacity(harness, SimonBoard.PAD_STYLE + "-" + Pad.BLUE)).isEqualTo(1);
            assertThat(opacity(harness, SimonBoard.RIGHT_ID)).isZero();
            assertThat(enabledPads(harness)).isEqualTo(4);

            harness.fixate(node -> isPad(node, Pad.BLUE), FIXATION);
            harness.lookAway();
            assertThat(opacity(harness, SimonBoard.RIGHT_ID)).isEqualTo(1);
            assertThat(enabledPads(harness)).isZero();
            assertThat(computerTurn(harness).notes()).containsExactly(Pad.BLUE);

            harness.fixate(node -> isPad(node, Pad.BLUE), FIXATION);
            harness.fixate(node -> isPad(node, Pad.RED), FIXATION);
            harness.lookAway();
            assertThat(opacity(harness, SimonBoard.RIGHT_ID)).isEqualTo(1);
            assertThat(computerTurn(harness).notes()).containsExactly(Pad.BLUE, Pad.RED);
        }
    }

    @Test
    void inMultiplayerEachWrongTurnEliminatesAPlayerThenTheGameEnds() {
        try (GameHarness harness = GameHarness.launch(SimonGame.class, SimonVariant.MODE3, FAST)) {
            assertThat(playerText(harness)).isEqualTo("Player 1 turn");
            Pad first = computerTurn(harness).notes().getFirst();

            harness.fixate(node -> isPad(node, other(first)), FIXATION);
            harness.lookAway();
            assertThat(opacity(harness, SimonBoard.WRONG_ID)).isEqualTo(1);
            assertThat(playerText(harness)).isEqualTo("Player 2 turn");
            assertThat(harness.ended()).isFalse();

            assertThat(computerTurn(harness).notes()).containsExactly(first);
            harness.fixate(node -> isPad(node, other(first)), FIXATION);
            harness.lookAway();
            harness.waitUntil(harness::ended, Duration.ofSeconds(5), "the end of the game");
        }
    }

    /**
     * Follows a computer's turn until the pads are enabled again: the pads lit one after the other (a pad lit twice
     * in a row is unlit for 1 s in between).
     */
    private static Turn computerTurn(GameHarness harness) {
        long start = System.nanoTime();
        long deadline = start + TURN_TIMEOUT.toNanos();
        List<Pad> notes = new ArrayList<>();
        long firstNote = -1;
        Pad previous = null;
        while (enabledPads(harness) != 4) {
            assertThat(System.nanoTime()).as("end of the computer's turn").isLessThan(deadline);
            Pad lit = litPad(harness);
            if (lit != null && lit != previous) {
                notes.add(lit);
                if (firstNote < 0) {
                    firstNote = (System.nanoTime() - start) / 1_000_000;
                }
            }
            previous = lit;
            harness.waitFor(Duration.ofMillis(20));
        }
        assertThat(litPad(harness)).as("no pad lit during the player's turn").isNull();
        return new Turn(notes, firstNote);
    }

    private static boolean isPad(Node node, Pad pad) {
        return (SimonBoard.PAD_STYLE + "-" + pad).equals(node.getId());
    }

    private static Pad other(Pad pad) {
        return switch (pad) {
            case RED -> Pad.GREEN;
            case GREEN -> Pad.YELLOW;
            case YELLOW -> Pad.BLUE;
            case BLUE -> Pad.RED;
        };
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.

    private static int enabledPads(GameHarness harness) {
        return FxToolkit.call(() -> (int) harness.context().root().getChildren().stream()
            .filter(node -> node.getStyleClass().contains(SimonBoard.PAD_STYLE) && !node.isDisable()).count());
    }

    private static Pad litPad(GameHarness harness) {
        return FxToolkit.call(() -> {
            for (Pad pad : Pad.values()) {
                Node node = harness.context().root().lookup("#" + SimonBoard.PAD_STYLE + "-" + pad);
                if (node != null && Math.abs(node.getOpacity() - SimonBoard.LIT_OPACITY) < 0.01) {
                    return pad;
                }
            }
            return null;
        });
    }

    private static double opacity(GameHarness harness, String id) {
        return FxToolkit.call(() -> harness.context().root().lookup("#" + id).getOpacity());
    }

    private static String playerText(GameHarness harness) {
        return FxToolkit.call(() -> ((Label) harness.context().root().lookup("#" + SimonBoard.PLAYER_ID)).getText());
    }

    private static boolean picturesLoaded(GameHarness harness) {
        return FxToolkit.call(() -> {
            for (String id : List.of(SimonBoard.RIGHT_ID, SimonBoard.WRONG_ID)) {
                if (!(harness.context().root().lookup("#" + id) instanceof ImageView view) || view.getImage() == null
                    || view.getImage().isError()) {
                    return false;
                }
            }
            return true;
        });
    }
}
