package net.gazeplay.games.colors.logic;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;

/**
 * The picture being coloured, as ARGB pixels (v1 {@code ColorsGame}: a {@code WritableImage} read and written pixel by
 * pixel). Reproduces the v1 black-and-white conversion and the v1 paint bucket exactly, including their quirks: the
 * threshold is three quarters of the mean grey, colours closer than {@link #COLOR_EQUALITY_THRESHOLD} count as equal,
 * and a line filled to the right stops before the last column. Components are compared as JavaFX {@code Color} keeps
 * them (floats), so that every comparison gives the v1 result.
 */
public final class Drawing {

    /** v1: on a [0, 1] scale, distance under which two colours are considered equal. */
    public static final double COLOR_EQUALITY_THRESHOLD = 10d / 255d;

    /** Opaque black (v1 {@code Color.BLACK}). */
    public static final int BLACK = 0xFF000000;

    /** Opaque white (v1 {@code Color.WHITE}). */
    public static final int WHITE = 0xFFFFFFFF;

    private final int width;
    private final int height;
    private final int[] pixels;
    /** v1 {@code horiZones}: a FIFO of the lines still to extend. */
    private final Deque<int[]> zones = new ArrayDeque<>();
    private int minX;
    private int minY;
    private int maxX;
    private int maxY;

    /**
     * @param width  width in pixels
     * @param height height in pixels
     * @param argb   the pixels, row by row ({@code y * width + x}), kept and changed in place
     */
    public Drawing(int width, int height, int[] argb) {
        Objects.requireNonNull(argb, "argb");
        if (width <= 0 || height <= 0 || argb.length != width * height) {
            throw new IllegalArgumentException("Invalid picture " + width + "x" + height + " for " + argb.length);
        }
        this.width = width;
        this.height = height;
        this.pixels = argb;
        resetChanges();
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    /** The pixels (ARGB, row by row), changed in place by this object. */
    public int[] pixels() {
        return pixels;
    }

    /** The ARGB colour of a pixel. */
    public int argb(int x, int y) {
        return pixels[y * width + x];
    }

    /** A colour component as v1 read it ({@code Color.getRed()}: stored as a float). */
    static double component(int value) {
        return (float) (value / 255.0);
    }

    private static double red(int argb) {
        return component((argb >>> 16) & 0xFF);
    }

    private static double green(int argb) {
        return component((argb >>> 8) & 0xFF);
    }

    private static double blue(int argb) {
        return component(argb & 0xFF);
    }

    /** v1 {@code isEqualColors}: Euclidean distance of the components at most {@link #COLOR_EQUALITY_THRESHOLD}. */
    public static boolean isEqualColors(int argb1, int argb2) {
        double dist = Math.sqrt(Math.pow(red(argb1) - red(argb2), 2) + Math.pow(green(argb1) - green(argb2), 2)
            + Math.pow(blue(argb1) - blue(argb2), 2));
        return dist <= COLOR_EQUALITY_THRESHOLD;
    }

    /**
     * v1 {@code toBlackAndWhite}: each pixel lighter than three quarters of the mean grey becomes white, the others
     * black (the mean summed column by column, as v1).
     */
    public void toBlackAndWhite() {
        double sum = 0;
        for (int i = 0; i < width; ++i) {
            for (int j = 0; j < height; ++j) {
                int argb = pixels[j * width + i];
                sum = sum + (red(argb) + green(argb) + blue(argb)) / 3;
            }
        }
        sum = sum / ((double) width * height);
        double threshold = 3 * sum / 4;
        for (int i = 0; i < width; ++i) {
            for (int j = 0; j < height; ++j) {
                int argb = pixels[j * width + i];
                double avg = (red(argb) + green(argb) + blue(argb)) / 3;
                pixels[j * width + i] = avg > threshold ? WHITE : BLACK;
            }
        }
        minX = 0;
        minY = 0;
        maxX = width - 1;
        maxY = height - 1;
    }

    /**
     * v1 {@code colorize}: fills the zone of pixel ({@code x}, {@code y}) with {@code newColor}, unless the pixel lies
     * outside the picture (v1: an exception, nothing filled), already has that colour or is black.
     *
     * @return whether a zone was filled (a goal in v1)
     */
    public boolean fill(int x, int y, int newColor) {
        if (x < 0 || y < 0 || x >= width || y >= height) {
            return false;
        }
        int color = argb(x, y);
        if (isEqualColors(color, newColor) || isEqualColors(color, BLACK)) {
            return false;
        }
        floodInColumnAndLine(newColor, x, y, color);
        return true;
    }

    /** Forgets the changed area ({@link #changedMinX()}...); the next changes start a new one. */
    public void resetChanges() {
        minX = Integer.MAX_VALUE;
        minY = Integer.MAX_VALUE;
        maxX = -1;
        maxY = -1;
    }

    /** Whether a pixel changed since {@link #resetChanges()}. */
    public boolean hasChanges() {
        return maxX >= 0;
    }

    public int changedMinX() {
        return minX;
    }

    public int changedMinY() {
        return minY;
    }

    public int changedMaxX() {
        return maxX;
    }

    public int changedMaxY() {
        return maxY;
    }

    private void set(int x, int y, int argb) {
        pixels[y * width + x] = argb;
        minX = Math.min(minX, x);
        maxX = Math.max(maxX, x);
        minY = Math.min(minY, y);
        maxY = Math.max(maxY, y);
    }

    private void floodInColumnAndLine(int newColor, int x, int y, int oldColor) {
        int leftX = floodInLine(newColor, x, y, true, oldColor);
        int rightX = floodInLine(newColor, x, y, false, oldColor);
        searchZone(leftX, rightX, y, oldColor, newColor);
        while (!zones.isEmpty()) {
            int[] zone = zones.pop();
            searchZone(zone[0], zone[1], zone[2], oldColor, newColor);
        }
    }

    private void searchZone(int zoneLeftX, int zoneRightX, int y, int oldColor, int newColor) {
        int leftX = floodInLine(newColor, zoneLeftX, y, true, oldColor);
        int rightX = floodInLine(newColor, zoneRightX, y, false, oldColor);
        for (int i = leftX; i <= rightX; ++i) {
            if (y > 0 && isEqualColors(argb(i, y - 1), oldColor)) {
                int newLeftX = floodInLine(newColor, i, y - 1, true, oldColor);
                int newRightX = floodInLine(newColor, i, y - 1, false, oldColor);
                zones.add(new int[] {newLeftX, newRightX, y - 1});
            }
            if (y < height - 1 && isEqualColors(argb(i, y + 1), oldColor)) {
                int newLeftX = floodInLine(newColor, i, y + 1, true, oldColor);
                int newRightX = floodInLine(newColor, i, y + 1, false, oldColor);
                zones.add(new int[] {newLeftX, newRightX, y + 1});
            }
        }
    }

    /** v1 {@code floodInLine}: the first pixel is always written; the right fill stops before the last column. */
    private int floodInLine(int newColor, int x, int y, boolean isLeftFill, int oldColor) {
        int currentX = x;
        do {
            set(currentX, y, newColor);
            if (isLeftFill) {
                currentX--;
            } else {
                currentX++;
            }
        } while (currentX >= 0 && currentX < width - 1 && isEqualColors(argb(currentX, y), oldColor));
        return isLeftFill ? currentX + 1 : currentX - 1;
    }
}
