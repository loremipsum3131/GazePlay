package net.gazeplay.core.settings;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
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
 * A profile name becomes a folder name: it is used only once validated ({@link #isValidName}), so that every
 * path built from it stays in {@code ~/GazePlay/profiles}. As in v1, {@code profiles/} and a profile folder may
 * be symbolic links, followed (see {@link #named}).
 */
public final class Profiles {

    /** Configuration file of a profile (v1 {@code ConfigurationSource}). */
    public static final String SETTINGS_FILE = "GazePlay.properties";

    private static final Logger log = LoggerFactory.getLogger(Profiles.class);
    /**
     * A simple name: letters, decimal digits, space and {@code _'().-}, starting with a letter, a digit or
     * {@code _}: a folder name every OS accepts, which GazePlay 1.x accepts as {@code --user} too. Decimal digits only:
     * superscript digits would let through {@code COM¹} or {@code LPT²}, which Windows reserves too.
     */
    private static final Pattern NAME = Pattern.compile("[\\p{L}\\p{Nd}_][\\p{L}\\p{Nd} _'().-]{0,63}");
    /** First character of a {@link #NAME}. */
    private static final Pattern FIRST = Pattern.compile("[\\p{L}\\p{Nd}_]");
    /** Characters of a {@link #NAME}, whatever its length. */
    private static final Pattern CHARACTERS = Pattern.compile("[\\p{L}\\p{Nd} _'().-]+");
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

    /** Why a profile name is refused (see {@link #nameProblem}). */
    public enum NameProblem {
        /** No name. */
        EMPTY,
        /** Starts with something else than a letter, a decimal digit or {@code _} (a dot, a dash, a space...). */
        FIRST_CHARACTER,
        /** Contains something else than letters, decimal digits, space and {@code _'().-} (a path separator...). */
        CHARACTERS,
        /** More than 64 characters. */
        TOO_LONG,
        /** Contains {@code ..}. */
        DOUBLE_DOT,
        /** Ends with a dot or a space, which Windows drops. */
        TRAILING,
        /** A device name Windows reserves ({@code CON}, {@code NUL}, {@code COM1}...). */
        WINDOWS_DEVICE;

        /** Key of the message explaining it: {@code profiles.invalid.<name in lower case>}. */
        public String messageKey() {
            return "profiles.invalid." + name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * Whether {@code name} can be a profile folder: a simple name (see {@link #NAME}), never {@code ..}, no
     * trailing dot or space (Windows drops them) and no Windows device name.
     */
    public static boolean isValidName(String name) {
        return nameProblem(name).isEmpty();
    }

    /** Why {@code name} cannot be a profile folder, or empty when it can (see {@link #isValidName}). */
    public static Optional<NameProblem> nameProblem(String name) {
        if (name == null || name.isEmpty()) {
            return Optional.of(NameProblem.EMPTY);
        }
        if (!FIRST.matcher(name.substring(0, Character.charCount(name.codePointAt(0)))).matches()) {
            return Optional.of(NameProblem.FIRST_CHARACTER);
        }
        if (!CHARACTERS.matcher(name).matches()) {
            return Optional.of(NameProblem.CHARACTERS);
        }
        if (!NAME.matcher(name).matches()) {
            return Optional.of(NameProblem.TOO_LONG);
        }
        if (name.contains("..")) {
            return Optional.of(NameProblem.DOUBLE_DOT);
        }
        if (name.endsWith(".") || name.endsWith(" ")) {
            return Optional.of(NameProblem.TRAILING);
        }
        int dot = name.indexOf('.');
        String base = (dot < 0 ? name : name.substring(0, dot)).trim().toUpperCase(Locale.ROOT);
        return WINDOWS_DEVICES.contains(base) ? Optional.of(NameProblem.WINDOWS_DEVICE) : Optional.empty();
    }

    /**
     * The profile named {@code name}, whether its folder exists or not (v1 creates it on first use), or empty
     * when the name is not valid ({@link #nameProblem}).
     * <p>
     * As in v1, {@code profiles/} and {@code profiles/<name>} may be symbolic links (or Windows junctions), for
     * example to another disk: they are followed, and logged with their real target. Only the user can create
     * them, in their own folder. The profile's settings and statistics are then confined to the real profile
     * folder ({@link Profile#directory()}), not to {@code ~/GazePlay}.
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
        logLink(home, name, directory);
        return Optional.of(new Profile(name, gazePlayFolder(home), directory));
    }

    /** Logs where a profile reached through a link really is (INFO), or that the link leads nowhere (WARN). */
    private static void logLink(Path home, String name, Path directory) {
        Path profiles = directory.getParent();
        boolean linked = Files.isSymbolicLink(profiles) || Files.isSymbolicLink(directory);
        try {
            if (Files.isDirectory(directory)) {
                Path real = directory.toRealPath();
                Path expected = gazePlayFolder(home).toRealPath().resolve("profiles").resolve(name);
                // Also a Windows junction, which is not a symbolic link; case-insensitive file systems give the
                // real case of every name.
                if (linked || !real.toString().equalsIgnoreCase(expected.toString())) {
                    log.info("Profile {} follows a link, as in GazePlay 1.x: {} is {}", name, directory, real);
                }
            } else if (linked) {
                log.warn("Profile {}: the link {} leads to no folder", name,
                    Files.isSymbolicLink(directory) ? directory : profiles);
            }
        } catch (IOException e) {
            log.warn("Profile {}: cannot resolve {} ({})", name, directory, e.getMessage());
        }
    }

    /**
     * The named profiles of {@code ~/GazePlay/profiles}, sorted by name as in v1 ({@code findAllUsersProfiles}):
     * its visible folders, symbolic links to folders included (as in v1, see {@link #named}). Entries whose name
     * is not valid, and links leading to no folder, are skipped with a warning giving the reason.
     */
    public static List<Profile> list(Path home) {
        Path profiles = profilesFolder(home);
        if (!Files.isDirectory(profiles)) {
            return List.of();
        }
        List<Profile> found = new ArrayList<>();
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(profiles)) {
            for (Path entry : entries) {
                String name = entry.getFileName().toString();
                if (name.startsWith(".") || isHidden(entry)) {
                    continue;
                }
                if (!Files.isDirectory(entry)) {
                    if (Files.isSymbolicLink(entry)) {
                        log.warn("Profile {} ignored: link to no folder", entry);
                    }
                    continue;
                }
                Optional<NameProblem> problem = nameProblem(name);
                if (problem.isPresent()) {
                    log.warn("Profile {} ignored: invalid name ({})", entry, problem.get());
                    continue;
                }
                named(home, name).ifPresent(found::add);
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
     * longer exists (home folder moved), the file of the same name in the profile's folder is used. The folder
     * of a profile reached through a link (see {@link #named}) may hold its picture too.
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
                && Files.isRegularFile(candidate) && (isInside(profile.gazePlayFolder(), candidate)
                || isInside(profile.directory(), candidate))) {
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
