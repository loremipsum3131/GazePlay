package net.gazeplay.games.bottle.logic;

/**
 * Places and sizes of v1 {@code BottleGame} for a game area of {@code width} x {@code height}: {@code count} bottles
 * on two shelves, half on each.
 */
public record BottleLayout(double width, double height, int count, BottleSize size) {

    /** Width of a bottle picture. */
    public double bottleWidth() {
        return width / size.widthDivisor();
    }

    /** Height of a bottle picture. */
    public double bottleHeight() {
        return height / size.heightDivisor();
    }

    /** Left of bottle {@code index} (v1 formula, with the fractional {@code count / 2}). */
    public double bottleX(int index) {
        double perLine = count / 2d;
        double sideOffset = width / 10d;
        double spacing = (width - 2 * sideOffset) / (perLine + 1);
        return sideOffset + ((index % perLine) + 1) * spacing - bottleWidth() / 2;
    }

    /** Top of bottle {@code index}: the bottom of the picture rests on its shelf. */
    public double bottleY(int index) {
        double y = index < count / 2d ? height / 7d : height / 7d + height / 3.5;
        return y - (bottleHeight() - height / 6);
    }

    /** Radius of the ball. */
    public double ballRadius() {
        return Math.min(width / 40, height / 20) / 2;
    }

    /** Left of the shelves. */
    public double shelfX() {
        return width / 10;
    }

    /** Top of shelf 0 (upper) or 1 (lower). */
    public double shelfY(int shelf) {
        return height / 7 + (shelf == 0 ? 0 : height / 3.5) + height / 6;
    }

    public double shelfWidth() {
        return width * 8 / 10;
    }

    public double shelfHeight() {
        return height / 20;
    }
}
