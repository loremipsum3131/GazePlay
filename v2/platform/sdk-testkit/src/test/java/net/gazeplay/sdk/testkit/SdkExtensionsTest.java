package net.gazeplay.sdk.testkit;

import javafx.scene.image.Image;
import javafx.scene.shape.Rectangle;
import net.gazeplay.core.session.GameSession;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GameDescriptor;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.NumberedVariant;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.VariantNumber;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The SDK extensions for the last v1 games: channel of the gaze events, caregiver clicks and file dialogs, data kept
 * for the profile, number chosen with the variant, pause of the background music.
 */
@Tag("fx")
class SdkExtensionsTest {

    private static final Settings SETTINGS = new Settings(Duration.ofMillis(300), 1, 0, 0, false,
        BackgroundStyle.DARK, 100, Locale.ENGLISH);
    private static final Duration WAIT = Duration.ofSeconds(5);
    static final List<String> EVENTS = new CopyOnWriteArrayList<>();
    static final List<Integer> NUMBERS = new CopyOnWriteArrayList<>();
    static final List<Image> IMAGES = new CopyOnWriteArrayList<>();
    static final List<byte[]> FILES = new CopyOnWriteArrayList<>();
    static final List<Optional<String>> LOADED = new CopyOnWriteArrayList<>();
    static final List<Optional<String>> V1_LOADED = new CopyOnWriteArrayList<>();
    static final List<String> ERRORS = new CopyOnWriteArrayList<>();
    static final AtomicInteger CLICKS = new AtomicInteger();

    @TempDir
    Path temp;

    @GazePlayGame(id = "extensions", category = GameCategory.ACTION_REACTION, variants = ExtensionsGame.Level.class)
    public static final class ExtensionsGame implements Game<ExtensionsGame.Level> {

        private static final VariantNumber TRAINS = new VariantNumber("trains", 1, 50, 10);

        /** PLAIN takes no number, COUNTED takes the number of trains. */
        public enum Level implements NumberedVariant {
            PLAIN, COUNTED;

            @Override
            public VariantNumber number() {
                return this == COUNTED ? TRAINS : null;
            }
        }

        @Override
        public void start(GameContext context, Level variant) {
            Rectangle area = new Rectangle(0, 0, 400, 300);
            area.getStyleClass().add("area");
            Rectangle load = new Rectangle(600, 0, 100, 100);
            load.getStyleClass().add("load");
            Rectangle open = new Rectangle(800, 0, 100, 100);
            open.getStyleClass().add("open");
            context.root().getChildren().addAll(area, load, open);
            context.gaze().onGaze(area, (channel, type, x, y) -> EVENTS.add(channel + " " + type));
            context.caregiver().onClick(load, () -> {
                CLICKS.incrementAndGet();
                context.audio().pauseBackgroundMusic();
                context.caregiver().chooseImage("Load", 50, 40, IMAGES::add);
            });
            context.caregiver().onClick(open, () ->
                context.caregiver().chooseFile("Open", "MIDI", List.of("mid", "midi"), FILES::add));
            try {
                context.caregiver().chooseImage("Load", 50, 40, IMAGES::add);
            } catch (IllegalStateException e) {
                ERRORS.add("chooseImage outside a click");
            }
            try {
                NUMBERS.add(context.variantNumber());
            } catch (IllegalStateException e) {
                NUMBERS.add(-1);
            }
            context.storage().load("best", LOADED::add);
            context.storage().loadV1Statistics("space-game", "highscore.dat", V1_LOADED::add);
            context.storage().save("best", "42");
        }
    }

    @BeforeEach
    void reset() {
        EVENTS.clear();
        NUMBERS.clear();
        IMAGES.clear();
        FILES.clear();
        LOADED.clear();
        V1_LOADED.clear();
        ERRORS.clear();
        CLICKS.set(0);
    }

    private static java.util.function.Predicate<javafx.scene.Node> styled(String styleClass) {
        return node -> node.getStyleClass().contains(styleClass);
    }

