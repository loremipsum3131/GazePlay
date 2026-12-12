package net.gazeplay.games.goosegame.logic;

/**
 * Where the pawns stand on the 64 squares of the v1 goose board ({@code data/goosegame/positions.json}), in pixels of
 * the v1 board picture (1799 x 1056). Generated from the v1 file.
 */
public final class BoardPositions {

    /** v1 size of the board picture. */
    public static final double WIDTH = 1799;
    public static final double HEIGHT = 1056;

    private static final double[][] SQUARES = {
        {931, 996},
        {1079, 985},
        {1218, 958},
        {1365, 917},
        {1507, 855},
        {1624, 763},
        {1695, 651},
        {1719, 524},
        {1683, 409},
        {1610, 297},
        {1509, 206},
        {1368, 141},
        {1229, 97},
        {1076, 76},
        {911, 58},
        {746, 61},
        {589, 76},
        {424, 109},
        {277, 174},
        {112, 327},
        {82, 542},
        {144, 657},
        {241, 746},
        {356, 811},
        {486, 840},
        {628, 864},
        {766, 875},
        {911, 872},
        {1055, 858},
        {1188, 831},
        {1315, 787},
        {1453, 696},
        {1524, 539},
        {1501, 433},
        {1424, 342},
        {1291, 265},
        {1129, 212},
        {973, 188},
        {805, 188},
        {642, 206},
        {498, 235},
        {371, 291},
        {280, 386},
        {271, 495},
        {330, 583},
        {418, 651},
        {533, 693},
        {654, 716},
        {772, 728},
        {905, 728},
        {1038, 713},
        {1173, 681},
        {1318, 572},
        {1247, 412},
        {1129, 359},
        {999, 327},
        {861, 327},
        {716, 333},
        {510, 380},
        {504, 519},
        {607, 563},
        {731, 586},
        {855, 580},
        {1017, 536}
    };

    private BoardPositions() {
    }

    /** Centre of square {@code number} (0 to 63), as {@code {x, y}}. */
    public static double[] square(int number) {
        return SQUARES[number].clone();
    }

    /** Number of squares. */
    public static int count() {
        return SQUARES.length;
    }
}
