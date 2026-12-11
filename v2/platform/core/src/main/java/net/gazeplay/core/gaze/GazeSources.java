package net.gazeplay.core.gaze;

import net.gazeplay.gaze.GazeSource;
import net.gazeplay.gaze.ScreenGeometry;
import net.gazeplay.gaze.mouse.MouseGazeSource;
import net.gazeplay.gaze.tobii.TobiiBackend;
import net.gazeplay.gaze.tobii.TobiiFfmGazeSource;
import net.gazeplay.gaze.tobii.TobiiJniGazeSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Locale;
import java.util.Optional;
import java.util.function.Supplier;

/** Eye-tracker source for the {@code EYE_TRACKER} setting. The mouse is always available on top of it. */
public final class GazeSources {

    /**
     * System property choosing the Tobii backend: {@code jni} (default, v1 library) or {@code ffm} (Stream Engine
     * called directly, experimental until validated on hardware). Set by {@code --tobii-backend}.
     */
    public static final String TOBII_BACKEND_PROPERTY = TobiiBackend.PROPERTY;

    private static final Logger log = LoggerFactory.getLogger(GazeSources.class);

    private GazeSources() {
    }

    /** Whether this version can use the tracker configured as {@code eyeTracker} (the mouse always works). */
    public static boolean isAvailable(String eyeTracker) {
        String value = eyeTracker.trim().toLowerCase(Locale.ROOT);
        return value.equals(MouseGazeSource.ID) || value.equals(TobiiJniGazeSource.ID);
    }

    /**
     * Returns the tracker source for {@code eyeTracker}, or empty for mouse-only mode. Never fails: an
     * unknown or not-yet-ported tracker falls back to the mouse with a warning. The Tobii backend is read from
     * {@value #TOBII_BACKEND_PROPERTY} (JNI by default).
     */
    public static Optional<GazeSource> forSetting(String eyeTracker, Supplier<ScreenGeometry> screen) {
        return forSetting(eyeTracker, TobiiBackend.fromSystemProperty(), screen);
    }

    /** As {@link #forSetting(String, Supplier)}, with the Tobii backend given explicitly. */
    static Optional<GazeSource> forSetting(String eyeTracker, TobiiBackend tobiiBackend, Supplier<ScreenGeometry> screen) {
        String value = eyeTracker.trim().toLowerCase(Locale.ROOT);
        if (value.equals(MouseGazeSource.ID)) {
            return Optional.empty();
        }
        if (value.equals(TobiiJniGazeSource.ID)) {
            if (tobiiBackend == TobiiBackend.FFM) {
                log.info("Tobii backend: FFM (Stream Engine called directly; not yet validated on hardware)");
                return Optional.of(new TobiiFfmGazeSource(screen));
            }
            return Optional.of(new TobiiJniGazeSource(screen));
        }
        // EyeTribe is still supported by v1; its v2 source is pending a product decision (ROADMAP).
        log.warn("Eye tracker {} is not available in this version; using the mouse", eyeTracker);
        return Optional.empty();
    }
}
