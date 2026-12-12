package net.gazeplay.games.catchbloobloop.logic;

/**
 * "Cover" fill of a picture: the largest part of the picture with the proportions of the area, centred, so that the
 * picture fills the whole area without being stretched (the edges that do not fit are cut).
 */
public final class Cover {

    private Cover() {
    }

    /** The part of the picture to show, in pixels of the picture. */
    public record Crop(double x, double y, double width, double height) {
    }

    /**
     * The centred part of a {@code imageWidth} x {@code imageHeight} picture with the proportions of an
     * {@code areaWidth} x {@code areaHeight} area (the whole picture for an empty area).
     */
    public static Crop crop(double imageWidth, double imageHeight, double areaWidth, double areaHeight) {
        if (!(areaWidth > 0) || !(areaHeight > 0)) {
            return new Crop(0, 0, imageWidth, imageHeight);
        }
        double scale = Math.max(areaWidth / imageWidth, areaHeight / imageHeight);
        double width = areaWidth / scale;
        double height = areaHeight / scale;
        return new Crop((imageWidth - width) / 2, (imageHeight - height) / 2, width, height);
    }

    /**
     * How much the picture is enlarged (above 1) or reduced (below 1) to cover the area: used to decode it at the
     * size it is shown, never larger than its own size.
     */
    public static double scale(double imageWidth, double imageHeight, double areaWidth, double areaHeight) {
        return Math.max(areaWidth / imageWidth, areaHeight / imageHeight);
    }
}
