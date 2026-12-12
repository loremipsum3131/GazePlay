package net.gazeplay.sdk.testkit;

import javafx.scene.Node;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.GazeRegistration;
import net.gazeplay.sdk.Report;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.UserFiles;
import net.gazeplay.sdk.UserFolderVariant;
import org.junit.jupiter.api.BeforeEach;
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
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Second wave of SDK extensions (colors, gazeplayEval): saving and printing a picture, a modal layer for the gaze,
 * pictures kept for the profile, the user's files, the folder chosen with the variant, the report of results.
 */
@Tag("fx")
class SdkExtensions2Test {

    private static final Settings SETTINGS = new Settings(Duration.ofMillis(300), 1, 0, 0, false,
        BackgroundStyle.DARK, 100, Locale.ENGLISH);
    private static final Duration WAIT = Duration.ofSeconds(5);
    static final List<String> EVENTS = new CopyOnWriteArrayList<>();
    static final List<Object> RESULTS = new CopyOnWriteArrayList<>();

    @TempDir
    Path temp;

    @BeforeEach
    void clear() {
        EVENTS.clear();
        RESULTS.clear();
    }

    @GazePlayGame(id = "rebound", category = GameCategory.ACTION_REACTION, variants = ReboundGame.Kind.class)
    public static final class ReboundGame implements Game<ReboundGame.Kind> {

        /** PLAIN: a plain variant; EVALS: one of the user's folders of evals/. */
        public enum Kind implements UserFolderVariant {
            PLAIN, EVALS;

            @Override
            public String userFolder() {
                return this == EVALS ? "evals" : null;
            }
        }

        private GazeRegistration modal;

        @Override
        public void start(GameContext context, Kind variant) {
            WritableImage drawing = new WritableImage(30, 20);
            for (int x = 0; x < 30; x++) {
                for (int y = 0; y < 20; y++) {
                    drawing.getPixelWriter().setColor(x, y, Color.RED);
                }
            }
            Rectangle behind = rectangle("behind", 0, 0, 200, 200);
            context.gaze().onDwell(behind, () -> EVENTS.add("behind"));
            Rectangle save = rectangle("save", 600, 600, 50, 50);
            Rectangle print = rectangle("print", 700, 600, 50, 50);
            Rectangle printNode = rectangle("print-node", 800, 600, 50, 50);
            Rectangle open = rectangle("open", 900, 600, 50, 50);
            context.root().getChildren().addAll(behind, save, print, printNode, open);
            context.caregiver().onClick(save, () -> context.caregiver().saveImage("Save", "my drawing", drawing,
                saved -> EVENTS.add("saved:" + saved)));
            context.caregiver().onClick(print, () -> context.caregiver().print(drawing,
                printed -> EVENTS.add("printed:" + printed)));
            context.caregiver().onClick(printNode, () -> context.caregiver().print(behind,
                printed -> EVENTS.add("printed-node:" + printed)));
            context.caregiver().onClick(open, () -> openLayer(context));
        }

        /** The v1 custom colour dialog as a layer of the game area, modal for the gaze. */
        private void openLayer(GameContext context) {
            Pane layer = new Pane();
            layer.getStyleClass().add("layer");
            layer.setPrefSize(1280, 800);
            layer.setBackground(new Background(new BackgroundFill(Color.color(0, 0, 0, 0.5), null, null)));
            Rectangle inside = rectangle("inside", 400, 0, 100, 100);
            Rectangle close = rectangle("close", 600, 0, 100, 100);
            layer.getChildren().addAll(inside, close);
            context.root().getChildren().add(layer);
            context.gaze().onDwell(inside, () -> EVENTS.add("inside"));
            context.gaze().onDwell(close, () -> {
                modal.close();
                modal = null;
                context.root().getChildren().remove(layer);
                EVENTS.add("closed");
            });
            modal = context.gaze().modal(layer);
            // Registered while the layer is open, outside it: disabled too.
            Rectangle late = rectangle("late", 0, 300, 100, 100);
            context.root().getChildren().add(0, late);
            context.gaze().onDwell(late, () -> EVENTS.add("late"));
            EVENTS.add("opened");
        }

        private static Rectangle rectangle(String styleClass, double x, double y, double width, double height) {
            Rectangle rectangle = new Rectangle(x, y, width, height);
            rectangle.getStyleClass().add(styleClass);
            return rectangle;
        }
    }

    /** A variant that takes both a folder and a number: refused. */
    public enum Both implements UserFolderVariant, net.gazeplay.sdk.NumberedVariant {
        ONE;

        @Override
        public String userFolder() {
            return "evals";
        }

        @Override
        public net.gazeplay.sdk.VariantNumber number() {
            return new net.gazeplay.sdk.VariantNumber("n", 1, 2, 1);
        }
    }

