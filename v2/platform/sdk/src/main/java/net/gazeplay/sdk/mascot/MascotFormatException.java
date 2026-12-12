package net.gazeplay.sdk.mascot;

import java.io.Serial;

/**
 * A mascot SVG file that is not well-formed or uses something outside the supported subset (elements {@code svg},
 * {@code g}, {@code path}, {@code ellipse}, {@code circle}; path commands {@code M Q C L Z}; no DTD).
 */
public final class MascotFormatException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    public MascotFormatException(String message) {
        super(message);
    }

    public MascotFormatException(String message, Throwable cause) {
        super(message, cause);
    }
}
