package net.gazeplay.core.session;

import javafx.scene.image.Image;
import net.gazeplay.core.files.UserFolders;
import net.gazeplay.sdk.testkit.FxToolkit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** The user's files of a session: the game is always answered, texts of Windows editors, pictures read once. */
@Tag("fx")
class SessionUserFilesTest {

    @TempDir
    Path temp;

    private final ExecutorService worker = SessionUserFiles.newWorker();
    private final List<Object> results = new CopyOnWriteArrayList<>();

    @AfterEach
    void stop() {
        worker.shutdownNow();
    }

    private SessionUserFiles files(java.util.function.Supplier<UserFolders> lookup) {
        FxToolkit.ensureStarted();
        return new SessionUserFiles(lookup, 0, () -> true, () -> worker, new ArrayList<>());
    }

    private void waitFor(int count) throws InterruptedException {
        for (int i = 0; i < 250 && results.size() < count; i++) {
            TimeUnit.MILLISECONDS.sleep(20);
        }
        assertThat(results).hasSize(count);
    }

    @Test
    void anUnexpectedFailureStillAnswersTheGameWithNothing() throws Exception {
        SessionUserFiles failing = files(() -> {
            throw new IllegalStateException("broken");
        });
        FxToolkit.run(() -> {
            failing.list("images", results::add);
            failing.readText("questions.csv", results::add);
            failing.readLegacyText("questions.csv", results::add);
            failing.image("images/a.png", 10, 10, results::add);
            failing.sound("sounds/a.wav", results::add);
        });
        waitFor(5);
        assertThat(results).containsExactly(List.of(), Optional.empty(), Optional.empty(), Optional.empty(),
            Optional.empty());
    }

    @Test
    void aWindowsTextIsReadAsWindows1252OnlyWhenAsked() throws Exception {
        Path folder = Files.createDirectories(temp.resolve("where-is-it"));
        Files.write(folder.resolve("questions.csv"), ",fra\nbus,Où est le bus ?\n".getBytes(Charset.forName("windows-1252")));
        Files.writeString(folder.resolve("utf8.csv"), "﻿,fra\nbus,Où est le bus ?\n");
        SessionUserFiles files = files(() -> UserFolders.at(folder));
        FxToolkit.run(() -> {
            files.readText("questions.csv", results::add);
            files.readLegacyText("questions.csv", results::add);
            files.readLegacyText("utf8.csv", results::add);
        });
        waitFor(3);
        assertThat(results).containsExactly(Optional.empty(), Optional.of(",fra\nbus,Où est le bus ?\n"),
            Optional.of(",fra\nbus,Où est le bus ?\n"));
    }

    @Test
    void picturesAreDecodedFromTheBytesReadOnce() throws Exception {
        Path folder = Files.createDirectories(temp.resolve("where-is-it/images"));
        ImageIO.write(new BufferedImage(40, 20, BufferedImage.TYPE_INT_RGB), "png", folder.resolve("a.png").toFile());
        Files.writeString(folder.resolve("fake.png"), "not a picture");
        SessionUserFiles files = files(() -> UserFolders.at(temp.resolve("where-is-it")));
        FxToolkit.run(() -> {
            files.image("images/a.png", 20, 20, results::add);
            files.image("images/fake.png", 20, 20, results::add);
            files.image("images/missing.png", 20, 20, results::add);
        });
        waitFor(3);
        Image image = (Image) ((Optional<?>) results.get(0)).orElseThrow();
        assertThat(image.getWidth()).isEqualTo(20);
        assertThat(image.getHeight()).isEqualTo(10);
        assertThat(results.subList(1, 3)).containsExactly(Optional.empty(), Optional.empty());
    }
}
