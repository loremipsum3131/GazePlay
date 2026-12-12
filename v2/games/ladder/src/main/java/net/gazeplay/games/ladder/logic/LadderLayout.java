package net.gazeplay.games.ladder.logic;

/**
 * Sizes and places of v1 {@code Ladder} for a game area of {@code width} x {@code height}: the ladder leaves 15 %
 * of the width on each side and 20 % of the height above and below.
 */
public record LadderLayout(double width, double height) {

    /** v1 {@code ecartw}: left margin, also the x of the first upright. */
    public double marginX() {
        return width * 0.15;
    }

    /** v1 {@code spacew}: distance between two uprights. */
    public double columnSpacing() {
        return (width - 2 * marginX()) / (LadderMap.COLUMNS - 1);
    }

    /** v1 {@code ecarth}: top margin, also the y of the top of the uprights. */
    public double marginY() {
        return height * 0.2;
    }

    /** v1 {@code spaceh}: height of a segment of upright. */
    public double levelSpacing() {
        return (height - 2 * marginY()) / LadderMap.LEVELS;
    }

    /** x of upright {@code column}. */
    public double x(int column) {
        return marginX() + column * columnSpacing();
    }

    /** y of level {@code level}. */
    public double y(int level) {
        return marginY() + level * levelSpacing();
    }

    /** v1 {@code radius}: radius of the start buttons. */
    public double buttonRadius() {
        return marginY() / 3;
    }

    /** Left of start button {@code column} (its box is 2 radius wide, centred on the upright). */
    public double buttonX(int column) {
        return x(column) - buttonRadius();
    }

    /** Top of the start buttons. */
    public double buttonY() {
        return marginY() / 3;
    }

    /** Side of the pictures under the uprights. */
    public double pictureSize() {
        return height / 8;
    }

    /** Left of the picture under upright {@code column}. */
    public double pictureX(int column) {
        return x(column) - pictureSize() / 2;
    }

    /** Top of the pictures. */
    public double pictureY() {
        return 4 * height / 5;
    }

    /** Side of the player. */
    public double playerSize() {
        return height / 10;
    }

    /** Translation of the player standing on point ({@code column}, {@code level}): centred on it. */
    public double playerX(int column) {
        return x(column) - height / 20;
    }

    /** See {@link #playerX}. */
    public double playerY(int level) {
        return y(level) - height / 20;
    }
}
