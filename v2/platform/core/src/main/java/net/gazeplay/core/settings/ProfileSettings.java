package net.gazeplay.core.settings;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;

/**
 * The settings of one profile: read from its v1 {@code GazePlay.properties}, changed by the settings screen,
 * written back with {@link SettingsWriter}.
 * <p>
 * A named profile that does not exist yet ({@code --user} with a new name) is created as v1 creates it: its
 * {@code USER_NAME} and its own files folder ({@code FILE_DIR = profiles/<name>/files}), written with the
 * first change only (nothing is written by merely starting with a profile).
 * <p>
 * {@link #apply} runs on the JavaFX thread, {@link #save} on a background thread.
 */
public final class ProfileSettings {

    private final Profile profile;
    private final Locale systemLocale;
    private final Properties properties;
    /** Keys v1 writes when it creates a named profile, written with the first change. */
    private final Map<String, String> creationKeys;
    private AppSettings settings;

    private ProfileSettings(Profile profile, Locale systemLocale, Properties properties,
                            Map<String, String> creationKeys) {
        this.profile = profile;
        this.systemLocale = systemLocale;
        this.properties = properties;
        this.creationKeys = Map.copyOf(creationKeys);
        this.settings = toSettings();
    }

    /** Reads the settings of {@code profile}; a missing or unreadable file gives the v1 defaults. I/O. */
    public static ProfileSettings load(Profile profile, Locale systemLocale) {
        Objects.requireNonNull(profile, "profile");
        Objects.requireNonNull(systemLocale, "systemLocale");
        Properties properties = LegacySettingsReader.load(profile.settingsFile());
        Map<String, String> creation = new LinkedHashMap<>();
        if (!profile.isDefault() && !Files.exists(profile.settingsFile())) {
            creation.put(SettingKeys.USER_NAME, profile.name());
            creation.put(SettingKeys.FILE_DIR, profile.directory().resolve("files").toString());
            creation.forEach(properties::setProperty);
        }
        return new ProfileSettings(profile, systemLocale, properties, creation);
    }

    public Profile profile() {
        return profile;
    }

    /** The current settings, with the changes applied so far. */
    public synchronized AppSettings settings() {
        return settings;
    }

    /** Raw value of a key, or null. */
    public synchronized String value(String key) {
        return properties.getProperty(key);
    }

    /** The profile's picture ({@code USER_PICTURE}), when it can be shown (see {@link Profiles#picture}). I/O. */
    public Optional<Path> picture() {
        return Profiles.picture(profile, value(SettingKeys.USER_PICTURE));
    }

    /**
     * Applies changed v1 keys in memory (the next game launched uses them) and returns the new settings.
     * Call {@link #save} with the same changes to write them.
     */
    public synchronized AppSettings apply(Map<String, String> changes) {
        changes.forEach(properties::setProperty);
        settings = toSettings();
        return settings;
    }

    /**
     * Writes changed keys into the profile's file (see {@link SettingsWriter}). Background thread.
     *
     * @return whether the file was written
     */
    public boolean save(Map<String, String> changes) throws IOException {
        Map<String, String> written = new LinkedHashMap<>();
        if (!Files.exists(profile.settingsFile())) {
            written.putAll(creationKeys);
        }
        written.putAll(changes);
        // Confined to the profile folder, links resolved: a profile reached through a link (v1) is written there.
        return SettingsWriter.write(profile.directory(), profile.settingsFile(), written);
    }

    private AppSettings toSettings() {
        // v1 default for every profile: ~/GazePlay/files (FILE_DIR is set when v1 creates a named profile).
        return LegacySettingsReader.fromProperties(properties, systemLocale,
            profile.gazePlayFolder().resolve("files"));
    }
}
