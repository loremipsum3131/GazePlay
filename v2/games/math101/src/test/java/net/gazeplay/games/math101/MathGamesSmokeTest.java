package net.gazeplay.games.math101;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Text;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Plays the five Math101 games for real with a simulated gaze, then checks that nothing leaks. The display's pointer
 * (a gaze channel, as in v1) is parked outside the window.
 */
@Tag("fx")
class MathGamesSmokeTest {

    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);
    private static final Duration FIXATION = Duration.ofMillis(700);
    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    @Test
    void addition() {
        play(AdditionGame.class, AdditionVariant.TO_8);
    }

    @Test
    void subtraction() {
        play(SubtractionGame.class, SubtractionVariant.TO_20);
    }

    @Test
    void multiplication() {
        play(MultiplicationGame.class, MultiplicationVariant.TO_12);
    }

    @Test
    void division() {
        play(DivisionGame.class, DivisionVariant.TO_10);
    }

    @Test
    void allOperations() {
        play(AllOperationsGame.class, AllOperationsVariant.TO_5);
    }

    private static <V extends Enum<V>> void play(Class<? extends Game<V>> game, V variant) {
        try (GameHarness harness = GameHarness.launch(game, variant, FAST)) {
            assertThat(cards(harness)).isEqualTo(3);
            int answer = answer(formula(harness));
            int right = cardWith(harness, answer);
            int wrong = (right + 1) % 3;

            // A wrong card: a cross, then it fades out; it no longer reacts.
            harness.fixate(node -> isCard(node, wrong), FIXATION);
            harness.lookAway();
            assertThat(harness.goalsReached()).isZero();
            assertThat(numberShown(harness, wrong)).isFalse();
            harness.waitUntil(() -> cardOpacity(harness, wrong) == 0, TIMEOUT, "the wrong card to fade out");

            harness.fixate(node -> isCard(node, right), FIXATION);
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(1);
            assertThat(cards(harness)).isEqualTo(1);
            // The tick grows, the win transition plays, then a new question.
            harness.waitUntil(() -> cards(harness) == 3, TIMEOUT, "a new question");
            assertThat(harness.context().stats().goalsToReach()).isEqualTo(2);
            assertThat(harness.ended()).isFalse();
        }
    }

    private static boolean isCard(Node node, int index) {
        return (MathBoard.CARD_STYLE + "-" + index).equals(node.getId());
    }

    private static int answer(String formula) {
        String[] parts = formula.trim().split(" ", -1);
        int a = Integer.parseInt(parts[0]);
        int b = Integer.parseInt(parts[2]);
        return switch (parts[1]) {
            case "+" -> a + b;
            case "-" -> a - b;
            case "*" -> a * b;
            default -> a / b;
        };
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.

    private static int cards(GameHarness harness) {
        return FxToolkit.call(() -> (int) harness.context().root().getChildren().stream()
            .filter(node -> node.getStyleClass().contains(MathBoard.CARD_STYLE)).count());
    }

    private static String formula(GameHarness harness) {
        return FxToolkit.call(() -> ((Text) harness.context().root().lookup("." + MathBoard.FORMULA_STYLE)).getText());
    }

    private static Text number(GameHarness harness, int index) {
        Parent card = (Parent) harness.context().root().lookup("#" + MathBoard.CARD_STYLE + "-" + index);
        StackPane stack = (StackPane) card.getChildrenUnmodifiable().getFirst();
        return (Text) stack.getChildren().get(1);
    }

    private static int cardWith(GameHarness harness, int value) {
        return FxToolkit.call(() -> {
            for (int index = 0; index < 3; index++) {
                if (number(harness, index).getText().equals(Integer.toString(value))) {
                    return index;
                }
            }
            throw new AssertionError("no card holds " + value);
        });
    }

    private static boolean numberShown(GameHarness harness, int index) {
        return FxToolkit.call(() -> number(harness, index).getOpacity() > 0);
    }

    private static double cardOpacity(GameHarness harness, int index) {
        return FxToolkit.call(() -> ((StackPane) ((Parent) harness.context().root()
            .lookup("#" + MathBoard.CARD_STYLE + "-" + index)).getChildrenUnmodifiable().getFirst())
            .getChildren().getFirst().getOpacity());
    }
}
