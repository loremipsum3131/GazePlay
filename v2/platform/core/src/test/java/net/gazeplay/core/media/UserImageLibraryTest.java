package net.gazeplay.core.media;

import javafx.scene.image.Image;
import net.gazeplay.sdk.testkit.FxToolkit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import static org.assertj.core.api.Assertions.assertThat;

/** User images never break a game: unusable files are skipped, the defaults always work. */
@Tag("fx")
class UserImageLibraryTest {

    @TempDir
    Path files;

    @Test
    void corruptedUserImagesFallBackToTheDefaults() throws IOException {
        Path portraits = Files.createDirectories(files.resolve("images/portraits"));
        Files.writeString(portraits.resolve("broken.jpg"), "this is not a JPEG");
        UserImageLibrary library = new UserImageLibrary(UserImageFiles.of(files, "portraits"), new SplittableRandom(1));

        Image image = FxToolkit.call(() -> library.random(100, 100));

        assertThat(library.fromUserFolder()).isTrue();
        assertThat(image.isError()).isFalse();
        assertThat(image.getWidth()).isPositive();
    }

    @Test
    void validUserImagesAreUsedAndDecodedAtTheRequestedSize() throws IOException {
        Path portraits = Files.createDirectories(files.resolve("images/portraits"));
        ImageIO.write(new BufferedImage(2000, 1000, BufferedImage.TYPE_INT_RGB), "png", portraits.resolve("photo.png").toFile());
        UserImageLibrary library = new UserImageLibrary(UserImageFiles.of(files, "portraits"), new SplittableRandom(1));

        Image image = FxToolkit.call(() -> library.random(100, 100));

        assertThat(image.getWidth()).isLessThanOrEqualTo(400); // never the full 2000 px
        assertThat(image.getUrl()).contains("photo.png");
    }

    @Test
    void imagesWithTooManyPixelsAreDetectedFromTheirHeaderOnly() throws IOException {
        Path portraits = Files.createDirectories(files.resolve("images/portraits"));
        // A tiny file declaring 10000 x 6000 pixels (60 Mpx): the header says it all, no decoding needed.
        BufferedImage huge = new BufferedImage(10_000, 6_000, BufferedImage.TYPE_BYTE_BINARY);
        Path file = portraits.resolve("scan.png");
        ImageIO.write(huge, "png", file.toFile());

        assertThat(Files.size(file)).isLessThan(UserImageFiles.MAX_FILE_BYTES);
        assertThat(UserImageLibrary.tooLarge(file.toUri().toURL())).isTrue();
    }

    /** Pictures are decoded ahead in the background, but the drawn sequence only depends on the seed. */
    @Test
    void theSequenceOfPicturesIsReplayableWithTheSeed() throws Exception {
        Path portraits = Files.createDirectories(files.resolve("images/portraits"));
        for (int i = 0; i < 20; i++) {
            ImageIO.write(new BufferedImage(50 + i, 50, BufferedImage.TYPE_INT_RGB), "png",
                portraits.resolve("photo" + i + ".png").toFile());
        }

        assertThat(draws(42, 12)).isEqualTo(draws(42, 12)).hasSize(12);
    }

    @Test
    void aClosedLibraryStillAnswersWithDefaultImages() throws IOException {
        Path portraits = Files.createDirectories(files.resolve("images/portraits"));
        ImageIO.write(new BufferedImage(60, 60, BufferedImage.TYPE_INT_RGB), "png", portraits.resolve("a.png").toFile());
        UserImageLibrary library = new UserImageLibrary(UserImageFiles.of(files, "portraits"), new SplittableRandom(3));
        FxToolkit.call(() -> library.random(50, 50));
        library.close();

        Image image = FxToolkit.call(() -> library.random(50, 50));

        assertThat(image.isError()).isFalse();
    }

    private List<String> draws(long seed, int count) {
        UserImageLibrary library = new UserImageLibrary(UserImageFiles.of(files, "portraits"), new SplittableRandom(seed));
        try {
            return FxToolkit.call(() -> {
                List<String> urls = new ArrayList<>();
                for (int i = 0; i < count; i++) {
                    urls.add(library.random(40, 40).getUrl());
                }
                return urls;
            });
        } finally {
            library.close();
        }
    }

    @Test
    void unreadableHeadersAndEndlessAnimationsAreRefusedBeforeDecoding() throws Exception {
        Path portraits = Files.createDirectories(files.resolve("images/portraits"));
        Path garbage = portraits.resolve("garbage.png");
        Files.writeString(garbage, "not an image at all");
        assertThat(UserImageLibrary.tooLarge(garbage.toUri().toURL())).isTrue();

        Path animation = portraits.resolve("animation.gif");
        javax.imageio.ImageWriter writer = ImageIO.getImageWritersByFormatName("gif").next();
        try (javax.imageio.stream.ImageOutputStream out = ImageIO.createImageOutputStream(animation.toFile())) {
            writer.setOutput(out);
            writer.prepareWriteSequence(null);
            BufferedImage frame = new BufferedImage(2, 2, BufferedImage.TYPE_BYTE_INDEXED);
            for (int i = 0; i <= UserImageLibrary.MAX_FRAMES; i++) {
                writer.writeToSequence(new javax.imageio.IIOImage(frame, null, null), null);
            }
            writer.endWriteSequence();
        } finally {
            writer.dispose();
        }
        assertThat(UserImageLibrary.tooLarge(animation.toUri().toURL())).isTrue();
    }

    @Test
    void randomFittingKeepsTheNaturalProportions() throws IOException {
        Path portraits = Files.createDirectories(files.resolve("images/portraits"));
        ImageIO.write(new BufferedImage(2000, 1000, BufferedImage.TYPE_INT_RGB), "png", portraits.resolve("wide.png").toFile());
        UserImageLibrary library = new UserImageLibrary(UserImageFiles.of(files, "portraits"), new SplittableRandom(1));

        Image fitted = FxToolkit.call(() -> library.randomFitting(400, 400));
        Image stretched = FxToolkit.call(() -> library.random(400, 400));

        assertThat(fitted.getWidth() / fitted.getHeight()).isCloseTo(2.0, org.assertj.core.data.Offset.offset(0.02));
        assertThat(stretched.getWidth()).isEqualTo(stretched.getHeight());
        library.close();
    }
}
