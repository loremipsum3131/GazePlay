package net.gazeplay.gaze.tobii;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.nio.file.attribute.UserPrincipal;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.EnumSet;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * A Tobii Stream Engine binary shipped in the jar of the JNI bridge ({@code TobiiStreamEngineForJava:5.0},
 * the same binary v1 uses), and how to extract it to a place it can be loaded from safely.
 * <p>
 * Rules (GAZE-COMPAT §5, ADR-0010):
 * <ul>
 *   <li>the binary is extracted to a folder of GazePlay v2 under {@code user.home}, one sub-folder per
 *       SHA-256, never to the working directory nor to a folder writable by other accounts;</li>
 *   <li>never to {@code %LocalAppData%\.tobiiStreamEngineForJava}, which the JNI library of v1 overwrites
 *       in every JVM (a DLL loaded by one process cannot be replaced by another one);</li>
 *   <li>the SHA-256 of the binary is checked in the jar, then again on disk just before loading it.</li>
 * </ul>
 *
 * @param resource class path resource in the JNI jar
 * @param fileName file name on disk
 * @param sha256   expected SHA-256, lower-case hexadecimal
 * @param version  Stream Engine version of that binary (checked at load time)
 */
record StreamEngineLibrary(String resource, String fileName, String sha256, String version) {

    /** Stream Engine 3.0.4.6031 for Linux x64 (version read with {@code tobii_get_api_version}). */
    static final StreamEngineLibrary LINUX_X64 = new StreamEngineLibrary("lib/tobii/x64/libtobii_stream_engine.so",
        "libtobii_stream_engine.so", "f801a804cffadca4946d0f0e9f83fb5cf583e82681a6dd84ddbc8fe88e3011c1", "3.0.4.6031");

    /** Stream Engine 2.0.2.2335 for Windows x64 (version read in the DLL's version resource). */
    static final StreamEngineLibrary WINDOWS_X64 = new StreamEngineLibrary("lib/tobii/x64/tobii_stream_engine.dll",
        "tobii_stream_engine.dll", "4b7f6590e728d2556c8c84535463d23055dff377957a664f9328f6430635c018", "2.0.2.2335");

    private static final Set<PosixFilePermission> WRITABLE_BY_OTHERS =
        EnumSet.of(PosixFilePermission.GROUP_WRITE, PosixFilePermission.OTHERS_WRITE);

    StreamEngineLibrary {
        Objects.requireNonNull(resource, "resource");
        Objects.requireNonNull(fileName, "fileName");
        Objects.requireNonNull(version, "version");
        if (!sha256.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("Not a SHA-256: " + sha256);
        }
    }

    /** The binary for this platform: Windows x64 and Linux x64 only (no Tobii natives elsewhere). */
    static Optional<StreamEngineLibrary> forPlatform(String osName, String osArch) {
        if (!TobiiJniGazeSource.isSupported(osName, osArch)) {
            return Optional.empty();
        }
        return Optional.of(osName.toLowerCase(Locale.ROOT).startsWith("windows") ? WINDOWS_X64 : LINUX_X64);
    }

    /**
     * Folder of GazePlay v2 for its natives: {@code <user.home>\AppData\Local\GazePlay\v2\native\tobii-stream-engine}
     * on Windows (the default {@code %LocalAppData%}, but derived from {@code user.home} so that tests never
     * touch the real profile), {@code <user.home>/.local/share/GazePlay/v2/native/tobii-stream-engine} elsewhere.
     */
    static Path defaultDirectory(String osName, Path userHome) {
        Path base = osName.toLowerCase(Locale.ROOT).startsWith("windows")
            ? userHome.resolve("AppData").resolve("Local")
            : userHome.resolve(".local").resolve("share");
        return base.resolve("GazePlay").resolve("v2").resolve("native").resolve("tobii-stream-engine");
    }

    /**
     * Extracts the binary into {@code baseDirectory/<first 16 hex digits of the SHA-256>/} unless an identical
     * file is already there, and returns its absolute path after checking its SHA-256 on disk.
     *
     * @throws StreamEngineException when the resource is missing, does not match its SHA-256, or cannot be
     *                               written to a private folder
     */
    Path extract(Path baseDirectory, ClassLoader loader) throws StreamEngineException {
        return extract(baseDirectory, null, loader);
    }

