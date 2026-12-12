package net.gazeplay.core.data;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Data of the games of one profile (ADR-0014): confined, atomic, in order, tolerant of corrupt files. */
@SuppressWarnings("FutureReturnValueIgnored") // saves are checked by reading back
class GameDataStoreTest {

    @TempDir
    Path temp;

    private GameDataStore store;

    private GameDataStore open(Path profile) {
        store = new GameDataStore(profile);
        return store;
    }

    @AfterEach
    void close() {
        if (store != null) {
            store.close();
        }
    }

    private static Optional<String> get(java.util.concurrent.CompletableFuture<Optional<String>> future)
        throws Exception {
        return future.get(10, TimeUnit.SECONDS);
    }

    @Test
    void readsTheFolderOfAV1SettingWithoutWritingAnything() throws Exception {
        Path profile = Files.createDirectories(temp.resolve("GazePlay"));
        GameDataStore data = open(profile);
        assertThat(data.loadV1Folder("WHERE_IS_IT_DIR").get(10, TimeUnit.SECONDS)).isEmpty();

        Path folder = Files.createDirectories(temp.resolve("Où est-ce"));
        java.util.Properties settings = new java.util.Properties();
        settings.setProperty("WHERE_IS_IT_DIR", folder.toAbsolutePath() + "/sub/..");
        settings.setProperty("EMPTY", " ");
        settings.setProperty("RELATIVE", "data/whereisit");
        Path missing = temp.resolve("missing").toAbsolutePath();
        settings.setProperty("MISSING", missing.toString());
        Path file = Files.writeString(temp.resolve("file.txt"), "x").toAbsolutePath();
        settings.setProperty("FILE", file.toString());
        settings.setProperty("UNC", "\\\\host\\share\\where-is-it");
        settings.setProperty("UNC_V1", "//host/share/where-is-it");
        settings.setProperty("DEVICE", "\\\\?\\C:\\where-is-it");
        settings.setProperty("DEVICE_DOT", "\\\\.\\pipe\\x");
        settings.setProperty("ROOT", temp.getRoot().toString());
        try (java.io.Writer out = Files.newBufferedWriter(profile.resolve("GazePlay.properties"),
            StandardCharsets.ISO_8859_1)) {
            settings.store(out, null);
        }
        byte[] before = Files.readAllBytes(profile.resolve("GazePlay.properties"));

        // Anywhere, as v1 allows it (as FILE_DIR), normalized.
        assertThat(data.loadV1Folder("WHERE_IS_IT_DIR").get(10, TimeUnit.SECONDS))
            .contains(folder.toAbsolutePath().normalize());
        // Network and device paths are never contacted, a whole volume never offered.
        for (String unusable : new String[] {"EMPTY", "RELATIVE", "ABSENT", "UNC", "UNC_V1", "DEVICE", "DEVICE_DOT",
            "ROOT"}) {
            assertThat(data.loadV1Folder(unusable).get(10, TimeUnit.SECONDS)).as(unusable).isEmpty();
        }
        // The folder itself is not looked at on the store's thread: the caller checks it on its own.
        assertThat(data.loadV1Folder("MISSING").get(10, TimeUnit.SECONDS)).contains(missing);
        assertThat(net.gazeplay.core.files.UserFolders.isFolder(missing)).isFalse();
        assertThat(net.gazeplay.core.files.UserFolders.isFolder(file)).isFalse();
        assertThat(net.gazeplay.core.files.UserFolders.isFolder(folder)).isTrue();
        assertThat(GameDataStore.isNetworkOrDevicePath("\\\\host\\share")).isTrue();
        assertThat(GameDataStore.isNetworkOrDevicePath("/\\host")).isTrue();
        assertThat(GameDataStore.isNetworkOrDevicePath("C:\\Users\\Léo\\where-is-it")).isFalse();
        assertThat(GameDataStore.isNetworkOrDevicePath("C:/Users/Léo/where-is-it")).isFalse();
        assertThat(GameDataStore.isNetworkOrDevicePath("/home/leo/where-is-it")).isFalse();
        assertThatThrownBy(() -> data.loadV1Folder("where_is_it_dir")).isInstanceOf(IllegalArgumentException.class);
        assertThat(Files.readAllBytes(profile.resolve("GazePlay.properties"))).isEqualTo(before);
        assertThat(profile.resolve("data")).doesNotExist();
    }

    @Test
    void savesUnderDataOfTheGameAndReadsItBackInOrder() throws Exception {
        Path profile = temp.resolve("GazePlay");
        GameDataStore data = open(profile);
        assertThat(get(data.load("biboulejump", "highscores"))).isEmpty();
        assertThat(profile).doesNotExist();

        data.save("biboulejump", "highscores", "12:40:300");
        // Asked after the save, on the same thread: reads what was saved.
        assertThat(get(data.load("biboulejump", "highscores"))).contains("12:40:300");
        Path file = profile.resolve("data/biboulejump/highscores.txt");
        assertThat(file).hasContent("12:40:300");

        data.save("biboulejump", "highscores", "é 漢字");
        assertThat(get(data.load("biboulejump", "highscores"))).contains("é 漢字");
        assertThat(get(data.load("space", "highscores"))).isEmpty();
        // No temporary file left behind.
        try (var files = Files.list(file.getParent())) {
            assertThat(files.map(path -> path.getFileName().toString())).containsExactly("highscores.txt");
        }
    }

