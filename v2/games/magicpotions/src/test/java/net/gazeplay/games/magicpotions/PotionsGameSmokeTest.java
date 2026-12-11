package net.gazeplay.games.magicpotions;

import javafx.scene.Node;
import javafx.scene.paint.Paint;
import javafx.scene.shape.Shape;
import net.gazeplay.games.magicpotions.logic.Hue;
import net.gazeplay.games.magicpotions.logic.PotionMix;
import net.gazeplay.games.magicpotions.logic.Primary;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.NoVariant;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Plays magic potions for real with a simulated eye tracker, then checks that nothing leaks. The display's
 * pointer (a gaze channel, as in v1) is parked outside the window.
 */
@Tag("fx")
class PotionsGameSmokeTest {

    /** Short fixation: a potion is chosen 300 ms + 400 ms after the gaze enters it. Pours always take 2 + 2 s. */
    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);
    private static final Duration FIXATION = Duration.ofSeconds(1);
    /** Longer than the fixation length alone, shorter than the v1 button delay plus the fixation length. */
    private static final Duration UNDER_BUTTON_DWELL = Duration.ofMillis(550);
    private static final Duration ANIMATION = Duration.ofSeconds(10);
    private static final Duration NEW_ROUND = Duration.ofSeconds(20);

    @Test
    void theRightColoursMakeTheRequestedPotionThenANewRoundStarts() {
        try (GameHarness harness = GameHarness.launch(PotionsGame.class, NoVariant.DEFAULT, FAST)) {
            assertThat(picturesLoaded(harness)).isTrue();
            assertThat(goalsToReach(harness)).isEqualTo(1);
            makeTheRequest(harness, 1);

            // After the win transition (about 7 s), a new request with three new potions.
            harness.waitUntil(() -> visiblePotions(harness) == 3, NEW_ROUND, "a new round");
            assertThat(harness.ended()).isFalse();
            // The harness seed asks for a one-colour potion, then a two-colour one: both paths are played.
            assertThat(request(harness).ingredients()).as("second request of the harness seed").hasSize(2);
            makeTheRequest(harness, 2);
        }
    }

    /** Pours the colours of the current request one after the other; {@code round} goals are then reached. */
    private static void makeTheRequest(GameHarness harness, int round) {
        PotionMix request = request(harness);
        int goals = goalsToReach(harness);
        assertThat(brew(harness)).isEqualTo(PotionsBoard.color(Hue.WHITE));
        for (Primary colour : Primary.values()) {
            assertThat(ownDisable(harness, colour)).isFalse();
        }
        List<Primary> ingredients = request.ingredients();
        for (int i = 0; i < ingredients.size(); i++) {
            Primary colour = ingredients.get(i);
            harness.fixate(node -> isPotion(node, colour), FIXATION);
            harness.lookAway();
            // Chosen: it cannot be chosen again; the three potions are disabled while it is poured.
            assertThat(ownDisable(harness, colour)).isTrue();
            assertThat(allPotionsDisabled(harness)).isTrue();
            if (i < ingredients.size() - 1) {
                assertThat(opacity(harness, colour)).isEqualTo(0.3);
                harness.waitUntil(() -> !anyPotionDisabledByItsGroup(harness), ANIMATION, "the end of the pour");
                // A right colour, others missing: the cauldron takes its colour, one more goal to reach.
                assertThat(brew(harness)).isEqualTo(PotionsBoard.color(colour.hue()));
                assertThat(goalsToReach(harness)).isEqualTo(goals + i + 1);
                assertThat(harness.goalsReached()).isEqualTo(round - 1);
                assertThat(ownDisable(harness, colour)).isTrue();
                assertThat(opacity(harness, colour)).isEqualTo(0.3);
            }
        }
        harness.waitUntil(() -> harness.goalsReached() == round, ANIMATION, "the potion to be made");
        assertThat(brew(harness)).isEqualTo(PotionsBoard.color(request.hue()));
        assertThat(visiblePotions(harness)).isZero();
        for (Primary colour : Primary.values()) {
            assertThat(ownDisable(harness, colour)).isTrue();
        }
    }

    @Test
    void aWrongColourMakesTheCauldronExplodeThenANewRoundStarts() {
        try (GameHarness harness = GameHarness.launch(PotionsGame.class, NoVariant.DEFAULT, FAST)) {
            PotionMix request = request(harness);
            assertThat(request).as("first request of the harness seed").isNotEqualTo(PotionMix.BLACK);
            Primary wrong = List.of(Primary.values()).stream()
                .filter(colour -> !request.ingredients().contains(colour)).findFirst().orElseThrow();

            harness.fixate(node -> isPotion(node, wrong), FIXATION);
            harness.lookAway();
            harness.waitUntil(() -> explosion(harness), ANIMATION, "the explosion");
            assertThat(brewPresent(harness)).isFalse();
            assertThat(visiblePotions(harness)).isZero();
            for (Primary colour : Primary.values()) {
                assertThat(ownDisable(harness, colour)).isTrue();
            }
            assertThat(harness.goalsReached()).isZero();
            assertThat(goalsToReach(harness)).isEqualTo(1);

            harness.waitUntil(() -> !explosion(harness), NEW_ROUND, "the explosion to fade out");
            assertThat(visiblePotions(harness)).isEqualTo(3);
            assertThat(brewPresent(harness)).isTrue();
            assertThat(goalsToReach(harness)).isEqualTo(2);
            assertThat(harness.goalsReached()).isZero();
        }
    }

    @Test
    void aPotionNeedsTheButtonDelayAndTheFixation() {
        try (GameHarness harness = GameHarness.launch(PotionsGame.class, NoVariant.DEFAULT, FAST)) {
            // Longer than the fixation length but within the 300 ms delay of the v1 ProgressButton: not chosen.
            harness.fixate(node -> isPotion(node, Primary.BLUE), UNDER_BUTTON_DWELL);
            assertThat(gaugeOpacity(harness, Primary.BLUE)).isEqualTo(0.5);
            harness.lookAway();
            assertThat(gaugeOpacity(harness, Primary.BLUE)).isZero();
            assertThat(ownDisable(harness, Primary.BLUE)).isFalse();
            assertThat(allPotionsDisabled(harness)).isFalse();
            assertThat(opacity(harness, Primary.BLUE)).isEqualTo(1);
        }
    }

    @Test
    void duringAPourTheOtherPotionsKeepTheV1EyeTrackerBehaviour() {
        try (GameHarness harness = GameHarness.launch(PotionsGame.class, NoVariant.DEFAULT, FAST)) {
            harness.fixate(node -> isPotion(node, Primary.RED), FIXATION);
            harness.lookAway();
            // v1 disabled the parents of the buttons during the pour (the mouse ignores them), not the buttons.
            assertThat(allPotionsDisabled(harness)).isTrue();
            assertThat(ownDisable(harness, Primary.YELLOW)).isFalse();
            assertThat(ownDisable(harness, Primary.BLUE)).isFalse();
            // v1 eye tracker (AbstractGazeDeviceManager): only the button's own flag counts, so another potion
            // can still be chosen while the first one is poured.
            harness.fixate(node -> isPotion(node, Primary.YELLOW), FIXATION);
            harness.lookAway();
            assertThat(ownDisable(harness, Primary.YELLOW)).isTrue();
            assertThat(opacity(harness, Primary.YELLOW)).isEqualTo(0.3);
            assertThat(ownDisable(harness, Primary.BLUE)).isFalse();
        }
    }

    private static boolean isPotion(Node node, Primary colour) {
        return id(colour).equals(node.getId());
    }

    private static String id(Primary colour) {
        return PotionsBoard.POTION_STYLE + "-" + colour.name().toLowerCase(Locale.ROOT);
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.

    private static PotionMix request(GameHarness harness) {
        Paint fill = FxToolkit.call(() -> ((Shape) harness.context().root().lookup("." + PotionsBoard.REQUEST_STYLE))
            .getFill());
        return List.of(PotionMix.values()).stream()
            .filter(mix -> PotionsBoard.color(mix.hue()).equals(fill)).findFirst().orElseThrow();
    }

    private static Paint brew(GameHarness harness) {
        return FxToolkit.call(() -> ((Shape) harness.context().root().lookup("." + PotionsBoard.BREW_STYLE)).getFill());
    }

    private static boolean brewPresent(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().lookup("." + PotionsBoard.BREW_STYLE) != null);
    }

    private static boolean explosion(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().lookup("." + PotionsBoard.EXPLOSION_STYLE) != null);
    }

    private static int goalsToReach(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().stats().goalsToReach());
    }

    private static boolean ownDisable(GameHarness harness, Primary colour) {
        return FxToolkit.call(() -> harness.context().root().lookup("#" + id(colour)).isDisable());
    }

    private static double opacity(GameHarness harness, Primary colour) {
        return FxToolkit.call(() -> harness.context().root().lookup("#" + id(colour)).getOpacity());
    }

    private static double gaugeOpacity(GameHarness harness, Primary colour) {
        return FxToolkit.call(() -> harness.context().root()
            .lookup("#" + PotionsBoard.GAUGE_STYLE + "-" + colour.name().toLowerCase(Locale.ROOT)).getOpacity());
    }

    /** Potions shown at full opacity. */
    private static int visiblePotions(GameHarness harness) {
        return FxToolkit.call(() -> {
            int visible = 0;
            for (Primary colour : Primary.values()) {
                Node button = harness.context().root().lookup("#" + id(colour));
                if (button != null && button.getOpacity() == 1) {
                    visible++;
                }
            }
            return visible;
        });
    }

    /** Whether every potion is disabled (by its own flag or its group's). */
    private static boolean allPotionsDisabled(GameHarness harness) {
        return FxToolkit.call(() -> {
            for (Primary colour : Primary.values()) {
                if (!harness.context().root().lookup("#" + id(colour)).isDisabled()) {
                    return false;
                }
            }
            return true;
        });
    }

    private static boolean anyPotionDisabledByItsGroup(GameHarness harness) {
        return FxToolkit.call(() -> {
            for (Primary colour : Primary.values()) {
                if (harness.context().root().lookup("#" + id(colour)).getParent().isDisable()) {
                    return true;
                }
            }
            return false;
        });
    }

    private static boolean picturesLoaded(GameHarness harness) {
        return FxToolkit.call(() -> {
            for (Node node : harness.context().root().lookupAll("ImageView")) {
                if (node instanceof javafx.scene.image.ImageView view
                    && (view.getImage() == null || view.getImage().isError())) {
                    return false;
                }
            }
            return harness.context().root().lookupAll("ImageView").size() == 3;
        });
    }
}
