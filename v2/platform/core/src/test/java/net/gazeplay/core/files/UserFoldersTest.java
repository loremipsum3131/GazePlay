package net.gazeplay.core.files;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Read-only access to a folder of the user's files: names checked before any I/O, confinement, limits. */
class UserFoldersTest {

    @TempDir
    Path files;

    @Test
    void pathsStayInTheirFolder() {
        UserFolders evals = new UserFolders(files, "evals");
        assertThat(evals.resolve("")).isEqualTo(files.toAbsolutePath().resolve("evals"));
        assertThat(evals.resolve("Évaluation 1/images/Vélo (1).jpg"))
            .isEqualTo(files.toAbsolutePath().resolve("evals/Évaluation 1/images/Vélo (1).jpg"));
        for (String invalid : new String[] {"../x", "a/../../x", "/etc/passwd", ".hidden", "a//b", "a/", "a\\b",
            "C:x", "a/b/c/d/e", "..", "a/.."}) {
            assertThatThrownBy(() -> evals.resolve(invalid)).as(invalid).isInstanceOf(IllegalArgumentException.class);
        }
        assertThatThrownBy(() -> new UserFolders(files, "../files")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new UserFolders(files, "a/b")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> UserFolders.checkPath("x/../y")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void listsValidNamesSortedWithoutLinks() throws IOException {
        Path evals = Files.createDirectories(files.resolve("evals"));
        Files.createDirectories(evals.resolve("beta"));
        Files.createDirectories(evals.resolve("Alpha"));
        Files.createDirectories(evals.resolve(".git"));
        Files.writeString(evals.resolve("notes.txt"), "x");
        UserFolders folders = new UserFolders(files, "evals");
        assertThat(folders.list("", true, 10)).containsExactly("Alpha", "beta");
        assertThat(folders.list("", false, 10)).containsExactly("Alpha", "beta", "notes.txt");
        assertThat(folders.list("", false, 2)).containsExactly("Alpha", "beta");
        assertThat(new UserFolders(files, "missing").list("", true, 10)).isEmpty();
        assertThat(folders.list("notes.txt", false, 10)).isEmpty();

        Path outside = Files.createDirectories(files.resolveSibling(files.getFileName() + "-outside"));
        try {
            Files.createSymbolicLink(evals.resolve("linked"), outside);
        } catch (UnsupportedOperationException | IOException e) {
            assumeTrue(false, "symbolic links not supported");
        }
        assertThat(folders.list("", true, 10)).containsExactly("Alpha", "beta");
        assertThat(folders.list("linked", false, 10)).isEmpty();
    }

    @Test
    void readsBoundedRegularFilesOnly() throws IOException {
        Path evals = Files.createDirectories(files.resolve("evals/one"));
        Files.writeString(evals.resolve("config.json"), "{}");
        Files.write(evals.resolve("big.json"), new byte[2048]);
        UserFolders folders = new UserFolders(files, "evals");
        assertThat(folders.read("one/config.json", 1024)).containsExactly('{', '}');
        assertThat(folders.read("one/big.json", 1024)).isNull();
        assertThat(folders.read("one/missing.json", 1024)).isNull();
        assertThat(folders.read("one", 1024)).isNull();

        Path secret = Files.writeString(files.resolveSibling(files.getFileName() + "-secret.txt"), "secret");
        try {
            Files.createSymbolicLink(evals.resolve("link.json"), secret);
        } catch (UnsupportedOperationException | IOException e) {
            assumeTrue(false, "symbolic links not supported");
        }
        assertThat(folders.read("one/link.json", 1024)).isNull();
    }

    @Test
    void checksExtensions() {
        UserFolders.requireExtension("a/b.WAV", java.util.List.of("wav", "mp3"));
        assertThatThrownBy(() -> UserFolders.requireExtension("a/b.exe", java.util.List.of("wav")))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
