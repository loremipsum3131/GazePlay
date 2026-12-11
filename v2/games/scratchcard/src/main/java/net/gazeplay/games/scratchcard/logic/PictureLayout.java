package net.gazeplay.games.scratchcard.logic;

/**
 * Where the hidden picture is drawn (v1 {@code AspectRatioImageRectangleUtil.setFillImageKeepingAspectRatio}): as
 * high as the game area, width following the picture's ratio, centred (a wide picture overflows on both sides).
 *
 * @param x      left edge
 * @param y      top edge
 * @param width  width
 * @param height height
 */
public record PictureLayout(double x, double y, double width, double height) {

    /** Layout of a {@code imageWidth} x {@code imageHeight} picture in an {@code areaWidth} x {@code areaHeight} area. */
    public static PictureLayout of(double imageWidth, double imageHeight, double areaWidth, double areaHeight) {
        double width = areaHeight / (imageHeight / imageWidth);
        // v1 centres vertically too, but the picture is exactly as high as the area: top edge 0.
        return new PictureLayout((areaWidth - width) / 2, 0, width, areaHeight);
    }
}
