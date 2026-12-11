package net.gazeplay.games.colorblend.logic;

/**
 * An opaque colour, components from 0 to 1. As in a JavaFX {@code Color}, which v1 used, each component is kept
 * with {@code float} precision, so that successive blends give exactly the v1 colours.
 *
 * @param red   red component
 * @param green green component
 * @param blue  blue component
 */
public record Rgb(double red, double green, double blue) {

    public Rgb {
        red = component(red, "red");
        green = component(green, "green");
        blue = component(blue, "blue");
    }

    /** The colour of 8-bit components (0..255), as the JavaFX named colours. */
    public static Rgb of8Bit(int red, int green, int blue) {
        return new Rgb(red / 255.0, green / 255.0, blue / 255.0);
    }

    /** v1 {@code blendColors}: the average of each component, opaque. */
    public Rgb blend(Rgb other) {
        return new Rgb((red + other.red) / 2, (green + other.green) / 2, (blue + other.blue) / 2);
    }

    private static double component(double value, String name) {
        if (!(value >= 0 && value <= 1)) {
            throw new IllegalArgumentException(name + " must be between 0 and 1: " + value);
        }
        return (float) value;
    }
}
