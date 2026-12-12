package net.gazeplay.sdk.mascot;

import javafx.scene.paint.Color;

import java.util.Objects;

/**
 * The semantic colours of BlooBloop, one per {@link PaintRole}. Only {@link #body()} is meant to be chosen by the
 * user; the eyes, pupils, mouth and tongue keep their own colours so that every expression stays readable.
 * {@link #outline()} is the dark outline of the kit: {@link MascotView} replaces it by a light one when the body is
 * too dark for it ({@link MascotContrast#outline}).
 */
public record MascotPalette(Color body, Color outline, Color eyeWhite, Color pupil, Color mouth, Color tongue,
                            Color highlight) {

    /** Dark outline of the kit ({@code #302018}). */
    public static final Color DARK_OUTLINE = Color.web("#302018");
    /** Light outline used on dark bodies. */
    public static final Color LIGHT_OUTLINE = Color.web("#FFF8EC");

    /** The palette of the kit ({@code manifest.json}, {@code defaultPalette}): Mango body. */
    public static final MascotPalette DEFAULT = new MascotPalette(Color.web("#FFB800"), DARK_OUTLINE,
        Color.WHITE, DARK_OUTLINE, DARK_OUTLINE, Color.web("#F46A79"), Color.WHITE);

    public MascotPalette {
        Objects.requireNonNull(body, "body");
        Objects.requireNonNull(outline, "outline");
        Objects.requireNonNull(eyeWhite, "eyeWhite");
        Objects.requireNonNull(pupil, "pupil");
        Objects.requireNonNull(mouth, "mouth");
        Objects.requireNonNull(tongue, "tongue");
        Objects.requireNonNull(highlight, "highlight");
    }

    /** The colour of {@code role}. */
    public Color color(PaintRole role) {
        return switch (role) {
            case BODY -> body;
            case OUTLINE -> outline;
            case EYE_WHITE -> eyeWhite;
            case PUPIL -> pupil;
            case MOUTH -> mouth;
            case TONGUE -> tongue;
            case HIGHLIGHT -> highlight;
        };
    }

    /** The same palette with another body colour (opaque: a transparent body would hide nothing behind it). */
    public MascotPalette withBody(Color newBody) {
        Objects.requireNonNull(newBody, "newBody");
        Color opaque = Color.color(newBody.getRed(), newBody.getGreen(), newBody.getBlue());
        return new MascotPalette(opaque, outline, eyeWhite, pupil, mouth, tongue, highlight);
    }

    /** {@code #RRGGBB} of the body, upper case. */
    public String bodyHex() {
        return hex(body);
    }

    /** {@code #RRGGBB} of {@code color}, upper case, alpha ignored. */
    public static String hex(Color color) {
        return String.format(java.util.Locale.ROOT, "#%02X%02X%02X", Math.round(color.getRed() * 255),
            Math.round(color.getGreen() * 255), Math.round(color.getBlue() * 255));
    }
}
