package net.gazeplay.core.media;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Which image files a {@link net.gazeplay.sdk.UserImages} uses (no JavaFX here: unit-tested).
 * The user's folder wins when it has at least one image, as in v1; otherwise the default images.
 */
public final class UserImageFiles {

    /** Extensions JavaFX can decode (v1 also listed wbmp, which JavaFX cannot read). */
    static final Set<String> EXTENSIONS = Set.of("jpg", "jpeg", "png", "gif", "bmp");
    static final String DEFAULT_ROOT = "net/gazeplay/core/default-images/";
    /** Larger files are ignored (a portrait never needs that much; protects memory and start-up time). */
    static final long MAX_FILE_BYTES = 30L * 1024 * 1024;
    private static volatile List<URL> defaults;
    private static final Pattern FOLDER_NAME = Pattern.compile("[a-zA-Z0-9_-]+");
    private static final Logger log = LoggerFactory.getLogger(UserImageFiles.class);

    private final List<URL> urls;
    private final boolean fromUserFolder;

    private UserImageFiles(List<URL> urls, boolean fromUserFolder) {
        this.urls = List.copyOf(urls);
        this.fromUserFolder = fromUserFolder;
    }

    /**
     * Images of {@code filesDirectory/images/folder}, or the defaults.
     *
     * @param filesDirectory the user's files directory (v1 {@code FILE_DIR}), may be null
     * @param folder         a simple folder name such as {@code portraits}
     */
    public static UserImageFiles of(Path filesDirectory, String folder) {
        if (!FOLDER_NAME.matcher(folder).matches()) {
            throw new IllegalArgumentException("Invalid image folder name: " + folder);
        }
        if (filesDirectory != null) {
            List<URL> user = list(filesDirectory.resolve("images").resolve(folder));
            if (!user.isEmpty()) {
                return new UserImageFiles(user, true);
            }
        }
        return new UserImageFiles(defaultUrls(), false);
    }

    private static List<URL> list(Path directory) {
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(directory)) {
            List<URL> result = new ArrayList<>();
            // Sorted: the same folder and the same seed always give the same images (replays).
            for (Path file : files.filter(Files::isRegularFile).filter(UserImageFiles::isImage)
                .filter(UserImageFiles::reasonableSize).sorted().toList()) {
                result.add(file.toUri().toURL());
            }
            return result;
        } catch (IOException | RuntimeException e) {
            log.warn("Cannot read the images of {}: default images used", directory.getFileName(), e);
            return List.of();
        }
    }

    private static boolean reasonableSize(Path file) {
        try {
            if (Files.size(file) <= MAX_FILE_BYTES) {
                return true;
            }
            log.warn("Image {} is larger than {} MB: ignored", file.getFileName(), MAX_FILE_BYTES / (1024 * 1024));
            return false;
        } catch (IOException e) {
            return false;
        }
    }

    static boolean isImage(Path file) {
        String name = file.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return !name.startsWith(".") && dot > 0 && EXTENSIONS.contains(name.substring(dot + 1).toLowerCase(Locale.ROOT));
    }

    /** The default images shipped with GazePlay, read once. */
    static List<URL> defaultUrls() {
        List<URL> result = defaults;
        if (result == null) {
            result = readDefaults();
            defaults = result;
        }
        return result;
    }

    private static List<URL> readDefaults() {
        ClassLoader loader = UserImageFiles.class.getClassLoader();
        List<URL> result = new ArrayList<>();
        try (InputStream index = loader.getResourceAsStream(DEFAULT_ROOT + "index.txt")) {
            if (index == null) {
                throw new IllegalStateException("Missing " + DEFAULT_ROOT + "index.txt");
            }
            for (String line : new String(index.readAllBytes(), StandardCharsets.UTF_8).lines().toList()) {
                String name = line.strip();
                if (!name.isEmpty() && !name.startsWith("#")) {
                    URL url = loader.getResource(DEFAULT_ROOT + name);
                    if (url == null) {
                        throw new IllegalStateException("Missing default image " + name);
                    }
                    result.add(url);
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read the default images", e);
        }
        return List.copyOf(result);
    }

    public List<URL> urls() {
        return urls;
    }

    public boolean fromUserFolder() {
        return fromUserFolder;
    }
}
