package net.gazeplay.games.magiccards.logic;

/**
 * Geometry of the cards (v1 {@code MagicCards.createCards} and {@code Card}), for a game area of
 * {@code areaWidth} x {@code areaHeight} and a grid of {@code lines} x {@code columns}: the cards fill 90 % of
 * the height, keep a 3:4 ratio and are spread evenly across the width.
 */
public final class CardLayout {

    /** v1 {@code cardRatio}: width / height of a card. */
    public static final float CARD_RATIO = 0.75f;
    /** v1 {@code minHeight}: vertical gap between two lines (half of it above the first line). */
    public static final int LINE_GAP = 30;
    /** v1 {@code zoomFactor}: a card under the gaze grows by 10 % around its centre (a float in v1). */
    public static final float HOVER_ZOOM = 1.1f;
    /** v1 {@code finalZoom}: the winning card doubles its size, in the middle of the area. */
    public static final int REVEAL_ZOOM = 2;
    /** v1: duration of the growth of the winning card. */
    public static final int REVEAL_MILLIS = 1000;
    /** v1: duration of the fading of a wrong card. */
    public static final int FADE_MILLIS = 2000;

    private final double areaWidth;
    private final double areaHeight;
    private final double cardWidth;
    private final double cardHeight;
    /** v1 {@code width}: horizontal space around a card. */
    private final double spacing;

    public CardLayout(double areaWidth, double areaHeight, int lines, int columns) {
        if (lines < 1 || columns < 1) {
            throw new IllegalArgumentException("Invalid grid: " + lines + " x " + columns);
        }
        this.areaWidth = areaWidth;
        this.areaHeight = areaHeight;
        this.cardHeight = areaHeight * 0.9 / lines;
        this.cardWidth = cardHeight * CARD_RATIO;
        this.spacing = areaWidth / columns - cardWidth;
    }

    public double cardWidth() {
        return cardWidth;
    }

    public double cardHeight() {
        return cardHeight;
    }

    /** The card of {@code line} and {@code column} at rest. */
    public Box home(int line, int column) {
        double x = spacing / 2 + (spacing + cardWidth) * column;
        double y = LINE_GAP / 2d + (LINE_GAP + cardHeight) * line;
        return new Box(x, y, cardWidth, cardHeight);
    }

    /** The card at rest {@code home} under the gaze: 10 % larger, same centre. */
    public static Box hovered(Box home) {
        double width = home.width() * HOVER_ZOOM;
        double height = home.height() * HOVER_ZOOM;
        return new Box(home.x() - (width - home.width()) / 2, home.y() - (height - home.height()) / 2, width, height);
    }

    /** The winning card, of current size {@code width} x {@code height}, once grown: twice as large, centred. */
    public Box revealed(double width, double height) {
        double finalWidth = width * REVEAL_ZOOM;
        double finalHeight = height * REVEAL_ZOOM;
        return new Box((areaWidth - finalWidth) / 2, (areaHeight - finalHeight) / 2, finalWidth, finalHeight);
    }

    /**
     * v1 {@code createProgressIndicator}: the gauge of the card at rest {@code home}, a square of 90 % of the
     * card's width, 5 % from its left side and 20 % of its height from its top (it does not follow the zoom).
     */
    public static Box gauge(Box home) {
        double size = home.width() * 0.9;
        return new Box(home.x() + home.width() * 0.05, home.y() + home.height() * 0.2, size, size);
    }
}
