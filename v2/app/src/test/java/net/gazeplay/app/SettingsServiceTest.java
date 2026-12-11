package net.gazeplay.app;

import net.gazeplay.core.settings.AppSettings;
import net.gazeplay.core.settings.ProfileSettings;
import net.gazeplay.core.settings.Profiles;
import net.gazeplay.core.settings.SettingKeys;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** The settings of the profile in use: applied in memory at once, written in the background. */
class SettingsServiceTest {

    private static final String QUIT_KEY = "QUIT_KEY";

    @TempDir
    Path home;

    private ProfileSettings profile() {
        return ProfileSettings.load(Profiles.defaultProfile(home), Locale.FRENCH);
    }

    private Path settingsFile() {
        return Profiles.defaultProfile(home).settingsFile();
    }

    @Test
    void theCommandLineOverrideHoldsUntilTheSettingIsChangedOnTheScreen() {
        SettingsService service = new SettingsService(profile(), AppSettings.GazeCursor.KEYBOARD, "mouse");
        try {
            assertThat(service.settings().gazeCursor()).isEqualTo(AppSettings.GazeCursor.KEYBOARD);

            AppSettings other = service.apply(Map.of(QUIT_KEY, "W"), error -> { });
            assertThat(other.gazeCursor()).as("another setting keeps the override")
                .isEqualTo(AppSettings.GazeCursor.KEYBOARD);

            AppSettings changed = service.apply(Map.of(SettingKeys.GAZE_DRIVEN_CURSOR, "false"), error -> { });
            assertThat(changed.gazeCursor()).as("chosen on the screen").isEqualTo(AppSettings.GazeCursor.OFF);
            assertThat(service.settings().gazeCursor()).isEqualTo(AppSettings.GazeCursor.OFF);
            assertThat(service.runningTracker()).isEqualTo("mouse");
        } finally {
            service.close();
        }
    }

    @Test
    void changesAreWrittenToTheProfileInTheBackground() throws Exception {
        SettingsService service = new SettingsService(profile(), null, "mouse");

        AppSettings applied = service.apply(Map.of(QUIT_KEY, "W"), error -> { });
        service.close();

        assertThat(applied.quitKey()).isEqualTo("W");
        waitUntil(() -> Files.isRegularFile(settingsFile()) && read(settingsFile()).contains("QUIT_KEY=W"));
        assertThat(read(settingsFile())).contains("QUIT_KEY=W");
    }

    @Test
    void nothingIsWrittenAfterClose() throws Exception {
        SettingsService service = new SettingsService(profile(), null, "mouse");
        service.close();

        AppSettings applied = service.apply(Map.of(QUIT_KEY, "W"), error -> { });

        assertThat(applied.quitKey()).as("still applied in memory").isEqualTo("W");
        Thread.sleep(200);
        assertThat(settingsFile()).doesNotExist();
    }

    @Test
    void aWriteErrorIsReportedOnTheWritingThread() throws Exception {
        // A folder where the file should be: it cannot be replaced.
        Files.createDirectories(settingsFile());
        SettingsService service = new SettingsService(profile(), null, "mouse");
        CompletableFuture<String> reportedOn = new CompletableFuture<>();
        try {
            service.apply(Map.of(QUIT_KEY, "W"), error -> reportedOn.complete(Thread.currentThread().getName()));

            assertThat(reportedOn.get(10, TimeUnit.SECONDS)).isEqualTo("gazeplay-settings-writer");
        } finally {
            service.close();
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file, java.nio.charset.StandardCharsets.ISO_8859_1);
        } catch (java.io.IOException e) {
            return "";
        }
    }

    private static void waitUntil(java.util.function.BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (!condition.getAsBoolean() && System.nanoTime() < deadline) {
            Thread.sleep(20);
        }
    }
}
