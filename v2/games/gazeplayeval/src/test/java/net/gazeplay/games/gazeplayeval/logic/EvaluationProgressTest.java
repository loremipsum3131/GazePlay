package net.gazeplay.games.gazeplayeval.logic;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static net.gazeplay.games.gazeplayeval.logic.EvaluationProgress.Next.END;
import static net.gazeplay.games.gazeplayeval.logic.EvaluationProgress.Next.ITEM;
import static org.assertj.core.api.Assertions.assertThat;

class EvaluationProgressTest {

    private static Evaluation evaluation(int items, String tags) {
        List<Evaluation.Item> list = new ArrayList<>();
        for (int i = 0; i < items; i++) {
            list.add(new Evaluation.Item("a", "", "b", "", "s", "", true, tags));
        }
        return new Evaluation("E", true, list,
            List.of(new Evaluation.Score("One", "A", 1, 10), new Evaluation.Score("Two", "B", 3, 10)));
    }

    @Test
    void recordsEachAnswerAndEndsAfterTheLastItem() {
        EvaluationProgress progress = new EvaluationProgress(evaluation(3, "A"));

        assertThat(progress.correct()).isEqualTo(ITEM);
        assertThat(progress.wrong()).isEqualTo(ITEM);
        assertThat(progress.index()).isEqualTo(2);
        assertThat(progress.correct()).isEqualTo(END);

        assertThat(progress.results()).containsExactly(Optional.of(true), Optional.of(false), Optional.of(true));
        assertThat(progress.points()).containsExactly(2, 0);
    }

    @Test
    void aWrongLastAnswerIsRecordedToo() {
        EvaluationProgress progress = new EvaluationProgress(evaluation(1, "A"));

        assertThat(progress.wrong()).isEqualTo(END);

        assertThat(progress.results()).containsExactly(Optional.of(false));
    }

    @Test
    void stopsAtTheFifthWrongAnswerInARowLeavingTheItemUnanswered() {
        EvaluationProgress progress = new EvaluationProgress(evaluation(10, "A"));
        for (int i = 0; i < 4; i++) {
            assertThat(progress.wrong()).isEqualTo(ITEM);
        }

        assertThat(progress.wrong()).isEqualTo(END);

        assertThat(progress.results()).hasSize(10);
        assertThat(progress.results().subList(0, 4)).containsOnly(Optional.of(false));
        assertThat(progress.results().subList(4, 10)).containsOnly(Optional.empty());
    }

    @Test
    void aRightAnswerResetsTheWrongAnswersInARow() {
        EvaluationProgress progress = new EvaluationProgress(evaluation(10, "A"));
        for (int i = 0; i < 4; i++) {
            progress.wrong();
        }
        progress.correct();

        assertThat(progress.errorsInARow()).isZero();
        for (int i = 0; i < 4; i++) {
            assertThat(progress.wrong()).isEqualTo(ITEM);
        }
    }

    @Test
    void countsEachTagOfAnItemForItsScore() {
        EvaluationProgress progress = new EvaluationProgress(evaluation(2, "A,B,A,C"));

        progress.correct();

        assertThat(progress.points()).containsExactly(2, 3);
    }

    @Test
    void splitsTagsAsV1() {
        assertThat(EvaluationProgress.tags("A,B")).containsExactly("A", "B");
        assertThat(EvaluationProgress.tags(" A, B")).containsExactly(" A", " B");
        assertThat(EvaluationProgress.tags("A,,B,,")).containsExactly("A", "", "B");
        assertThat(EvaluationProgress.tags("")).containsExactly("");
        assertThat(EvaluationProgress.tags(",,")).isEmpty();
    }

    @Test
    void keyXCountsARightAnswerAddedManually() {
        EvaluationProgress progress = new EvaluationProgress(evaluation(3, "B"));

        assertThat(progress.addedManually()).isEqualTo(ITEM);

        assertThat(progress.itemsAddedManually()).isEqualTo(1);
        assertThat(progress.results().getFirst()).contains(true);
        assertThat(progress.points()).containsExactly(0, 3);
    }

    @Test
    void keyVTakesBackOneItemAddedManuallyOncePerItem() {
        EvaluationProgress progress = new EvaluationProgress(evaluation(10, "A"));
        progress.wrong();
        progress.wrong();
        progress.itemShown();
        progress.addedManually();
        progress.addedManually();
        progress.itemShown();

        progress.takeBack();
        progress.takeBack();

        assertThat(progress.itemsAddedManually()).isEqualTo(1);
        // v1: the wrong answers in a row are those before the last X, plus one.
        assertThat(progress.errorsInARow()).isEqualTo(1);
        progress.itemShown();
        progress.takeBack();
        assertThat(progress.itemsAddedManually()).isZero();
        progress.itemShown();
        progress.takeBack();
        assertThat(progress.itemsAddedManually()).isZero();
    }

    @Test
    void keyVBringsTheWrongAnswersInARowBackAfterAManualAdd() {
        EvaluationProgress progress = new EvaluationProgress(evaluation(10, "A"));
        for (int i = 0; i < 3; i++) {
            progress.wrong();
        }
        progress.addedManually();
        progress.itemShown();

        progress.takeBack();

        assertThat(progress.errorsInARow()).isEqualTo(4);
        assertThat(progress.wrong()).isEqualTo(END);
    }
}
