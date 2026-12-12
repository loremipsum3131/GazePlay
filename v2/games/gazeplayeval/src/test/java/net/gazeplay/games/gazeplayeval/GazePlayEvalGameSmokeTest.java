package net.gazeplay.games.gazeplayeval;

import javafx.event.Event;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.text.Text;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.NoVariant;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Plays the demonstration and an evaluation of the user's folder (the example of the test resources, copied to a
 * temporary files directory, never the real {@code ~/GazePlay}) with a simulated gaze and the caregiver's keys, then
 * checks that nothing leaks. The v1 timing applies: 500 ms to see a picture, {@code TRANSITION_TIME} (2 s), an arrow
 * key, {@code DELAY_BEFORE_SELECTION_TIME} (1 s), 2 s to choose.
 */
@Tag("fx")
class GazePlayEvalGameSmokeTest {

    private static final Settings SETTINGS = new Settings(Duration.ofMillis(600), 1, 0, 0, true, BackgroundStyle.DARK,
        100, Locale.ENGLISH);
    private static final Duration LONG = Duration.ofSeconds(15);
    private static final List<String> EXAMPLE_FILES = List.of("config.json", "images/red.png", "images/blue.png",
        "sounds/red.mp3", "sounds/blue.mp3");

    @TempDir
    Path temporary;

    @Test
    void playsTheDemonstrationWithTheGazeAndTheKeys() {
        try (GameHarness harness = GameHarness.launch(GazePlayEvalTestGame.class, NoVariant.DEFAULT, SETTINGS)) {
            // Item 1: the right picture is the second one.
            harness.waitUntil(() -> cards(harness) == 2 && !firstCardWins(harness), LONG, "the first item");
            harness.fixate(picture(false), Duration.ofMillis(900));
            harness.waitUntil(() -> markShown(harness, false), LONG, "the first picture seen");
            assertThat(markShown(harness, true)).isFalse();
            harness.fixate(picture(true), Duration.ofMillis(900));
            harness.lookAway();
            harness.waitUntil(() -> shown(harness, EvaluationBoard.CROSS_STYLE), LONG, "the question");
            assertThat(shown(harness, EvaluationCard.PICTURE_STYLE)).isFalse();

            // Without question time (v1 default), only an arrow key brings the pictures back.
            harness.waitFor(Duration.ofMillis(500));
            assertThat(shown(harness, EvaluationBoard.CROSS_STYLE)).isTrue();
            key(harness, KeyCode.RIGHT);
            harness.waitUntil(() -> !shown(harness, EvaluationBoard.CROSS_STYLE)
                && shown(harness, EvaluationCard.PICTURE_STYLE), LONG, "the pictures again");

            // The choice: 1 s before the gaze counts, then 2 s.
            assertThat(harness.goalsReached()).isZero();
            harness.fixate(picture(true), Duration.ofMillis(3800));
            harness.waitUntil(() -> harness.goalsReached() == 1, LONG, "the first item answered");
            harness.lookAway();

            // Item 2 (the first picture is the right one), answered by the caregiver: the last one ends the round.
            harness.waitUntil(() -> cards(harness) == 2 && firstCardWins(harness), LONG, "the second item");
            key(harness, KeyCode.X);
            harness.waitUntil(harness::ended, LONG, "the end of the round");
            assertThat(harness.reports()).isEmpty();
        }
    }

    @Test
    void writesTheReportOfAnEvaluationWithoutTheIdentity() throws IOException {
        Path files = example();
        Path config = files.resolve("evals/demo/config.json");
        // A v1 file with the person's identity: never read, never written.
        Files.writeString(config, Files.readString(config).replace("\"Anonymous\": \"true\",",
            "\"Anonymous\": \"false\", \"Profil\": [\"Dupont\", \"Jeanne\", \"Féminin\", \"12\", \"03/04/2014\","
                + " \"Grenoble\"],"));
        GameHarness.Options options = GameHarness.Options.DEFAULT.withFilesDirectory(files)
            .withVariantFolder("demo").withProfileDirectory(Files.createDirectories(temporary.resolve("profile")));
        try (GameHarness harness = GameHarness.launch(GazePlayEvalGame.class, EvaluationVariant.EVALUATION, SETTINGS,
            options)) {
            harness.waitUntil(() -> cards(harness) == 2 && firstCardWins(harness), LONG, "the first item");
            key(harness, KeyCode.X);
            harness.waitUntil(() -> harness.goalsReached() == 1 && cards(harness) == 2 && !firstCardWins(harness),
                LONG, "the second item");
            key(harness, KeyCode.C);
            harness.waitUntil(harness::ended, LONG, "the end of the round");

            List<String> reports = harness.reports();
            assertThat(reports).hasSize(1);
            String report = reports.getFirst();
            assertThat(report).contains("Name of the evaluation;Demo", "Number of items added manually;1",
                "Result;Correct", "Result;Incorrect", "Colours;1 / 2", "Shapes;0 / 2", "Sound used;blue.mp3",
                "Description of the sound;the word blue");
            assertThat(report).doesNotContain("Dupont", "Jeanne", "Féminin", "2014", "Grenoble");
        }
    }

