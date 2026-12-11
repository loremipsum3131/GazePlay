package net.gazeplay.gaze.tobii;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TobiiBackendTest {

    @Test
    void jniIsTheDefault() {
        assertThat(TobiiBackend.parse(null)).isEqualTo(TobiiBackend.JNI);
        assertThat(TobiiBackend.parse(" ")).isEqualTo(TobiiBackend.JNI);
        assertThat(TobiiBackend.parse("jni")).isEqualTo(TobiiBackend.JNI);
    }

    @Test
    void ffmIsChosenExplicitly() {
        assertThat(TobiiBackend.parse("ffm")).isEqualTo(TobiiBackend.FFM);
        assertThat(TobiiBackend.parse(" FFM ")).isEqualTo(TobiiBackend.FFM);
    }

    @Test
    void unknownValueKeepsTheDefault() {
        assertThat(TobiiBackend.parse("jna")).isEqualTo(TobiiBackend.JNI);
    }
}
