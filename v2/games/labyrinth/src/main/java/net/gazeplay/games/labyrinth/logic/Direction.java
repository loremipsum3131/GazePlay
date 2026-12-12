package net.gazeplay.games.labyrinth.logic;

/** A move of one cell (v1 arrows {@code up}, {@code down}, {@code left}, {@code right}). */
public enum Direction {
    UP(-1, 0, "up"),
    DOWN(1, 0, "down"),
    LEFT(0, -1, "left"),
    RIGHT(0, 1, "right");

    private final int rowStep;
    private final int columnStep;
    private final String imageName;

    Direction(int rowStep, int columnStep, String imageName) {
        this.rowStep = rowStep;
        this.columnStep = columnStep;
        this.imageName = imageName;
    }

    /** Change of row. */
    public int rowStep() {
        return rowStep;
    }

    /** Change of column. */
    public int columnStep() {
        return columnStep;
    }

    /** v1 name of the arrow images ({@code <name>Arrow.png}, {@code <name>ArrowLight.png}). */
    public String imageName() {
        return imageName;
    }
}
