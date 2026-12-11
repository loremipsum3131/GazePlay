package net.gazeplay.games.spotthedifferences.logic;

import java.util.List;
import java.util.Objects;

/**
 * A pair of pictures and their differences (an entry of the v1 {@code data/spotthedifferences/instances.json}).
 *
 * @param leftImage   picture shown on the left (v1 {@code image1}), relative to the game's resource folder
 * @param rightImage  picture shown on the right (v1 {@code image2})
 * @param imageWidth  natural width of both pictures, in pixels: the unit of the differences
 * @param imageHeight natural height of both pictures, in pixels
 * @param differences the differences, in picture pixels
 */
public record Puzzle(String leftImage, String rightImage, double imageWidth, double imageHeight,
                     List<Difference> differences) {

    /**
     * A difference: a circle, in picture pixels.
     *
     * @param x      centre, horizontal
     * @param y      centre, vertical
     * @param radius radius
     */
    public record Difference(double x, double y, double radius) {
    }

    public Puzzle {
        Objects.requireNonNull(leftImage, "leftImage");
        Objects.requireNonNull(rightImage, "rightImage");
        differences = List.copyOf(differences);
        if (!(imageWidth > 0) || !(imageHeight > 0)) {
            throw new IllegalArgumentException("Invalid picture size: " + imageWidth + " x " + imageHeight);
        }
        if (differences.isEmpty()) {
            throw new IllegalArgumentException("A puzzle needs at least one difference");
        }
    }
}