    @GazePlayGame(id = "both", category = GameCategory.ACTION_REACTION, variants = Both.class)
    public static final class BothGame implements Game<Both> {
        @Override
        public void start(GameContext context, Both variant) {
            // Never started.
        }
    }

    /** A user folder that is not a plain name: refused. */
    public enum Escaping implements UserFolderVariant {
        ONE;

        @Override
        public String userFolder() {
            return "../images";
        }
    }

    @GazePlayGame(id = "escaping", category = GameCategory.ACTION_REACTION, variants = Escaping.class)
    public static final class EscapingGame implements Game<Escaping> {
        @Override
        public void start(GameContext context, Escaping variant) {
            // Never started.
        }
    }

    /** A v1 folder setting that is not a v1 key: refused. */
    public enum BadSetting implements UserFolderVariant {
        ONE;

        @Override
        public String userFolder() {
            return "whereisit";
        }

        @Override
        public String legacyFolderSetting() {
            return "../GazePlay.properties";
        }
    }

    @GazePlayGame(id = "bad-setting", category = GameCategory.ACTION_REACTION, variants = BadSetting.class)
    public static final class BadSettingGame implements Game<BadSetting> {
        @Override
        public void start(GameContext context, BadSetting variant) {
            // Never started.
        }
    }

    @Test
    void userFoldersAreCheckedWithTheDescriptor() {
        assertThatThrownBy(() -> net.gazeplay.sdk.GameDescriptor.of(BadSettingGame.class))
            .isInstanceOf(IllegalArgumentException.class);
        assertThat(net.gazeplay.sdk.GameDescriptor.legacyFolderSettingOf(ReboundGame.Kind.EVALS)).isNull();
        assertThatThrownBy(() -> net.gazeplay.sdk.GameDescriptor.of(BothGame.class))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> net.gazeplay.sdk.GameDescriptor.of(EscapingGame.class))
            .isInstanceOf(IllegalArgumentException.class);
        assertThat(net.gazeplay.sdk.GameDescriptor.userFolderOf(ReboundGame.Kind.EVALS)).isEqualTo("evals");
        assertThat(net.gazeplay.sdk.GameDescriptor.userFolderOf(ReboundGame.Kind.PLAIN)).isNull();
    }

    private static Predicate<Node> styled(String styleClass) {
        return node -> node.getStyleClass().contains(styleClass);
    }

    private static boolean disabled(GameHarness harness, String styleClass) {
        Node node = harness.find(styled(styleClass));
        return FxToolkit.call(node::isDisable);
    }

    @Test
    void savesThePictureWhereTheCaregiverChoseOnlyFromAClick() throws IOException {
        Path chosen = temp.resolve("out/drawing.png");
        Files.createDirectories(chosen.getParent());
        try (GameHarness harness = GameHarness.launch(ReboundGame.class, ReboundGame.Kind.PLAIN, SETTINGS,
            GameHarness.Options.DEFAULT.withChosenFile(chosen))) {
            harness.waitFor(Duration.ofMillis(450));
            harness.click(styled("save"));
            harness.waitUntil(() -> EVENTS.contains("saved:true"), WAIT, "picture saved");
            assertThat(harness.fileDialogs()).isEqualTo(1);
            BufferedImage written = ImageIO.read(chosen.toFile());
            assertThat(written.getWidth()).isEqualTo(30);
            assertThat(written.getHeight()).isEqualTo(20);
            assertThat(written.getRGB(3, 3) & 0xFFFFFF).isEqualTo(0xFF0000);
            try (var files = Files.list(chosen.getParent())) {
                assertThat(files).containsExactly(chosen);
            }
            // Never by gaze, never outside a click.
            assertThatThrownBy(() -> FxToolkit.run(() -> harness.context().caregiver().saveImage("Save", "x",
                new WritableImage(2, 2)))).isInstanceOf(IllegalStateException.class);
            assertThatThrownBy(() -> FxToolkit.run(() -> harness.context().caregiver().print(new WritableImage(2, 2))))
                .isInstanceOf(IllegalStateException.class);
            assertThatThrownBy(() -> FxToolkit.run(() -> harness.context().caregiver().saveImage("Save", "../x",
                new WritableImage(2, 2)))).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void cancellingTheSaveDialogWritesNothing() {
        try (GameHarness harness = GameHarness.launch(ReboundGame.class, ReboundGame.Kind.PLAIN, SETTINGS)) {
            harness.waitFor(Duration.ofMillis(450));
            harness.click(styled("save"));
            harness.waitUntil(() -> EVENTS.contains("saved:false"), WAIT, "save cancelled");
        }
    }

    @Test
    void printsACopyOfThePictureOrOfTheNode() {
        try (GameHarness harness = GameHarness.launch(ReboundGame.class, ReboundGame.Kind.PLAIN, SETTINGS)) {
            harness.waitFor(Duration.ofMillis(450));
            harness.click(styled("print"));
            harness.waitUntil(() -> EVENTS.contains("printed:true"), WAIT, "picture printed");
            harness.click(styled("print-node"));
            harness.waitUntil(() -> EVENTS.contains("printed-node:true"), WAIT, "node printed");
            assertThat(harness.printDialogs()).isEqualTo(2);
            assertThat(harness.printedPages()).hasSize(2);
            assertThat(harness.printedPages().get(0)).containsExactly(30, 20);
            assertThat(harness.printedPages().get(1)[0]).isBetween(200, 202);
        }
        try (GameHarness harness = GameHarness.launch(ReboundGame.class, ReboundGame.Kind.PLAIN, SETTINGS,
            GameHarness.Options.DEFAULT.withoutPrinter())) {
            harness.waitFor(Duration.ofMillis(450));
            harness.click(styled("print"));
            harness.waitUntil(() -> EVENTS.contains("printed:false"), WAIT, "nothing printed");
            assertThat(harness.printDialogs()).isZero();
        }
    }

    @Test
    void aModalLayerStopsTheGazeBehindItUntilItCloses() {
        try (GameHarness harness = GameHarness.launch(ReboundGame.class, ReboundGame.Kind.PLAIN, SETTINGS)) {
            harness.fixate(styled("behind"), Duration.ofMillis(600));
            assertThat(EVENTS).containsExactly("behind");
            harness.lookAway();
            harness.waitFor(Duration.ofMillis(450));
            harness.click(styled("open"));
            assertThat(EVENTS).contains("opened");
            assertThat(disabled(harness, "behind")).isTrue();
            assertThat(disabled(harness, "late")).isTrue();
            assertThat(disabled(harness, "inside")).isFalse();

            // The tracker reaches every target under the gaze, above or not: only the modal layer stops it.
            harness.fixate(styled("behind"), Duration.ofMillis(600));
            harness.fixate(styled("late"), Duration.ofMillis(600));
            assertThat(EVENTS).containsExactly("behind", "opened");
            harness.fixate(styled("inside"), Duration.ofMillis(600));
            assertThat(EVENTS).containsExactly("behind", "opened", "inside");

            harness.fixate(styled("close"), Duration.ofMillis(600));
            assertThat(EVENTS).contains("closed");
            assertThat(disabled(harness, "behind")).isFalse();
            assertThat(disabled(harness, "late")).isFalse();
            harness.fixate(styled("late"), Duration.ofMillis(600));
            assertThat(EVENTS).endsWith("late");
        }
    }

    @Test
    void picturesKeptForTheProfile() {
        Path profile = temp.resolve("GazePlay");
        for (Path directory : new Path[] {null, profile}) {
            GameHarness.Options options = directory == null ? GameHarness.Options.DEFAULT
                : GameHarness.Options.DEFAULT.withProfileDirectory(directory);
            try (GameHarness harness = GameHarness.launch(ReboundGame.class, ReboundGame.Kind.PLAIN, SETTINGS,
                options)) {
                FxToolkit.run(() -> {
                    WritableImage picture = new WritableImage(8, 4);
                    picture.getPixelWriter().setColor(1, 1, Color.BLUE);
                    harness.context().storage().saveImage("last-image", picture);
                    harness.context().storage().loadImage("last-image", 100, 100, RESULTS::add);
                    harness.context().storage().loadImage("other", 100, 100, RESULTS::add);
                    harness.context().storage().loadV1Image("COLORS_DEFAULT_IMAGE", 100, 100, RESULTS::add);
                });
                harness.waitUntil(() -> RESULTS.size() == 3, WAIT, "pictures read");
                Optional<?> read = (Optional<?>) RESULTS.get(0);
                assertThat(read).isPresent();
                Image image = (Image) read.get();
                // Natural proportions kept (decoded to fit, as chooseImage).
                assertThat(image.getWidth() / image.getHeight()).isEqualTo(2.0);
                assertThat(RESULTS.get(1)).isEqualTo(Optional.empty());
                assertThat(RESULTS.get(2)).isEqualTo(Optional.empty());
                assertThatThrownBy(() -> FxToolkit.run(() -> harness.context().storage().saveImage("Bad Key",
                    new WritableImage(1, 1)))).isInstanceOf(IllegalArgumentException.class);
            }
            RESULTS.clear();
        }
        assertThat(profile.resolve("data/rebound/last-image.png")).exists();
    }

    private Path evalsFolder() throws Exception {
        Path files = temp.resolve("files");
        Path one = Files.createDirectories(files.resolve("evals/Évaluation 1"));
        Files.createDirectories(files.resolve("evals/Two"));
        Files.writeString(one.resolve("config.json"), "\uFEFF{\"EvalName\": \"Été\"}");
        Files.createDirectories(one.resolve("images"));
        ImageIO.write(new BufferedImage(40, 20, BufferedImage.TYPE_INT_RGB), "png",
            one.resolve("images/vélo.png").toFile());
        Files.createDirectories(one.resolve("sounds"));
        AudioFormat format = new AudioFormat(8000, 16, 1, true, false);
        byte[] silence = new byte[1600];
        try (AudioInputStream stream = new AudioInputStream(new ByteArrayInputStream(silence), format, 800)) {
            AudioSystem.write(stream, AudioFileFormat.Type.WAVE, one.resolve("sounds/bip.wav").toFile());
        }
        return files;
    }

    @Test
    void readsTheUserFilesOfTheChosenFolder() throws Exception {
        Path files = evalsFolder();
        try (GameHarness harness = GameHarness.launch(ReboundGame.class, ReboundGame.Kind.EVALS, SETTINGS,
            GameHarness.Options.DEFAULT.withFilesDirectory(files).withVariantFolder("Évaluation 1"))) {
            assertThat(FxToolkit.call(harness.context()::variantFolder)).contains("Évaluation 1");
            FxToolkit.run(() -> {
                UserFiles evals = harness.context().userFiles("evals");
                evals.list("", RESULTS::add);
                evals.readText("Évaluation 1/config.json", RESULTS::add);
                evals.image("Évaluation 1/images/vélo.png", 20, 20, RESULTS::add);
                evals.sound("Évaluation 1/sounds/bip.wav", sound -> {
                    sound.ifPresent(UserFiles.UserSound::play);
                    RESULTS.add("sound");
                });
                evals.readText("Évaluation 1/missing.json", RESULTS::add);
            });
            // The same folder through variantFiles(), paths relative to the chosen folder.
            FxToolkit.run(() -> harness.context().variantFiles().readText("config.json", RESULTS::add));
            harness.waitUntil(() -> RESULTS.size() == 6, WAIT, "user files read");
            assertThat(RESULTS.get(5)).isEqualTo(Optional.of("{\"EvalName\": \"Été\"}"));
            assertThat(RESULTS.get(0)).isEqualTo(List.of("Two", "Évaluation 1"));
            assertThat(RESULTS.get(1)).isEqualTo(Optional.of("{\"EvalName\": \"Été\"}"));
            Image image = (Image) ((Optional<?>) RESULTS.get(2)).orElseThrow();
            assertThat(image.getWidth()).isEqualTo(20);
            assertThat(image.getHeight()).isEqualTo(10);
            assertThat(RESULTS.get(4)).isEqualTo(Optional.empty());

            assertThatThrownBy(() -> FxToolkit.run(() -> harness.context().userFiles("evals").readText("../GazePlay.properties",
                RESULTS::add))).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> FxToolkit.run(() -> harness.context().userFiles("evals").image("Évaluation 1/x.svg", 1, 1,
                RESULTS::add))).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> FxToolkit.run(() -> harness.context().userFiles("../files")))
                .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void theFolderChosenWithTheVariant() {
        try (GameHarness harness = GameHarness.launch(ReboundGame.class, ReboundGame.Kind.EVALS, SETTINGS)) {
            assertThat(FxToolkit.call(harness.context()::variantFolder)).isEmpty();
        }
        try (GameHarness harness = GameHarness.launch(ReboundGame.class, ReboundGame.Kind.PLAIN, SETTINGS)) {
            assertThatThrownBy(() -> FxToolkit.run(harness.context()::variantFolder)).isInstanceOf(IllegalStateException.class);
            assertThatThrownBy(() -> FxToolkit.run(harness.context()::variantFiles)).isInstanceOf(IllegalStateException.class);
            // Without a files directory, the user's folders are empty.
            FxToolkit.run(() -> harness.context().userFiles("evals").list("", RESULTS::add));
            harness.waitUntil(() -> RESULTS.size() == 1, WAIT, "listed");
            assertThat(RESULTS.get(0)).isEqualTo(List.of());
        }
    }

    @Test
    void reportsAreKeptByTheHarness() {
        try (GameHarness harness = GameHarness.launch(ReboundGame.class, ReboundGame.Kind.PLAIN, SETTINGS)) {
            FxToolkit.run(() -> harness.context().report().save(List.of(List.of("Score", "3 / 5")), RESULTS::add));
            harness.waitUntil(() -> RESULTS.size() == 1, WAIT, "report saved");
            assertThat(RESULTS.get(0)).isEqualTo(Report.Outcome.SAVED);
            assertThat(harness.reports()).containsExactly("\uFEFFScore;3 / 5\r\n");
        }
    }
}
