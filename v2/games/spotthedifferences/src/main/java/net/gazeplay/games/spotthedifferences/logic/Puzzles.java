package net.gazeplay.games.spotthedifferences.logic;

import java.util.Arrays;
import java.util.List;

/**
 * The puzzles of v1 ({@code data/spotthedifferences/instances.json}), in the same order, with the same differences.
 * v1 plays them in this order, from the first one, and starts again after the last one.
 */
public final class Puzzles {

    /** Natural size of every v1 picture (1725 x 1725 pixels): the unit of the differences. */
    public static final double V1_PICTURE_SIZE = 1725;

    /** Folder of the pictures, relative to the game's resources (v1 {@code data/spotthedifferences/}). */
    private static final String IMAGES = "images/";

    /** The v1 puzzles, in the v1 order. */
    public static final List<Puzzle> ALL = List.of(
        puzzle("house1.png", "house2.png",
            d(400, 275, 150),
            d(1160, 385, 150),
            d(1500, 480, 200),
            d(560, 980, 150)),
        puzzle("camp1.png", "camp2.png",
            d(140, 290, 150),
            d(980, 165, 150),
            d(790, 510, 180),
            d(225, 1090, 250),
            d(1025, 1250, 150),
            d(1160, 910, 250)),
        puzzle("sea1.png", "sea2.png",
            d(355, 190, 150),
            d(1420, 375, 150),
            d(260, 615, 150),
            d(1530, 1450, 200)),
        puzzle("oasis1.png", "oasis2.png",
            d(320, 285, 200),
            d(1030, 450, 150),
            d(1115, 910, 150),
            d(500, 1175, 150),
            d(1615, 980, 150),
            d(1550, 1550, 175)),
        puzzle("snow1.png", "snow2.png",
            d(275, 800, 150),
            d(1260, 410, 150),
            d(1555, 1020, 150),
            d(1170, 1315, 150)),
        puzzle("concert1.png", "concert2.png",
            d(1330, 215, 150),
            d(1620, 500, 150),
            d(1350, 1200, 150),
            d(630, 550, 150)),
        puzzle("kitchen1.png", "kitchen2.png",
            d(355, 535, 150),
            d(660, 230, 150),
            d(1460, 650, 150),
            d(1360, 1370, 150),
            d(850, 1550, 150)));

    private Puzzles() {
    }

    /** Index of the puzzle after {@code index} (v1 {@code (currentInstance + 1) % instances.size()}). */
    public static int next(int index) {
        return (index + 1) % ALL.size();
    }

    private static Puzzle puzzle(String left, String right, Puzzle.Difference... differences) {
        return new Puzzle(IMAGES + left, IMAGES + right, V1_PICTURE_SIZE, V1_PICTURE_SIZE, Arrays.asList(differences));
    }

    private static Puzzle.Difference d(double x, double y, double radius) {
        return new Puzzle.Difference(x, y, radius);
    }
}
