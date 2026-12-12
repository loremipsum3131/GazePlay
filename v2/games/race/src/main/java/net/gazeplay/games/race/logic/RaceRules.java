package net.gazeplay.games.race.logic;

import java.util.random.RandomGenerator;

/**
 * Rules and draws of v1 {@code Race} (FrogsRace): 14 flies cross the screen; each fly caught raises the score; every
 * two flies, the player's frog jumps forward by 5 % of the width; 18 jumps win the race. Three other frogs run
 * meanwhile; the first one at the finish starts a new race.
 */
public final class RaceRules {

    /** v1 {@code bugsAmount}. */
    public static final int FLIES = 14;
    /** v1 {@code movementPerBug}: flies per jump. */
    static final int FLIES_PER_JUMP = 2;
    /** v1: the race is won after this many jumps. */
    public static final int JUMPS_TO_WIN = 18;
    /** v1: each jump moves the frog by 5 % of the width (from its start). */
    public static final double JUMP_RATIO = 0.05;

    /** Result of a caught fly. */
    public enum Catch {
        /** Only the score changes. */
        SCORE,
        /** The player's frog jumps. */
        JUMP,
        /** The frog jumps for the last time: the race is won. */
        WIN
    }

    private int score;
    private int jumps;

    /** Score of the race. */
    public int score() {
        return score;
    }

    /** Jumps of the player's frog. */
    public int jumps() {
        return jumps;
    }

    /** A fly is caught (v1 {@code enter}). */
    public Catch caught() {
        score++;
        if (score % FLIES_PER_JUMP != 0) {
            return Catch.SCORE;
        }
        jumps++;
        return jumps == JUMPS_TO_WIN ? Catch.WIN : Catch.JUMP;
    }

    /** A new race. */
    public void restart() {
        score = 0;
        jumps = 0;
    }

    /**
     * Where a new fly appears (v1 {@code newCircle}): anywhere in the left 90 % of the width, between 10 % and 35 %
     * of the height. Two draws, in the v1 order.
     */
    public static double[] flyStart(RandomGenerator random, double width, double height) {
        double x = random.nextDouble() * (width * 0.9);
        double y = random.nextDouble() * (height * 0.25) + height * 0.1;
        return new double[] {x, y};
    }

    /**
     * A fly's flight (v1 {@code moveCircle}): 4 to 7 s towards one of the eight v1 end points, moving only a quarter
     * of the way vertically. Two draws, in the v1 order.
     *
     * @return {@code {durationMillis, translateX, translateY, endPointIndex}}
     */
    public static double[] flight(RandomGenerator random, double width, double height, double startX, double startY) {
        double duration = (3 * random.nextDouble() + 4) * 1000;
        int index = (int) Math.floor(random.nextDouble() * 8);
        double[] end = endPoint(index, width, height);
        return new double[] {duration, -startX + end[0], (-startY + end[1]) / 4, index};
    }

    /** v1 {@code endPoints}, as set by {@code updatePoints}. */
    static double[] endPoint(int index, double width, double height) {
        return switch (index) {
            case 1 -> new double[] {0, height};
            case 2 -> new double[] {width / 2, height};
            case 3 -> new double[] {width * 0.96, 0};
            case 4 -> new double[] {width * 0.96, height / 2};
            case 5 -> new double[] {0, height / 2};
            case 6 -> new double[] {width / 2, 0};
            case 7 -> new double[] {width * 0.96, height};
            default -> new double[] {0, 0};
        };
    }

    /**
     * v1 {@code makeRacers}: an opponent runs to 90 % of the width in 15 to 30 s (whatever the animation speed). Two
     * draws, in the v1 order (the second one was for an unused animation).
     */
    public static double opponentMillis(RandomGenerator random) {
        double millis = (15 * random.nextDouble() + 15) * 1000;
        random.nextDouble();
        return millis;
    }

    /** v1 {@code getAngle}: rotation of the hand at the bottom middle towards ({@code x}, {@code y}). */
    public static double handAngle(double x, double y, double width, double height) {
        float angle = (float) Math.toDegrees(Math.atan2(x - (width / 2), -y + height));
        if (angle < 0) {
            angle += 360;
        }
        return angle;
    }
}
