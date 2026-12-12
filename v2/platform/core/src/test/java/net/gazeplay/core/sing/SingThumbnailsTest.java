package net.gazeplay.core.sing;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** The pictures of the videos: downloaded once from YouTube's picture server, kept in the profile folder. */
class SingThumbnailsTest {

    private static final byte[] JPEG = TestJpegs.of(480, 360);

    @TempDir
    Path profile;

    private final List<URI> asked = new CopyOnWriteArrayList<>();

    private SingThumbnails.Fetcher answering(byte[] bytes) {
        return (uri, max) -> {
            asked.add(uri);
            return bytes.clone();
        };
    }

    private static Optional<Path> get(SingThumbnails thumbnails, String id) throws Exception {
        return thumbnails.thumbnail(id).get(5, TimeUnit.SECONDS);
    }

    @Test
    void downloadedOnceThenReadFromTheProfileFolder() throws Exception {
        try (SingThumbnails thumbnails = new SingThumbnails(profile, answering(JPEG))) {
            Optional<Path> file = get(thumbnails, "NPYr6f9ivXs");
            assertThat(file).contains(profile.resolve("data/chantons/NPYr6f9ivXs.jpg"));
            assertThat(Files.readAllBytes(file.orElseThrow())).isEqualTo(JPEG);
            assertThat(get(thumbnails, "NPYr6f9ivXs")).isEqualTo(file);
            assertThat(asked).containsExactly(URI.create("https://i.ytimg.com/vi/NPYr6f9ivXs/hqdefault.jpg"));
        }
        // Another run: read from the cache, nothing asked.
        try (SingThumbnails thumbnails = new SingThumbnails(profile, answering(JPEG))) {
            assertThat(get(thumbnails, "NPYr6f9ivXs")).isPresent();
        }
        assertThat(asked).hasSize(1);
        try (var files = Files.list(SingThumbnails.folder(profile))) {
            assertThat(files.map(f -> f.getFileName().toString())).containsExactly("NPYr6f9ivXs.jpg");
        }
    }

    @Test
    void notAJpegFileOrTooLargeIsNotKeptAndNotAskedAgain() throws Exception {
        try (SingThumbnails thumbnails = new SingThumbnails(profile, answering("<html>".getBytes(
            java.nio.charset.StandardCharsets.US_ASCII)))) {
            assertThat(get(thumbnails, "NPYr6f9ivXs")).isEmpty();
            assertThat(get(thumbnails, "NPYr6f9ivXs")).isEmpty();
        }
        assertThat(asked).hasSize(1);
        byte[] large = new byte[SingThumbnails.MAX_BYTES + 1];
        System.arraycopy(JPEG, 0, large, 0, JPEG.length);
        try (SingThumbnails thumbnails = new SingThumbnails(profile, answering(large))) {
            assertThat(get(thumbnails, "au6du1rItcM")).isEmpty();
        }
        assertThat(SingThumbnails.folder(profile).resolve("NPYr6f9ivXs.jpg")).doesNotExist();
        assertThat(SingThumbnails.folder(profile).resolve("au6du1rItcM.jpg")).doesNotExist();
    }

    @Test
    void aFailedDownloadGivesNoPicture() throws Exception {
        SingThumbnails.Fetcher failing = (uri, max) -> {
            asked.add(uri);
            throw new IOException("offline");
        };
        try (SingThumbnails thumbnails = new SingThumbnails(profile, failing)) {
            assertThat(get(thumbnails, "NPYr6f9ivXs")).isEmpty();
            assertThat(get(thumbnails, "not an id")).isEmpty();
        }
        assertThat(asked).hasSize(1);
    }

    @Test
    @DisabledOnOs(OS.WINDOWS) // Symbolic links need a privilege there.
    void aLinkLeadingOutOfTheProfileIsNeverFollowed(@TempDir Path elsewhere) throws Exception {
        Files.createDirectories(profile.resolve("data"));
        Files.createSymbolicLink(SingThumbnails.folder(profile), elsewhere);
        try (SingThumbnails thumbnails = new SingThumbnails(profile, answering(JPEG))) {
            assertThat(get(thumbnails, "NPYr6f9ivXs")).isEmpty();
        }
        assertThat(asked).isEmpty();
        try (var files = Files.list(elsewhere)) {
            assertThat(files).isEmpty();
        }
    }

