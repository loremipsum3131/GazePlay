package net.gazeplay.games.spotthedifferences;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.image.ImageView;
import javafx.scene.shape.Circle;
import javafx.scene.text.Text;
import net.gazeplay.games.spotthedifferences.logic.BoardLayout;
import net.gazeplay.games.spotthedifferences.logic.Puzzle;
import net.gazeplay.games.spotthedifferences.logic.Puzzles;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.NoVariant;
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
import static org.assertj.core.api.Assertions.within;

/**
 * Plays Spot the Difference with a simulated gaze, then checks that nothing leaks. The harness window is
 * 1280 x 800. The display's pointer (a gaze channel, as in v1) is parked outside the window.
 */
@Tag("fx")
class SpotTheDifferencesGameSmokeTest {

    /** The "next" button fires after 300 ms + 400 ms. */
    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);
    /** A 5 s fixation: the differences do not depend on it (v1: one second). */
    private static final Settings SLOW = new Settings(Duration.ofSeconds(5), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);
    /** More than the v1 second on a difference. */
    private static final Duration FIND = Duration.ofMillis(1400);
    /** Well under the v1 second (the harness adds about 60 ms). */
    private static final Duration GLANCE = Duration.ofMillis(550);

    @Test
    void startsWithTheFirstV1PuzzleItsTextsAndInvisibleCirclesPlacedAsInV1() {
        try (GameHarness harness = GameHarness.launch(SpotTheDifferencesGame.class, NoVariant.DEFAULT, SLOW)) {
            assertThat(pictureUrls(harness)).hasSize(2);
            assertThat(pictureUrls(harness).getFirst()).endsWith("/games/spotthedifferences/images/house1.png");
            assertThat(pictureUrls(harness).getLast()).endsWith("/games/spotthedifferences/images/house2.png");
            assertThat(texts(harness)).containsExactly("Spot all the differences", "Differences found:", "0/4");
            assertThat(FxToolkit.call(() -> harness.context().stats().goalsToReach())).isEqualTo(4);

            Puzzle house = Puzzles.ALL.getFirst();
            BoardLayout layout = FxToolkit.call(() -> BoardLayout.of(harness.context().widthProperty().get(),
                harness.context().heightProperty().get(), house.imageWidth(), house.imageHeight()));
            List<double[]> circles = circles(harness);
            assertThat(circles).hasSize(8);
            for (int i = 0; i < 4; i++) {
                assertCircle(circles.get(2 * i), layout.left(house.differences().get(i)));
                assertCircle(circles.get(2 * i + 1), layout.right(house.differences().get(i)));
            }
            assertThat(circles).allSatisfy(circle -> assertThat(circle[3]).as("opacity").isZero());

            // The v1 layout: pictures at the top, centred, GAP / 2 px left of where v1 puts the circles.
            List<double[]> pictures = pictureBounds(harness);
            double offset = BoardLayout.GAP / 2;
            assertThat(pictures.getFirst()).containsExactly(new double[] {layout.leftOrigin() - offset, 0,
                layout.pictureWidth(), layout.pictureHeight()}, within(0.5));
            assertThat(pictures.getLast()).containsExactly(new double[] {layout.rightOrigin() - offset, 0,
                layout.pictureWidth(), layout.pictureHeight()}, within(0.5));
        }
    }

    /** Min x, min y, width and height of both pictures in the game area. */
    private static List<double[]> pictureBounds(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root()
            .lookupAll("." + SpotTheDifferencesBoard.PICTURE_STYLE).stream()
            .map(node -> {
                javafx.geometry.Bounds bounds = harness.context().root().sceneToLocal(
                    node.localToScene(node.getBoundsInLocal()));
                return new double[] {bounds.getMinX(), bounds.getMinY(), bounds.getWidth(), bounds.getHeight()};
            }).toList());
    }

    @Test
    void lookingAtADifferenceForOneSecondCirclesItOnBothPicturesWhateverTheFixationLength() {
        try (GameHarness harness = GameHarness.launch(SpotTheDifferencesGame.class, NoVariant.DEFAULT, SLOW)) {
            harness.fixate(node -> "right-1".equals(node.getId()), FIND);
            harness.lookAway();

            assertThat(opacity(harness, "left-1")).isEqualTo(1);
            assertThat(opacity(harness, "right-1")).isEqualTo(1);
            assertThat(opacity(harness, "left-0")).isZero();
            assertThat(harness.goalsReached()).isEqualTo(1);
            assertThat(texts(harness).getLast()).isEqualTo("1/4");

            // A found difference counts once.
            harness.fixate(node -> "left-1".equals(node.getId()), FIND);
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(1);
        }
    }

    @Test
    void glancesShorterThanOneSecondFindNothingEvenTogether() {
        try (GameHarness harness = GameHarness.launch(SpotTheDifferencesGame.class, NoVariant.DEFAULT, SLOW)) {
            // Two visits of about 0.6 s: leaving the circle resets its timer, as in v1.
            harness.fixate(node -> "left-2".equals(node.getId()), GLANCE);
            harness.lookAway();
            harness.fixate(node -> "left-2".equals(node.getId()), GLANCE);
            harness.lookAway();

            assertThat(opacity(harness, "left-2")).isZero();
            assertThat(harness.goalsReached()).isZero();
        }
    }

    @Test
    void theNextButtonShowsTheNextPuzzle() {
        try (GameHarness harness = GameHarness.launch(SpotTheDifferencesGame.class, NoVariant.DEFAULT, FAST)) {
            harness.fixate(node -> "left-0".equals(node.getId()), FIND);
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(1);

            harness.fixate(node -> SpotTheDifferencesBoard.NEXT_ID.equals(node.getId()), Duration.ofSeconds(1));
            harness.lookAway();

            assertThat(pictureUrls(harness).getFirst()).endsWith("/images/camp1.png");
            assertThat(pictureUrls(harness).getLast()).endsWith("/images/camp2.png");
            assertThat(circles(harness)).hasSize(12)
                .allSatisfy(circle -> assertThat(circle[3]).as("opacity").isZero());
            assertThat(texts(harness).getLast()).isEqualTo("0/6");
            // v1: the goals of the skipped puzzle stay counted.
            assertThat(FxToolkit.call(() -> harness.context().stats().goalsToReach())).isEqualTo(10);
            assertThat(harness.goalsReached()).isEqualTo(1);
        }
    }

    @Test
    void findingEveryDifferenceEndsTheRoundWithTheWinTransition() {
        try (GameHarness harness = GameHarness.launch(SpotTheDifferencesGame.class, NoVariant.DEFAULT, SLOW)) {
            for (int i = 0; i < 4; i++) {
                String id = "left-" + i;
                harness.fixate(node -> id.equals(node.getId()), FIND);
                harness.lookAway();
                assertThat(harness.goalsReached()).isEqualTo(i + 1);
            }
            assertThat(texts(harness).getLast()).isEqualTo("4/4");
            assertThat(harness.ended()).isFalse();
            // Win transition (about 7 s), then the end of the round.
            harness.waitUntil(harness::ended, Duration.ofSeconds(20), "the end of the round");
        }
    }

    private static void assertCircle(double[] actual, BoardLayout.Circle expected) {
        assertThat(actual[0]).as("centre x").isCloseTo(expected.centerX(), within(1e-6));
        assertThat(actual[1]).as("centre y").isCloseTo(expected.centerY(), within(1e-6));
        assertThat(actual[2]).as("radius").isCloseTo(expected.radius(), within(1e-6));
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.

    /** Centre x, centre y, radius and opacity of each circle, in order. */
    private static List<double[]> circles(GameHarness harness) {
        return FxToolkit.call(() -> {
            List<double[]> circles = new ArrayList<>();
            for (Node node : harness.context().root().getChildren()) {
                if (node instanceof Circle circle
                    && circle.getStyleClass().contains(SpotTheDifferencesBoard.DIFFERENCE_STYLE)) {
                    circles.add(new double[] {circle.getCenterX(), circle.getCenterY(), circle.getRadius(),
                        circle.getOpacity()});
                }
            }
            return circles;
        });
    }

    private static double opacity(GameHarness harness, String id) {
        return FxToolkit.call(() -> harness.context().root().lookup("#" + id).getOpacity());
    }

    private static List<String> pictureUrls(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root()
            .lookupAll("." + SpotTheDifferencesBoard.PICTURE_STYLE).stream()
            .map(node -> ((ImageView) node).getImage())
            .filter(image -> image != null && !image.isError())
            .map(javafx.scene.image.Image::getUrl).toList());
    }

    private static List<String> texts(GameHarness harness) {
        return FxToolkit.call(() -> {
            List<String> texts = new ArrayList<>();
            collectTexts(harness.context().root(), texts);
            return texts;
        });
    }

    private static void collectTexts(Node node, List<String> texts) {
        if (node instanceof Text text) {
            texts.add(text.getText());
        }
        // The gauge of the "next" button has texts of its own.
        if (node instanceof Parent parent && !SpotTheDifferencesBoard.NEXT_ID.equals(node.getId())) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                collectTexts(child, texts);
            }
        }
    }
}
