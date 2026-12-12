package net.gazeplay.core.files;

import net.gazeplay.sdk.UserFiles;
import net.gazeplay.sdk.UserFolderVariant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.NotDirectoryException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Read-only access to a folder of the user's files directory ({@code FILE_DIR}), {@code <files>/<folder>/}, for
 * {@link UserFiles} and {@link UserFolderVariant}: every path is checked before any I/O (names of
 * {@link UserFiles#NAME_PATTERN}, at most {@link UserFiles#MAX_DEPTH}), then confined: nothing below the files
 * directory may be a link (the files directory itself may be one, as v1 allows it anywhere). Blocking I/O: never on
 * the JavaFX thread. Never writes, creates nor deletes anything.
 */
public final class UserFolders {

    private static final Logger log = LoggerFactory.getLogger(UserFolders.class);

    private final Path files;
    private final Path base;

    /**
     * {@code <filesDirectory>/<folder>/}.
     *
     * @param folder a simple name ({@link UserFolderVariant#FOLDER_PATTERN})
     * @throws IllegalArgumentException for any other name
     */
    public UserFolders(Path filesDirectory, String folder) {
        Objects.requireNonNull(filesDirectory, "filesDirectory");
        if (folder == null || !UserFolderVariant.FOLDER_PATTERN.matcher(folder).matches()) {
            throw new IllegalArgumentException("Invalid folder name (" + UserFolderVariant.FOLDER_PATTERN + "): "
                + folder);
        }
        this.files = filesDirectory.toAbsolutePath().normalize();
        this.base = files.resolve(folder);
    }

    private UserFolders(Path files, Path base) {
        this.files = files;
        this.base = base;
    }

    /**
     * A folder the user chose outside the files directory (v1 WhereIsIt: {@code WHERE_IS_IT_DIR}), read as the files
     * directory is: the folder itself may be anywhere and may be a link, as v1 allows it; nothing below it may be.
     *
     * @throws IllegalArgumentException for a relative path
     */
    public static UserFolders at(Path folder) {
        Objects.requireNonNull(folder, "folder");
        if (!folder.isAbsolute()) {
            throw new IllegalArgumentException("Relative folder");
        }
        Path normalized = folder.normalize();
        return new UserFolders(normalized, normalized);
    }

    /**
     * Whether {@code folder} (a v1 folder, {@link #at}) is an existing folder. Blocking I/O, maybe slow (a disk
     * waking up): never on the JavaFX thread, nor on a thread whose work must not wait.
     */
    public static boolean isFolder(Path folder) {
        try {
            return Files.isDirectory(folder);
        } catch (SecurityException e) {
            return false;
        }
    }

    /**
     * The sub-folder {@code name} of this folder ({@link UserFolderVariant}: the folder chosen on the variant screen),
     * confined to the same files directory; no I/O.
     *
     * @throws IllegalArgumentException for a name that does not match {@link UserFiles#NAME_PATTERN}
     */
    public UserFolders folder(String name) {
        Objects.requireNonNull(name, "name");
        if (!UserFiles.NAME_PATTERN.matcher(name).matches()) {
            throw new IllegalArgumentException("Invalid folder name (" + UserFiles.NAME_PATTERN + ")");
        }
        return new UserFolders(files, resolve(name));
    }

    /**
     * The file {@code path} of the folder ({@code ""}: the folder itself), after checking its names; no I/O.
     *
     * @throws IllegalArgumentException for an absolute path, an empty, hidden, {@code ..} or invalid name, or too
     *                                  many names
     */
    public Path resolve(String path) {
        return resolveIn(base, path);
    }

    /**
     * Checks the names of {@code path} as {@link #resolve} does, without any files directory.
     *
     * @throws IllegalArgumentException for an invalid path
     */
    public static void checkPath(String path) {
        resolveIn(Path.of("folder").toAbsolutePath(), path);
    }

    private static Path resolveIn(Path base, String path) {
        Objects.requireNonNull(path, "path");
        if (path.isEmpty()) {
            return base;
        }
        String[] names = path.split("/", -1);
        if (names.length > UserFiles.MAX_DEPTH) {
            throw new IllegalArgumentException("Path with more than " + UserFiles.MAX_DEPTH + " names: " + path);
        }
        Path result = base;
        for (String name : names) {
            if (!UserFiles.NAME_PATTERN.matcher(name).matches()) {
                throw new IllegalArgumentException("Invalid name (" + UserFiles.NAME_PATTERN + ") in " + path);
            }
            result = result.resolve(name);
        }
        Path normalized = result.normalize();
        if (!normalized.startsWith(base) || !normalized.equals(result)) {
            throw new IllegalArgumentException("Path outside its folder: " + path);
        }
        return normalized;
    }

    /** Checks the extension of {@code path} (lower case, without dot). */
    public static void requireExtension(String path, List<String> extensions) {
        String lower = path.toLowerCase(Locale.ROOT);
        if (extensions.stream().noneMatch(extension -> lower.endsWith("." + extension))) {
            throw new IllegalArgumentException("Extension not one of " + extensions + ": " + path);
        }
    }

    /**
     * The names of the entries of folder {@code path} matching {@link UserFiles#NAME_PATTERN}, sorted, at most
     * {@code max}, links left out; {@code foldersOnly}: only folders. Empty when the folder is missing or unusable.
     */
    public List<String> list(String path, boolean foldersOnly, int max) {
        Path folder = resolve(path);
        try {
            ConfinedPaths.requireNoLinkBelow(files, folder);
            List<String> names = new ArrayList<>();
            try (DirectoryStream<Path> entries = Files.newDirectoryStream(folder)) {
                for (Path entry : entries) {
                    String name = String.valueOf(entry.getFileName());
                    if (!UserFiles.NAME_PATTERN.matcher(name).matches()) {
                        continue;
                    }
                    BasicFileAttributes attributes =
                        Files.readAttributes(entry, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
                    if (attributes.isSymbolicLink() || attributes.isOther()
                        || (foldersOnly && !attributes.isDirectory())) {
                        continue;
                    }
                    names.add(name);
                    // A folder of millions of entries must not exhaust memory: keep reading a bounded amount.
                    if (names.size() > 10 * max) {
                        break;
                    }
                }
            }
            Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
            return List.copyOf(names.subList(0, Math.min(max, names.size())));
        } catch (NoSuchFileException | NotDirectoryException e) {
            return List.of();
        } catch (IOException | RuntimeException e) {
            log.warn("Folder {} of the user's files not read: {}", folder.getFileName(), e.getClass().getSimpleName());
            return List.of();
        }
    }

    /**
     * The file {@code path}, checked to be a regular file confined to the files directory, of at most
     * {@code maxBytes}; null (logged with its name) otherwise.
     */
    public Path regularFile(String path, long maxBytes) {
        Path file = resolve(path);
        String name = String.valueOf(file.getFileName());
        try {
            ConfinedPaths.requireNoLinkBelow(files, file);
            BasicFileAttributes attributes =
                Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (!attributes.isRegularFile()) {
                log.warn("User file {} ignored: not a regular file", name);
                return null;
            }
            if (attributes.size() > maxBytes) {
                log.warn("User file {} ignored: {} bytes, more than {}", name, attributes.size(), maxBytes);
                return null;
            }
            return file;
        } catch (NoSuchFileException e) {
            log.info("User file {} missing", name);
            return null;
        } catch (IOException | RuntimeException e) {
            log.warn("User file {} not read: {}", name, e.getClass().getSimpleName());
            return null;
        }
    }

    /** The bytes of {@code path} (at most {@code maxBytes}, even if it grows meanwhile); null when unusable. */
    public byte[] read(String path, long maxBytes) {
        Path file = regularFile(path, maxBytes);
        if (file == null) {
            return null;
        }
        try (InputStream in = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
            byte[] bytes = in.readNBytes((int) maxBytes + 1);
            if (bytes.length > maxBytes) {
                log.warn("User file {} ignored: larger than {} bytes", file.getFileName(), maxBytes);
                return null;
            }
            return bytes;
        } catch (IOException | RuntimeException e) {
            log.warn("User file {} not read: {}", file.getFileName(), e.getClass().getSimpleName());
            return null;
        }
    }
}
