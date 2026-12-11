package net.gazeplay.games.flowerofnumbers.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Where everything is, in fractions of the game area (v1 {@code createNumbers} and {@code calculateCoordinates}).
 * The flower picture is a square as high as the area, centred horizontally.
 */
public final class FlowerLayout {

    /** v1: width of the pistil number, in fraction of the area width. */
    public static final double PISTIL_WIDTH = 0.09;

    private static final List<Source> SOURCES = createSources();

    private FlowerLayout() {
    }

    /**
     * A number object that can be chosen: its centre is at ({@code x} x area width, {@code y} x area height) and its
     * width is {@code size} x area width (height in proportion).
     */
    public record Source(Petal petal, int value, double size, double x, double y) {

        /** Picture of a picture object ({@link Petal#FINGERS}, {@link Petal#DICE}, {@link Petal#MONEY}). */
        public Optional<String> picture() {
            return switch (petal) {
                case DIGITS, WORDS -> Optional.empty();
                case FINGERS -> Optional.of("images/fingers/fingers" + value + ".png");
                case DICE -> Optional.of("images/dice/die" + value + ".png");
                case MONEY -> Optional.of("images/money/money" + value + ".png");
            };
        }
    }

    /** Centre of a cell of a petal, in fractions of the area width and height. */
    public record Point(double x, double y) {
    }

    /** The number objects, in the v1 order (also their drawing order). */
    public static List<Source> sources() {
        return SOURCES;
    }

    /** The number objects of {@code petal}, in the v1 order. */
    public static List<Source> sources(Petal petal) {
        return SOURCES.stream().filter(source -> source.petal() == petal).toList();
    }

    private static List<Source> createSources() {
        List<Source> sources = new ArrayList<>();
        sources.add(new Source(Petal.DIGITS, 1, 0.035, 0.74, 0.10));
        for (int i = 0; i < Petal.DIGITS.numberOfObjects() / 2; i++) {
            sources.add(new Source(Petal.DIGITS, i + 2, 0.035, 0.79 + i * 0.05, 0.10));
            sources.add(new Source(Petal.DIGITS, i + 6, 0.035, 0.79 + i * 0.05, 0.23));
        }
        for (int i = 0; i < Petal.WORDS.numberOfObjects() / 2; i++) {
            sources.add(new Source(Petal.WORDS, i + 1, 0.11, 0.06, 0.06 + i * 0.05));
            sources.add(new Source(Petal.WORDS, i + 11, 0.11, 0.16, 0.06 + i * 0.05));
        }
        sources.add(new Source(Petal.FINGERS, 1, 0.0295, 0.04, 0.67));
        sources.add(new Source(Petal.FINGERS, 2, 0.0295, 0.09, 0.67));
        sources.add(new Source(Petal.FINGERS, 3, 0.0343, 0.14, 0.67));
        sources.add(new Source(Petal.FINGERS, 4, 0.0381, 0.19, 0.67));
        sources.add(new Source(Petal.FINGERS, 5, 0.0500, 0.24, 0.67));
        for (int i = 0; i < Petal.DICE.numberOfObjects() / 2; i++) {
            sources.add(new Source(Petal.DICE, i + 1, 0.05, 0.79 + i * 0.07, 0.72));
            sources.add(new Source(Petal.DICE, i + 4, 0.05, 0.79 + i * 0.07, 0.85));
        }
        sources.add(new Source(Petal.MONEY, 1, 0.050, 0.82, 0.42));
        sources.add(new Source(Petal.MONEY, 2, 0.050, 0.92, 0.42));
        sources.add(new Source(Petal.MONEY, 5, 0.083, 0.82, 0.54));
        sources.add(new Source(Petal.MONEY, 10, 0.085, 0.92, 0.54));
        return List.copyOf(sources);
    }

    /**
     * Centre of the cell {@code index} of {@code petal}, where a chosen object flies to.
     *
     * @throws IllegalArgumentException if the petal has no such cell
     */
    public static Point cell(Petal petal, int index) {
        if (index < 0 || index >= petal.capacity()) {
            throw new IllegalArgumentException(petal + " has no cell " + index);
        }
        return switch (petal) {
            case DIGITS -> switch (index) {
                case 0 -> new Point(0.47, 0.11);
                case 1 -> new Point(0.53, 0.11);
                case 2 -> new Point(0.47, 0.25);
                default -> new Point(0.53, 0.25);
            };
            case WORDS -> new Point(0.34, 0.40);
            case FINGERS -> switch (index) {
                case 0 -> new Point(0.37, 0.69);
                case 1 -> new Point(0.44, 0.69);
                case 2 -> new Point(0.35, 0.83);
                default -> new Point(0.42, 0.83);
            };
            case DICE -> switch (index) {
                case 0 -> new Point(0.555, 0.70);
                case 1 -> new Point(0.625, 0.70);
                case 2 -> new Point(0.575, 0.83);
                default -> new Point(0.645, 0.83);
            };
            case MONEY -> switch (index) {
                case 0 -> new Point(0.61, 0.38);
                case 1 -> new Point(0.70, 0.33);
                case 2 -> new Point(0.62, 0.49);
                default -> new Point(0.71, 0.43);
            };
        };
    }
}
