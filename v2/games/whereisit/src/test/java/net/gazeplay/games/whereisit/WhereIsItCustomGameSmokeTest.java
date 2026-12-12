package net.gazeplay.games.whereisit;

import javafx.scene.Node;
import javafx.scene.text.Text;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Plays the customized WhereIsIt (v1 {@code WhereIsIt}) for real with a simulated gaze, from a folder of the files
 * directory chosen on the variant screen, from the v1 folder {@code WHERE_IS_IT_DIR}, and without a usable folder.
 * The display's pointer (a gaze channel, as in v1) is parked outside the window.
 */
@Tag("fx")
class WhereIsItCustomGameSmokeTest {

    /** Short fixation; the question lasts 7.5 s (v1 default QUESTION_LENGTH, 5 s, then the move). */
    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK,
        100, Locale.FRENCH);
    private static final Duration FIXATION = Duration.ofMillis(700);
    private static final Duration QUESTION = Duration.ofSeconds(20);
    private static final Duration READ = Duration.ofSeconds(10);

    @TempDir
    Path temp;

    /** A v1 folder: images/ (three things and a stray file), questions.csv, sounds/, pictos/. */
    private static Path caregiverFolder(Path folder) throws IOException {
        for (String thing : List.of("bus", "maison", "vélo")) {
            Path images = Files.createDirectories(folder.resolve("images").resolve(thing));
            ImageIO.write(new BufferedImage(60, 40, BufferedImage.TYPE_INT_RGB), "png",
                images.resolve(thing + ".png").toFile());
        }
        Files.writeString(folder.resolve("images/notes.txt"), "not a folder");
        Files.createDirectories(folder.resolve("images/vide"));
        Files.writeString(folder.resolve("questions.csv"), """
            ,pictos,fra
            bus,bus.png;autobus.png,Où est le bus ?
            maison,maison.png,Où est la maison ?
            vélo,vélo.png,Où est le vélo ?
            """, StandardCharsets.UTF_8);
        Path pictos = Files.createDirectories(folder.resolve("pictos"));
        for (String pictogram : List.of("bus.png", "autobus.png", "maison.png", "vélo.png")) {
            ImageIO.write(new BufferedImage(30, 30, BufferedImage.TYPE_INT_RGB), "png",
                pictos.resolve(pictogram).toFile());
        }
        Path sounds = Files.createDirectories(folder.resolve("sounds"));
        AudioFormat format = new AudioFormat(8000, 16, 1, true, false);
        for (String thing : List.of("bus", "maison", "vélo")) {
            try (AudioInputStream stream = new AudioInputStream(new ByteArrayInputStream(new byte[1600]), format,
                800)) {
                AudioSystem.write(stream, AudioFileFormat.Type.WAVE, sounds.resolve(thing + ".wav").toFile());
            }
        }
        return folder;
    }

    @Test
    void aFolderOfTheFilesDirectoryChosenOnTheVariantScreen() throws IOException {
        Path files = temp.resolve("files");
        caregiverFolder(files.resolve("whereisit/Ma maison"));
        play(GameHarness.Options.DEFAULT.withFilesDirectory(files).withVariantFolder("Ma maison"));
    }

    @Test
    void theV1FolderChosenOnTheVariantScreen() throws IOException {
        Path folder = caregiverFolder(temp.resolve("Où est-ce"));
        play(GameHarness.Options.DEFAULT.withLegacyVariantFolder(folder));
    }

    @Test
    void theV1FolderOfTheProfileWhenStartedWithoutAChoice() throws IOException {
        Path folder = caregiverFolder(temp.resolve("where-is-it"));
        Path profile = Files.createDirectories(temp.resolve("GazePlay"));
        Properties settings = new Properties();
        settings.setProperty("WHERE_IS_IT_DIR", folder.toAbsolutePath().toString());
        try (var out = Files.newOutputStream(profile.resolve("GazePlay.properties"))) {
            settings.store(out, null);
        }
        // Command line (--game WhereIsIt): no folder chosen, the v1 one is played, as in v1.
        play(GameHarness.Options.DEFAULT.withProfileDirectory(profile));
    }

    @Test
    void withoutAFolderTheV1MessageAndNoCard() {
        try (GameHarness harness = GameHarness.launch(WhereIsItCustomGame.class, CustomVariant.GRID_1X2, FAST)) {
            harness.waitUntil(() -> errorMessage(harness) != null, READ, "the message");
            assertThat(errorMessage(harness)).isEqualTo("Vérifiez le répertoire du jeu « Où est-ce ? ».");
            assertThat(cards(harness)).isEmpty();
            assertThat(questionShown(harness)).isFalse();
        }
    }

    @Test
    void fewerFoldersThanCardsShowTheMessage() throws IOException {
        Path files = temp.resolve("files");
        caregiverFolder(files.resolve("whereisit/Trois"));
        // Three usable folders ("vide" holds no picture) for four cards: v1 failed; the v1 message instead.
        try (GameHarness harness = GameHarness.launch(WhereIsItCustomGame.class, CustomVariant.GRID_2X2, FAST,
            GameHarness.Options.DEFAULT.withFilesDirectory(files).withVariantFolder("Trois"))) {
            harness.waitUntil(() -> errorMessage(harness) != null, READ, "the message");
            assertThat(cards(harness)).isEmpty();
        }
    }

    @Test
    void aCardWhosePictureCannotBeReadIsSelectableOnItsWholeSurface() throws IOException {
        Path files = temp.resolve("files");
        Path folder = caregiverFolder(files.resolve("whereisit/Illisible"));
        // Every picture corrupted: both cards are empty, the one to find included.
        for (String thing : List.of("bus", "maison", "vélo")) {
            Files.writeString(folder.resolve("images").resolve(thing).resolve(thing + ".png"), "not a picture");
        }
        try (GameHarness harness = GameHarness.launch(WhereIsItCustomGame.class, CustomVariant.GRID_1X2, FAST,
            GameHarness.Options.DEFAULT.withFilesDirectory(files).withVariantFolder("Illisible"))) {
            harness.waitUntil(() -> cards(harness).size() == 2, QUESTION, "the cards");
            assertThat(picturesLoaded(harness)).isZero();
            // The mouse: JavaFX picks the card at its corners (its transparent area), not only where a picture is.
            assertThat(cornersPicked(harness)).isTrue();
            harness.waitUntil(() -> !rootDisabled(harness), Duration.ofSeconds(5), "the end of the mouse pause");

            // The eye tracker, near a corner of each card.
            int wrong = firstWrongCard(harness);
            harness.fixate(node -> (PictureCard.STYLE + "-" + wrong).equals(node.getId()), -0.9, -0.9, FIXATION);
            harness.lookAway();
            harness.waitUntil(() -> crossShown(harness, wrong), Duration.ofSeconds(5), "the cross");
            harness.fixate(node -> node.getStyleClass().contains(PictureCard.WINNER_STYLE), 0.9, 0.9, FIXATION);
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(1);
        }
    }

    /** Whether the top node JavaFX finds at each corner of each card belongs to that card. */
    private static boolean cornersPicked(GameHarness harness) {
        return FxToolkit.call(() -> {
            for (Node node : harness.context().root().getChildren()) {
                if (node instanceof PictureCard card) {
                    javafx.geometry.Bounds bounds = card.getBoundsInParent();
                    for (double[] corner : new double[][] {{bounds.getMinX() + 2, bounds.getMinY() + 2},
                        {bounds.getMaxX() - 2, bounds.getMaxY() - 2}}) {
                        javafx.geometry.Point2D local = card.parentToLocal(corner[0], corner[1]);
                        if (!card.contains(local)) {
                            return false;
                        }
                    }
                }
            }
            return true;
        });
    }

    private static boolean rootDisabled(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().isDisable());
    }

    private static void play(GameHarness.Options options) {
        try (GameHarness harness = GameHarness.launch(WhereIsItCustomGame.class, CustomVariant.GRID_1X2, FAST,
            options)) {
            // The question of the caregiver's folder, alone in the middle, with its pictograms under it.
            harness.waitUntil(() -> questionShown(harness), READ, "the question");
            assertThat(question(harness)).matches("Où est (le bus|la maison|le vélo) \\?");
            assertThat(cards(harness)).isEmpty();
            int expectedPictograms = question(harness).contains("bus") ? 2 : 1;
            assertThat(pictograms(harness)).isEqualTo(expectedPictograms);
            assertThat(errorMessage(harness)).isNull();

            // Then the cards, the pictograms gone.
            harness.waitUntil(() -> cards(harness).size() == 2, QUESTION, "the cards");
            assertThat(pictograms(harness)).isZero();
            assertThat(picturesLoaded(harness)).isEqualTo(2);

            // A wrong card: no point, its cross.
            int wrong = firstWrongCard(harness);
            harness.fixate(node -> (PictureCard.STYLE + "-" + wrong).equals(node.getId()), FIXATION);
            harness.lookAway();
            assertThat(harness.goalsReached()).isZero();
            harness.waitUntil(() -> crossShown(harness, wrong), Duration.ofSeconds(5), "the cross");

            // The right card: one point, the other card goes.
            harness.fixate(node -> node.getStyleClass().contains(PictureCard.WINNER_STYLE), FIXATION);
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(1);
            assertThat(cards(harness)).hasSize(1);
        }
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.

    private static List<String> cards(GameHarness harness) {
        return FxToolkit.call(() -> {
            List<String> ids = new ArrayList<>();
            for (Node node : harness.context().root().getChildren()) {
                if (node.getStyleClass().contains(PictureCard.STYLE)) {
                    ids.add(node.getId());
                }
            }
            return ids;
        });
    }

    private static int pictograms(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().lookupAll("." + WhereIsItBoard.PICTOGRAM_STYLE).size());
    }

    private static int picturesLoaded(GameHarness harness) {
        return FxToolkit.call(() -> {
            int loaded = 0;
            for (Node node : harness.context().root().getChildren()) {
                if (node instanceof PictureCard card && card.picture().getImage() != null
                    && card.picture().getImage().getWidth() > 0) {
                    loaded++;
                }
            }
            return loaded;
        });
    }

    private static int firstWrongCard(GameHarness harness) {
        return FxToolkit.call(() -> {
            for (Node node : harness.context().root().getChildren()) {
                if (node instanceof PictureCard card && !card.winner()) {
                    return card.index();
                }
            }
            throw new AssertionError("no wrong card");
        });
    }

    private static boolean crossShown(GameHarness harness, int index) {
        return FxToolkit.call(() -> {
            PictureCard card = (PictureCard) harness.context().root().lookup("#" + PictureCard.STYLE + "-" + index);
            return card.error().isVisible() && card.error().getOpacity() == 1;
        });
    }

    private static boolean questionShown(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().lookup("." + WhereIsItBoard.QUESTION_STYLE) != null);
    }

    private static String question(GameHarness harness) {
        return FxToolkit.call(() -> ((Text) harness.context().root().lookup("." + WhereIsItBoard.QUESTION_STYLE))
            .getText());
    }

    private static String errorMessage(GameHarness harness) {
        return FxToolkit.call(() -> {
            Node message = harness.context().root().lookup("." + WhereIsItBoard.ERROR_STYLE);
            return message == null ? null : ((Text) message).getText();
        });
    }
}