    /**
     * {@link #extract(Path, ClassLoader)}, and on POSIX systems also checks every folder from {@code userHome}
     * (included) down to {@code baseDirectory}: none may be a symbolic link (except {@code userHome} itself),
     * nor be writable by other accounts (group write is accepted for the owner's private group, the default
     * on Debian and Ubuntu). An account that could rename one of them could put another binary in its place.
     *
     * @param userHome {@code user.home}, which must contain {@code baseDirectory}; null: no folder above
     *                 {@code baseDirectory} is checked
     */
    Path extract(Path baseDirectory, Path userHome, ClassLoader loader) throws StreamEngineException {
        try {
            Path base = baseDirectory.toAbsolutePath().normalize();
            Path directory = base.resolve(sha256.substring(0, 16));
            Path home = userHome == null ? null : userHome.toAbsolutePath().normalize();
            if (home != null && (!base.startsWith(home) || base.equals(home))) {
                throw new IOException(base + " is not inside " + home);
            }
            // Before creating anything: never create folders through a link or a folder others can change.
            checkAncestors(home, base);
            createPrivateDirectories(directory);
            checkAncestors(home, base);
            checkPrivate(base);
            checkPrivate(directory);
            Path target = directory.resolve(fileName);
            if (!Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS) || !sha256.equals(sha256(target))) {
                byte[] content = read(loader);
                if (!sha256.equals(sha256(content))) {
                    throw new StreamEngineException("The bundled " + resource + " does not match its SHA-256", -1);
                }
                write(directory, target, content);
            }
            checkPrivate(target);
            if (!sha256.equals(sha256(target))) {
                throw new StreamEngineException(target + " does not match its SHA-256", -1);
            }
            return target;
        } catch (IOException e) {
            throw new StreamEngineException("Cannot extract " + resource + " to " + baseDirectory, e);
        }
    }

    private byte[] read(ClassLoader loader) throws IOException, StreamEngineException {
        try (InputStream in = loader.getResourceAsStream(resource)) {
            if (in == null) {
                throw new StreamEngineException(resource + " not found on the class path", -1);
            }
            return in.readAllBytes();
        }
    }

    /** Written next to the target, then moved: a reader never sees a partial file. */
    private void write(Path directory, Path target, byte[] content) throws IOException {
        Path temporary = Files.createTempFile(directory, fileName, ".tmp");
        try {
            Files.write(temporary, content);
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static void createPrivateDirectories(Path directory) throws IOException {
        if (Files.isSymbolicLink(directory)) {
            throw new IOException(directory + " is a symbolic link");
        }
        if (directory.getFileSystem().supportedFileAttributeViews().contains("posix")) {
            Files.createDirectories(directory,
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
        } else {
            Files.createDirectories(directory);
        }
    }

    /**
     * POSIX: the existing folders from {@code home} down to {@code base} are neither symbolic links (except
     * {@code home}) nor writable by other accounts. Nothing is changed. Other systems: nothing is checked (the
     * folders are under the user profile, private by default).
     */
    static void checkAncestors(Path home, Path base) throws IOException {
        if (home == null || !base.getFileSystem().supportedFileAttributeViews().contains("posix")) {
            return;
        }
        for (Path folder = base; folder != null && folder.startsWith(home); folder = folder.getParent()) {
            if (!Files.exists(folder, LinkOption.NOFOLLOW_LINKS)) {
                continue;
            }
            PosixFileAttributes attributes = Files.readAttributes(folder, PosixFileAttributes.class,
                LinkOption.NOFOLLOW_LINKS);
            if (!folder.equals(home) && (attributes.isSymbolicLink() || !attributes.isDirectory())) {
                throw new IOException(folder + " is a symbolic link or not a folder");
            }
            if (folder.equals(home) && attributes.isSymbolicLink()) {
                // The home folder may be a link (/home on another disk): its target is checked instead.
                attributes = Files.readAttributes(folder, PosixFileAttributes.class);
            }
            Set<PosixFilePermission> permissions = attributes.permissions();
            boolean privateGroup = attributes.group().getName().equals(attributes.owner().getName());
            if (permissions.contains(PosixFilePermission.OTHERS_WRITE)
                || (permissions.contains(PosixFilePermission.GROUP_WRITE) && !privateGroup)) {
                throw new IOException(folder + " is writable by other accounts");
            }
        }
    }

    /**
     * POSIX: {@code path} must belong to the current user ({@code user.name}), then
     * {@link #checkNotWritableByOthers}.
     */
    static void checkPrivate(Path path) throws IOException {
        PosixFileAttributeView view = Files.getFileAttributeView(path, PosixFileAttributeView.class,
            LinkOption.NOFOLLOW_LINKS);
        if (view != null) {
            UserPrincipal owner = view.getOwner();
            UserPrincipal user = path.getFileSystem().getUserPrincipalLookupService()
                .lookupPrincipalByName(System.getProperty("user.name"));
            if (!owner.equals(user)) {
                throw new IOException(path + " belongs to " + owner.getName() + ", not to " + user.getName());
            }
        }
        checkNotWritableByOthers(path);
    }

    /**
     * POSIX: refuses a file or folder that another account could modify, after removing group and others
     * write access when this account owns it. Windows: the folder is under the user profile, whose
     * permissions are private by default.
     */
    static void checkNotWritableByOthers(Path path) throws IOException {
        PosixFileAttributeView view = Files.getFileAttributeView(path, PosixFileAttributeView.class,
            LinkOption.NOFOLLOW_LINKS);
        if (view == null) {
            return;
        }
        Set<PosixFilePermission> permissions = view.readAttributes().permissions();
        if (permissions.stream().noneMatch(WRITABLE_BY_OTHERS::contains)) {
            return;
        }
        Set<PosixFilePermission> fixed = EnumSet.copyOf(permissions);
        fixed.removeAll(WRITABLE_BY_OTHERS);
        try {
            view.setPermissions(fixed);
        } catch (IOException | SecurityException e) {
            throw new IOException(path + " is writable by other accounts", e);
        }
    }

    static String sha256(Path file) throws IOException {
        MessageDigest digest = newDigest();
        byte[] buffer = new byte[64 * 1024];
        try (InputStream in = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
            for (int read = in.read(buffer); read >= 0; read = in.read(buffer)) {
                digest.update(buffer, 0, read);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    static String sha256(byte[] content) {
        return HexFormat.of().formatHex(newDigest().digest(content));
    }

    private static MessageDigest newDigest() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is mandatory in every Java runtime", e);
        }
    }
}
