package net.gazeplay.core.stats;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class TraceRecorderTest {

    private static final long START = 5_000_000_000L;
    private static final long MS = 1_000_000L;

    private static int feed(TraceRecorder recorder, GazeChannel channel, double hz, double seconds) {
        int samples = (int) (hz * seconds);
        for (int i = 0; i < samples; i++) {
            recorder.accept(channel, START + Math.round(i * 1e9 / hz), 0.5, 0.5);
        }
        return samples;
    }

    @Test
    void aFastTrackerIsSubSampledTo30Hz() {
        TraceRecorder recorder = new TraceRecorder(START);
        feed(recorder, GazeChannel.GAZE, 100, 10);
        assertThat(recorder.trace().size()).isBetween(299, 301);
    }

    @Test
    void a60HzTrackerGivesOneSampleOutOfTwo() {
        TraceRecorder recorder = new TraceRecorder(START);
        feed(recorder, GazeChannel.GAZE, 60, 10);
        assertThat(recorder.trace().size()).isBetween(299, 301);
    }

    @Test
    void aSlowSourceKeepsEverySample() {
        TraceRecorder recorder = new TraceRecorder(START);
        assertThat(recorder.trace().size()).isZero();
        int fed = feed(recorder, GazeChannel.MOUSE, 20, 5);
        assertThat(recorder.trace().size()).isEqualTo(fed);
    }

    @Test
    void channelsAreSubSampledIndependently() {
        TraceRecorder recorder = new TraceRecorder(START);
        assertThat(recorder.accept(GazeChannel.GAZE, START + 10 * MS, 0.1, 0.1)).isTrue();
        assertThat(recorder.accept(GazeChannel.MOUSE, START + 11 * MS, 0.2, 0.2)).isTrue();
        assertThat(recorder.accept(GazeChannel.GAZE, START + 20 * MS, 0.3, 0.3)).as("same slot").isFalse();
        assertThat(recorder.accept(GazeChannel.GAZE, START + 34 * MS, 0.3, 0.3)).as("next slot").isTrue();
        GazeTrace trace = recorder.trace();
        assertThat(trace.size()).isEqualTo(3);
        assertThat(trace.time(0)).isEqualTo(10);
        assertThat(trace.channel(1)).isEqualTo(GazeChannel.MOUSE);
        assertThat(trace.x(1)).isEqualTo(0.2, org.assertj.core.data.Offset.offset(1e-6));
    }

    @Test
    void positionsOutsideTheAreaOrBeforeTheStartAreIgnored() {
        TraceRecorder recorder = new TraceRecorder(START);
        assertThat(recorder.accept(GazeChannel.GAZE, START - MS, 0.5, 0.5)).isFalse();
        assertThat(recorder.accept(GazeChannel.GAZE, START, -0.01, 0.5)).isFalse();
        assertThat(recorder.accept(GazeChannel.GAZE, START, 0.5, 1.01)).isFalse();
        assertThat(recorder.accept(GazeChannel.GAZE, START, Double.NaN, 0.5)).isFalse();
        assertThat(recorder.accept(GazeChannel.GAZE, START, 1, 0)).isTrue();
        assertThat(recorder.acceptMillis(GazeChannel.MOUSE, -1, 0.5, 0.5)).isFalse();
        assertThat(recorder.acceptMillis(GazeChannel.MOUSE, 1L << 40, 0.5, 0.5)).isFalse();
    }

    @Test
    void aFullTraceDropsFurtherPoints() {
        GazeTrace trace = new GazeTrace(3);
        for (int i = 0; i < 5; i++) {
            trace.add(i, 0.5, 0.5, GazeChannel.GAZE);
        }
        assertThat(trace.size()).isEqualTo(3);
        assertThat(trace.truncated()).isTrue();
    }

    @Test
    void sortingByTimeIsStable() {
        GazeTrace trace = new GazeTrace();
        trace.add(20, 0.2, 0, GazeChannel.GAZE);
        trace.add(10, 0.1, 0, GazeChannel.GAZE);
        trace.add(20, 0.3, 0, GazeChannel.MOUSE);
        trace.add(5, 0.0, 0, GazeChannel.MOUSE);
        trace.sortByTime();
        assertThat(new long[] {trace.time(0), trace.time(1), trace.time(2), trace.time(3)})
            .containsExactly(5, 10, 20, 20);
        assertThat(trace.channel(2)).isEqualTo(GazeChannel.GAZE);
        assertThat(trace.channel(3)).isEqualTo(GazeChannel.MOUSE);
    }

    @Test
    void heatMapPeaksWhereTheGazeStayed() {
        GazeTrace trace = new GazeTrace();
        for (int i = 0; i < 100; i++) {
            trace.add(i, 0.25, 0.75, GazeChannel.GAZE);
        }
        trace.add(200, 0.91, 0.11, GazeChannel.MOUSE);
        HeatMap gaze = HeatMap.of(trace, Set.of(GazeChannel.GAZE), 40, 20, 1.5);
        assertThat(gaze.value(10, 15)).isEqualTo(1f);
        assertThat(gaze.value(36, 2)).isZero();
        assertThat(gaze.value(11, 15)).isBetween(0.5f, 1f);
        HeatMap mouse = HeatMap.of(trace, Set.of(GazeChannel.MOUSE), 40, 20, 0);
        assertThat(mouse.value(36, 2)).isEqualTo(1f);
        assertThat(mouse.value(10, 15)).isZero();
        HeatMap empty = HeatMap.of(new GazeTrace(), Set.of(GazeChannel.GAZE), 10, 10, 2);
        assertThat(empty.value(5, 5)).isZero();
    }
}