    @Test
    void picturesDeclaringMoreThan1280x720AreRefusedDownloadedOrCached() throws Exception {
        assertThat(SingThumbnails.jpegSize(JPEG)).containsExactly(480, 360);
        assertThat(SingThumbnails.isAcceptable(TestJpegs.of(1280, 720))).isTrue();
        assertThat(SingThumbnails.isAcceptable(TestJpegs.of(1281, 10))).isFalse();
        assertThat(SingThumbnails.isAcceptable(TestJpegs.of(10, 721))).isFalse();
        // A frame header claiming a huge picture in a small file.
        byte[] huge = JPEG.clone();
        int sof = indexOfFrameHeader(huge);
        huge[sof + 5] = (byte) 0xFF;
        huge[sof + 6] = (byte) 0xFF;
        assertThat(SingThumbnails.isAcceptable(huge)).isFalse();
        assertThat(SingThumbnails.isAcceptable(new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0}))
            .as("cut").isFalse();
        try (SingThumbnails thumbnails = new SingThumbnails(profile, answering(huge))) {
            assertThat(get(thumbnails, "NPYr6f9ivXs")).isEmpty();
        }
        // A cached file changed since: refused, deleted, downloaded again.
        Path cached = SingThumbnails.folder(profile).resolve("au6du1rItcM.jpg");
        Files.createDirectories(cached.getParent());
        Files.write(cached, huge);
        try (SingThumbnails thumbnails = new SingThumbnails(profile, answering(JPEG))) {
            assertThat(get(thumbnails, "au6du1rItcM")).contains(cached);
        }
        assertThat(Files.readAllBytes(cached)).isEqualTo(JPEG);
        Files.writeString(cached, "<html>");
        try (SingThumbnails thumbnails = new SingThumbnails(profile, answering("x".getBytes(
            java.nio.charset.StandardCharsets.US_ASCII)))) {
            assertThat(get(thumbnails, "au6du1rItcM")).isEmpty();
        }
        assertThat(cached).doesNotExist();
    }

    private static int indexOfFrameHeader(byte[] jpeg) {
        for (int i = 2; i + 1 < jpeg.length; i++) {
            if ((jpeg[i] & 0xFF) == 0xFF && (jpeg[i + 1] & 0xFF) == 0xC0) {
                return i;
            }
        }
        throw new IllegalStateException("no SOF0");
    }

    @Test
    void turningItOffDeletesOnlyItsPicturesInTheProfile(@TempDir Path elsewhere) throws Exception {
        try (SingThumbnails thumbnails = new SingThumbnails(profile, answering(JPEG))) {
            assertThat(get(thumbnails, "NPYr6f9ivXs")).isPresent();
        }
        Path folder = SingThumbnails.folder(profile);
        Files.writeString(folder.resolve("notes.txt"), "kept");
        new SingThumbnails(profile, answering(JPEG)).clearAndClose().get(5, TimeUnit.SECONDS);
        try (var files = Files.list(folder)) {
            assertThat(files.map(f -> f.getFileName().toString())).containsExactly("notes.txt");
        }
        Files.delete(folder.resolve("notes.txt"));
        new SingThumbnails(profile, answering(JPEG)).clearAndClose().get(5, TimeUnit.SECONDS);
        assertThat(folder).as("empty folder removed").doesNotExist();
        // Nothing to delete: no error.
        new SingThumbnails(profile, answering(JPEG)).clearAndClose().get(5, TimeUnit.SECONDS);
        assertThat(asked).hasSize(1);
        if (!System.getProperty("os.name", "").startsWith("Windows")) {
            Path outside = elsewhere.resolve("NPYr6f9ivXs.jpg");
            Files.write(outside, JPEG);
            Files.createSymbolicLink(folder, elsewhere);
            assertThat(new SingThumbnails(profile, answering(JPEG)).clearAndClose())
                .failsWithin(5, TimeUnit.SECONDS);
            assertThat(outside).as("a link is never followed").exists();
        }
    }

    @Test
    void creatingItDownloadsNothing() {
        try (SingThumbnails thumbnails = new SingThumbnails(profile, answering(JPEG))) {
            assertThat(thumbnails).isNotNull();
        }
        assertThat(asked).isEmpty();
        assertThat(SingThumbnails.folder(profile)).doesNotExist();
    }
}
