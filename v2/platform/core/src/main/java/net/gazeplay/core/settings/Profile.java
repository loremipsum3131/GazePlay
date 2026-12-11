package net.gazeplay.core.settings;

import java.nio.file.Path;
import java.util.Objects;

/**
 * A v1 user profile: the default profile ({@code ~/GazePlay/GazePlay.properties}) or a named profile
 * ({@code ~/GazePlay/profiles/<name>/GazePlay.properties}). Obtained from {@link Profiles}, which validates the
 * name and keeps every path inside the GazePlay folder.
 *
 * @param name           profile name, or null for the default profile
 * @param gazePlayFolder {@code ~/GazePlay}, absolute and normalized
 * @param directory      the profile's folder: {@code gazePlayFolder} itself for the default profile
 */
public record Profile(String name, Path gazePlayFolder, Path directory) {

    public Profile {
        Objects.requireNonNull(gazePlayFolder, "gazePlayFolder");
        Objects.requireNonNull(directory, "directory");
    }

    /** Whether this is the default profile ({@code ~/GazePlay/GazePlay.properties}). */
    public boolean isDefault() {
        return name == null;
    }

    /** The profile's {@code GazePlay.properties}. */
    public Path settingsFile() {
        return directory.resolve(Profiles.SETTINGS_FILE);
    }
}
