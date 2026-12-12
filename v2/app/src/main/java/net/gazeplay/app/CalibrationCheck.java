package net.gazeplay.app;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Measures how far the gaze lands from 9 targets (the calibration check of the settings). Pure logic, no JavaFX:
 * the screen feeds it positions in its own pixels and shows the results.
 * <p>
 * The targets are measured one after the other, the centre first, then clockwise from the top left corner. A
 * target is measured once a stable fixation is seen near it: the positions stay within {@link #stabilityRadius()}
 * of their mean for {@link #SETTLING} (ignored: the eye lands and settles), then for {@link #MEASURING} more,
 * whose mean is the measured position. A position nearer another target, an invalid sample (blink, user absent)
 * or a move away from the fixation starts again: a gaze still resting on the previous target is never measured
 * for the next one.
 * <p>
 * Thresholds, in percent of the screen diagonal ({@link Quality}): on a 13-inch tablet (TD I-13) seen from 60 cm,
 * 1 % of the diagonal is about 0.3 degree of visual angle, so {@link #GOOD_PERCENT} (3 %, about 1 cm or 1 degree)
 * is the accuracy of a correct Tobii calibration, and {@link #FAIR_PERCENT} (6 %, about 2 degrees) still lets a
 * player hit the large targets of GazePlay. Beyond it, recalibrate.
 */
final class CalibrationCheck {

    /** Ignored start of a fixation: the eye lands on the target and settles. */
    static final Duration SETTLING = Duration.ofMillis(300);
    /** Averaged part of a fixation, after {@link #SETTLING}. */
    static final Duration MEASURING = Duration.ofSeconds(1);
    /** Up to this offset (percent of the diagonal), the calibration is good. */
    static final double GOOD_PERCENT = 3;
    /** Up to this offset (percent of the diagonal), the calibration is usable; beyond, recalibrate. */
    static final double FAIR_PERCENT = 6;
    /** Stability radius of a fixation, in percent of the diagonal, never under {@link #MINIMUM_RADIUS} pixels. */
    static final double STABILITY_PERCENT = 4;
    static final double MINIMUM_RADIUS = 40;
    /** Order of measurement: the centre, then clockwise from the top left corner (indexes of {@link #targets}). */
    static final int[] ORDER = {4, 0, 1, 2, 5, 8, 7, 6, 3};

    /** A position, in the pixels of the screen. */
    record Point(double x, double y) {
        double distance(Point other) {
            return Math.hypot(x - other.x, y - other.y);
        }
    }

    /** How well a target was hit; never shown by colour alone. */
    enum Quality {
        GOOD, FAIR, POOR;

        /** The quality of an offset of {@code percent} of the diagonal. */
        static Quality of(double percent) {
            if (percent <= GOOD_PERCENT) {
                return GOOD;
            }
            return percent <= FAIR_PERCENT ? FAIR : POOR;
        }
    }

    /**
     * The measure of one target.
     *
     * @param measured mean position of the fixation
     * @param pixels   distance between the target and {@code measured}
     * @param percent  {@code pixels} in percent of the diagonal
     */
    record Result(Point target, Point measured, double pixels, double percent, Quality quality) {
        static Result of(Point target, Point measured, double diagonal) {
            double pixels = target.distance(measured);
            double percent = diagonal > 0 ? 100 * pixels / diagonal : 0;
            return new Result(target, measured, pixels, percent, Quality.of(percent));
        }
    }

    /**
     * The 9 targets of an area of {@code width} × {@code height}, {@code margin} from its edges, row by row from
     * the top left corner: corners, middles of the edges, centre.
     */
    static List<Point> targets(double width, double height, double margin) {
        return targets(width, height, margin, margin);
    }

    /**
     * The 9 targets of an area of {@code width} × {@code height}, {@code margin} from its top, left and right edges
     * and {@code bottomMargin} from its bottom edge; the middle row halfway between the top and bottom rows.
     */
    static List<Point> targets(double width, double height, double margin, double bottomMargin) {
        List<Point> points = new ArrayList<>(9);
        double bottom = height - bottomMargin;
        for (double y : new double[] {margin, (margin + bottom) / 2, bottom}) {
            for (double x : new double[] {margin, width / 2, width - margin}) {
                points.add(new Point(x, y));
            }
        }
        return points;
    }

    /** Mean offset of {@code results}, as a result of its own (empty without results). */
    static Optional<Double> meanPercent(List<Result> results) {
        return results.isEmpty() ? Optional.empty()
            : Optional.of(results.stream().mapToDouble(Result::percent).average().orElse(0));
    }

    private List<Point> targets;
    private double diagonal;
    private final Result[] results = new Result[9];
    private int step;
    /** Current fixation: start time, sums of the positions since its start and of its measured part. */
    private long fixationStart = Long.MIN_VALUE;
    private double sumX;
    private double sumY;
    private int count;
    private double measuredX;
    private double measuredY;
    private int measuredCount;

    /** @param diagonal diagonal of the screen, in the pixels of the positions */
    CalibrationCheck(List<Point> targets, double diagonal) {
        place(targets, diagonal);
    }

    /** Moves the targets (the window was resized): the fixation in progress starts again. */
    void place(List<Point> newTargets, double newDiagonal) {
        if (newTargets.size() != 9) {
            throw new IllegalArgumentException("9 targets expected: " + newTargets.size());
        }
        this.targets = List.copyOf(newTargets);
        this.diagonal = newDiagonal;
        resetFixation();
    }

    /** Index (in {@link #targets}) of the target to look at, or -1 once every target is measured. */
    int active() {
        return step < ORDER.length ? ORDER[step] : -1;
    }

    boolean finished() {
        return step >= ORDER.length;
    }

    /** The result of target {@code index}, or null while it is not measured. */
    Result result(int index) {
        return results[index];
    }

    List<Result> results() {
        return Arrays.stream(results).filter(Objects::nonNull).toList();
    }

    /** Forgets every result: the centre is measured again first. */
    void restart() {
        Arrays.fill(results, null);
        step = 0;
        resetFixation();
    }

    double stabilityRadius() {
        return Math.max(MINIMUM_RADIUS, diagonal * STABILITY_PERCENT / 100);
    }

    /**
     * A valid position at {@code nanos} ({@link System#nanoTime()} base, non-decreasing).
     *
     * @return the result of the active target when this position completes its fixation
     */
    Optional<Result> offer(Point position, long nanos) {
        int active = active();
        if (active < 0) {
            return Optional.empty();
        }
        if (!nearest(position, active)) {
            resetFixation();
            return Optional.empty();
        }
        if (count > 0 && position.distance(new Point(sumX / count, sumY / count)) > stabilityRadius()) {
            resetFixation(); // a move: a new fixation starts at this position
        }
        if (count == 0) {
            fixationStart = nanos;
        }
        sumX += position.x();
        sumY += position.y();
        count++;
        long elapsed = nanos - fixationStart;
        if (elapsed >= SETTLING.toNanos()) {
            measuredX += position.x();
            measuredY += position.y();
            measuredCount++;
        }
        if (elapsed < SETTLING.plus(MEASURING).toNanos() || measuredCount == 0) {
            return Optional.empty();
        }
        Result result = Result.of(targets.get(active), new Point(measuredX / measuredCount, measuredY / measuredCount),
            diagonal);
        results[active] = result;
        step++;
        resetFixation();
        return Optional.of(result);
    }

    /** No usable position (blink, user absent, tracker lost): the fixation in progress starts again. */
    void lost() {
        resetFixation();
    }

    /** Whether {@code position} is at least as near target {@code index} as any other target. */
    private boolean nearest(Point position, int index) {
        double distance = position.distance(targets.get(index));
        for (Point other : targets) {
            if (position.distance(other) < distance) {
                return false;
            }
        }
        return true;
    }

    private void resetFixation() {
        fixationStart = Long.MIN_VALUE;
        sumX = 0;
        sumY = 0;
        count = 0;
        measuredX = 0;
        measuredY = 0;
        measuredCount = 0;
    }
}
