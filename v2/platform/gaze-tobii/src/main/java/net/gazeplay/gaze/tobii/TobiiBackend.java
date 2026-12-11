package net.gazeplay.gaze.tobii;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Locale;

/**
 * Binding used to talk to Tobii Stream Engine (ADR-0003). {@link #JNI} stays the default until the
 * {@link #FFM} backend is validated on real hardware (GAZE-COMPAT §4 and §4 ter).
 */
public enum TobiiBackend {

    /** The v1 JNI library {@code TobiiStreamEngineForJava} ({@link TobiiJniGazeSource}). Default. */
    JNI,

    /** Stream Engine called directly through the Foreign Function and Memory API ({@link TobiiFfmGazeSource}). */
    FFM;

    /** System property selecting the backend ({@code jni} or {@code ffm}); set by {@code --tobii-backend}. */
    public static final String PROPERTY = "gazeplay.tobii.backend";

    private static final Logger log = LoggerFactory.getLogger(TobiiBackend.class);

    /** Parses {@code jni} or {@code ffm} (any case); a missing or unknown value gives {@link #JNI}. */
    public static TobiiBackend parse(String value) {
        if (value == null || value.isBlank()) {
            return JNI;
        }
        return switch (value.trim().toLowerCase(Locale.ROOT)) {
            case "jni" -> JNI;
            case "ffm" -> FFM;
            default -> {
                log.warn("Unknown Tobii backend {}: using the default (jni)", value);
                yield JNI;
            }
        };
    }

    /** Backend chosen with the {@value #PROPERTY} system property, {@link #JNI} by default. */
    public static TobiiBackend fromSystemProperty() {
        return parse(System.getProperty(PROPERTY));
    }
}
