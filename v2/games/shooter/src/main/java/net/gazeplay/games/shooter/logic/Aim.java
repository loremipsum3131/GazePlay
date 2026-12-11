package net.gazeplay.games.shooter.logic;

/** v1 {@code ShooterGame.getAngle}: rotation of the hand towards a point. */
public final class Aim {

    private Aim() {
    }

    /**
     * Rotation in degrees of the hand pointing at {@code (x, y)} of a {@code width} x {@code height} area, with the
     * v1 formula and float rounding kept as is (negative angles unchanged, others shifted by 360).
     */
    public static double angle(double x, double y, double width, double height) {
        float angle = (float) Math.toDegrees(Math.atan2(x - (width / 2), -y + height));
        return angle < 0 ? angle : angle + 360;
    }
}
