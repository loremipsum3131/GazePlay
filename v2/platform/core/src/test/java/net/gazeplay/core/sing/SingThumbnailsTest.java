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

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1, 2, 3};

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
    void creatingItDownloadsNothing() {
        try (SingThumbnails thumbnails = new SingThumbnails(profile, answering(JPEG))) {
            assertThat(thumbnails).isNotNull();
        }
        assertThat(asked).isEmpty();
        assertThat(SingThumbnails.folder(profile)).doesNotExist();
    }
}
