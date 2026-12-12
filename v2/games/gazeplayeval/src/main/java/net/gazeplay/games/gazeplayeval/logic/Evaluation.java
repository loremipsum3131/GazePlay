package net.gazeplay.games.gazeplayeval.logic;

import java.util.List;
import java.util.Objects;

/**
 * An evaluation (v1 {@code config.json} of a folder of {@code evals/}): its items, in order, and its scores.
 * The person's identity that v1 also read ({@code Anonymous}, {@code Profil}) is not part of it (ADR-0015).
 *
 * @param name   {@code EvalName}
 * @param report whether a results report is written ({@code Output}: {@code csv}, {@code xls} or {@code all})
 * @param items  {@code Assets}, at least one
 * @param scores {@code Scores}
 */
public record Evaluation(String name, boolean report, List<Item> items, List<Score> scores) {

    public Evaluation {
        Objects.requireNonNull(name, "name");
        items = List.copyOf(items);
        scores = List.copyOf(scores);
        if (items.isEmpty()) {
            throw new IllegalArgumentException("An evaluation has at least one item");
        }
    }

    /**
     * One item: two pictures shown side by side, then a sound naming one of them.
     *
     * @param firstPicture       file of the first picture (v1 column 0), in the {@code images} folder
     * @param firstDescription   its description (column 1), for the report
     * @param secondPicture      file of the second picture (column 2)
     * @param secondDescription  its description (column 3)
     * @param sound              file of the sound (column 4), in the sound folder
     * @param soundDescription   its description (column 5)
     * @param firstWins          whether the first picture is the right one (column 6 is {@code First})
     * @param tags               the scores this item counts for when answered right (column 7, comma-separated tags)
     */
    public record Item(String firstPicture, String firstDescription, String secondPicture, String secondDescription,
                       String sound, String soundDescription, boolean firstWins, String tags) {

        public Item {
            Objects.requireNonNull(firstPicture, "firstPicture");
            Objects.requireNonNull(firstDescription, "firstDescription");
            Objects.requireNonNull(secondPicture, "secondPicture");
            Objects.requireNonNull(secondDescription, "secondDescription");
            Objects.requireNonNull(sound, "sound");
            Objects.requireNonNull(soundDescription, "soundDescription");
            Objects.requireNonNull(tags, "tags");
        }
    }

    /**
     * A score (v1 {@code Scores} row).
     *
     * @param name  shown in the report
     * @param tag   items whose tags contain it count for this score
     * @param value points added by each such item answered right
     * @param max   maximum shown in the report
     */
    public record Score(String name, String tag, int value, int max) {

        public Score {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(tag, "tag");
        }
    }
}
