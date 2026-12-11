package net.gazeplay.core.stats;

import java.io.IOException;

/** A statistics file that is not valid JSON, too large, or not in the expected format. */
public final class MalformedJsonException extends IOException {

    private static final long serialVersionUID = 1L;

    public MalformedJsonException(String message) {
        super(message);
    }
}
