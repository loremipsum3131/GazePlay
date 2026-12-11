package net.gazeplay.gaze.tobii;

/**
 * Bridge backed by the v1 JNI library {@code com.github.GazePlay:TobiiStreamEngineForJava:5.0}.
 * <p>
 * Behaviour of that library, observed on 2026-12-11 (docs/refonte/GAZE-COMPAT.md):
 * on first call it copies its natives into {@code ~/.tobiiStreamEngineForJava} (or
 * {@code %LocalAppData%\.tobiiStreamEngineForJava}) and loads them; when no tracker is connected the
 * initialisation fails silently and every call returns {@code {0.5, 0.5}}. That failure can only be
 * detected by the frozen-position check of {@link TobiiJniGazeSource}.
 */
public final class LegacyJniTobiiBridge implements TobiiBridge {

    @Override
    public float[] gazePosition() {
        return tobii.Tobii.gazePosition();
    }
}
