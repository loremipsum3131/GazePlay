package net.gazeplay.core.settings;

import net.gazeplay.core.files.ConfinedPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The v1 user profiles, where v1 keeps them ({@code GazePlayDirectories}): the default profile in
 * {@code ~/GazePlay/GazePlay.properties}, the others in {@code ~/GazePlay/profiles/<name>/}, each with its own
 * {@code GazePlay.properties} and picture ({@code USER_PICTURE}).
 * <p>
 * A profile name becomes a folder name: it is used only once validated ({@link #isValidName}), and every
 * path built from it stays inside {@code ~/GazePlay}.
 */
public final class Profiles {

    /** Configuration file of a profile (v1 {@code ConfigurationSource}). */
    public static final String SETTINGS_FILE = "GazePlay.properties";

    private static final Logger log = LoggerFactory.getLogger(Profiles.class);
    /**
     * A simple name: letters, decimal digits, space and {@code _'().-}, starting with a letter, a digit or
     * {@code _} (same rule as the GazePlay 1.x bridge, {@code LegacyLaunch.isValidUser}). Decimal digits only:
     * superscript digits would let through {@code COM¹} or {@code LPT²}, which Windows reserves too.
     */
    private static final Pattern NAME = Pattern.compile("[\\p{L}\\p{Nd}_][\\p{L}\\p{Nd} _'().-]{0,63}");
    /** Names Windows reserves for devices, whatever the extension. */
    private static final Set<String> WINDOWS_DEVICES = Set.of("CON", "PRN", "AUX", "NUL",
        "COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9",
        "LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6", "LPT7", "LPT8", "LPT9");
    /** Picture formats JavaFX decodes. */
    private static final Pattern PICTURE = Pattern.compile("(?i).+\\.(png|jpe?g|gif|bmp)");

    private Profiles() {
    }

    /** {@code ~/GazePlay}, absolute and normalized. */
    public static Path gazePlayFolder(Path home) {
        return home.resolve("GazePlay").toAbsolutePath().normalize();
    }

    /** {@code ~/GazePlay/profiles}. */
    public static Path profilesFolder(Path home) {
        return gazePlayFolder(home).resolve("profiles");
    }

    /** The default profile: {@code ~/GazePlay/GazePlay.properties}. */
    public static Profile defaultProfile(Path home) {
        Path folder = gazePlayFolder(home);
        return new Profile(null, folder, folder);
    }

    /**
     * Whether {@code name} can be a profile folder: a simple name (see {@link #NAME}), never {@code ..}, no
     * trailing dot or space (Windows drops them) and no Windows device name.
     */
    public static boolean isValidName(String name) {
        if (name == null || !NAME.matcher(name).matches() || name.contains("..")
            || name.endsWith(".") || name.endsWith(" ")) {
            return false;
        }
        int dot = name.indexOf('.');
        String base = (dot < 0 ? name : name.substring(0, dot)).trim().toUpperCase(Locale.ROOT);
        return !WINDOWS_DEVICES.contains(base);
    }

    /**
     * The profile named {@code name}, whether its folder exists or not (v1 creates it on first use), or empty
     * when its folder (or {@code profiles/}) is a link, which could lead out of {@code ~/GazePlay}, or
     * when the name is not valid.
     */
    public static Optional<Profile> named(Path home, String name) {
        if (!isValidName(name)) {
            return Optional.empty();
        }
        Path profiles = profilesFolder(home);
        Path directory;
        try {
            directory = profiles.resolve(name).normalize();
        } catch (InvalidPathException e) {
            return Optional.empty();
        }
        if (!profiles.equals(directory.getParent())) {
            return Optional.empty();
        }
        // profiles/ or profiles/<name> as a link would lead the settings and statistics out of ~/GazePlay.
        try {
            ConfinedPaths.requireNoLinkBelow(gazePlayFolder(home), directory);
        } catch (IOException e) {
            log.warn("Profile {} ignored: {}", name, e.getMessage());
            return Optional.empty();
        }
        return Optional.of(new Profile(name, gazePlayFolder(home), directory));
    }

    /**
     * The named profiles of {@code ~/GazePlay/profiles}, sorted by name as in v1 ({@code findAllUsersProfiles}):
     * its visible folders. Folders whose name is not valid and symbolic links (which could lead outside
     * {@code ~/GazePlay}) are skipped with a warning.
     */
    public static List<Profile> list(Path home) {
        Path profiles = profilesFolder(home);
        if (!Files.isDirectory(profiles, LinkOption.NOFOLLOW_LINKS)) {
            return List.of();
        }
        List<Profile> found = new ArrayList<>();
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(profiles)) {
            for (Path entry : entries) {
                String name = entry.getFileName().toString();
                if (name.startsWith(".") || !Files.isDirectory(entry, LinkOption.NOFOLLOW_LINKS) || isHidden(entry)) {
                    if (Files.isSymbolicLink(entry)) {
                        log.warn("Profile {} ignored: symbolic link", entry);
                    }
                    continue;
                }
                Optional<Profile> profile = named(home, name);
                if (profile.isEmpty()) {
                    log.warn("Profile {} ignored: not a simple name", entry);
                    continue;
                }
                found.add(profile.get());
            }
        } catch (IOException | RuntimeException e) {
            log.warn("Cannot list the profiles of {}", profiles, e);
            return List.of();
        }
        found.sort(Comparator.comparing(Profile::name));
        return List.copyOf(found);
    }

    private static boolean isHidden(Path entry) {
        try {
            return Files.isHidden(entry);
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * The picture of a profile ({@code USER_PICTURE}, an absolute path written by v1, which copies the picture
     * into the profile's folder). A picture outside {@code ~/GazePlay} is not read; when the recorded path no
     * longer exists (home folder moved), the file of the same name in the profile's folder is used.
     */
    public static Optional<Path> picture(Profile profile, String userPicture) {
        if (userPicture == null || userPicture.isBlank()) {
            return Optional.empty();
        }
        List<Path> candidates = new ArrayList<>();
        try {
            Path recorded = Path.of(userPicture.trim());
            candidates.add(recorded);
            if (recorded.getFileName() != null) {
                candidates.add(profile.directory().resolve(recorded.getFileName().toString()));
            }
        } catch (InvalidPathException e) {
            log.warn("Invalid USER_PICTURE {} of profile {}", userPicture, profile.name());
            return Optional.empty();
        }
        for (Path candidate : candidates) {
            if (candidate.isAbsolute() && PICTURE.matcher(candidate.getFileName().toString()).matches()
                && Files.isRegularFile(candidate) && isInside(profile.gazePlayFolder(), candidate)) {
                return Optional.of(candidate);
            }
        }
        log.info("No usable picture for profile {} ({})", profile.name(), userPicture);
        return Optional.empty();
    }

    /** Whether {@code file}, links resolved, lies inside {@code folder}, links resolved. */
    static boolean isInside(Path folder, Path file) {
        try {
            return file.toRealPath().startsWith(folder.toRealPath());
        } catch (IOException e) {
            return false;
        }
    }
}