    @Test
    void gazeEventsTellTheirChannel() {
        try (GameHarness harness = GameHarness.launch(ExtensionsGame.class, ExtensionsGame.Level.PLAIN, SETTINGS)) {
            harness.fixate(styled("area"), Duration.ofMillis(200));
            harness.lookAway();
            harness.waitUntil(() -> EVENTS.contains("EYE_TRACKER EXITED"), WAIT, "the tracker to leave");
            assertThat(EVENTS).contains("EYE_TRACKER ENTERED", "EYE_TRACKER MOVED").doesNotContain("POINTER MOVED");

            EVENTS.clear();
            harness.pointer(styled("area"), GazeEventType.ENTERED, 10, 10);
            harness.pointer(styled("area"), GazeEventType.MOVED, 20, 10);
            harness.pointer(styled("area"), GazeEventType.EXITED, 500, 10);
            assertThat(EVENTS).containsExactly("POINTER ENTERED", "POINTER MOVED", "POINTER EXITED");
        }
    }

    @Test
    void variantNumberIsTheChosenOneWithinItsBounds() {
        try (GameHarness harness = GameHarness.launch(ExtensionsGame.class, ExtensionsGame.Level.PLAIN, SETTINGS,
            GameHarness.Options.DEFAULT.withVariantNumber(12))) {
            assertThat(harness.ended()).isFalse();
            assertThat(NUMBERS).containsExactly(-1);
        }
        try (GameHarness harness = GameHarness.launch(ExtensionsGame.class, ExtensionsGame.Level.COUNTED, SETTINGS)) {
            assertThat(harness.ended()).isFalse();
            assertThat(NUMBERS).containsExactly(-1, 10);
        }
        try (GameHarness harness = GameHarness.launch(ExtensionsGame.class, ExtensionsGame.Level.COUNTED, SETTINGS,
            GameHarness.Options.DEFAULT.withVariantNumber(99))) {
            assertThat(harness.ended()).isFalse();
            assertThat(NUMBERS).containsExactly(-1, 10, 50);
        }
    }

    /** Every variant that takes a number takes the same one. */
    public enum Mixed implements NumberedVariant {
        A, B;

        @Override
        public VariantNumber number() {
            return new VariantNumber("n", 1, this == A ? 5 : 6, 1);
        }
    }

    @GazePlayGame(id = "mixed", category = GameCategory.ACTION_REACTION, variants = Mixed.class)
    public static final class MixedGame implements Game<Mixed> {
        @Override
        public void start(GameContext context, Mixed variant) {
            context.endGame();
        }
    }

    @Test
    void variantNumbersAreCheckedWithTheDescriptor() {
        assertThatThrownBy(() -> GameDescriptor.of(MixedGame.class)).isInstanceOf(IllegalArgumentException.class);
        GameDescriptor game = GameDescriptor.of(ExtensionsGame.class);
        assertThat(game.variantNumber()).contains(new VariantNumber("trains", 1, 50, 10));
        assertThat(GameDescriptor.takesNumber(ExtensionsGame.Level.PLAIN)).isFalse();
        assertThat(GameDescriptor.takesNumber(ExtensionsGame.Level.COUNTED)).isTrue();
        assertThatThrownBy(() -> new VariantNumber("trains", 5, 4, 5)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new VariantNumber("trains", 1, 4, 5)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new VariantNumber("a b", 1, 4, 2)).isInstanceOf(IllegalArgumentException.class);
    }

    private Path png() throws IOException {
        Path file = temp.resolve("drawing.png");
        ImageIO.write(new BufferedImage(200, 100, BufferedImage.TYPE_INT_RGB), "png", file.toFile());
        return file;
    }

    @Test
    void caregiverClickOpensTheFileDialogAndHandsTheImageDecodedAtSize() throws IOException {
        Path png = png();
        AtomicInteger pauses = new AtomicInteger();
        AtomicInteger resumes = new AtomicInteger();
        try (GameHarness harness = GameHarness.launch(ExtensionsGame.class, ExtensionsGame.Level.PLAIN, SETTINGS,
            GameHarness.Options.DEFAULT.withChosenFile(png))) {
            assertThat(ERRORS).containsExactly("chooseImage outside a click");
            assertThat(harness.fileDialogs()).isZero();
            FxToolkit.run(() -> ((GameSession) harness.context()).setBackgroundMusic(() -> {
                pauses.incrementAndGet();
                return resumes::incrementAndGet;
            }));

            // The second click of a double click on the variant tile: ignored.
            harness.click(styled("load"));
            assertThat(CLICKS).hasValue(0);
            harness.waitFor(Duration.ofMillis(450));

            harness.click(styled("load"));
            assertThat(CLICKS).hasValue(1);
            assertThat(harness.fileDialogs()).isEqualTo(1);
            harness.waitUntil(() -> !IMAGES.isEmpty(), WAIT, "the chosen image");
            Image image = IMAGES.get(0);
            // Natural proportions (2:1) kept within 50 x 40.
            assertThat(image.getWidth()).isEqualTo(50);
            assertThat(image.getHeight()).isEqualTo(25);
            assertThat(pauses).hasValue(1);
            assertThat(resumes).hasValue(0);

            // Paused once only.
            harness.click(styled("load"));
            assertThat(pauses).hasValue(1);
        }
        // The music resumes when the game ends.
        assertThat(resumes).hasValue(1);
    }

