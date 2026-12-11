package net.gazeplay.games.flowerofnumbers;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import net.gazeplay.games.flowerofnumbers.logic.FlowerLayout.Source;
import net.gazeplay.games.flowerofnumbers.logic.Making;
import net.gazeplay.games.flowerofnumbers.logic.Petal;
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
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Plays the game for real with a simulated gaze, then checks that nothing leaks. */
@Tag("fx")
class FlowerOfNumbersGameSmokeTest {

    /** Fixation of 200 ms: an object fires after 300 + 200 ms (v1 {@code ProgressButton}). */
    private static final Duration FIXATION = Duration.ofMillis(200);
    /** Long enough for 300 + 200 ms. */
    private static final Duration CHOOSE = Duration.ofMillis(650);
    /** Animation speed 4: the copies fly in 250 ms. */
    private static final Settings FAST = new Settings(FIXATION, 4, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);
    /** Animation speed 1: the copies fly in 1 s, as in v1 by default. */
    private static final Settings NORMAL = new Settings(FIXATION, 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH, true, "RED", 100);

    @Test
    void makingTheNumberOnEveryPetalWinsThenANewNumberIsDrawn() {
        try (GameHarness harness = GameHarness.launch(FlowerOfNumbersGame.class, NoVariant.DEFAULT, FAST)) {
            int pistil = pistil(harness);
            assertThat(pistil).isBetween(1, 20);

            int chosen = 0;
            for (Petal petal : Petal.values()) {
                for (int value : Making.values(petal, pistil)) {
                    assertThat(harness.goalsReached()).isZero();
                    choose(harness, source(petal, value));
                    int expected = ++chosen;
                    harness.waitUntil(() -> landed(harness) == expected, Duration.ofSeconds(5), "the copy to land");
                }
                assertThat(auraVisible(harness, petal)).isTrue();
            }

            harness.waitUntil(() -> harness.goalsReached() == 1, Duration.ofSeconds(2), "the win");
            // Complete: every object and copy ignores the gaze until the next number.
            assertThat(states(harness, FlowerBoard.SOURCE_STYLE_CLASS)).containsOnly(true);
            assertThat(states(harness, FlowerBoard.TOKEN_STYLE_CLASS)).hasSize(chosen).containsOnly(true);
            choose(harness, source(Petal.DIGITS, 1));
            assertThat(states(harness, FlowerBoard.TOKEN_STYLE_CLASS)).hasSize(chosen);

            // After the win transition (about 7 s): a new number, an empty flower, every object active again.
            harness.waitUntil(() -> states(harness, FlowerBoard.TOKEN_STYLE_CLASS).isEmpty(), Duration.ofSeconds(15),
                "the next round");
            assertThat(pistil(harness)).isBetween(1, 20).isNotEqualTo(pistil);
            assertThat(states(harness, FlowerBoard.SOURCE_STYLE_CLASS)).hasSize(44).containsOnly(false);
            for (Petal petal : Petal.values()) {
                assertThat(auraVisible(harness, petal)).isFalse();
            }
            assertThat(harness.goalsReached()).isEqualTo(1);
        }
    }

    @Test
    void aCopyIgnoresTheGazeWhileFlyingAndLeavesWhenLookedAtOnItsPetal() {
        try (GameHarness harness = GameHarness.launch(FlowerOfNumbersGame.class, NoVariant.DEFAULT, NORMAL)) {
            int pistil = pistil(harness);

            // The gauge shows from the entry, in the user's colour; 300 + 200 ms are needed: about 400 ms of
            // gaze (two fixations of 150 ms, each followed by 50 ms) are not enough.
            harness.fixate(source(Petal.WORDS, pistil), Duration.ofMillis(150));
            assertThat(gauge(harness, pistil)).isEqualTo(0.5);
            assertThat(gaugeStyle(harness)).contains("RED");
            harness.fixate(source(Petal.WORDS, pistil), Duration.ofMillis(150));
            harness.lookAway();
            assertThat(gauge(harness, pistil)).isZero();
            assertThat(states(harness, FlowerBoard.TOKEN_STYLE_CLASS)).isEmpty();

            // Chosen: a copy flies to the petal for 1 s, ignoring the gaze; the words petal (one word) is full.
            harness.fixate(source(Petal.WORDS, pistil), CHOOSE);
            assertThat(states(harness, FlowerBoard.TOKEN_STYLE_CLASS)).containsExactly(true);
            assertThat(landed(harness)).isZero();
            assertThat(states(harness, sourcesOf(Petal.WORDS))).hasSize(20).containsOnly(true);
            assertThat(states(harness, sourcesOf(Petal.DIGITS))).hasSize(9).containsOnly(false);
            harness.lookAway();

            harness.waitUntil(() -> landed(harness) == 1, Duration.ofSeconds(5), "the copy to land");
            assertThat(states(harness, FlowerBoard.TOKEN_STYLE_CLASS)).containsExactly(false);
            assertThat(auraVisible(harness, Petal.WORDS)).isTrue();
            assertThat(tokenCentre(harness)).containsExactly(new double[] {0.34, 0.40}, within(0.002));

            // Looked at on the petal: it leaves, the words can be chosen again.
            choose(harness, token(Petal.WORDS));
            assertThat(states(harness, FlowerBoard.TOKEN_STYLE_CLASS)).isEmpty();
            assertThat(auraVisible(harness, Petal.WORDS)).isFalse();
            assertThat(states(harness, sourcesOf(Petal.WORDS))).containsOnly(false);
            assertThat(harness.goalsReached()).isZero();
        }
    }

