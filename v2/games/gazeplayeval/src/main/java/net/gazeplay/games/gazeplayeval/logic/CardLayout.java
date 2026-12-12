package net.gazeplay.games.gazeplayeval.logic;

import java.util.List;

/**
 * Where the two pictures go (v1 {@code GameSizingComputer} with one line, two columns and no 4:3 frame, then
 * {@code pickAndBuildRandomPictures}): side by side, each in half of the width minus 50 px and 90 % of the height;
 * or, with {@code COLUMNAR_IMAGES_ENABLED}, one above the other, half as large, from x = 750.
 */
public final class CardLayout {

    /** A picture's box, in the game area's coordinates. */
    public record Box(double x, double y, double width, double height) {
    }

    private CardLayout() {
    }

    /**
     * The boxes of the first and second pictures in a game area of {@code width} x {@code height}.
     *
     * @throws IllegalStateException for an empty area (v1 too)
     */
    public static List<Box> boxes(double width, double height, boolean columnar) {
        double sceneHeight = height * 0.9;
        if (width == 0 || sceneHeight == 0) {
            throw new IllegalStateException("Invalid gaming area size: " + width + " x " + height);
        }
        double cellWidth = width / 2;
        double cellHeight = sceneHeight;
        if (columnar) {
            double gap = 750;
            double boxWidth = (cellWidth - 50) / 2.0;
            double boxHeight = cellHeight / 2.0;
            return List.of(new Box(gap, 50, boxWidth, boxHeight),
                new Box(gap, cellHeight / 1.5 - 100, boxWidth, boxHeight));
        }
        double gap = 25;
        return List.of(new Box(gap, 0, cellWidth - 50, cellHeight),
            new Box(cellWidth + gap, 0, cellWidth - 50, cellHeight));
    }
}
