package net.gazeplay.games.colors;

import javafx.scene.Node;
import javafx.scene.image.Image;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import net.gazeplay.games.colors.logic.Gallery;
import net.gazeplay.games.colors.logic.Palette;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.NoVariant;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Colours the pictures with a simulated gaze (paint bucket, colours, custom colours in their modal layer, stop
 * button, previous / next), plays the caregiver (load, save, print, kept picture) and checks for leaks.
 */
@Tag("fx")
class ColorsGameSmokeTest {

    private static final Settings SETTINGS = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK,
        100, Locale.ENGLISH);
    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    /** Long enough for a fixation of 400 ms, too short for two. */
    private static final Duration FIXATION = Duration.ofMillis(700);
    /** A v1 button: 300 ms, then the fixation. */
    private static final Duration BUTTON_FIXATION = Duration.ofSeconds(1);
    /** The pixel looked at: the white background on the left of the flower (720 x 789). */
    private static final int PIXEL_X = 5;
    private static final int PIXEL_Y = 400;
    private static final int RED = Palette.TOOL_BOX.get(0);
    private static final int BLUE = Palette.TOOL_BOX.get(1);

    private static Predicate<Node> style(String style) {
        return node -> node.getStyleClass().contains(style);
    }

    @Test
    void aFixationOnTheFlowerFillsItsZoneOncePerPlace() {
        try (GameHarness harness = GameHarness.launch(ColorsGame.class, NoVariant.DEFAULT, SETTINGS)) {
            waitForPicture(harness, 720);
            assertThat(pixel(harness, PIXEL_X, PIXEL_Y)).isEqualTo(0xFFFFFFFF);
            lookAtPixel(harness, PIXEL_X, PIXEL_Y, Duration.ofMillis(1500));
            assertThat(pixel(harness, PIXEL_X, PIXEL_Y)).isEqualTo(RED);
            // The zone is filled once: the gaze has to move 25 px away or leave to fill again.
            assertThat(harness.goalsReached()).isEqualTo(1);
            harness.lookAway();

            // Another colour, then the same place.
            harness.fixate(style(ToolBox.BOX_STYLE + 1), FIXATION);
            harness.lookAway();
            lookAtPixel(harness, PIXEL_X, PIXEL_Y, FIXATION);
            harness.lookAway();
            assertThat(pixel(harness, PIXEL_X, PIXEL_Y)).isEqualTo(BLUE);
            assertThat(harness.goalsReached()).isEqualTo(2);

            // A short glance fills nothing.
            harness.fixate(style(ToolBox.BOX_STYLE + 0), Duration.ofMillis(150));
            harness.lookAway();
            lookAtPixel(harness, PIXEL_X, PIXEL_Y, FIXATION);
            harness.lookAway();
            assertThat(pixel(harness, PIXEL_X, PIXEL_Y)).isEqualTo(BLUE);
            assertThat(harness.goalsReached()).isEqualTo(2);
        }
    }

    @Test
    void theStopButtonStopsAndResumesTheColouring() {
        try (GameHarness harness = GameHarness.launch(ColorsGame.class, NoVariant.DEFAULT, SETTINGS)) {
            waitForPicture(harness, 720);
            harness.fixate(style(ToolBox.COLORIZE_STYLE), FIXATION);
            harness.lookAway();
            assertThat(visible(harness, ToolBox.STOP_COLORIZE_STYLE)).isTrue();
            assertThat(visible(harness, ToolBox.COLORIZE_STYLE)).isFalse();
            lookAtPixel(harness, PIXEL_X, PIXEL_Y, FIXATION);
            harness.lookAway();
            assertThat(pixel(harness, PIXEL_X, PIXEL_Y)).isEqualTo(0xFFFFFFFF);
            assertThat(harness.goalsReached()).isZero();

            harness.fixate(style(ToolBox.STOP_COLORIZE_STYLE), FIXATION);
            harness.lookAway();
            assertThat(visible(harness, ToolBox.COLORIZE_STYLE)).isTrue();
            lookAtPixel(harness, PIXEL_X, PIXEL_Y, FIXATION);
            harness.lookAway();
            assertThat(pixel(harness, PIXEL_X, PIXEL_Y)).isEqualTo(RED);
        }
    }

    @Test
    void customColoursOpenInAModalLayer() {
        try (GameHarness harness = GameHarness.launch(ColorsGame.class, NoVariant.DEFAULT, SETTINGS)) {
            waitForPicture(harness, 720);
            assertThat(present(harness, ToolBox.LAYER_STYLE)).isFalse();
            harness.fixate(style(ToolBox.CUSTOM_BUTTON_STYLE), FIXATION);
            harness.lookAway();
            assertThat(present(harness, ToolBox.LAYER_STYLE)).isTrue();
            // The game behind no longer reacts to the gaze, and the colouring stops meanwhile (v1).
            assertThat(boxDisabled(harness, ToolBox.BOX_STYLE + 2)).isTrue();
            assertThat(visible(harness, ToolBox.STOP_COLORIZE_STYLE)).isTrue();
            // The stop button, under the dimmed part of the layer, is disabled too.
            harness.fixate(style(ToolBox.COLORIZE_STYLE), FIXATION);
            harness.lookAway();
            assertThat(visible(harness, ToolBox.STOP_COLORIZE_STYLE)).isTrue();
            assertThat(boxColor(harness, ToolBox.CUSTOM_BOX_STYLE)).isEqualTo(Palette.CUSTOM_BOX_START);

            // A custom colour goes to the custom box of the tool box, which is selected.
            harness.fixate(style(ToolBox.CUSTOM_COLOR_STYLE + 1), FIXATION);
            harness.lookAway();
            assertThat(boxColor(harness, ToolBox.CUSTOM_BOX_STYLE)).isEqualTo(Palette.CUSTOM.get(1));
            assertThat(present(harness, ToolBox.LAYER_STYLE)).isTrue();

            harness.fixate(style(ToolBox.CLOSE_STYLE), Duration.ofMillis(600));
            harness.lookAway();
            assertThat(present(harness, ToolBox.LAYER_STYLE)).isFalse();
            assertThat(boxDisabled(harness, ToolBox.BOX_STYLE + 2)).isFalse();
            assertThat(visible(harness, ToolBox.COLORIZE_STYLE)).isTrue();

            lookAtPixel(harness, PIXEL_X, PIXEL_Y, FIXATION);
            harness.lookAway();
            assertThat(pixel(harness, PIXEL_X, PIXEL_Y)).isEqualTo(Palette.CUSTOM.get(1));
        }
    }

    @Test
    void theGaugeButtonsShowThePreviousAndNextPictures() {
        try (GameHarness harness = GameHarness.launch(ColorsGame.class, NoVariant.DEFAULT, SETTINGS)) {
            waitForPicture(harness, 720);
            // 300 ms, then the fixation: a fixation alone is not enough.
            harness.fixate(style(ColorsGame.NEXT_STYLE), Duration.ofMillis(500));
            harness.lookAway();
            assertThat(pictureWidth(harness)).isEqualTo(720);
            harness.fixate(style(ColorsGame.NEXT_STYLE), BUTTON_FIXATION);
            harness.lookAway();
            assertThat(pictureWidth(harness)).isEqualTo(745); // cupcake
            harness.fixate(style(ColorsGame.PREVIOUS_STYLE), BUTTON_FIXATION);
            harness.lookAway();
            harness.fixate(style(ColorsGame.PREVIOUS_STYLE), BUTTON_FIXATION);
            harness.lookAway();
            assertThat(pictureWidth(harness)).isEqualTo(595); // hello kitty, the last one
        }
    }

    @Test
    void theCaregiversPictureIsKeptUntilPreviousOrNext(@TempDir Path folder) throws IOException {
        Path profile = Files.createDirectories(folder.resolve("profile"));
        Path chosen = folder.resolve("chosen.png");
        writePicture(chosen, 200, 100);
        Path state = profile.resolve("data/colors/" + ColorsGame.STATE_KEY + ".txt");
        try (GameHarness harness = GameHarness.launch(ColorsGame.class, NoVariant.DEFAULT, SETTINGS,
            GameHarness.Options.DEFAULT.withChosenFile(chosen).withProfileDirectory(profile))) {
            waitForPicture(harness, 720);
            // Clicks are ignored for 400 ms after the launch.
            harness.waitFor(Duration.ofMillis(600));
            harness.click(style(ToolBox.LOAD_STYLE));
            harness.waitUntil(() -> harness.fileDialogs() == 1, TIMEOUT, "the file dialog");
            harness.waitUntil(() -> pictureWidth(harness) == 2 * pictureHeight(harness), TIMEOUT, "the picture");
            assertThat(pictureWidth(harness)).isLessThanOrEqualTo((int) ColorsGame.MAX_PICTURE_SIZE);
        }
        assertThat(profile.resolve("data/colors/" + ColorsGame.IMAGE_KEY + ".png")).isRegularFile();
        assertThat(Files.readString(state, StandardCharsets.UTF_8)).isEqualTo(Gallery.STATE_CAREGIVER);

        try (GameHarness harness = GameHarness.launch(ColorsGame.class, NoVariant.DEFAULT, SETTINGS,
            GameHarness.Options.DEFAULT.withProfileDirectory(profile))) {
            harness.waitUntil(() -> hasPicture(harness) && pictureWidth(harness) == 2 * pictureHeight(harness),
                TIMEOUT, "the kept picture");
            // v1: after the caregiver's picture, "next" shows the flower first.
            harness.fixate(style(ColorsGame.NEXT_STYLE), BUTTON_FIXATION);
            harness.lookAway();
            assertThat(pictureWidth(harness)).isEqualTo(720);
        }
        assertThat(Files.readString(state, StandardCharsets.UTF_8)).isEqualTo(Gallery.STATE_DEFAULT);

        try (GameHarness harness = GameHarness.launch(ColorsGame.class, NoVariant.DEFAULT, SETTINGS,
            GameHarness.Options.DEFAULT.withProfileDirectory(profile))) {
            waitForPicture(harness, 720);
            harness.fixate(style(ColorsGame.NEXT_STYLE), BUTTON_FIXATION);
            harness.lookAway();
            assertThat(pictureWidth(harness)).isEqualTo(745);
        }
    }

    @Test
    void thePictureLoadedWithV1IsShownFirst(@TempDir Path folder) throws IOException {
        Path profile = Files.createDirectories(folder.resolve("profile"));
        Path picture = Files.createDirectories(profile.resolve("data/colors")).resolve("mine.png");
        writePicture(picture, 300, 100);
        Files.writeString(profile.resolve("GazePlay.properties"),
            "COLORS_DEFAULT_IMAGE=" + picture.toAbsolutePath() + "\n", StandardCharsets.ISO_8859_1);
        try (GameHarness harness = GameHarness.launch(ColorsGame.class, NoVariant.DEFAULT, SETTINGS,
            GameHarness.Options.DEFAULT.withProfileDirectory(profile))) {
            // Decoded to fit 2048 x 2048: 2048 x 683.
            harness.waitUntil(() -> hasPicture(harness) && Math.abs(pictureWidth(harness) - 3 * pictureHeight(harness)) <= 3,
                TIMEOUT, "the v1 picture");
        }
        assertThat(picture).isRegularFile();
    }

    @Test
    void theCaregiverSavesAndPrintsThePicture(@TempDir Path folder) {
        Path saved = folder.resolve("mine.png");
        try (GameHarness harness = GameHarness.launch(ColorsGame.class, NoVariant.DEFAULT, SETTINGS,
            GameHarness.Options.DEFAULT.withChosenFile(saved))) {
            waitForPicture(harness, 720);
            lookAtPixel(harness, PIXEL_X, PIXEL_Y, FIXATION);
            harness.lookAway();
            harness.waitFor(Duration.ofMillis(600));
            harness.click(style(ToolBox.SAVE_STYLE));
            harness.waitUntil(() -> Files.isRegularFile(saved), TIMEOUT, "the saved picture");
            harness.click(style(ToolBox.PRINT_STYLE));
            harness.waitUntil(() -> harness.printedPages().size() == 1, TIMEOUT, "the printed page");
            assertThat(harness.printDialogs()).isEqualTo(1);
            assertThat(harness.printedPages().get(0)).containsExactly(720, 789);
        }
        BufferedImage image = read(saved);
        assertThat(image.getWidth()).isEqualTo(720);
        assertThat(image.getRGB(PIXEL_X, PIXEL_Y)).isEqualTo(RED);
    }

    @Test
    void withAGazeDrivenCursorTheCaregiversButtonsDoNothing(@TempDir Path folder) throws IOException {
        Path chosen = folder.resolve("chosen.png");
        writePicture(chosen, 200, 100);
        try (GameHarness harness = GameHarness.launch(ColorsGame.class, NoVariant.DEFAULT, SETTINGS,
            GameHarness.Options.DEFAULT.withChosenFile(chosen).withGazeDrivenCursor())) {
            waitForPicture(harness, 720);
            harness.waitFor(Duration.ofMillis(600));
            harness.click(style(ToolBox.LOAD_STYLE));
            harness.click(style(ToolBox.PRINT_STYLE));
            harness.waitFor(Duration.ofMillis(300));
            assertThat(harness.fileDialogs()).isZero();
            assertThat(harness.printDialogs()).isZero();
            assertThat(pictureWidth(harness)).isEqualTo(720);
        }
    }

    @Test
    void aClickOfTheCaregiverFillsAndSelects() {
        try (GameHarness harness = GameHarness.launch(ColorsGame.class, NoVariant.DEFAULT, SETTINGS)) {
            waitForPicture(harness, 720);
            harness.waitFor(Duration.ofMillis(600));
            harness.click(node -> node instanceof javafx.scene.control.ToggleButton
                && style(ToolBox.BOX_STYLE + 1).test(node.getParent()));
            harness.pointer(style(ColorsGame.PICTURE_STYLE), net.gazeplay.gaze.GazeEventType.ENTERED,
                localX(harness, PIXEL_X), localY(harness, PIXEL_Y));
            harness.click(style(ColorsGame.PICTURE_STYLE));
            assertThat(pixel(harness, PIXEL_X, PIXEL_Y)).isEqualTo(BLUE);
            assertThat(harness.goalsReached()).isEqualTo(1);
            harness.pointer(style(ColorsGame.PICTURE_STYLE), net.gazeplay.gaze.GazeEventType.EXITED,
                localX(harness, PIXEL_X), localY(harness, PIXEL_Y));
        }
    }

    private static void writePicture(Path file, int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                boolean border = x < 3 || y < 3 || x >= width - 3 || y >= height - 3;
                image.setRGB(x, y, border ? 0 : 0xFFFFFF);
            }
        }
        ImageIO.write(image, "png", file.toFile());
    }

    private static BufferedImage read(Path file) {
        try {
            return ImageIO.read(file.toFile());
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static void waitForPicture(GameHarness harness, int width) {
        harness.waitUntil(() -> hasPicture(harness) && pictureWidth(harness) == width, TIMEOUT, "the picture");
    }

    private static boolean hasPicture(GameHarness harness) {
        Rectangle picture = (Rectangle) harness.find(style(ColorsGame.PICTURE_STYLE));
        return FxToolkit.call(() -> picture.getFill() instanceof ImagePattern);
    }

    private static Image image(GameHarness harness) {
        Rectangle picture = (Rectangle) harness.find(style(ColorsGame.PICTURE_STYLE));
        return FxToolkit.call(() -> ((ImagePattern) picture.getFill()).getImage());
    }

    private static int pictureWidth(GameHarness harness) {
        return (int) image(harness).getWidth();
    }

    private static int pictureHeight(GameHarness harness) {
        return (int) image(harness).getHeight();
    }

    private static int pixel(GameHarness harness, int x, int y) {
        Image image = image(harness);
        return FxToolkit.call(() -> image.getPixelReader().getArgb(x, y));
    }

    /** The point of the picture rectangle showing pixel ({@code x}, {@code y}). */
    private static double localX(GameHarness harness, int x) {
        Rectangle picture = (Rectangle) harness.find(style(ColorsGame.PICTURE_STYLE));
        int width = pictureWidth(harness);
        return FxToolkit.call(() -> picture.getX() + (x + 0.5) * picture.getWidth() / width);
    }

    private static double localY(GameHarness harness, int y) {
        Rectangle picture = (Rectangle) harness.find(style(ColorsGame.PICTURE_STYLE));
        int height = pictureHeight(harness);
        return FxToolkit.call(() -> picture.getY() + (y + 0.5) * picture.getHeight() / height);
    }

    private static void lookAtPixel(GameHarness harness, int x, int y, Duration duration) {
        harness.fixatePoint(style(ColorsGame.PICTURE_STYLE), localX(harness, x), localY(harness, y), duration);
    }

    private static boolean visible(GameHarness harness, String style) {
        Node node = harness.find(style(style));
        return FxToolkit.call(node::isVisible);
    }

    private static boolean present(GameHarness harness, String style) {
        return FxToolkit.call(() -> lookup(harness.context().root(), style));
    }

    private static boolean lookup(Node node, String style) {
        if (node.getStyleClass().contains(style)) {
            return true;
        }
        if (node instanceof javafx.scene.Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                if (lookup(child, style)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean boxDisabled(GameHarness harness, String style) {
        ColorBox box = (ColorBox) harness.find(style(style));
        return FxToolkit.call(() -> box.button().isDisable());
    }

    private static int boxColor(GameHarness harness, String style) {
        ColorBox box = (ColorBox) harness.find(style(style));
        return FxToolkit.call(box::color);
    }
}
