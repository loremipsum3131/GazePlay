package net.gazeplay.sdk.mascot;

import javafx.scene.paint.Color;

/**
 * Contrast computations of WCAG 2.x (relative luminance, contrast ratio), used to choose the outline and the halo
 * of BlooBloop. A computed ratio is not a clinical validation: the kit asks for tests with the children and their
 * caregivers before generalising.
 */
public final class MascotContrast {

    /** WCAG 2.x minimum for graphical objects and large text (success criterion 1.4.11, AA): 3:1. */
    public static final double GRAPHICS_AA = 3.0;
    /** WCAG 2.x minimum for normal text (success criterion 1.4.3, AA): 4.5:1. */
    public static final double TEXT_AA = 4.5;

    private MascotContrast() {
    }

    /** Relative luminance of {@code color} (sRGB, WCAG 2.x definition), from 0 (black) to 1 (white). */
    public static double luminance(Color color) {
        return 0.2126 * linear(color.getRed()) + 0.7152 * linear(color.getGreen()) + 0.0722 * linear(color.getBlue());
    }

    private static double linear(double channel) {
        return channel <= 0.04045 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4);
    }

    /** Contrast ratio between two colours, from 1 (same luminance) to 21 (black on white). */
    public static double ratio(Color first, Color second) {
        double a = luminance(first);
        double b = luminance(second);
        return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
    }

    /**
     * The outline drawn around the body and for the line features of the face (closed eyes, brows, closed mouths):
     * <ol>
     *   <li>the features must stay readable on the body: only outlines with at least {@link #GRAPHICS_AA} against the
     *       body are considered ({@code dark} first: it is the look of the kit);</li>
     *   <li>when the body itself does not stand out from {@code backdrop} (below {@link #GRAPHICS_AA}), the
     *       candidate standing out most from the backdrop draws the silhouette;</li>
     *   <li>when neither reaches {@link #GRAPHICS_AA} against the body, the one with the higher contrast.</li>
     * </ol>
     *
     * @param backdrop the colour behind the mascot, or null when unknown (only the body counts then)
     */
    public static Color outline(Color body, Color dark, Color light, Color backdrop) {
        double darkOnBody = ratio(dark, body);
        double lightOnBody = ratio(light, body);
        boolean darkReadable = darkOnBody >= GRAPHICS_AA;
        boolean lightReadable = lightOnBody >= GRAPHICS_AA;
        if (darkReadable && lightReadable && backdrop != null && ratio(body, backdrop) < GRAPHICS_AA) {
            return ratio(light, backdrop) > ratio(dark, backdrop) ? light : dark;
        }
        if (darkReadable) {
            return dark;
        }
        if (lightReadable) {
            return light;
        }
        return lightOnBody > darkOnBody ? light : dark;
    }

    /**
     * Contrast of the silhouette against {@code backdrop}: the better of the body and of its outline (the outline
     * alone draws the shape when the body is close to the backdrop).
     */
    public static double silhouette(Color body, Color outline, Color backdrop) {
        return Math.max(ratio(body, backdrop), ratio(outline, backdrop));
    }

    /** Colour of the optional static halo: light around a mascot on a dark backdrop (or unknown), dark otherwise. */
    public static Color halo(Color backdrop) {
        boolean darkBackdrop = backdrop == null || luminance(backdrop) < 0.18;
        return darkBackdrop ? Color.rgb(255, 255, 255, 0.9) : Color.rgb(48, 32, 24, 0.75);
    }
}
