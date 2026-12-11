package net.gazeplay.games.dice;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.shape.MeshView;
import javafx.scene.text.Text;
import javafx.scene.transform.Rotate;
import net.gazeplay.games.dice.logic.DieRoll;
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

/** Plays each variant for real with a simulated gaze on the roll button, then checks that nothing leaks. */
@Tag("fx")
class DiceGameSmokeTest {

    /** Fixation of 400 ms: the button fires after 300 + 400 ms (v1 {@code ProgressButton}). */
    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);

    private static boolean isButton(Node node) {
        return node.getStyleClass().contains(DiceBoard.BUTTON_STYLE_CLASS);
    }

    @ParameterizedTest
    @EnumSource(DiceVariant.class)
    void lookingAtTheButtonRollsTheDiceAndShowsTheirTotal(DiceVariant variant) {
        try (GameHarness harness = GameHarness.launch(DiceGame.class, variant, FAST)) {
            assertThat(faces(harness)).hasSize(variant.count()).containsOnly(1);
            assertThat(totalText(harness)).isEmpty();

            // The still pointer of the nested display may have rolled the dice at launch: count from here.
            harness.lookAway();
            harness.waitFor(Duration.ofMillis(1800));
            int before = harness.goalsReached();

            harness.fixate(DiceGameSmokeTest::isButton, Duration.ofMillis(900));
            assertThat(harness.goalsReached()).isEqualTo(before + 1);
            assertThat(totalOpacity(harness)).isZero();
            assertThat(diceTurned(harness)).isTrue();

            // The dice roll for 1.5 s: a fixation that ends meanwhile throws nothing (v1 "active" flag).
            harness.lookAway();
            harness.fixate(DiceGameSmokeTest::isButton, Duration.ofMillis(750));
            assertThat(harness.goalsReached()).isEqualTo(before + 1);

            // At rest: the total of the faces shown fades in over 2 s.
            harness.lookAway();
            harness.waitFor(Duration.ofMillis(3200));
            List<Integer> faces = faces(harness);
            assertThat(faces).hasSize(variant.count()).allMatch(face -> face >= 1 && face <= 6);
            assertThat(totalText(harness)).isEqualTo(
                Integer.toString(faces.stream().mapToInt(Integer::intValue).sum()));
            assertThat(totalOpacity(harness)).isEqualTo(1);

            // A new throw.
            harness.fixate(DiceGameSmokeTest::isButton, Duration.ofMillis(900));
            assertThat(harness.goalsReached()).isEqualTo(before + 2);
            assertThat(totalOpacity(harness)).isZero();
        }
    }

    @Test
    void theGaugeShowsFromTheEntryAndAShortGlanceThrowsNothing() {
        try (GameHarness harness = GameHarness.launch(DiceGame.class, DiceVariant.DICE_2, FAST)) {
            harness.lookAway();
            harness.waitFor(Duration.ofMillis(1800));
            int before = harness.goalsReached();

            // Inside the 300 ms delay of the v1 button: the gauge is shown, still empty.
            harness.fixate(DiceGameSmokeTest::isButton, Duration.ofMillis(150));
            assertThat(gaugeOpacity(harness)).isEqualTo(0.5);
            harness.lookAway();
            assertThat(gaugeOpacity(harness)).isZero();

            // 300 + 400 ms are needed: 600 ms are not enough.
            harness.fixate(DiceGameSmokeTest::isButton, Duration.ofMillis(600));
            harness.lookAway();
            harness.waitFor(Duration.ofMillis(300));
            assertThat(harness.goalsReached()).isEqualTo(before);
            assertThat(gaugeOpacity(harness)).isZero();
        }
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.

    private static List<Integer> faces(GameHarness harness) {
        return FxToolkit.call(() -> {
            List<Integer> faces = new ArrayList<>();
            collectFaces(harness.context().root(), faces);
            return faces;
        });
    }

    private static void collectFaces(Node node, List<Integer> faces) {
        if (node instanceof MeshView die && die.getStyleClass().contains(DieView.STYLE_CLASS)) {
            faces.add(DieRoll.face(restAngle(die, 0), restAngle(die, 1)));
        } else if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                collectFaces(child, faces);
            }
        }
    }

    private static int restAngle(MeshView die, int axis) {
        return Math.floorMod((int) Math.round(((Rotate) die.getTransforms().get(axis)).getAngle()), 360);
    }

    private static boolean diceTurned(GameHarness harness) {
        Node die = harness.find(node -> node.getStyleClass().contains(DieView.STYLE_CLASS));
        return FxToolkit.call(() -> ((Rotate) die.getTransforms().get(0)).getAngle() > 0);
    }

    private static String totalText(GameHarness harness) {
        Node total = harness.find(node -> node.getStyleClass().contains(DiceBoard.TOTAL_STYLE_CLASS));
        return FxToolkit.call(() -> ((Text) total).getText());
    }

    private static double totalOpacity(GameHarness harness) {
        Node total = harness.find(node -> node.getStyleClass().contains(DiceBoard.TOTAL_STYLE_CLASS));
        return FxToolkit.call(total::getOpacity);
    }

    private static double gaugeOpacity(GameHarness harness) {
        Node gauge = harness.find(node -> node instanceof ProgressIndicator
            && node.getStyleClass().contains(DiceBoard.GAUGE_STYLE_CLASS));
        return FxToolkit.call(gauge::getOpacity);
    }
}