    @Test
    void theWordsAreInTheUserLanguage() {
        Settings french = new Settings(FIXATION, 1, 0, 0, true, BackgroundStyle.LIGHT, 100, Locale.FRENCH);
        try (GameHarness harness = GameHarness.launch(FlowerOfNumbersGame.class, NoVariant.DEFAULT, french)) {
            assertThat(text(harness, source(Petal.WORDS, 17))).isEqualTo("dix-sept");
            assertThat(text(harness, source(Petal.DIGITS, 7))).isEqualTo("7");
        }
    }

    private static void choose(GameHarness harness, Predicate<Node> filter) {
        harness.fixate(filter, CHOOSE);
        harness.lookAway();
    }

    private static Predicate<Node> source(Petal petal, int value) {
        return node -> node.getStyleClass().contains(FlowerBoard.SOURCE_STYLE_CLASS)
            && node.getProperties().get(FlowerBoard.SOURCE_PROPERTY) instanceof Source source
            && source.petal() == petal && source.value() == value;
    }

    private static Predicate<Node> sourcesOf(Petal petal) {
        return node -> node.getStyleClass().contains(FlowerBoard.SOURCE_STYLE_CLASS)
            && node.getProperties().get(FlowerBoard.SOURCE_PROPERTY) instanceof Source source
            && source.petal() == petal;
    }

    private static Predicate<Node> token(Petal petal) {
        return node -> node.getStyleClass().contains(FlowerBoard.TOKEN_STYLE_CLASS)
            && node.getProperties().get(FlowerBoard.SOURCE_PROPERTY) instanceof Source source
            && source.petal() == petal;
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.

    private static int pistil(GameHarness harness) {
        Node pistil = harness.find(node -> node.getStyleClass().contains(FlowerBoard.PISTIL_STYLE_CLASS));
        return FxToolkit.call(() -> (Integer) pistil.getProperties().get(FlowerBoard.PISTIL_PROPERTY));
    }

    private static List<Node> all(GameHarness harness, Predicate<Node> filter) {
        return FxToolkit.call(() -> {
            List<Node> found = new ArrayList<>();
            collect(harness.context().root(), filter, found);
            return found;
        });
    }

    private static void collect(Node node, Predicate<Node> filter, List<Node> found) {
        if (filter.test(node)) {
            found.add(node);
        }
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                collect(child, filter, found);
            }
        }
    }

    /** Disabled state of each node with {@code styleClass}. */
    private static List<Boolean> states(GameHarness harness, String styleClass) {
        return states(harness, node -> node.getStyleClass().contains(styleClass));
    }

    private static List<Boolean> states(GameHarness harness, Predicate<Node> filter) {
        List<Node> nodes = all(harness, filter);
        return FxToolkit.call(() -> nodes.stream().map(Node::isDisable).toList());
    }

    /** Copies that reached their cell (their position then follows the area size). */
    private static long landed(GameHarness harness) {
        List<Node> tokens = all(harness, node -> node.getStyleClass().contains(FlowerBoard.TOKEN_STYLE_CLASS));
        return FxToolkit.call(() -> tokens.stream().filter(token -> token.layoutXProperty().isBound()).count());
    }

    private static boolean auraVisible(GameHarness harness, Petal petal) {
        Node aura = harness.find(node -> node.getStyleClass().contains(
            FlowerBoard.AURA_STYLE_CLASS + "-" + petal.resourceName()));
        return FxToolkit.call(aura::isVisible);
    }

    /** Centre of the only copy, in fractions of the area. */
    private static double[] tokenCentre(GameHarness harness) {
        Node token = harness.find(node -> node.getStyleClass().contains(FlowerBoard.TOKEN_STYLE_CLASS));
        return FxToolkit.call(() -> {
            ImageView picture = (ImageView) ((StackPane) token).getChildren().get(1);
            double width = harness.context().widthProperty().get();
            double height = harness.context().heightProperty().get();
            return new double[] {
                (token.getLayoutX() + picture.getFitWidth() / 2) / width,
                (token.getLayoutY() + picture.getFitHeight() / 2) / height};
        });
    }

    /** Opacity of the gauge of the word {@code value}. */
    private static double gauge(GameHarness harness, int value) {
        Node gauge = harness.find(node -> node.getStyleClass().contains(FlowerBoard.GAUGE_STYLE_CLASS)
            && node.getParent() != null && node.getParent().getProperties().get(FlowerBoard.SOURCE_PROPERTY)
            instanceof Source source && source.petal() == Petal.WORDS && source.value() == value);
        return FxToolkit.call(gauge::getOpacity);
    }

    private static String gaugeStyle(GameHarness harness) {
        Node gauge = harness.find(node -> node.getStyleClass().contains(FlowerBoard.GAUGE_STYLE_CLASS));
        return FxToolkit.call(gauge::getStyle);
    }

    private static String text(GameHarness harness, Predicate<Node> filter) {
        Node node = harness.find(filter);
        return FxToolkit.call(() -> (String) node.getProperties().get(FlowerBoard.TEXT_PROPERTY));
    }
}
