package net.gazeplay.legacy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** The 1.x variant dialog starts the game in a new process and ends: the game lasts as long as that process. */
@EnabledOnOs({OS.LINUX, OS.MAC})
class LegacyProcessTreeTest {

    @Test
    void waitsForTheProcessesStartedByTheFirstOne() throws Exception {
        long start = System.nanoTime();
        // The first process starts a 1.5 s "game" and ends after 0.5 s, like the 1.x launcher.
        Process launcher = new ProcessBuilder("sh", "-c", "sleep 1.5 & sleep 0.5; exit 0").start();
        try (LegacyProcessTree tree = new LegacyProcessTree(launcher)) {
            int code = tree.ended().get(10, TimeUnit.SECONDS);

            assertThat(code).isZero();
            assertThat(Duration.ofNanos(System.nanoTime() - start)).isGreaterThan(Duration.ofMillis(1400));
        }
    }

    @Test
    void destroyStopsTheWholeTree() throws IOException, Exception {
        Process launcher = new ProcessBuilder("sh", "-c", "sleep 30 & sleep 0.3; wait").start();
        try (LegacyProcessTree tree = new LegacyProcessTree(launcher)) {
            TimeUnit.MILLISECONDS.sleep(600);
            tree.destroy();

            tree.ended().get(10, TimeUnit.SECONDS);
            assertThat(launcher.toHandle().descendants().filter(ProcessHandle::isAlive)).isEmpty();
        }
    }
}
