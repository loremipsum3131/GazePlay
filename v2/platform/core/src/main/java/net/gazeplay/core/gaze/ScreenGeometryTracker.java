package net.gazeplay.core.gaze;

import javafx.geometry.Rectangle2D;
import javafx.stage.Screen;
import javafx.stage.Window;
import net.gazeplay.gaze.ScreenGeometry;

import java.util.List;
import java.util.function.Supplier;

/**
 * Geometry of the screen showing the GazePlay window, for converting eye-tracker ratios (GAZE-COMPAT
 * invariant 1). Recomputed on the JavaFX thread when the window moves or resizes, and published in a
 * volatile field because the tracker reads it from its own thread at 100 Hz.
 * Uses {@link Screen#getBounds()} (not the visual bounds) and the window corner + 1 px, like v1.
 */
public final class ScreenGeometryTracker implements Supplier<ScreenGeometry> {

    private volatile ScreenGeometry current = toGeometry(Screen.getPrimary().getBounds());

    /** Follows {@code window}; call on the JavaFX thread. */
    public void track(Window window) {
        window.xProperty().addListener((observable, oldValue, newValue) -> update(window));
        window.yProperty().addListener((observable, oldValue, newValue) -> update(window));
        window.widthProperty().addListener((observable, oldValue, newValue) -> update(window));
        window.heightProperty().addListener((observable, oldValue, newValue) -> update(window));
        // Resolution or screen layout changes without the window moving.
        Screen.getScreens().addListener((javafx.collections.ListChangeListener<Screen>) change -> update(window));
        update(window);
    }

    private void update(Window window) {
        List<Screen> screens = Screen.getScreensForRectangle(window.getX() + 1, window.getY() + 1, 1, 1);
        Screen screen = screens.isEmpty() ? Screen.getPrimary() : screens.get(0);
        current = toGeometry(screen.getBounds());
    }

    private static ScreenGeometry toGeometry(Rectangle2D bounds) {
        return new ScreenGeometry(bounds.getMinX(), bounds.getMinY(), bounds.getWidth(), bounds.getHeight());
    }

    @Override
    public ScreenGeometry get() {
        return current;
    }
}
