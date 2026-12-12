package net.gazeplay.games.cassebrique.logic;

/**
 * A brick (v1 {@code Rectangle} of {@code walllist}, or of {@code wallhardlist} when {@code hard}: never broken).
 *
 * @param x      left
 * @param y      top
 * @param width  width
 * @param height height
 * @param colour its colour
 * @param hard   whether the ball bounces on it without breaking it
 */
public record Brick(double x, double y, double width, double height, Colour colour, boolean hard) {

    /** v1 brick colours ({@code javafx.scene.paint.Color} constants). */
    public enum Colour {
        PURPLE, BLUE, CYAN, GREEN, YELLOW, ORANGE, RED, GRAY
    }
}
