package net.gazeplay.games.shooter.logic;

/**
 * The two looks of the v1 {@code ShooterGame} ({@code gameType} {@code "biboule"} or {@code "robot"}) and the
 * layout constants that differ between them. Values copied from v1.
 */
public enum Theme {

    /** v1 {@code ShootTheBiboules}: the cage rises and travels far; the score is written under a date. */
    BIBOULES(-1, 2.5, 2, 6.5, true),
    /** v1 {@code ShootTheRobots}: the cage drops and travels less; the score is a number under "Score:". */
    ROBOTS(1, 3, 1.7, 8.5, false);

    private final double dropDirection;
    private final double slideDivisor;
    private final double handDivisor;
    private final double cageHeightDivisor;
    private final boolean dated;

    Theme(double dropDirection, double slideDivisor, double handDivisor, double cageHeightDivisor, boolean dated) {
        this.dropDirection = dropDirection;
        this.slideDivisor = slideDivisor;
        this.handDivisor = handDivisor;
        this.cageHeightDivisor = cageHeightDivisor;
        this.dated = dated;
    }

    /** v1 {@code moveBox}: vertical offset of the cage during its first move (up for the biboules). */
    public double dropOffset(double height) {
        return dropDirection * (height / 5);
    }

    /** v1 {@code moveBox}: horizontal offset reached by the cage when it slides away from the left side. */
    public double slideOffset(double width) {
        return width / slideDivisor;
    }

    /** v1 {@code updateHand}: vertical position of the hand. */
    public double handY(double height) {
        return height / handDivisor;
    }

    /** v1: the height of the cage is the height of the area divided by this value. */
    public double cageHeightDivisor() {
        return cageHeightDivisor;
    }

    /** Whether the cage is lowered to 8.5/21 of the height and the score is written under the date (biboules). */
    public boolean dated() {
        return dated;
    }

    /**
     * v1 text of the score label: {@code "<date>\n\tScore:<n>"} for the biboules, {@code "<n>"} for the robots
     * (whose "Score:" is a separate label); {@code label} is the translated word.
     */
    public String scoreText(String date, String label, int score) {
        return dated ? date + "\n\t" + label + ":" + score : String.valueOf(score);
    }
}