    @Test
    void pendingWritesCompleteWhenClosed() throws IOException {
        Path profile = temp.resolve("profile");
        GameDataStore data = new GameDataStore(profile);
        for (int i = 0; i < 20; i++) {
            data.save("space", "highscore", Integer.toString(i));
        }
        data.close();
        assertThat(profile.resolve("data/space/highscore.txt")).hasContent("19");
        assertThat(data.load("space", "highscore")).isCompletedExceptionally();
    }

    @Test
    void corruptTooLargeOrNonRegularFilesReadAsNothing() throws Exception {
        Path profile = temp.resolve("GazePlay");
        Path folder = Files.createDirectories(profile.resolve("data/space"));
        Files.write(folder.resolve("bad.txt"), new byte[] {(byte) 0xC3, (byte) 0x28});
        Files.write(folder.resolve("big.txt"), new byte[(int) GameDataStore.MAX_FILE_BYTES + 1]);
        Files.createDirectories(folder.resolve("dir.txt"));
        GameDataStore data = open(profile);
        assertThat(get(data.load("space", "bad"))).isEmpty();
        assertThat(get(data.load("space", "big"))).isEmpty();
        assertThat(get(data.load("space", "dir"))).isEmpty();
        // A corrupt file is replaced by the next save.
        data.save("space", "bad", "3");
        assertThat(get(data.load("space", "bad"))).contains("3");
    }

    @Test
    void namesAreCheckedBeforeAnyFileIsTouched() {
        GameDataStore data = open(temp.resolve("GazePlay"));
        assertThatThrownBy(() -> data.load("space", "../x")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> data.load("space", "A")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> data.load("space", "")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> data.save("../space", "k", "")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> data.save("space", "k", "x".repeat(net.gazeplay.sdk.GameStorage.MAX_CHARS + 1)))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> data.loadV1Statistics("..", "highscore.dat"))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> data.loadV1Statistics("space-game", "a/b"))
            .isInstanceOf(IllegalArgumentException.class);
        assertThat(temp.resolve("GazePlay")).doesNotExist();
    }

    @Test
    void linksBelowTheProfileAreNeverFollowed() throws Exception {
        Path profile = Files.createDirectories(temp.resolve("GazePlay"));
        Path elsewhere = Files.createDirectories(temp.resolve("elsewhere"));
        Files.writeString(elsewhere.resolve("highscores.txt"), "secret");
        try {
            Files.createSymbolicLink(Files.createDirectories(profile.resolve("data")).resolve("biboulejump"), elsewhere);
        } catch (UnsupportedOperationException | IOException e) {
            assumeTrue(false, "symbolic links not supported here");
        }
        GameDataStore data = open(profile);
        assertThat(get(data.load("biboulejump", "highscores"))).isEmpty();
        data.save("biboulejump", "highscores", "1");
        data.close();
        store = null;
        assertThat(elsewhere.resolve("highscores.txt")).hasContent("secret");
    }

    @Test
    void aProfileFolderThatIsALinkIsFollowedAsInV1() throws Exception {
        Path real = Files.createDirectories(temp.resolve("disk/profile"));
        Path profiles = Files.createDirectories(temp.resolve("GazePlay/profiles"));
        Path link;
        try {
            link = Files.createSymbolicLink(profiles.resolve("lea"), real);
        } catch (UnsupportedOperationException | IOException e) {
            assumeTrue(false, "symbolic links not supported here");
            return;
        }
        GameDataStore data = open(link);
        data.save("space", "highscore", "7");
        assertThat(get(data.load("space", "highscore"))).contains("7");
        assertThat(real.resolve("data/space/highscore.txt")).hasContent("7");
    }

    @Test
    void readsV1HighScoresWithoutChangingThem() throws Exception {
        Path profile = temp.resolve("GazePlay/profiles/lea");
        Path v1 = Files.createDirectories(profile.resolve("statistics/biboule-jump")).resolve("highscores.dat");
        Files.writeString(v1, "10:25:31:", StandardCharsets.UTF_8);
        long modified = Files.getLastModifiedTime(v1).toMillis();
        GameDataStore data = open(profile);
        assertThat(get(data.loadV1Statistics("biboule-jump", "highscores.dat"))).contains("10:25:31:");
        assertThat(get(data.loadV1Statistics("space-game", "highscore.dat"))).isEmpty();
        assertThat(v1).hasContent("10:25:31:");
        assertThat(Files.getLastModifiedTime(v1).toMillis()).isEqualTo(modified);
    }
}
