package net.gazeplay.games.ladder.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * The ladder of v1 {@code Ladder}: five uprights of ten segments, and three random rungs between each pair of
 * neighbouring uprights. A player dropped at the top of an upright goes down and takes every rung it meets, in
 * either direction, until it reaches the bottom.
 */
public final class LadderMap {

    /** Number of uprights (and of start buttons). */
    public static final int COLUMNS = 5;
    /** Number of segments of an upright (v1 {@code size}). */
    public static final int LEVELS = 10;
    /** Number of rungs between two neighbouring uprights (v1 {@code cross}). */
    public static final int CROSSES = 3;

    /** A segment from ({@code x1}, {@code y1}) to ({@code x2}, {@code y2}), in columns and levels (v1 {@code Step}). */
    public record Segment(int x1, int y1, int x2, int y2) {
    }

    /** A segment travelled by the player, {@code forward} from its first end to its second, or backwards. */
    public record Move(Segment segment, boolean forward) {

        /** Column where the move ends. */
        public int toX() {
            return forward ? segment.x2() : segment.x1();
        }

        /** Level where the move ends. */
        public int toY() {
            return forward ? segment.y2() : segment.y1();
        }
    }

    private final List<Segment> uprights;
    private final List<Segment> rungs;

    private LadderMap(List<Segment> uprights, List<Segment> rungs) {
        this.uprights = List.copyOf(uprights);
        this.rungs = List.copyOf(rungs);
    }

    /**
     * v1 {@code creation}: for each gap between uprights, rung {@code j} goes from a level drawn in
     * {@code 3j+1..3j+3} to another drawn in the same range; it never starts where rung {@code j} of the previous
     * gap ended, so that no point joins two rungs.
     */
    public static LadderMap generate(RandomGenerator random) {
        List<Segment> uprights = new ArrayList<>();
        for (int x = 0; x < COLUMNS; x++) {
            for (int y = 0; y < LEVELS; y++) {
                uprights.add(new Segment(x, y, x, y + 1));
            }
        }
        List<Segment> rungs = new ArrayList<>();
        int[] previousEnds = {-1, -1, -1};
        for (int x = 0; x < COLUMNS - 1; x++) {
            for (int j = 0; j < CROSSES; j++) {
                int start = j * 3 + random.nextInt(3) + 1;
                while (start == previousEnds[j]) {
                    start = j * 3 + random.nextInt(3) + 1;
                }
                int end = j * 3 + random.nextInt(3) + 1;
                previousEnds[j] = end;
                rungs.add(new Segment(x, start, x + 1, end));
            }
        }
        return new LadderMap(uprights, rungs);
    }

    /** Segments of the uprights, column by column, top to bottom. */
    public List<Segment> uprights() {
        return uprights;
    }

    /** The rungs, gap by gap. */
    public List<Segment> rungs() {
        return rungs;
    }

    /**
     * The way of a player dropped on upright {@code column} (v1 {@code move} and {@code find}): from each point, the
     * first unused rung touching it (by either end), otherwise the upright below; it stops when there is neither.
     */
    public List<Move> path(int column) {
        if (column < 0 || column >= COLUMNS) {
            throw new IllegalArgumentException("No such column: " + column);
        }
        List<Segment> unusedRungs = new ArrayList<>(rungs);
        List<Segment> unusedUprights = new ArrayList<>(uprights);
        List<Move> moves = new ArrayList<>();
        Move move = new Move(uprights.get(column * LEVELS), true);
        while (move != null) {
            moves.add(move);
            unusedRungs.remove(move.segment());
            unusedUprights.remove(move.segment());
            move = next(move.toX(), move.toY(), unusedRungs, unusedUprights);
        }
        return moves;
    }

    private static Move next(int x, int y, List<Segment> rungs, List<Segment> uprights) {
        for (Segment rung : rungs) {
            if (rung.x1() == x && rung.y1() == y) {
                return new Move(rung, true);
            }
            if (rung.x2() == x && rung.y2() == y) {
                return new Move(rung, false);
            }
        }
        for (Segment upright : uprights) {
            if (upright.x1() == x && upright.y1() == y) {
                return new Move(upright, true);
            }
        }
        return null;
    }
}
