package net.gazeplay.games.spotthedifferences.logic;

/**
 * Size of the two pictures and position of the difference circles, with the exact v1 formulas
 * ({@code SpotTheDifferences.launch} and {@code createDifference}). Pure logic, no JavaFX.
 *
 * <p>v1 lays the two pictures out side by side in a {@code GridPane} (gap of {@value #GAP} px) at the top of the
 * game area: a landscape picture gets half the width, any other picture two thirds of the height, keeping its ratio.
 * The circles are then placed from the middle of the game area: the left picture is assumed to end at the middle,
 * the right one to start {@value #GAP} px after it. All the v1 pictures are square: they take two thirds of the
 * height, and the grid is centred in a pane as wide as the game area, so the pictures are in fact
 * {@value #GAP} / 2 px further left than assumed; the circles keep these v1 positions.
 *
 * @param fitWidth        {@code true} when the pictures are fitted to a width ({@link #fitSize}), {@code false}
 *                        when they are fitted to a height
 * @param fitSize         v1 {@code fitWidth} or {@code fitHeight} of the pictures
 * @param pictureWidth    displayed width of a picture
 * @param pictureHeight   displayed height of a picture
 * @param scale           displayed size / natural size (v1 {@code ratio})
 * @param leftOrigin      horizontal origin of the left circles (v1 {@code leftGap})
 * @param rightOrigin     horizontal origin of the right circles (v1 {@code rightGap})
 */
public record BoardLayout(boolean fitWidth, double fitSize, double pictureWidth, double pictureHeight, double scale,
                          double leftOrigin, double rightOrigin) {

    /** v1 {@code gridPane.setHgap(5)}: space between the two pictures. */
    public static final double GAP = 5;

    /**
     * A circle in the game area.
     *
     * @param centerX centre, horizontal
     * @param centerY centre, vertical
     * @param radius  radius
     */
    public record Circle(double centerX, double centerY, double radius) {
    }

    /** Layout of a puzzle whose pictures are {@code imageWidth} x {@code imageHeight}, in a game area. */
    public static BoardLayout of(double areaWidth, double areaHeight, double imageWidth, double imageHeight) {
        boolean landscape = imageWidth > imageHeight;
        double fitSize = landscape ? areaWidth / 2 : 2 * areaHeight / 3;
        double pictureWidth = landscape ? fitSize : imageWidth * fitSize / imageHeight;
        double pictureHeight = landscape ? imageHeight * fitSize / imageWidth : fitSize;
        double scale = pictureHeight / imageHeight;
        return new BoardLayout(landscape, fitSize, pictureWidth, pictureHeight, scale,
            areaWidth / 2 - pictureWidth, areaWidth / 2 + GAP);
    }

    /** The circle of {@code difference} on the left picture. */
    public Circle left(Puzzle.Difference difference) {
        return circle(leftOrigin, difference);
    }

    /** The circle of {@code difference} on the right picture. */
    public Circle right(Puzzle.Difference difference) {
        return circle(rightOrigin, difference);
    }

    private Circle circle(double origin, Puzzle.Difference difference) {
        return new Circle(origin + scale * difference.x(), scale * difference.y(), scale * difference.radius());
    }
}
