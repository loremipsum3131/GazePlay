package net.gazeplay.app;

import java.io.IOException;
import java.net.URI;

/**
 * Opens a video of "Let's sing" (ADR-0017) in the default web browser: always the player page GazePlay serves
 * on the loopback interface ({@link net.gazeplay.core.sing.LocalPlayerServer}), never an address typed by the
 * user. Called on the JavaFX thread: under GTK, {@code HostServices.showDocument} calls the toolkit directly,
 * which must stay on that thread. Tests give their own: never a real browser.
 */
@FunctionalInterface
interface VideoBrowser {

    /** Asks the system to open {@code uri}; throws when it cannot be asked. */
    void open(URI uri) throws IOException;

    /** Without a browser (until the application gives its own): every video fails to open, with a notice. */
    VideoBrowser NONE = uri -> {
        throw new IOException("No web browser");
    };

    /**
     * The default browser through JavaFX's {@link javafx.application.HostServices} (the operating system's way:
     * {@code rundll32 url.dll} on Windows, {@code open} on macOS, the desktop's browser on Linux). The system
     * gives no answer: the opening is requested, never confirmed.
     */
    static VideoBrowser of(javafx.application.HostServices services) {
        return uri -> {
            if (!isPlayerPage(uri)) {
                throw new IOException("Not the local player page");
            }
            services.showDocument(uri.toString());
        };
    }

    /** {@code http://127.0.0.1:<port>/<token>/<id>}: the only address opened. */
    static boolean isPlayerPage(URI uri) {
        return "http".equals(uri.getScheme()) && "127.0.0.1".equals(uri.getHost()) && uri.getPort() > 0
            && uri.getRawUserInfo() == null && uri.getRawQuery() == null && uri.getRawFragment() == null
            && uri.getRawPath() != null && uri.getRawPath().matches("/[A-Za-z0-9_-]{16,}/[A-Za-z0-9_-]{11}");
    }
}
