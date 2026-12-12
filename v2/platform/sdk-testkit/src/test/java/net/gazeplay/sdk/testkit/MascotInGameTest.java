package net.gazeplay.sdk.testkit;

import javafx.scene.Node;
import javafx.scene.shape.Rectangle;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.NoVariant;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.mascot.Emotion;
import net.gazeplay.sdk.mascot.MascotAnimation;
import net.gazeplay.sdk.mascot.MascotPreferences;
import net.gazeplay.sdk.mascot.MascotRole;
import net.gazeplay.sdk.mascot.MascotView;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * BlooBloop in a game: a decorative mascot never interferes with the fixation of the game's targets (not even one
 * it covers), an interactive one takes exactly one gaze registration and one fixation, both released with the game,
 * and the mascot never outlives the game (leak check of the harness, animations still running at the end).
 */
@Tag("fx")
class MascotInGameTest {

    private static final Duration FIXATION = Duration.ofMillis(400);
    private static final Settings SETTINGS = new Settings(FIXATION, 1, 0, 0, false, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);

    private static Rectangle target(GameContext context) {
        Rectangle target = new Rectangle(300, 300, 200, 200);
        target.setId("target");
        context.root().getChildren().add(target);
        return target;
    }

    @GazePlayGame(id = "plain", category = GameCategory.SELECTION)
    public static final class PlainGame implements Game<NoVariant> {
        @Override
        public void start(GameContext context, NoVariant variant) {
            context.stats().addGoalsToReach(1);
            context.gaze().onDwell(target(context), () -> context.stats().goalReached());
        }
    }

    /** The same game with a decorative mascot over its target, animated until the game ends. */
    @GazePlayGame(id = "decorated", category = GameCategory.SELECTION)
    public static final class DecoratedGame implements Game<NoVariant> {
        @Override
        public void start(GameContext context, NoVariant variant) {
            context.stats().addGoalsToReach(1);
            context.gaze().onDwell(target(context), () -> context.stats().goalReached());
            MascotView mascot = MascotView.forGame(context, 300);
            mascot.relocate(250, 250);
            mascot.setEmotion(Emotion.HAPPY);
            mascot.setAutoBlink(true);
            mascot.play(MascotAnimation.IDLE);
            mascot.play(MascotAnimation.WAVE);
            context.root().getChildren().add(mascot);
        }
    }

    /** A game whose only target is an interactive mascot (one hover registration, one fixation). */
    @GazePlayGame(id = "interactive", category = GameCategory.SELECTION)
    public static final class InteractiveGame implements Game<NoVariant> {
        @Override
        public void start(GameContext context, NoVariant variant) {
            context.stats().addGoalsToReach(1);
            MascotView mascot = MascotView.forGame(context, 300);
            mascot.relocate(250, 250);
            mascot.bindGaze(context.gaze(), DwellSpec.of(context.settings().fixationLength()), () -> {
                context.stats().goalReached();
                mascot.play(MascotAnimation.CELEBRATE);
            });
            context.root().getChildren().add(mascot);
        }
    }

    /** BlooBloop IS the target: kept for a profile that turned the mascot off. */
    @GazePlayGame(id = "catch", category = GameCategory.SELECTION)
    public static final class CatchGame implements Game<NoVariant> {
        @Override
        public void start(GameContext context, NoVariant variant) {
            context.stats().addGoalsToReach(1);
            MascotView mascot = MascotView.forGame(context, 300, MascotRole.GAME_TARGET);
            mascot.relocate(250, 250);
            mascot.bindGaze(context.gaze(), DwellSpec.of(context.settings().fixationLength()),
                () -> context.stats().goalReached());
            context.root().getChildren().add(mascot);
        }
    }

    /** Greets the player (if the profile asked for it), then counts a goal. */
    @GazePlayGame(id = "greeting", category = GameCategory.SELECTION)
    public static final class GreetingGame implements Game<NoVariant> {
        @Override
        public void start(GameContext context, NoVariant variant) {
            context.stats().addGoalsToReach(1);
            MascotView mascot = MascotView.forGame(context, 200);
            mascot.relocate(400, 400);
            context.root().getChildren().add(mascot);
            mascot.greet(context, () -> context.stats().goalReached());
        }
    }

    /** The registrations an interactive mascot should take: one {@code onGaze}, one {@code onDwell}. */
    @GazePlayGame(id = "reference", category = GameCategory.SELECTION)
    public static final class ReferenceGame implements Game<NoVariant> {
        @Override
        public void start(GameContext context, NoVariant variant) {
            Rectangle node = target(context);
            context.gaze().onGaze(node, (type, x, y) -> { });
            context.gaze().onDwell(node, DwellSpec.of(context.settings().fixationLength()), () -> { });
        }
    }

    /** Reads the mascot of the game without keeping it (the leak check of the harness must see it collected). */
    private static <T> T mascot(GameHarness harness, java.util.function.Function<MascotView, T> read) {
        Node node = harness.find(candidate -> candidate instanceof MascotView);
        return FxToolkit.call(() -> read.apply((MascotView) node));
    }

