package net.gazeplay.games.literacy;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Text;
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

/** Plays Letters for real with a simulated gaze, for every variant, then checks that nothing leaks. */
@Tag("fx")
class LettersGameSmokeTest {

    /** The wrong-answer path depends on the drawn layout: at least one variant must have gone through it. */
    private static final java.util.concurrent.atomic.AtomicBoolean WRONG_ANSWER_CHECKED =
        new java.util.concurrent.atomic.AtomicBoolean();

    @org.junit.jupiter.api.AfterAll
    static void theWrongAnswerPathWasChecked() {
        assertThat(WRONG_ANSWER_CHECKED).as("no variant drew a wrong answer: the check never ran").isTrue();
    }


    private static final Settings FAST =
        new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100, Locale.ENGLISH);
    private static final Duration FIXATION = Duration.ofMillis(700);
    /** Question shown, then dropped in half that time (v1 default QUESTION_LENGTH), with a margin. */
    private static final Duration QUESTION = Settings.DEFAULT_QUESTION_LENGTH.multipliedBy(3).dividedBy(2)
        .plusSeconds(5);

    @ParameterizedTest
    @EnumSource(LettersVariant.class)
    void fixatingEachAskedLetterRevealsThePictureAndWins(LettersVariant variant) {
        try (GameHarness harness = GameHarness.launch(LettersGame.class, variant, FAST)) {
            assertThat(question(harness)).matches("Choose the Letter: [A-Z]");
            assertThat(cells(harness)).isEmpty();
            String asked = waitForBlocks(harness);
            List<CellLook> cells = cells(harness);
            assertThat(cells).hasSize(variant.lines() * variant.columns())
                .allSatisfy(cell -> assertThat(cell.removed()).isFalse());
            assertThat(cells.stream().filter(cell -> cell.letter().equals(asked))).isNotEmpty();

            // A block showing another letter only dims (opacity towards 0.9), nothing is counted.
            cells.stream().filter(cell -> !cell.letter().equals(asked)).findFirst().ifPresent(wrong -> {
                WRONG_ANSWER_CHECKED.set(true);
                harness.fixate(block(wrong), FIXATION);
                harness.lookAway();
                harness.waitFor(Duration.ofMillis(300));
                CellLook after = cell(harness, wrong.line(), wrong.column());
                assertThat(after.removed()).isFalse();
                assertThat(after.blockOpacity()).isLessThan(1).isGreaterThanOrEqualTo(0.9);
                assertThat(after.gaugeOpacity()).isZero();
                assertThat(harness.goalsReached()).isZero();
            });

            List<CellLook> asking = cells.stream().filter(cell -> cell.letter().equals(asked)).toList();
            for (int k = 0; k < asking.size(); k++) {
                CellLook target = asking.get(k);
                harness.fixate(block(target), FIXATION);
                harness.lookAway();
                assertThat(cell(harness, target.line(), target.column()).removed()).isTrue();
                assertThat(harness.goalsReached()).isEqualTo(k == asking.size() - 1 ? 1 : 0);
            }
            // The last one removes every block: the whole picture shows.
            assertThat(cells(harness)).allSatisfy(cell -> assertThat(cell.removed()).isTrue());
            assertThat(pictureShown(harness)).isTrue();
        }
    }

    @Test
    void aShortGlanceShowsTheGaugeButSelectsNothing() {
        try (GameHarness harness = GameHarness.launch(LettersGame.class, LettersVariant.SIZE_2X2, FAST)) {
            String asked = waitForBlocks(harness);
            CellLook target = cells(harness).stream().filter(cell -> cell.letter().equals(asked)).findFirst()
                .orElseThrow();
            harness.fixate(block(target), Duration.ofMillis(200));
            assertThat(cell(harness, target.line(), target.column()).gaugeOpacity()).isEqualTo(1);
            harness.lookAway();
            assertThat(cell(harness, target.line(), target.column()).gaugeOpacity()).isZero();
            harness.fixate(block(target), Duration.ofMillis(200));
            harness.lookAway();
            harness.waitFor(Duration.ofMillis(400));

            assertThat(cell(harness, target.line(), target.column()).removed()).isFalse();
            assertThat(harness.goalsReached()).isZero();
        }
    }

    /** v1 onGameStarted(3000) once the blocks show: the mouse is held back for 3 s, the eye tracker is not. */
    @Test
    void theGameAreaIgnoresTheMouseForThreeSecondsOnceTheBlocksShow() {
        try (GameHarness harness = GameHarness.launch(LettersGame.class, LettersVariant.SIZE_2X3, FAST)) {
            assertThat(rootDisabled(harness)).isFalse();
            waitForBlocks(harness);
            assertThat(rootDisabled(harness)).isTrue();
            harness.waitUntil(() -> !rootDisabled(harness), Duration.ofSeconds(5), "the mouse guard to end");
        }
    }

    @Test
    void aNewLetterIsAskedAfterTheWinTransition() {
        try (GameHarness harness = GameHarness.launch(LettersGame.class, LettersVariant.SIZE_2X2, FAST)) {
            String asked = waitForBlocks(harness);
            for (CellLook cell : cells(harness)) {
                if (cell.letter().equals(asked) && !cell(harness, cell.line(), cell.column()).removed()) {
                    harness.fixate(block(cell), FIXATION);
                    harness.lookAway();
                }
            }
            assertThat(harness.goalsReached()).isEqualTo(1);

            // 1 s, then the win transition (about 7 s), then a new question and new blocks.
            harness.waitUntil(() -> cells(harness).isEmpty(), Duration.ofSeconds(20), "a new question");
            assertThat(question(harness)).matches("Choose the Letter: [A-Z]");
            waitForBlocks(harness);
            assertThat(cells(harness)).hasSize(4).allSatisfy(cell -> assertThat(cell.removed()).isFalse());
            assertThat(harness.goalsReached()).isEqualTo(1);
        }
    }

    @Test
    void theQuestionIsInTheUserLanguage() {
        Settings french = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100,
            Locale.FRENCH);
        try (GameHarness harness = GameHarness.launch(LettersGame.class, LettersVariant.SIZE_2X2, french)) {
            assertThat(question(harness)).matches("Choisissez la Lettre: [A-Z]");
        }
    }

    /** What the player sees of a block. */
    private record CellLook(int line, int column, String letter, boolean removed, double blockOpacity,
                            double gaugeOpacity) {
    }

    /** Waits until the question has dropped and the blocks show; returns the asked letter. */
    private static String waitForBlocks(GameHarness harness) {
        String question = question(harness);
        harness.waitUntil(() -> !cells(harness).isEmpty(), QUESTION, "the blocks after the question");
        return question.substring(question.length() - 1);
    }

    private static java.util.function.Predicate<Node> block(CellLook cell) {
        String id = "literacy-block-" + cell.line() + "-" + cell.column();
        return node -> id.equals(node.getId());
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.
    private static String question(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().getChildrenUnmodifiable().stream()
            .filter(node -> node.getStyleClass().contains("literacy-question")).map(node -> ((Text) node).getText())
            .findFirst().orElseThrow());
    }

    private static List<CellLook> cells(GameHarness harness) {
        return FxToolkit.call(() -> {
            List<CellLook> looks = new ArrayList<>();
            for (Node node : harness.context().root().getChildrenUnmodifiable()) {
                if (node.getStyleClass().contains("literacy-cell")) {
                    looks.add(look(node));
                }
            }
            return looks;
        });
    }

    private static CellLook cell(GameHarness harness, int line, int column) {
        return cells(harness).stream().filter(cell -> cell.line() == line && cell.column() == column).findFirst()
            .orElseThrow();
    }

    /** JavaFX thread. */
    private static CellLook look(Node cell) {
        String position = cell.getId().substring("literacy-cell-".length());
        int dash = position.indexOf('-');
        Rectangle block = (Rectangle) find(cell, "literacy-block");
        Text letter = (Text) find(cell, "literacy-letter");
        ProgressIndicator gauge = (ProgressIndicator) find(cell, "literacy-gauge");
        boolean removed = cell.getTranslateX() < -1000 && cell.getOpacity() == 0;
        return new CellLook(Integer.parseInt(position.substring(0, dash)),
            Integer.parseInt(position.substring(dash + 1)), letter.getText(), removed,
            block.getOpacity(), gauge.getOpacity());
    }

    private static Node find(Node node, String styleClass) {
        if (node.getStyleClass().contains(styleClass)) {
            return node;
        }
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                Node found = find(child, styleClass);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static boolean pictureShown(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().getChildrenUnmodifiable().stream()
            .anyMatch(node -> node.getStyleClass().contains("literacy-picture") && node.isVisible()
                && ((Rectangle) node).getFill() instanceof javafx.scene.paint.ImagePattern pattern
                && !pattern.getImage().isError()));
    }

    private static boolean rootDisabled(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().isDisable());
    }
}
