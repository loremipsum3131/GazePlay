package net.gazeplay.core.gaze;

import net.gazeplay.gaze.ScreenGeometry;
import net.gazeplay.gaze.tobii.TobiiBackend;
import net.gazeplay.gaze.tobii.TobiiFfmGazeSource;
import net.gazeplay.gaze.tobii.TobiiJniGazeSource;
import org.junit.jupiter.api.Test;

import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

/** Creating a source loads nothing: the natives are loaded by the source's own thread once started. */
class GazeSourcesTest {

    private final Supplier<ScreenGeometry> screen = GazeSourcesTest::screen;

    private static ScreenGeometry screen() {
        return new ScreenGeometry(0, 0, 1920, 1080);
    }

    @Test
    void tobiiUsesTheJniBackendByDefault() {
        assertThat(System.getProperty(GazeSources.TOBII_BACKEND_PROPERTY)).isNull();

        assertThat(GazeSources.forSetting("tobii", screen)).get().isInstanceOf(TobiiJniGazeSource.class);
        assertThat(GazeSources.forSetting("tobii", TobiiBackend.JNI, screen)).get().isInstanceOf(TobiiJniGazeSource.class);
    }

    @Test
    void tobiiUsesTheFfmBackendOnlyWhenAsked() {
        assertThat(GazeSources.forSetting(" Tobii ", TobiiBackend.FFM, screen)).get()
            .isInstanceOf(TobiiFfmGazeSource.class)
            .satisfies(source -> assertThat(source.id()).isEqualTo("tobii"));
    }

    @Test
    void theBackendDoesNotChangeTheOtherTrackers() {
        assertThat(GazeSources.forSetting("mouse_control", TobiiBackend.FFM, screen)).isEmpty();
        assertThat(GazeSources.forSetting("eyetribe", TobiiBackend.FFM, screen)).isEmpty();
        assertThat(GazeSources.isAvailable("tobii")).isTrue();
    }
}
