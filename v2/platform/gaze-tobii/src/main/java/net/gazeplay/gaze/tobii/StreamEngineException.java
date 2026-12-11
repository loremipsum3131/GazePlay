package net.gazeplay.gaze.tobii;

import java.io.Serial;

/** A Stream Engine call failed, or the library could not be loaded. */
final class StreamEngineException extends Exception {

    @Serial
    private static final long serialVersionUID = 1L;

    /** Stream Engine error code, or {@code -1} when the failure is not a Stream Engine error. */
    private final int errorCode;

    StreamEngineException(String message, int errorCode) {
        super(message);
        this.errorCode = errorCode;
    }

    StreamEngineException(String message, Throwable cause) {
        super(message, cause);
        this.errorCode = -1;
    }

    int errorCode() {
        return errorCode;
    }
}
