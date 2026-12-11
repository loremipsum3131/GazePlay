package net.gazeplay.games.colorblend.logic;

import java.util.Optional;

/**
 * The rules of v1 {@code ColorBlend}: the first colour chosen fills the circle; each next colour is blended with
 * the circle's colour (average of the components); the glass empties the circle, and the next colour fills it
 * again. There is no goal and no end.
 */
public final class ColorMixer {

    /** What a choice did. */
    public enum Outcome {
        /** The circle was empty: it takes the chosen colour. */
        FILLED,
        /** The chosen colour was blended into the circle's colour (v1 then outlines the chosen colour in white). */
        BLENDED
    }

    private Rgb current;

    /** Chooses {@code color}; {@link #current()} then gives the circle's colour. */
    public Outcome choose(Rgb color) {
        if (current == null) {
            current = color;
            return Outcome.FILLED;
        }
        current = current.blend(color);
        return Outcome.BLENDED;
    }

    /** v1 {@code handleReset}: the circle is emptied. */
    public void reset() {
        current = null;
    }

    /** Colour of the circle; empty before the first choice and after a reset. */
    public Optional<Rgb> current() {
        return Optional.ofNullable(current);
    }
}
