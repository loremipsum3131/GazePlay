package net.gazeplay.games.pianosight;

import javafx.scene.Node;
import javafx.scene.paint.Paint;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Shape;
import net.gazeplay.games.pianosight.logic.PianoRules;
import net.gazeplay.games.pianosight.logic.Song;
import net.gazeplay.games.pianosight.logic.Songs;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;

/** Plays both variants with a simulated gaze on the tiles, opens a MIDI file as the caregiver, checks for leaks. */
@Tag("fx")
class PianoGameSmokeTest {

    private static final Settings SETTINGS = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK,
        100, Locale.ENGLISH);
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private static Predicate<Node> tile(int index) {
        return node -> node.getStyleClass().contains(PianoGame.TILE_STYLE + "-" + index);
    }

    private static boolean isOpen(Node node) {
        return node.getStyleClass().contains(PianoGame.OPEN_STYLE);
    }

    @Test
    void inFreePlayEachFixationOnATilePlaysAndBursts() {
        try (GameHarness harness = GameHarness.launch(PianoGame.class, PianoVariant.FREEPLAY, SETTINGS)) {
            assertThat(litTiles(harness)).isZero();
            lookAtTile(harness, 1, Duration.ofMillis(700));
            assertThat(harness.goalsReached()).isEqualTo(1);
            harness.waitUntil(() -> fragmentShown(harness), TIMEOUT, "the fragments to burst");
            harness.lookAway();
            // v1: the eye tracker on a black tile is on the white tile under it too, and both play.
            lookAtTile(harness, 9, Duration.ofMillis(700));
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(3);
            // A short glance plays nothing; a hidden black tile never plays (only the white one under it).
            lookAtTile(harness, 3, Duration.ofMillis(150));
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(3);
            lookAtTile(harness, 8, Duration.ofMillis(700));
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(4);
        }
    }

    @Test
    void withInstructionsTheLitTilesFollowTheSong() {
        PianoRules expected = new PianoRules(true);
        expected.load(river());
        try (GameHarness harness = GameHarness.launch(PianoGame.class, PianoVariant.NORMAL, SETTINGS)) {
            int goals = harness.context().stats().goalsToReach();
            assertThat(goals).isEqualTo(river().noteCount());
            int first = expected.expected();
            assertThat(fill(harness, first)).isEqualTo(PianoGame.TILE_COLOR);
            assertThat(litTiles(harness)).isEqualTo(1);

            // Another tile looks pressed while the pointer is over it, and plays nothing.
            int other = first == 0 ? 1 : 0;
            harness.pointer(tile(other), GazeEventType.ENTERED, 1, 1);
            assertThat(fill(harness, other)).isNotEqualTo(PianoGame.TILE_COLOR).isNotEqualTo(normalFill(other));
            harness.pointer(tile(other), GazeEventType.EXITED, 1, 1);
            assertThat(fill(harness, other)).isEqualTo(normalFill(other));

            lookAtTile(harness, first, Duration.ofMillis(700));
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(1);
            expected.enterTile(first);
            expected.finishTile(first);
            expected.exitTile(first);
            if (expected.circleLit()) {
                assertThat(circleOpacity(harness)).isEqualTo(1);
            } else {
                assertThat(fill(harness, expected.expected())).isEqualTo(PianoGame.TILE_COLOR);
                assertThat(fill(harness, first)).isEqualTo(normalFill(first));
            }
        }
    }

    @Test
    void theCaregiverOpensAMidiFileByClick(@TempDir Path folder) throws IOException {
        Path midi = folder.resolve("song.mid");
        // E then F: tile 4 (pitch class of the first note), then tile 3.
        Files.write(midi, Songs.file(64, 65));
        try (GameHarness harness = GameHarness.launch(PianoGame.class, PianoVariant.NORMAL, SETTINGS,
            GameHarness.Options.DEFAULT.withChosenFile(midi))) {
            int before = harness.context().stats().goalsToReach();
            // Clicks are ignored for 400 ms after the launch.
            harness.waitFor(Duration.ofMillis(600));
            harness.click(PianoGameSmokeTest::isOpen);
            harness.waitUntil(() -> harness.fileDialogs() == 1, TIMEOUT, "the file dialog");
            harness.waitUntil(() -> fill(harness, 4).equals(PianoGame.TILE_COLOR), TIMEOUT, "the song to load");
            assertThat(litTiles(harness)).isEqualTo(1);
            assertThat(harness.context().stats().goalsToReach()).isEqualTo(before + 2);
            lookAtTile(harness, 4, Duration.ofMillis(700));
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(1);
            assertThat(fill(harness, 3)).isEqualTo(PianoGame.TILE_COLOR);
        }
    }

    @Test
    void theOpenButtonDoesNothingWithAGazeDrivenCursorNorByGaze(@TempDir Path folder) throws IOException {
        Path midi = folder.resolve("song.mid");
        Files.write(midi, Songs.file(64, 65));
        try (GameHarness harness = GameHarness.launch(PianoGame.class, PianoVariant.NORMAL, SETTINGS,
            GameHarness.Options.DEFAULT.withChosenFile(midi).withGazeDrivenCursor())) {
            harness.waitFor(Duration.ofMillis(600));
            harness.click(PianoGameSmokeTest::isOpen);
            harness.fixate(PianoGameSmokeTest::isOpen, Duration.ofMillis(900));
            harness.lookAway();
            assertThat(harness.fileDialogs()).isZero();
            assertThat(fill(harness, 4)).isNotEqualTo(PianoGame.TILE_COLOR);
        }
    }

    private static Song river() {
        try (InputStream in = PianoGameSmokeTest.class.getResourceAsStream("/games/" + "pianosight/"
            + PianoGame.DEFAULT_SONG)) {
            return Song.read(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (javax.sound.midi.InvalidMidiDataException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Paint normalFill(int tile) {
        return tile < 7 ? javafx.scene.paint.Color.GHOSTWHITE : javafx.scene.paint.Color.BLACK;
    }

    private static Paint fill(GameHarness harness, int index) {
        Shape shape = (Shape) harness.find(tile(index));
        return FxToolkit.call(shape::getFill);
    }

    private static int litTiles(GameHarness harness) {
        int lit = 0;
        for (int i = 0; i < PianoRules.TILES; i++) {
            if (fill(harness, i).equals(PianoGame.TILE_COLOR)) {
                lit++;
            }
        }
        return lit;
    }

    private static double circleOpacity(GameHarness harness) {
        Circle circle = (Circle) harness.find(node -> node.getStyleClass().contains(PianoGame.CIRCLE_STYLE));
        return FxToolkit.call(circle::getOpacity);
    }

    /**
     * Looks at the middle of tile {@code index} (1280 x 800 window: centre (640, 363.6), inner radius 200, white tiles
     * up to 347.8, black ones, drawn over them, up to 296.3), as v1 {@code createArc} draws it: the outer part of
     * a white tile, which no black tile covers, or a black tile.
     */
    private static void lookAtTile(GameHarness harness, int index, Duration duration) {
        double height = 800;
        boolean white = index < 7;
        double angle = white ? 360d / 7d : 360d / 14d;
        double origin = white ? -90 + 720d / 7d : -90 + 720d / 7d + 2 * angle + angle / 2;
        // A black tile lies across the border of two white tiles: look at its first three quarters, over one of them.
        double middle = Math.toRadians(index * 360d / 7d - origin + angle * (white ? 0.5 : 0.75));
        double radius = white ? (height / 2.7 + height / 2.3) / 2 : (height / 4 + height / 2.7) / 2;
        harness.fixatePoint(tile(index), 640 + radius * Math.cos(middle), height / 2.2 - radius * Math.sin(middle),
            duration);
    }

    private static boolean fragmentShown(GameHarness harness) {
        Node fragment = harness.find(node -> node.getStyleClass().contains(PianoGame.FRAGMENT_STYLE));
        return FxToolkit.call(() -> fragment.getOpacity() > 0);
    }
}
