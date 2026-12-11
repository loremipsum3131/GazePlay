package net.gazeplay.games.literacy.logic;

/**
 * Where v1 {@code Letters.launch} draws the question and how far it drops it. v1 measures the text before giving it
 * its 60 px font (so with the default font): the text starts at {@code areaWidth / 2 - 2 x textWidth}, its baseline
 * at {@code areaHeight / 2 - textHeight / 2}, and it drops by {@code 0.9 x areaHeight - y + 3 x textHeight}.
 *
 * @param x     left edge of the text ({@code Text.setX})
 * @param y     baseline of the text ({@code Text.setY})
 * @param dropY vertical translation at the end of the drop
 */
public record QuestionLayout(double x, double y, double dropY) {

    /**
     * Layout of the question in an {@code areaWidth} x {@code areaHeight} area.
     *
     * @param textWidth  width of the question in the default font
     * @param textHeight height of the question in the default font
     */
    public static QuestionLayout of(double areaWidth, double areaHeight, double textWidth, double textHeight) {
        double x = areaWidth / 2d - textWidth * 2d;
        double y = areaHeight / 2d - textHeight / 2d;
        return new QuestionLayout(x, y, (0.9 * areaHeight) - y + textHeight * 3);
    }
}
