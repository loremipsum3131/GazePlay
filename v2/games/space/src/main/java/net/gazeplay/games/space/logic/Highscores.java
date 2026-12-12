package net.gazeplay.games.space.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The three best scores, in the v1 file format ({@code statistics/<user>/space-game/highscore.dat}, as in
 * biboulejump): the scores in ascending order, each followed by a colon ({@code "10:25:31:"}).
 */
public final class Highscores {

    /** v1 keeps the top 3. */
    public static final int KEPT = 3;

    private final List<Integer> scores;

    private Highscores(List<Integer> scores) {
        this.scores = List.copyOf(scores);
    }

    /** No score yet (v1: the file did not exist). */
    public static Highscores empty() {
        return new Highscores(List.of());
    }

    /**
     * Reads the v1 format as v1 did ({@code Scanner} with the {@code :} delimiter, {@code hasNextInt}): the whole
     * numbers up to the first piece that is not one. A file edited by hand or truncated gives what could be read.
     */
    public static Highscores parse(String text) {
        List<Integer> read = new ArrayList<>();
        String[] pieces = text.split(":", -1);
        for (int i = 0; i < pieces.length; i++) {
            String piece = pieces[i];
            if (piece.isEmpty() && i == 0) {
                // v1's scanner skips one delimiter before the first number.
                continue;
            }
            if (piece.isEmpty()) {
                // Two colons in a row (an empty piece: not a number), or the end of the text.
                break;
            }
            try {
                read.add(Integer.parseInt(piece));
            } catch (NumberFormatException e) {
                break;
            }
        }
        return new Highscores(read);
    }

    /**
     * v1 {@code getsetHighscore}: adds {@code score}, sorts, keeps the best {@link #KEPT}.
     *
     * @return the new list; its {@link #best()} is the high score to show
     */
    public Highscores record(int score) {
        List<Integer> all = new ArrayList<>(scores);
        all.add(score);
        Collections.sort(all);
        if (all.size() > KEPT) {
            all = all.subList(all.size() - KEPT, all.size());
        }
        return new Highscores(all);
    }

    /** The best score, or 0 when there is none. */
    public int best() {
        return scores.isEmpty() ? 0 : scores.get(scores.size() - 1);
    }

    /** The scores, as stored. */
    public List<Integer> scores() {
        return scores;
    }

    /** The v1 file format: {@code "10:25:31:"}. */
    public String format() {
        StringBuilder text = new StringBuilder();
        for (int score : scores) {
            text.append(score).append(':');
        }
        return text.toString();
    }
}
