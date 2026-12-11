package net.gazeplay.app;

import net.gazeplay.core.settings.AppSettings;
import net.gazeplay.core.settings.ProfileSettings;
import net.gazeplay.core.settings.SettingKeys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;

/**
 * Settings of the profile in use: applied at once in memory (the next game launched uses them), written to the
 * profile's file on a background thread (never on the JavaFX thread).
 */
final class SettingsService implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(SettingsService.class);

    private final ProfileSettings profile;
    /** Dropped once the setting is changed on the screen. */
    private AppSettings.GazeCursor gazeCursorOverride;
    private final String runningTracker;
    /** Not a daemon: a write in progress completes when the application closes. */
    private final ExecutorService writer = Executors.newSingleThreadExecutor(task -> new Thread(task, "gazeplay-settings-writer"));

    /**
     * @param gazeCursorOverride {@code --gaze-cursor}, or null: kept until the setting is changed on the screen
     * @param runningTracker     {@code EYE_TRACKER} in use since start-up (or {@code --tracker})
     */
    SettingsService(ProfileSettings profile, AppSettings.GazeCursor gazeCursorOverride, String runningTracker) {
        this.profile = profile;
        this.gazeCursorOverride = gazeCursorOverride;
        this.runningTracker = runningTracker;
    }

    ProfileSettings profile() {
        return profile;
    }

    /** The settings in use: those of the profile, with the command-line override. */
    AppSettings settings() {
        return withOverride(profile.settings());
    }

    /** The tracker in use: changing it needs a restart. */
    String runningTracker() {
        return runningTracker;
    }

    /**
     * Applies {@code changes} (v1 keys) and writes them in the background. JavaFX thread.
     *
     * @param onWriteError called on the writing thread when the file cannot be written
     * @return the new settings
     */
    AppSettings apply(Map<String, String> changes, Consumer<IOException> onWriteError) {
        if (changes.containsKey(SettingKeys.GAZE_DRIVEN_CURSOR)) {
            gazeCursorOverride = null;
        }
        AppSettings applied = withOverride(profile.apply(changes));
        Map<String, String> copy = Map.copyOf(changes);
        try {
            writer.execute(() -> {
                try {
                    profile.save(copy);
                } catch (IOException e) {
                    log.error("Cannot write the settings of {}", profile.profile().settingsFile(), e);
                    onWriteError.accept(e);
                }
            });
        } catch (RejectedExecutionException e) {
            log.error("Settings not written: the application is closing", e);
        }
        return applied;
    }

    private AppSettings withOverride(AppSettings settings) {
        return gazeCursorOverride == null ? settings : settings.withGazeCursor(gazeCursorOverride);
    }

    /** Lets a write in progress complete, accepts no other. */
    @Override
    public void close() {
        writer.shutdown();
    }
}