    @Test
    void chosenFileIsReadInTheBackgroundAndUnusableFilesAreDropped() throws IOException {
        Path midi = Files.write(temp.resolve("song.mid"), new byte[] {'M', 'T', 'h', 'd'});
        try (GameHarness harness = GameHarness.launch(ExtensionsGame.class, ExtensionsGame.Level.PLAIN, SETTINGS,
            GameHarness.Options.DEFAULT.withChosenFile(midi))) {
            harness.waitFor(Duration.ofMillis(450));
            harness.click(styled("open"));
            harness.waitUntil(() -> !FILES.isEmpty(), WAIT, "the chosen file");
            assertThat(FILES.get(0)).containsExactly('M', 'T', 'h', 'd');
        }
        // Not a picture: nothing is handed to the game.
        try (GameHarness harness = GameHarness.launch(ExtensionsGame.class, ExtensionsGame.Level.PLAIN, SETTINGS,
            GameHarness.Options.DEFAULT.withChosenFile(midi))) {
            harness.waitFor(Duration.ofMillis(450));
            harness.click(styled("load"));
            harness.waitFor(Duration.ofMillis(300));
            assertThat(IMAGES).isEmpty();
        }
        // Cancelled: nothing either.
        try (GameHarness harness = GameHarness.launch(ExtensionsGame.class, ExtensionsGame.Level.PLAIN, SETTINGS)) {
            harness.waitFor(Duration.ofMillis(450));
            harness.click(styled("open"));
            assertThat(harness.fileDialogs()).isEqualTo(1);
            harness.waitFor(Duration.ofMillis(300));
            assertThat(FILES).hasSize(1);
        }
    }

    @Test
    void clicksOfAGazeDrivenCursorAreIgnored() throws IOException {
        try (GameHarness harness = GameHarness.launch(ExtensionsGame.class, ExtensionsGame.Level.PLAIN, SETTINGS,
            GameHarness.Options.DEFAULT.withChosenFile(png()).withGazeDrivenCursor())) {
            harness.waitFor(Duration.ofMillis(450));
            harness.click(styled("load"));
            assertThat(CLICKS).hasValue(0);
            assertThat(harness.fileDialogs()).isZero();
        }
    }

    @Test
    void storageKeepsTheDataOfTheProfileFromOneGameToTheNext() throws IOException {
        Path profile = temp.resolve("GazePlay/profiles/lea");
        Files.createDirectories(profile.resolve("statistics/space-game"));
        Files.writeString(profile.resolve("statistics/space-game/highscore.dat"), "5:9:12:");
        try (GameHarness harness = GameHarness.launch(ExtensionsGame.class, ExtensionsGame.Level.PLAIN, SETTINGS,
            GameHarness.Options.DEFAULT.withProfileDirectory(profile))) {
            harness.waitUntil(() -> LOADED.size() == 1 && V1_LOADED.size() == 1, WAIT, "the data");
            assertThat(LOADED).containsExactly(Optional.empty());
            assertThat(V1_LOADED).containsExactly(Optional.of("5:9:12:"));
        }
        assertThat(profile.resolve("data/extensions/best.txt")).hasContent("42");
        try (GameHarness harness = GameHarness.launch(ExtensionsGame.class, ExtensionsGame.Level.PLAIN, SETTINGS,
            GameHarness.Options.DEFAULT.withProfileDirectory(profile))) {
            harness.waitUntil(() -> LOADED.size() == 2 && V1_LOADED.size() == 2, WAIT, "the data of the previous game");
            assertThat(LOADED.get(1)).contains("42");
        }
        // Without a profile (harness default): in memory, for the game only.
        try (GameHarness harness = GameHarness.launch(ExtensionsGame.class, ExtensionsGame.Level.PLAIN, SETTINGS)) {
            harness.waitUntil(() -> LOADED.size() == 3 && V1_LOADED.size() == 3, WAIT, "the data");
            assertThat(LOADED.get(2)).isEmpty();
            assertThat(V1_LOADED.get(2)).isEmpty();
        }
    }
}