    @Test
    void aDecorativeMascotTakesNoGazeRegistrationAndNeverHidesATarget() {
        int plain;
        try (GameHarness harness = GameHarness.launch(PlainGame.class, NoVariant.DEFAULT, SETTINGS)) {
            plain = harness.gazeRegistrations();
        }
        try (GameHarness harness = GameHarness.launch(DecoratedGame.class, NoVariant.DEFAULT, SETTINGS)) {
            assertThat(harness.gazeRegistrations()).isEqualTo(plain);
            assertThat(mascot(harness, MascotView::isMouseTransparent)).isTrue();
            harness.fixate(node -> "target".equals(node.getId()), Duration.ofMillis(900));
            assertThat(harness.goalsReached()).as("the target under the mascot").isEqualTo(1);
        } // close(): mascot disposed with the scope, nodes collectable, no registration left
    }

    @Test
    void anInteractiveMascotTakesOneHoverAndOneFixationAndReactsOnActivationOnly() {
        int reference;
        try (GameHarness harness = GameHarness.launch(ReferenceGame.class, NoVariant.DEFAULT, SETTINGS)) {
            reference = harness.gazeRegistrations();
        }
        try (GameHarness harness = GameHarness.launch(InteractiveGame.class, NoVariant.DEFAULT, SETTINGS)) {
            assertThat(harness.gazeRegistrations()).isEqualTo(reference);
            // A glance (hover) is not an activation.
            harness.fixate(node -> node.getStyleClass().contains("mascot-gaze-area"), Duration.ofMillis(200));
            harness.lookAway();
            assertThat(harness.goalsReached()).isZero();
            harness.fixate(node -> node.getStyleClass().contains("mascot-gaze-area"), Duration.ofMillis(900));
            assertThat(harness.goalsReached()).isEqualTo(1);
        }
    }

    @Test
    void aProfileWithoutMascotGetsAHiddenOne() {
        Settings without = new Settings(FIXATION, 1, 0, 0, false, BackgroundStyle.DARK, 100, Locale.ENGLISH, true,
            Settings.DEFAULT_PROGRESS_BAR_COLOR, 100, Settings.DEFAULT_QUESTION_LENGTH, true, "",
            MascotPreferences.DEFAULT.withEnabled(false).withSizePercent(150));
        try (GameHarness harness = GameHarness.launch(DecoratedGame.class, NoVariant.DEFAULT, without)) {
            assertThat(mascot(harness, MascotView::isVisible)).isFalse();
            assertThat(mascot(harness, MascotView::getSize)).isEqualTo(450);
        }
    }

    @Test
    void aProfileWithoutMascotRegistersNothingForACompanionButKeepsAGameTarget() {
        Settings without = new Settings(FIXATION, 1, 0, 0, false, BackgroundStyle.DARK, 100, Locale.ENGLISH, true,
            Settings.DEFAULT_PROGRESS_BAR_COLOR, 100, Settings.DEFAULT_QUESTION_LENGTH, true, "",
            MascotPreferences.DEFAULT.withEnabled(false));
        try (GameHarness harness = GameHarness.launch(InteractiveGame.class, NoVariant.DEFAULT, without)) {
            assertThat(harness.gazeRegistrations()).as("hidden companion: no target").isZero();
        }
        int reference;
        try (GameHarness harness = GameHarness.launch(ReferenceGame.class, NoVariant.DEFAULT, SETTINGS)) {
            reference = harness.gazeRegistrations();
        }
        try (GameHarness harness = GameHarness.launch(CatchGame.class, NoVariant.DEFAULT, without)) {
            assertThat(harness.gazeRegistrations()).isEqualTo(reference);
            assertThat(mascot(harness, MascotView::isVisible)).isTrue();
            harness.fixate(node -> node.getStyleClass().contains("mascot-gaze-area"), Duration.ofMillis(900));
            assertThat(harness.goalsReached()).isEqualTo(1);
        }
    }

    /** Effects volume 0 in these settings: the bubble only, the synthesizer is never opened. */
    @Test
    void theGreetingShowsTheNameOfTheProfileThenGoesOnAndIsOffByDefault() {
        Settings greeting = new Settings(FIXATION, 1, 0, 0, false, BackgroundStyle.DARK, 100, Locale.ENGLISH, true,
            Settings.DEFAULT_PROGRESS_BAR_COLOR, 100, Settings.DEFAULT_QUESTION_LENGTH, true, "Léo",
            MascotPreferences.DEFAULT.withGreeting(true).withGreetingName("Alex"));
        try (GameHarness harness = GameHarness.launch(GreetingGame.class, NoVariant.DEFAULT, greeting)) {
            assertThat(bubbleText(harness)).isEqualTo("Hello Alex!");
            assertThat(harness.goalsReached()).isZero();
            harness.waitUntil(() -> harness.goalsReached() == 1, Duration.ofSeconds(5), "the end of the greeting");
            assertThat(mascot(harness, MascotView::isSpeaking)).isFalse();
        }
        try (GameHarness harness = GameHarness.launch(GreetingGame.class, NoVariant.DEFAULT, SETTINGS)) {
            assertThat(harness.goalsReached()).as("no greeting by default: goes on at once").isEqualTo(1);
            assertThat(mascot(harness, MascotView::isSpeaking)).isFalse();
        }
    }

    private static String bubbleText(GameHarness harness) {
        Node node = harness.find(candidate -> candidate.getStyleClass().contains("mascot-bubble-text"));
        return FxToolkit.call(() -> ((javafx.scene.control.Label) node).getText());
    }
}
