package net.gazeplay.core.files;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Locale;

/**
 * Checks that a path of the GazePlay folder ({@code ~/GazePlay}) really lies in it once links are resolved,
 * before anything is read, written, created or deleted there. The GazePlay folder itself may be a link (a home
 * folder moved to another disk); what lies below it may not.
 * <p>
 * Blocking I/O: never on the JavaFX thread. The messages of its exceptions name files, never a full path (paths name
 * the user and may be logged).
 */
public final class ConfinedPaths {

    private ConfinedPaths() {
    }

    /**
     * Fails unless {@code path} lies in {@code root} and no existing part of it below {@code root} is a
     * symbolic link, nor any other redirection (a Windows junction): the real path of its deepest existing
     * part must be the real path of {@code root} followed by the same names. Parts that do not exist yet are
     * accepted: they will be created as plain folders inside {@code root}.
     *
     * @throws IOException when {@code path} leaves {@code root}, or cannot be checked
     */
    public static void requireNoLinkBelow(Path root, Path path) throws IOException {
        Path folder = root.toAbsolutePath().normalize();
        Path target = path.toAbsolutePath().normalize();
        if (!target.startsWith(folder)) {
            throw new IOException("Outside its folder: " + path.getFileName());
        }
        Path deepest = null;
        for (Path part = target; part != null && part.startsWith(folder) && !part.equals(folder);
             part = part.getParent()) {
            BasicFileAttributes attributes;
            try {
                attributes = Files.readAttributes(part, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            } catch (NoSuchFileException e) {
                continue;
            }
            if (attributes.isSymbolicLink()) {
                throw new IOException("Link in the path of " + target.getFileName() + ": " + part.getFileName());
            }
            if (deepest == null) {
                deepest = part;
            }
        }
        if (deepest == null || !Files.exists(folder)) {
            return;
        }
        Path real = deepest.toRealPath();
        Path expected = folder.toRealPath().resolve(folder.relativize(deepest));
        // Case-insensitive file systems (Windows, macOS) give the real case of every name.
        if (!real.equals(expected) && !real.toString().toLowerCase(Locale.ROOT)
            .equals(expected.toString().toLowerCase(Locale.ROOT))) {
            throw new IOException("Outside its folder once links are resolved: " + path.getFileName());
        }
    }

    /**
     * Whether {@code path} (existing or not) lies in {@code root} once links are resolved: the real path of
     * its deepest existing ancestor (or itself) must lie in the real path of {@code root}.
     */
    public static boolean isInside(Path root, Path path) {
        Path folder = root.toAbsolutePath().normalize();
        Path target = path.toAbsolutePath().normalize();
        if (!target.startsWith(folder)) {
            return false;
        }
        Path existing = target;
        while (existing != null && existing.startsWith(folder) && !Files.exists(existing, LinkOption.NOFOLLOW_LINKS)) {
            existing = existing.getParent();
        }
        if (existing == null || !existing.startsWith(folder)) {
            // Not even the root exists yet: what will be created there are plain folders.
            return true;
        }
        try {
            return existing.toRealPath().startsWith(folder.toRealPath());
        } catch (IOException e) {
            return false;
        }
    }
}
