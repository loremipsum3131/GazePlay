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
    void theFolderChosenWithTheVariantStaysConfinedToTheFilesDirectory() throws IOException {
        Path set = Files.createDirectories(files.resolve("whereisit/Ma maison/images/bus"));
        Files.writeString(set.resolve("bus.png"), "x");
        UserFolders chosen = new UserFolders(files, "whereisit").folder("Ma maison");
        assertThat(chosen.resolve("")).isEqualTo(files.toAbsolutePath().resolve("whereisit/Ma maison"));
        assertThat(chosen.list("images", true, 10)).containsExactly("bus");
        assertThat(chosen.read("images/bus/bus.png", 10)).containsExactly('x');
        for (String invalid : new String[] {"..", ".hidden", "a/b", ""}) {
            assertThatThrownBy(() -> new UserFolders(files, "whereisit").folder(invalid)).as(invalid)
                .isInstanceOf(IllegalArgumentException.class);
        }
        assertThatThrownBy(() -> chosen.resolve("../Autre/x.png")).isInstanceOf(IllegalArgumentException.class);

        // The chosen folder itself may not be a link out of the files directory.
        Path outside = Files.createDirectories(files.resolveSibling(files.getFileName() + "-set"));
        Files.writeString(outside.resolve("questions.csv"), "secret");
        try {
            Files.createSymbolicLink(files.resolve("whereisit/linked"), outside);
        } catch (UnsupportedOperationException | IOException e) {
            assumeTrue(false, "symbolic links not supported");
        }
        assertThat(new UserFolders(files, "whereisit").folder("linked").read("questions.csv", 100)).isNull();
    }

    @Test
    void aV1FolderIsReadAsTheFilesDirectoryIs() throws IOException {
        // v1 WHERE_IS_IT_DIR: anywhere, and may itself be a link (as FILE_DIR); nothing below it may be.
        Path real = Files.createDirectories(files.resolve("real where-is-it"));
        Files.createDirectories(real.resolve("images/bus"));
        Files.writeString(real.resolve("questions.csv"), ",fra");
        Path secret = Files.writeString(files.resolve("secret.txt"), "secret");
        Path linked = files.resolve("linked where-is-it");
        try {
            Files.createSymbolicLink(linked, real);
            Files.createSymbolicLink(real.resolve("link.csv"), secret);
        } catch (UnsupportedOperationException | IOException e) {
            assumeTrue(false, "symbolic links not supported");
        }
        for (Path folder : new Path[] {real, linked}) {
            UserFolders v1 = UserFolders.at(folder);
            assertThat(v1.list("", false, 10)).containsExactly("images", "questions.csv");
            assertThat(v1.read("questions.csv", 100)).containsExactly(',', 'f', 'r', 'a');
            assertThat(v1.read("link.csv", 100)).isNull();
            assertThatThrownBy(() -> v1.resolve("../secret.txt")).isInstanceOf(IllegalArgumentException.class);
        }
        assertThatThrownBy(() -> UserFolders.at(Path.of("relative"))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theLogsNeverNameTheFolderOfTheUser() throws IOException {
        // A path names the user (C:\Users\Léo\...): only file names and exception classes are logged.
        Path v1 = Files.createDirectories(files.resolve("Léo/where-is-it"));
        Path outside = Files.createDirectories(files.resolve("outside"));
        Files.writeString(outside.resolve("secret.csv"), "x");
        try {
            Files.createSymbolicLink(v1.resolve("questions.csv"), outside.resolve("secret.csv"));
            Files.createSymbolicLink(v1.resolve("images"), outside);
        } catch (UnsupportedOperationException | IOException e) {
            assumeTrue(false, "symbolic links not supported");
        }
        ch.qos.logback.classic.Logger root = (ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory
            .getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
        ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent> logs =
            new ch.qos.logback.core.read.ListAppender<>();
        logs.start();
        root.addAppender(logs);
        try {
            UserFolders folder = UserFolders.at(v1);
            assertThat(folder.read("questions.csv", 100)).isNull();
            assertThat(folder.list("images", false, 10)).isEmpty();
            assertThat(folder.regularFile("images/secret.csv", 100)).isNull();
        } finally {
            root.detachAppender(logs);
        }
        assertThat(logs.list).isNotEmpty();
        for (ch.qos.logback.classic.spi.ILoggingEvent event : logs.list) {
            String logged = event.getFormattedMessage()
                + (event.getThrowableProxy() == null ? "" : event.getThrowableProxy().getMessage());
            assertThat(logged).doesNotContain(files.toString()).doesNotContain("Léo");
        }
        assertThatThrownBy(() -> ConfinedPaths.requireNoLinkBelow(v1, v1.resolve("images/secret.csv")))
            .isInstanceOf(IOException.class)
            .satisfies(e -> assertThat(e.getMessage()).doesNotContain(files.toString()).doesNotContain("Léo"));
    }

    @Test
    void checksExtensions() {
        UserFolders.requireExtension("a/b.WAV", java.util.List.of("wav", "mp3"));
        assertThatThrownBy(() -> UserFolders.requireExtension("a/b.exe", java.util.List.of("wav")))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
