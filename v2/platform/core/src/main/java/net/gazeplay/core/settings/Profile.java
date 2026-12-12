package net.gazeplay.core.settings;

import java.nio.file.Path;
import java.util.Objects;

/**
 * A v1 user profile: the default profile ({@code ~/GazePlay/GazePlay.properties}) or a named profile
 * ({@code ~/GazePlay/profiles/<name>/GazePlay.properties}). Obtained from {@link Profiles}, which validates the
 * name: every path built from it stays in {@code ~/GazePlay/profiles}. As in v1, that folder or the profile
 * folder may be a symbolic link (to another disk...), followed: the profile's settings and statistics are confined
 * to {@link #directory()}, links resolved.
 *
 * @param name           profile name, or null for the default profile
 * @param gazePlayFolder {@code ~/GazePlay}, absolute and normalized
 * @param directory      the profile's folder (path as seen from {@code ~/GazePlay}, links not resolved):
 *                       {@code gazePlayFolder} itself for the default profile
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
