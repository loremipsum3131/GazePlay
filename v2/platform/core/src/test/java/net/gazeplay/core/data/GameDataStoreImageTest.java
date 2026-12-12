package net.gazeplay.core.data;

import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import net.gazeplay.core.media.PngImages;
import net.gazeplay.sdk.GameStorage;
import net.gazeplay.sdk.testkit.FxToolkit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Pictures kept for the profile (ADR-0014, addition): PNG written atomically and read back; the v1 picture of a
 * setting ({@code COLORS_DEFAULT_IMAGE}) read only when it lies in the profile's data folder.
 */
@Tag("fx")
@SuppressWarnings("FutureReturnValueIgnored") // saves are checked by reading back
class GameDataStoreImageTest {

    @TempDir
    Path temp;

    private GameDataStore store;

    @AfterEach
    void close() {
        if (store != null) {
            store.close();
        }
    }

    private static PngImages.Pixels pixels(int width, int height, Color colour) {
        FxToolkit.ensureStarted();
        return FxToolkit.call(() -> {
            WritableImage image = new WritableImage(width, height);
            for (int x = 0; x < width; x++) {
                for (int y = 0; y < height; y++) {
                    image.getPixelWriter().setColor(x, y, colour);
                }
            }
            return PngImages.copy(image, GameStorage.MAX_IMAGE_PIXELS);
        });
    }

    private static Optional<Image> get(java.util.concurrent.CompletableFuture<Optional<Image>> future)
        throws Exception {
        return future.get(10, TimeUnit.SECONDS);
    }

    private static void png(Path file, int width, int height) throws IOException {
        Files.createDirectories(file.getParent());
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "png", file.toFile());
    }

    private static void setting(Path profile, String key, String value) throws IOException {
        Files.createDirectories(profile);
        Properties properties = new Properties();
        properties.setProperty(key, value);
        try (Writer out = Files.newBufferedWriter(profile.resolve("GazePlay.properties"),
            StandardCharsets.ISO_8859_1)) {
            properties.store(out, null);
        }
    }

    @Test
    void savesAPngAndReadsItBackFitted() throws Exception {
        Path profile = temp.resolve("GazePlay");
        store = new GameDataStore(profile);
        assertThat(get(store.loadImage("colors", "last-image", 100, 100))).isEmpty();
        store.saveImage("colors", "last-image", pixels(40, 20, Color.RED));
        Optional<Image> read = get(store.loadImage("colors", "last-image", 20, 20));
        assertThat(read).isPresent();
        assertThat(read.get().getWidth()).isEqualTo(20);
        assertThat(read.get().getHeight()).isEqualTo(10);
        assertThat(FxToolkit.call(() -> read.get().getPixelReader().getColor(5, 5)).getRed()).isGreaterThan(0.9);
        Path file = profile.resolve("data/colors/last-image.png");
        assertThat(file).exists();
        try (Stream<Path> files = Files.list(file.getParent())) {
            assertThat(files).containsExactly(file);
        }
        // The text and the picture of a key do not mix.
        assertThat(store.load("colors", "last-image").get(10, TimeUnit.SECONDS)).isEmpty();

        Files.writeString(file, "not a png");
        assertThat(get(store.loadImage("colors", "last-image", 20, 20))).isEmpty();
        assertThatThrownBy(() -> store.loadImage("colors", "../x", 20, 20))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> store.loadImage("colors", "x", 0, 20)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void readsTheV1PictureOnlyFromTheDataFolderOfTheProfile() throws Exception {
        Path profile = temp.resolve("GazePlay");
        Path copy = profile.resolve("data/colors/flower.png");
        png(copy, 30, 30);
        store = new GameDataStore(profile);

        assertThat(get(store.loadV1Image("COLORS_DEFAULT_IMAGE", 10, 10))).isEmpty();
        setting(profile, "COLORS_DEFAULT_IMAGE", copy.toAbsolutePath().toString());
        Optional<Image> read = get(store.loadV1Image("COLORS_DEFAULT_IMAGE", 10, 10));
        assertThat(read).isPresent();
        assertThat(read.get().getWidth()).isEqualTo(10);
        // Never changed.
        assertThat(profile.resolve("GazePlay.properties")).content().contains("COLORS_DEFAULT_IMAGE");

        // The v1 default: a resource of the 1.x, not a file.
        setting(profile, "COLORS_DEFAULT_IMAGE", "data/colors/images/draw-flower.png");
        assertThat(get(store.loadV1Image("COLORS_DEFAULT_IMAGE", 10, 10))).isEmpty();
        // Elsewhere on the disk, or out of the data folder by "..": refused.
        Path elsewhere = temp.resolve("elsewhere/secret.png");
        png(elsewhere, 5, 5);
        setting(profile, "COLORS_DEFAULT_IMAGE", elsewhere.toAbsolutePath().toString());
        assertThat(get(store.loadV1Image("COLORS_DEFAULT_IMAGE", 10, 10))).isEmpty();
        setting(profile, "COLORS_DEFAULT_IMAGE",
            profile.toAbsolutePath().resolve("data/../../elsewhere/secret.png").toString());
        assertThat(get(store.loadV1Image("COLORS_DEFAULT_IMAGE", 10, 10))).isEmpty();
        // Not a picture.
        Path text = profile.resolve("data/colors/notes.txt");
        Files.writeString(text, "x");
        setting(profile, "COLORS_DEFAULT_IMAGE", text.toAbsolutePath().toString());
        assertThat(get(store.loadV1Image("COLORS_DEFAULT_IMAGE", 10, 10))).isEmpty();
        // A link in the data folder: refused.
        Path link = profile.resolve("data/colors/link.png");
        try {
            Files.createSymbolicLink(link, elsewhere.toAbsolutePath());
        } catch (UnsupportedOperationException | IOException e) {
            assumeTrue(false, "symbolic links not supported");
        }
        setting(profile, "COLORS_DEFAULT_IMAGE", link.toAbsolutePath().toString());
        assertThat(get(store.loadV1Image("COLORS_DEFAULT_IMAGE", 10, 10))).isEmpty();

        assertThatThrownBy(() -> store.loadV1Image("colors_default", 10, 10))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
