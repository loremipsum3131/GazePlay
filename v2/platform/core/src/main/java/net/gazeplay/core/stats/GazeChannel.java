package net.gazeplay.core.stats;

import java.util.Locale;
import java.util.Optional;

/** Where a recorded position comes from: the eye tracker or the pointer (mouse, or a program driving it). */
public enum GazeChannel {
    GAZE,
    MOUSE;

    /** Name in the statistics files: {@code gaze} or {@code mouse}, as the v1 {@code event} field. */
    public String jsonName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Channel named {@code name} in a statistics file, if known. */
    public static Optional<GazeChannel> fromJson(String name) {
        for (GazeChannel channel : values()) {
            if (channel.jsonName().equals(name)) {
                return Optional.of(channel);
            }
        }
        return Optional.empty();
    }
}
