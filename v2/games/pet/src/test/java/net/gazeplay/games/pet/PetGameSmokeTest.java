package net.gazeplay.games.pet;

import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.shape.Rectangle;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.NoVariant;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Looks after the pet with a simulated gaze (1280 x 800 window): the hand follows the gaze in the zone, the
 * buttons change the room after the v1 button fixation, the full spoon taken from the bowl feeds the pet, the
 * shower runs, and the ball comes when the hand touches the pet in the park. Then checks that nothing leaks.
 */
@Tag("fx")
class PetGameSmokeTest {

    /** 300 ms then 400 ms for a button. */
    private static final Settings SETTINGS = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK,
        100, Locale.ENGLISH);
    private static final Duration BUTTON = Duration.ofMillis(1200);
    private static final Duration WAIT = Duration.ofSeconds(20);

    @Test
    void theHandFollowsTheGazeInTheZone() {
        try (GameHarness harness = GameHarness.launch(PetGame.class, NoVariant.DEFAULT, SETTINGS)) {
            assertThat(FxToolkit.call(() -> hand(harness).isVisible())).isFalse();
            lookAt(harness, 400, 300);
            assertThat(FxToolkit.call(() -> hand(harness).isVisible())).isTrue();
            assertThat(handCentre(harness)).containsExactly(400, 300);
            harness.lookAway();
            harness.waitUntil(() -> !FxToolkit.call(() -> hand(harness).isVisible()), WAIT, "the hand to go");
        }
    }

    @Test
    void theFullSpoonFeedsThePet() {
        try (GameHarness harness = GameHarness.launch(PetGame.class, NoVariant.DEFAULT, SETTINGS)) {
            harness.fixate(node -> (PetHouse.BUTTON_STYLE + "-2").equals(node.getId()), BUTTON);
            harness.lookAway();
            harness.waitUntil(() -> count(harness, PetHouse.BOWL_STYLE) == 1, WAIT, "the kitchen");
            harness.waitFor(Duration.ofMillis(400)); // the pet shrinks back to its size

            harness.fixate(node -> node.getStyleClass().contains(PetHouse.BOWL_STYLE), Duration.ofMillis(200));
            double[] mouth = mouth(harness);
            // v1 checks what the hand touches when it moves horizontally (and before it moves vertically): it
            // needs two horizontal moves to know it is on the mouth, then two more to know it has left it.
            lookAt(harness, mouth[0] - 10, mouth[1]);
            lookAt(harness, mouth[0], mouth[1]);
            assertThat(harness.goalsReached()).isZero();
            lookAt(harness, mouth[0] + 30, mouth[1] + 250);
            lookAt(harness, mouth[0] + 40, mouth[1] + 250);
            harness.waitUntil(() -> harness.goalsReached() == 1, WAIT, "the pet to eat");
            harness.lookAway();
        }
    }

    @Test
    void theShowerAndTheBall() {
        try (GameHarness harness = GameHarness.launch(PetGame.class, NoVariant.DEFAULT, SETTINGS)) {
            harness.fixate(node -> (PetHouse.BUTTON_STYLE + "-3").equals(node.getId()), BUTTON);
            harness.lookAway();
            harness.waitUntil(() -> count(harness, PetHouse.DROP_STYLE) == 50, WAIT, "the shower");

            harness.fixate(node -> (PetHouse.BUTTON_STYLE + "-0").equals(node.getId()), BUTTON);
            harness.lookAway();
            harness.waitUntil(() -> count(harness, PetHouse.DROP_STYLE) == 0, WAIT, "the park");
            // The pet runs about: the gaze goes where its body is until the hand touches it.
            harness.waitUntil(() -> {
                double[] body = body(harness);
                lookAt(harness, body[0], body[1]);
                return count(harness, PetHouse.BALL_STYLE) == 1;
            }, WAIT, "the ball");
            harness.lookAway();
            harness.waitUntil(() -> harness.goalsReached() == 1, WAIT, "the ball to go");
            assertThat(count(harness, PetHouse.BALL_STYLE)).isZero();
        }
    }

    private static void lookAt(GameHarness harness, double x, double y) {
        harness.fixatePoint(node -> node.getStyleClass().contains(PetHouse.ZONE_STYLE), x, y, Duration.ofMillis(60));
    }

    private static Rectangle hand(GameHarness harness) {
        return (Rectangle) first(harness, PetHouse.HAND_STYLE);
    }

    private static double[] handCentre(GameHarness harness) {
        return FxToolkit.call(() -> {
            Rectangle hand = hand(harness);
            return new double[] {hand.getX() + hand.getWidth() / 2, hand.getY() + hand.getHeight() / 2};
        });
    }

    private static double[] mouth(GameHarness harness) {
        return FxToolkit.call(() -> {
            PetNode pet = (PetNode) first(harness, PetHouse.PET_STYLE);
            return centre(pet.localToParent(pet.mouth().getBoundsInParent()));
        });
    }

    private static double[] body(GameHarness harness) {
        return FxToolkit.call(() -> {
            PetNode pet = (PetNode) first(harness, PetHouse.PET_STYLE);
            return centre(pet.localToParent(pet.body().getBoundsInParent()));
        });
    }

    private static double[] centre(Bounds bounds) {
        return new double[] {bounds.getCenterX(), bounds.getCenterY()};
    }

    private static Node first(GameHarness harness, String style) {
        return harness.context().root().getChildren().stream()
            .filter(node -> node.getStyleClass().contains(style)).findFirst()
            .orElseThrow(() -> new AssertionError("No " + style));
    }

    private static int count(GameHarness harness, String style) {
        return FxToolkit.call(() -> (int) harness.context().root().getChildren().stream()
            .filter(node -> node.getStyleClass().contains(style)).count());
    }
}
