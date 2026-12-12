package net.gazeplay.games.draw.logic;

import java.util.List;

/**
 * Rules of the scribble (v1 {@code DrawBuilder} with its {@code RainbowColorPicker}): each entry on the drawing area
 * starts a new line in the next colour of the rainbow; every pointer move extends the line, but only one eye-tracker
 * move in five, and never one at the exact centre of the area (v1 filter of a missing tracker).
 */
public final class Scribble {

    /** v1 {@code RainbowColorPicker} colours. */
    public static final List<String> RAINBOW = List.of(
        "#9400D3", "#4B0082", "#0000FF", "#00FF00", "#FFFF00", "#FF7F00", "#FF0000");
    /** v1 {@code RATE_LIMIT}: one eye-tracker move in five is drawn. */
    public static final int EYE_TRACKER_RATE = 5;
    /** v1 width of the lines. */
    public static final double LINE_WIDTH = 8;
    /** v1 {@code coefficient}: the drawing area is the game area divided by 1.5. */
    public static final double AREA_DIVISOR = 1.5;
    /** v1 threshold of the squared distance to the centre under which an eye-tracker move is ignored. */
    private static final double CENTRE_THRESHOLD = 0.15;

    private int colour;
    private int trackerMoves;

    /**
     * The colour of the next line (v1 {@code pickColor}): the rainbow from its second colour, the first one coming
     * after the last.
     */
    public String nextColour() {
        colour++;
        if (colour >= RAINBOW.size()) {
            colour = 0;
        }
        return RAINBOW.get(colour);
    }

    /**
     * Whether an eye-tracker move at ({@code x}, {@code y}) of an area of {@code width} x {@code height} extends the
     * line: one move in five (counted over the whole game), unless it is at the centre of the area.
     */
    public boolean drawsTrackerMove(double x, double y, double width, double height) {
        trackerMoves++;
        if (trackerMoves != EYE_TRACKER_RATE) {
            return false;
        }
        trackerMoves = 0;
        double dx = x - width / 2;
        double dy = y - height / 2;
        return dx * dx + dy * dy > CENTRE_THRESHOLD;
    }
}
