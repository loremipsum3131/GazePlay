package net.gazeplay.games.memory.logic;

/**
 * Lines and columns of cards (v1 {@code Memory.nbLines} / {@code nbColumns}).
 *
 * @param lines   number of lines
 * @param columns number of columns
 */
public record Grid(int lines, int columns) {

    public Grid {
        if (lines < 1 || columns < 1 || (lines * columns) % 2 != 0) {
            // v1: "Cards count must be an even number in this game".
            throw new IllegalArgumentException("Invalid grid " + lines + "x" + columns);
        }
    }

    /** v1 {@code Memory.adaptLevel()}: the grid of a level of the dynamic variant (a level is its number of pairs). */
    public static Grid forLevel(int level) {
        return switch (level) {
            case 6 -> new Grid(3, 4);
            case 8 -> new Grid(4, 4);
            case 9 -> new Grid(3, 6);
            case 10 -> new Grid(4, 5);
            default -> new Grid(2, level);
        };
    }

    /** Number of cards. */
    public int cards() {
        return lines * columns;
    }

    /** Number of pairs. */
    public int pairs() {
        return cards() / 2;
    }
}
