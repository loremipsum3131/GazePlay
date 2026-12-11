package net.gazeplay.games.rushhour.logic;

/**
 * Where the gaze leaves a car (v1 {@code Car.checkPos}): a selected car is pushed one cell towards the gaze when
 * the gaze leaves it by one of its ends, and released when the gaze leaves it by a side.
 */
public final class GazeExit {

    private GazeExit() {
    }

    /**
     * Way of the push for a gaze leaving the car at ({@code x}, {@code y}), all in the same coordinates.
     *
     * @return -1 (left or up) or +1 (right or down) when the gaze is level with the car along its axis (strictly
     *     between its sides), 0 otherwise: the car is released. An unknown position ({@code NaN}, gaze lost) gives 0
     */
    public static int way(boolean horizontal, double carX, double carY, double carWidth, double carHeight,
                          double x, double y) {
        if (!horizontal && carX < x && x < carX + carWidth) {
            return carY > y ? -1 : 1;
        } else if (horizontal && carY < y && y < carY + carHeight) {
            return carX > x ? -1 : 1;
        }
        return 0;
    }
}
