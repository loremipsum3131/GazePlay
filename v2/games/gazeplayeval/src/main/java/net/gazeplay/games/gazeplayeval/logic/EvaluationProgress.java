package net.gazeplay.games.gazeplayeval.logic;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Progress of an evaluation, with the v1 rules ({@code GazeplayEval}, {@code PictureCard.onCorrectCardSelected} and
 * {@code onWrongCardSelected}, the caregiver's keys):
 * <ul>
 *   <li>a right answer records "correct" and adds the points of the item's tags; a wrong one records "incorrect";</li>
 *   <li>the evaluation ends after the last item, or at the {@value #MAX_ERRORS}th wrong answer in a row (the item is
 *       then left without result);</li>
 *   <li>X (item added manually): a right answer, counted as added manually; C: a wrong answer; V: takes back one item
 *       added manually, once per item, and counts a wrong answer after the last right one.</li>
 * </ul>
 */
public final class EvaluationProgress {

    /** v1: the evaluation stops at the fifth wrong answer in a row. */
    public static final int MAX_ERRORS = 5;

    /** What comes after an answer. */
    public enum Next {
        /** The next item. */
        ITEM,
        /** The end of the evaluation. */
        END
    }

    private final Evaluation evaluation;
    private final List<Optional<Boolean>> results;
    private final int[] points;
    private int index;
    private int errorsInARow;
    private int errorsInARowAtLastManualAdd;
    private int itemsAddedManually;
    private boolean canTakeBack = true;

    public EvaluationProgress(Evaluation evaluation) {
        this.evaluation = evaluation;
        this.results = new ArrayList<>(Collections.nCopies(evaluation.items().size(), Optional.empty()));
        this.points = new int[evaluation.scores().size()];
    }

    public Evaluation evaluation() {
        return evaluation;
    }

    /** Index of the current item. */
    public int index() {
        return index;
    }

    /** The current item. */
    public Evaluation.Item item() {
        return evaluation.items().get(index);
    }

    /** A new item is shown: V may take back an item again (v1 {@code canRemoveItemManually}). */
    public void itemShown() {
        canTakeBack = true;
    }

    /** The person chose the right picture (v1 {@code onCorrectCardSelected}). */
    public Next correct() {
        if (isLast()) {
            record(true);
            return Next.END;
        }
        errorsInARow = 0;
        record(true);
        return Next.ITEM;
    }

    /** The person chose the wrong picture (v1 {@code onWrongCardSelected}). */
    public Next wrong() {
        errorsInARow++;
        if (errorsInARow == MAX_ERRORS) {
            return Next.END;
        }
        record(false);
        return isLast(index - 1) ? Next.END : Next.ITEM;
    }

    /** Key X: the caregiver gives the item as right, added manually. */
    public Next addedManually() {
        errorsInARowAtLastManualAdd = errorsInARow;
        itemsAddedManually++;
        return correct();
    }

    /** Key V: takes back an item added manually (v1 {@code removeItemAddedManually}). */
    public void takeBack() {
        if (itemsAddedManually != 0 && canTakeBack) {
            errorsInARow = errorsInARowAtLastManualAdd + 1;
            itemsAddedManually--;
            canTakeBack = false;
        }
    }

    /** The result of each item: empty when it was not answered. */
    public List<Optional<Boolean>> results() {
        return List.copyOf(results);
    }

    /** Points of each score, in the order of {@link Evaluation#scores()}. */
    public int[] points() {
        return Arrays.copyOf(points, points.length);
    }

    /** Items added manually (X), minus those taken back (V). */
    public int itemsAddedManually() {
        return itemsAddedManually;
    }

    /** Wrong answers in a row so far. */
    public int errorsInARow() {
        return errorsInARow;
    }

    private boolean isLast() {
        return isLast(index);
    }

    private boolean isLast(int item) {
        return item == evaluation.items().size() - 1;
    }

    /**
     * The tags of an item, as v1 {@code tags.split(",")}: no trimming, trailing empty tags dropped, and a text
     * without comma is one tag (even empty).
     */
    static List<String> tags(String tags) {
        if (tags.indexOf(',') < 0) {
            return List.of(tags);
        }
        List<String> result = new ArrayList<>();
        int start = 0;
        while (true) {
            int comma = tags.indexOf(',', start);
            if (comma < 0) {
                result.add(tags.substring(start));
                break;
            }
            result.add(tags.substring(start, comma));
            start = comma + 1;
        }
        while (!result.isEmpty() && result.getLast().isEmpty()) {
            result.removeLast();
        }
        return result;
    }

    /** v1 {@code increaseIndexFileImage}. */
    private void record(boolean correct) {
        results.set(index, Optional.of(correct));
        if (correct) {
            // v1 calculScores: each tag of the item adds the score's value, once per occurrence.
            List<String> tags = tags(evaluation.items().get(index).tags());
            List<Evaluation.Score> scores = evaluation.scores();
            for (int i = 0; i < scores.size(); i++) {
                for (String tag : tags) {
                    if (tag.equals(scores.get(i).tag())) {
                        points[i] += scores.get(i).value();
                    }
                }
            }
        }
        index++;
    }
}
