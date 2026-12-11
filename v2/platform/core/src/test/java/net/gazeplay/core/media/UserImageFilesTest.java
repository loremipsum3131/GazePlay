package net.gazeplay.core.media;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** v1 rule: the user's folder when it has images, otherwise the default images; never created. */
class UserImageFilesTest {

    @TempDir
    Path files;

    @Test
    void defaultImagesWhenTheUserFolderIsMissingOrEmpty() throws IOException {
        UserImageFiles missing = UserImageFiles.of(files, "portraits");
        assertThat(missing.fromUserFolder()).isFalse();
        assertThat(missing.urls()).hasSize(19);
        assertThat(Files.exists(files.resolve("images"))).as("never created").isFalse();

        Files.createDirectories(files.resolve("images/portraits"));
        Files.writeString(files.resolve("images/portraits/notes.txt"), "not an image");
        assertThat(UserImageFiles.of(files, "portraits").fromUserFolder()).isFalse();
    }

    @Test
    void userImagesWinAndAreSortedForReplays() throws IOException {
        Path portraits = Files.createDirectories(files.resolve("images/portraits"));
        Files.write(portraits.resolve("b.PNG"), new byte[] {1});
        Files.write(portraits.resolve("a.jpg"), new byte[] {1});
        Files.write(portraits.resolve(".hidden.jpg"), new byte[] {1});
        Files.write(portraits.resolve("c.wbmp"), new byte[] {1});

        UserImageFiles user = UserImageFiles.of(files, "portraits");

        assertThat(user.fromUserFolder()).isTrue();
        assertThat(user.urls()).extracting(url -> Path.of(url.getPath()).getFileName().toString())
            .containsExactly("a.jpg", "b.PNG");
    }

    @Test
    void folderNamesCannotEscapeTheImagesDirectory() {
        assertThatThrownBy(() -> UserImageFiles.of(files, "../secret")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> UserImageFiles.of(files, "a/b")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void noFilesDirectoryMeansDefaultImages() {
        assertThat(UserImageFiles.of(null, "portraits").fromUserFolder()).isFalse();
    }
}
