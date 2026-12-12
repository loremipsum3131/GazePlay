package net.gazeplay.app;

import java.io.IOException;
import java.net.URI;

/**
 * Opens a video of "Let's sing" (ADR-0017) in the default web browser. The address is always one GazePlay
 * built from a checked YouTube identifier ({@link net.gazeplay.core.sing.YouTubeLinks#playUrl}). Called on a
 * background thread, never on the JavaFX thread. Tests give their own: never a real browser.
 */
@FunctionalInterface
interface VideoBrowser {

    /** Opens {@code uri}; throws when no browser can be started. */
    void open(URI uri) throws IOException;

    /** Without a browser (until the application gives its own): every video fails to open, with a notice. */
    VideoBrowser NONE = uri -> {
        throw new IOException("No web browser");
    };

    /**
     * The default browser through JavaFX's {@link javafx.application.HostServices} (the operating system's way:
     * {@code rundll32 url.dll} on Windows, {@code open} on macOS, the desktop's browser on Linux).
     */
    static VideoBrowser of(javafx.application.HostServices services) {
        return uri -> {
            if (!"https".equals(uri.getScheme())) {
                throw new IOException("Not an HTTPS address: " + uri);
            }
            services.showDocument(uri.toString());
        };
    }
}