    @Test
    void writesNoReportWithoutOutput() throws IOException {
        Path files = example();
        Path config = files.resolve("evals/demo/config.json");
        Files.writeString(config, Files.readString(config).replace("\"Output\": \"csv\",", ""));
        GameHarness.Options options = GameHarness.Options.DEFAULT.withFilesDirectory(files).withVariantFolder("demo");
        try (GameHarness harness = GameHarness.launch(GazePlayEvalGame.class, EvaluationVariant.EVALUATION, SETTINGS,
            options)) {
            harness.waitUntil(() -> cards(harness) == 2 && firstCardWins(harness), LONG, "the first item");
            key(harness, KeyCode.X);
            harness.waitUntil(() -> cards(harness) == 2 && !firstCardWins(harness), LONG, "the second item");
            key(harness, KeyCode.X);
            harness.waitUntil(harness::ended, LONG, "the end of the round");
            assertThat(harness.reports()).isEmpty();
        }
    }

    @Test
    void saysWhyAnEvaluationCannotBeRead() throws IOException {
        Path files = example();
        Files.writeString(files.resolve("evals/demo/config.json"), "{\"EvalName\": \"Demo\",", StandardCharsets.UTF_8);
        GameHarness.Options options = GameHarness.Options.DEFAULT.withFilesDirectory(files).withVariantFolder("demo");
        try (GameHarness harness = GameHarness.launch(GazePlayEvalGame.class, EvaluationVariant.EVALUATION, SETTINGS,
            options)) {
            harness.waitUntil(() -> message(harness) != null, LONG, "the message");
            assertThat(message(harness)).startsWith("The evaluation \"demo\" cannot be read: invalid JSON, line 1");
            assertThat(cards(harness)).isZero();
            assertThat(harness.ended()).isFalse();
        }
    }

    @Test
    void saysThatAnEvaluationHasNoConfigFile() throws IOException {
        Path files = example();
        Files.delete(files.resolve("evals/demo/config.json"));
        GameHarness.Options options = GameHarness.Options.DEFAULT.withFilesDirectory(files).withVariantFolder("demo");
        try (GameHarness harness = GameHarness.launch(GazePlayEvalGame.class, EvaluationVariant.EVALUATION, SETTINGS,
            options)) {
            harness.waitUntil(() -> message(harness) != null, LONG, "the message");
            assertThat(message(harness)).isEqualTo("The evaluation \"demo\" has no readable config.json file.");
        }
    }

    @Test
    void saysThatNoEvaluationWasChosen() {
        try (GameHarness harness = GameHarness.launch(GazePlayEvalGame.class, EvaluationVariant.EVALUATION,
            SETTINGS)) {
            assertThat(message(harness)).isEqualTo("No evaluations found !");
            assertThat(cards(harness)).isZero();
        }
    }

    /** Copies the example evaluation of the test resources to {@code <temporary>/files/evals/demo}. */
    private Path example() throws IOException {
        Path files = temporary.resolve("files");
        for (String name : EXAMPLE_FILES) {
            Path target = files.resolve("evals/demo/" + name);
            Files.createDirectories(target.getParent());
            try (InputStream in = getClass().getResourceAsStream("/evals/demo/" + name)) {
                assertThat(in).as(name).isNotNull();
                Files.copy(in, target);
            }
        }
        return files;
    }

    /** The picture of the right card ({@code winner}) or of the other one. */
    private static Predicate<Node> picture(boolean winner) {
        return node -> node.getStyleClass().contains(EvaluationCard.PICTURE_STYLE)
            && node.getParent().getStyleClass().contains(EvaluationCard.WINNER_STYLE) == winner;
    }

    private static void key(GameHarness harness, KeyCode code) {
        FxToolkit.run(() -> Event.fireEvent(harness.context().root().getScene(),
            new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false)));
    }

    private static int cards(GameHarness harness) {
        return FxToolkit.call(() -> (int) harness.context().root().getChildren().stream()
            .filter(node -> node.getStyleClass().contains(EvaluationCard.STYLE)).count());
    }

    private static boolean firstCardWins(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().getChildren().stream()
            .filter(node -> node.getStyleClass().contains(EvaluationCard.STYLE)).findFirst()
            .map(node -> node.getStyleClass().contains(EvaluationCard.WINNER_STYLE)).orElse(false));
    }

    /** Whether the mark "seen" of the right card ({@code winner}) or of the other one shows. */
    private static boolean markShown(GameHarness harness, boolean winner) {
        return FxToolkit.call(() -> harness.context().root().getChildren().stream()
            .filter(node -> node.getStyleClass().contains(EvaluationCard.STYLE)
                && node.getStyleClass().contains(EvaluationCard.WINNER_STYLE) == winner)
            .flatMap(card -> ((Parent) card).getChildrenUnmodifiable().stream())
            .anyMatch(node -> node.getStyleClass().contains(EvaluationCard.MARK_STYLE) && node.isVisible()
                && node.getOpacity() == 1));
    }

    /** Whether a node of {@code style} shows. */
    private static boolean shown(GameHarness harness, String style) {
        return FxToolkit.call(() -> anyShown(harness.context().root(), style));
    }

    private static boolean anyShown(Node node, String style) {
        if (node.getStyleClass().contains(style) && node.isVisible() && node.getScene() != null) {
            return true;
        }
        return node instanceof Parent parent
            && parent.getChildrenUnmodifiable().stream().anyMatch(child -> anyShown(child, style));
    }

    private static String message(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().getChildren().stream()
            .filter(node -> node.getStyleClass().contains(EvaluationBoard.MESSAGE_STYLE))
            .map(node -> ((Text) node).getText()).findFirst().orElse(null));
    }
}
