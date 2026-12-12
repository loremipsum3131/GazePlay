package net.gazeplay.app;

import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import net.gazeplay.core.catalog.GameCatalog;
import net.gazeplay.core.gaze.FxGazeService;
import net.gazeplay.core.i18n.BundleTranslations;
import net.gazeplay.core.settings.ProfileSettings;
import net.gazeplay.core.settings.Profiles;
import net.gazeplay.core.sing.SingThumbnails;
import net.gazeplay.core.stats.StatsDirectory;
import net.gazeplay.core.stats.StatsService;
import net.gazeplay.gaze.GazeSample;
import net.gazeplay.gaze.GazeSink;
import net.gazeplay.gaze.GazeSource;
import net.gazeplay.gaze.GazeSourceStatus;
import net.gazeplay.sdk.testkit.FxToolkit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * "Let's sing" (ADR-0017): absent and silent until the profile turns it on; then a home tile and a screen of
 * videos chosen by fixation, each opening the (fake) browser once, never the network nor a real browser.
 */
@Tag("fx")
class NavigatorSingTest {

    private static final byte[] JPEG = jpeg();

    private static byte[] jpeg() {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        try {
            javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(480, 360,
                java.awt.image.BufferedImage.TYPE_INT_RGB), "jpg", out);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    @TempDir
    Path temp;

    private Stage stage;
    private StackPane root;
    private FxGazeService gaze;
    private StatsService statistics;
    private SettingsService service;
    private Navigator navigator;
    private final FakeTracker tracker = new FakeTracker();
    private final List<URI> downloads = new CopyOnWriteArrayList<>();
    private final List<URI> opened = new CopyOnWriteArrayList<>();
    private volatile boolean browserFails;
    /** False: the application's own HTTP client, with every picture already in the profile (never the network). */
    private boolean fakeDownloads = true;
    /** Whether every opening was asked on the JavaFX thread (GTK). */
    private volatile boolean openedOnFxThread = true;
    /** The focus of GazePlay's window, moved by the tests. */
    private final javafx.beans.property.BooleanProperty focused = new javafx.beans.property.SimpleBooleanProperty(true);

    private void open(String settings) throws IOException {
        Path file = Profiles.defaultProfile(temp).settingsFile();
        Files.createDirectories(file.getParent());
        Files.writeString(file, "FIXATION_LENGTH=300\nEYE_TRACKER=tobii\nLANGUAGE=fra\n" + settings);
        statistics = new StatsService(new StatsDirectory(temp.resolve("GazePlay/statistics")));
        service = new SettingsService(ProfileSettings.load(Profiles.defaultProfile(temp), Locale.FRENCH), null,
            "tobii");
        BundleTranslations texts = BundleTranslations.load(getClass().getClassLoader(), Locale.FRENCH,
            BundleTranslations.COMMON_BUNDLE);
        FxToolkit.run(() -> {
            root = new StackPane();
            stage = new Stage();
            Scene scene = new Scene(root, 1600, 1000);
            scene.getStylesheets().add(getClass().getResource("/net/gazeplay/app/gazeplay.css").toExternalForm());
            stage.setScene(scene);
            stage.show();
            gaze = new FxGazeService(Optional.of(tracker));
            gaze.start();
            navigator = new Navigator(root, service.settings(), texts, GameCatalog.discover(getClass().getClassLoader()),
                Optional.empty(), gaze, statistics);
            navigator.enableSettings(service);
            // Never the network nor a real browser in tests.
            if (fakeDownloads) {
                navigator.downloadSongPicturesWith((uri, max) -> {
                    downloads.add(uri);
                    return JPEG.clone();
                });
            }
            navigator.judgeFocusWith(focused);
            navigator.openVideosWith(uri -> {
                openedOnFxThread &= javafx.application.Platform.isFxApplicationThread();
                if (browserFails) {
                    throw new IOException("no browser");
                }
                opened.add(uri);
            });
            navigator.showMenu();
            layout();
        });
    }

    @AfterEach
    void close() {
        FxToolkit.run(() -> {
            if (navigator != null) {
                navigator.close();
            }
            if (gaze != null) {
                gaze.close();
            }
            if (stage != null) {
                stage.close();
            }
        });
        if (service != null) {
            service.close();
        }
        if (statistics != null) {
            statistics.close();
        }
    }

    @Test
    void offByDefaultNoTileNoScreenNoConnection() throws Exception {
        open("");
        assertThat(lookup("#menu-sing")).isNull();
        FxToolkit.run(navigator::showSongs);
        assertThat(FxToolkit.call(navigator::shownScreen)).as("back to the home screen").isEqualTo("menu");
        assertThat(lookup("#sing-screen")).isNull();
        Thread.sleep(300);
        assertThat(downloads).isEmpty();
        assertThat(opened).isEmpty();
        assertThat(SingThumbnails.folder(Profiles.defaultProfile(temp).directory())).doesNotExist();
    }

    @Test
    void theTileOpensTheSongsAndAFixationOpensTheVideoOnce() throws Exception {
        open("SING_ENABLED=true\n");
        int menuTargets = FxToolkit.call(gaze::registeredCount);
        assertThat(lookup("#menu-sing")).isNotNull();
        assertThat(downloads).as("nothing downloaded for the home screen").isEmpty();

        fixate("#menu-sing", () -> "sing-screen".equals(navigator.shownScreen()));
        assertThat(FxToolkit.call(() -> root.lookupAll(".sing-video").size())).isEqualTo(2);
        assertThat(FxToolkit.call(() -> label("#sing-video-NPYr6f9ivXs"))).isEqualTo("Chanson 1");
        assertThat(FxToolkit.call(() -> label("#sing-video-au6du1rItcM"))).isEqualTo("Chanson 2");
        waitFor("the pictures", () -> root.lookupAll(".sing-thumbnail").size() == 2);
        assertThat(downloads).containsExactlyInAnyOrder(
            URI.create("https://i.ytimg.com/vi/NPYr6f9ivXs/hqdefault.jpg"),
            URI.create("https://i.ytimg.com/vi/au6du1rItcM/hqdefault.jpg"));
        Path pictures = SingThumbnails.folder(Profiles.defaultProfile(temp).directory());
        assertThat(pictures.resolve("NPYr6f9ivXs.jpg")).exists();

        Point2D song = centre("#sing-video-au6du1rItcM");
        fixate("#sing-video-au6du1rItcM", () -> !opened.isEmpty());
        assertThat(FxToolkit.call(navigator::shownScreen)).isEqualTo("sing-playing");
        // The gaze stays where the tile was, then leaves and comes back: nothing else opens.
        sendFor(song, 1500);
        away(400);
        sendFor(song, 1500);
        assertThat(opened).hasSize(1);
        assertThat(openedOnFxThread).isTrue();
        URI page = opened.get(0);
        assertThat(page.toString()).matches("http://127\\.0\\.0\\.1:\\d+/[A-Za-z0-9_-]{32}/au6du1rItcM");
        assertThat(VideoBrowser.isPlayerPage(page)).isTrue();
        // The page served on the loopback interface embeds the player without advertising cookies.
        try (java.net.http.HttpClient client = java.net.http.HttpClient.newBuilder()
            .proxy(java.net.http.HttpClient.Builder.NO_PROXY).build()) {
            java.net.http.HttpResponse<String> response = client.send(java.net.http.HttpRequest.newBuilder(page).build(),
                java.net.http.HttpResponse.BodyHandlers.ofString());
            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.body()).contains("https://www.youtube-nocookie.com/embed/au6du1rItcM?autoplay=1");
        }
        assertThat(FxToolkit.call(gaze::registeredCount)).as("no gaze target while the video plays").isZero();

        // Back to the songs (the caregiver's click), then the pictures come from the profile folder.
        FxToolkit.run(navigator::showSongs);
        waitFor("the pictures again", () -> root.lookupAll(".sing-thumbnail").size() == 2);
        assertThat(downloads).hasSize(2);
        // The quit key goes back to the home screen, which keeps exactly its own gaze targets.
        FxToolkit.run(navigator::leaveGame);
        assertThat(FxToolkit.call(navigator::shownScreen)).isEqualTo("menu");
        assertThat(FxToolkit.call(gaze::registeredCount)).isEqualTo(menuTargets);
        FxToolkit.run(navigator::leaveGame);
        assertThat(FxToolkit.call(navigator::shownScreen)).isEqualTo("menu");
    }

    @Test
    void theQuitKeyLeavesTheVideoScreenAndABrowserFailureIsSaid() throws Exception {
        open("SING_ENABLED=true\nSING_VIDEOS=NPYr6f9ivXs|Frère Jacques\n");
        browserFails = true;
        fixate("#menu-sing", () -> "sing-screen".equals(navigator.shownScreen()));
        assertThat(FxToolkit.call(() -> root.lookupAll(".sing-video").size())).isEqualTo(1);
        fixate("#sing-video-NPYr6f9ivXs", () -> root.lookupAll(".notice").size() == 1);
        waitFor("back to the songs", () -> "sing-screen".equals(navigator.shownScreen()));
        assertThat(opened).isEmpty();
        // The failure was said: the next choice opens at once (no 3 s guard).
        browserFails = false;
        fixate("#sing-video-NPYr6f9ivXs", () -> !opened.isEmpty());
        assertThat(opened).hasSize(1);
        FxToolkit.run(navigator::leaveGame);
        assertThat(FxToolkit.call(navigator::shownScreen)).isEqualTo("menu");
    }

    @Test
    void nothingOpensWithoutTheFocusAndTheSongsComeBackWithIt() throws Exception {
        open("SING_ENABLED=true\n");
        fixate("#menu-sing", () -> "sing-screen".equals(navigator.shownScreen()));
        // A browser lies over GazePlay: the eye tracker still "sees" the tile under it.
        FxToolkit.run(() -> focused.set(false));
        Point2D song = centre("#sing-video-NPYr6f9ivXs");
        away(350);
        sendFor(song, 1500);
        assertThat(opened).as("no video while GazePlay's window has not the focus").isEmpty();
        assertThat(FxToolkit.call(navigator::shownScreen)).isEqualTo("sing-screen");
        FxToolkit.run(() -> focused.set(true));
        fixate("#sing-video-NPYr6f9ivXs", () -> !opened.isEmpty());
        assertThat(FxToolkit.call(navigator::shownScreen)).isEqualTo("sing-playing");
        // The browser takes the focus, the caregiver closes it: the songs again, tiles armed only after leaving.
        FxToolkit.run(() -> focused.set(false));
        assertThat(FxToolkit.call(navigator::shownScreen)).isEqualTo("sing-playing");
        FxToolkit.run(() -> focused.set(true));
        assertThat(FxToolkit.call(navigator::shownScreen)).isEqualTo("sing-screen");
        Point2D first = centre("#sing-video-NPYr6f9ivXs");
        Thread.sleep(SongLaunchGuard.MINIMUM_INTERVAL.toMillis());
        sendFor(first, 1500);
        assertThat(opened).as("a still gaze on a tile that appeared under it").hasSize(1);
    }

    @Test
    void withAGazeDrivenPointerBackToTheSongsAsksForAConfirmation() throws Exception {
        open("SING_ENABLED=true\nGAZE_DRIVEN_CURSOR=true\n");
        fixate("#menu-sing", () -> "sing-screen".equals(navigator.shownScreen()));
        fixate("#sing-video-NPYr6f9ivXs", () -> !opened.isEmpty());
        Thread.sleep(450); // the press guard of the screen
        FxToolkit.run(() -> root.lookup(".sing-back-to-list").fireEvent(press()));
        assertThat(FxToolkit.call(navigator::shownScreen)).isEqualTo("sing-playing");
        assertThat(lookup(".home-confirm")).isNotNull();
    }

    @Test
    void turningItOffDeletesTheKeptPictures() throws Exception {
        open("SING_ENABLED=true\n");
        fixate("#menu-sing", () -> "sing-screen".equals(navigator.shownScreen()));
        Path pictures = SingThumbnails.folder(Profiles.defaultProfile(temp).directory());
        waitFor("the pictures", () -> root.lookupAll(".sing-thumbnail").size() == 2);
        assertThat(pictures.resolve("au6du1rItcM.jpg")).exists();
        FxToolkit.run(() -> {
            navigator.showSettings();
            layout();
            ((CheckBox) root.lookup("#settings-sing-enabled")).setSelected(false);
        });
        Thread.sleep(450);
        FxToolkit.run(() -> saveTile().fireEvent(press()));
        waitFor("the pictures deleted", () -> !Files.exists(pictures));
        assertThat(lookup("#menu-sing")).isNull();
    }

    @Test
    void turningItOffClosesThePlayerPageForGoodAndReleasesThePictureClient() throws Exception {
        fakeDownloads = false;
        Path pictures = SingThumbnails.folder(Profiles.defaultProfile(temp).directory());
        Files.createDirectories(pictures);
        Files.write(pictures.resolve("NPYr6f9ivXs.jpg"), JPEG);
        Files.write(pictures.resolve("au6du1rItcM.jpg"), JPEG);
        open("SING_ENABLED=true\n");
        fixate("#menu-sing", () -> "sing-screen".equals(navigator.shownScreen()));
        waitFor("the pictures from the profile", () -> root.lookupAll(".sing-thumbnail").size() == 2);
        assertThat(FxToolkit.call(navigator::holdsPictureClient)).isTrue();
        fixate("#sing-video-NPYr6f9ivXs", () -> !opened.isEmpty());
        net.gazeplay.core.sing.LocalPlayerServer served = FxToolkit.call(navigator::playerServer);
        assertThat(served.isClosed()).isFalse();

        FxToolkit.run(() -> {
            navigator.showSettings();
            layout();
            ((CheckBox) root.lookup("#settings-sing-enabled")).setSelected(false);
        });
        Thread.sleep(450);
        FxToolkit.run(() -> saveTile().fireEvent(press()));
        waitFor("the pictures deleted", () -> !Files.exists(pictures));
        assertThat(served.isClosed()).as("the page served before").isTrue();
        assertThatThrownBy(() -> served.pageFor("NPYr6f9ivXs", java.util.Set.of("NPYr6f9ivXs")))
            .as("a page asked after turning it off").isInstanceOf(IOException.class);
        assertThat(FxToolkit.call(navigator::holdsPictureClient)).isFalse();
        assertThat(FxToolkit.call(() -> navigator.playerServer().isClosed())).as("a new one, not started").isFalse();
        // The old page does not answer any more.
        java.net.HttpURLConnection connection = (java.net.HttpURLConnection) opened.get(0).toURL()
            .openConnection(java.net.Proxy.NO_PROXY);
        connection.setConnectTimeout(2000);
        assertThatThrownBy(connection::getResponseCode).isInstanceOf(IOException.class);
    }

    private Node saveTile() {
        return root.lookupAll(".tile").stream()
            .filter(tile -> tile.lookupAll(".tile-label").stream()
                .anyMatch(l -> ((Label) l).getText().equals("Enregistrer")))
            .findFirst().orElseThrow();
    }

    private static javafx.scene.input.MouseEvent press() {
        return new javafx.scene.input.MouseEvent(javafx.scene.input.MouseEvent.MOUSE_PRESSED, 1, 1, 1, 1,
            javafx.scene.input.MouseButton.PRIMARY, 1, false, false, false, false, true, false, false, false,
            false, true, null);
    }

    @Test
    void anEmptyListSaysWhereToAddVideos() throws Exception {
        open("SING_ENABLED=true\nSING_VIDEOS=\n");
        FxToolkit.run(navigator::showSongs);
        assertThat(lookup(".sing-empty")).isNotNull();
        assertThat(lookup(".sing-back")).isNotNull();
    }

    @Test
    void theSettingsTurnItOnAndEditTheListWithCheckedLinks() throws Exception {
        open("");
        FxToolkit.run(() -> {
            navigator.showSettings();
            layout();
        });
        assertThat(FxToolkit.call(() -> ((Label) root.lookup("#settings-sing-consent")).getText()))
            .contains("YouTube").contains("Internet");
        FxToolkit.run(() -> {
            ((CheckBox) root.lookup("#settings-sing-enabled")).setSelected(true);
            ((TextField) root.lookup("#settings-sing-link")).setText("https://youtube.com.evil.com/watch?v=au6du1rItcM");
            ((Button) root.lookup("#settings-sing-add")).fire();
        });
        assertThat(FxToolkit.call(() -> root.lookup("#settings-sing-error").isVisible())).isTrue();
        assertThat(FxToolkit.call(() -> ((Label) root.lookup("#settings-sing-error")).getText()))
            .startsWith("Ce n'est pas un lien YouTube");
        FxToolkit.run(() -> {
            ((TextField) root.lookup("#settings-sing-link")).setText("https://youtu.be/a-b_C1234xY?feature=shared");
            ((TextField) root.lookup("#settings-sing-title")).setText("Une souris verte; | \\");
            ((Button) root.lookup("#settings-sing-add")).fire();
        });
        assertThat(FxToolkit.call(() -> root.lookup("#settings-sing-error").isVisible())).isFalse();
        FxToolkit.run(() -> {
            // The new video, selected, goes first; the second default video is renamed, the first one removed.
            ((Button) root.lookup("#settings-sing-up")).fire();
            ((Button) root.lookup("#settings-sing-up")).fire();
            list().getSelectionModel().select(2);
            ((TextField) root.lookup("#settings-sing-title")).setText("Pirouette");
            ((Button) root.lookup("#settings-sing-rename")).fire();
            list().getSelectionModel().select(1);
            ((Button) root.lookup("#settings-sing-remove")).fire();
        });
        assertThat(FxToolkit.call(() -> list().getItems().stream().map(v -> v.title()).toList()))
            .containsExactly("Une souris verte; | \\", "Pirouette");
        // The tiles ignore a press right after the screen appeared (double press on the previous screen).
        Thread.sleep(450);
        FxToolkit.run(() -> root.lookupAll(".tile").stream()
            .filter(tile -> tile.lookupAll(".tile-label").stream()
                .anyMatch(l -> ((Label) l).getText().equals("Enregistrer")))
            .findFirst().orElseThrow()
            .fireEvent(new javafx.scene.input.MouseEvent(javafx.scene.input.MouseEvent.MOUSE_PRESSED, 1, 1, 1, 1,
                javafx.scene.input.MouseButton.PRIMARY, 1, false, false, false, false, true, false, false, false,
                false, true, null)));
        Path file = Profiles.defaultProfile(temp).settingsFile();
        waitFor("the profile written", () -> {
            try {
                return Files.readString(file).contains("SING_ENABLED=true");
            } catch (IOException e) {
                return false;
            }
        });
        ProfileSettings again = ProfileSettings.load(Profiles.defaultProfile(temp), Locale.FRENCH);
        assertThat(again.settings().sing().enabled()).isTrue();
        assertThat(again.settings().sing().videos()).extracting(v -> v.id() + "=" + v.title())
            .containsExactly("a-b_C1234xY=Une souris verte; | \\", "au6du1rItcM=Pirouette");
        // Saving went back to the home screen, which now has the tile; nothing was downloaded by the settings.
        assertThat(lookup("#menu-sing")).isNotNull();
        assertThat(downloads).isEmpty();
    }

    @Test
    void withAGazeDrivenPointerTheSectionCannotBeChanged() throws Exception {
        open("GAZE_DRIVEN_CURSOR=true\n");
        FxToolkit.run(() -> {
            navigator.showSettings();
            layout();
        });
        assertThat(lookup("#settings-sing-locked")).isNotNull();
        assertThat(FxToolkit.call(() -> root.lookup("#settings-sing-enabled").isDisabled())).isTrue();
        assertThat(FxToolkit.call(() -> root.lookup("#settings-sing-add").isDisabled())).isTrue();
    }

    @SuppressWarnings("unchecked")
    private ListView<net.gazeplay.core.sing.SingVideo> list() {
        return (ListView<net.gazeplay.core.sing.SingVideo>) root.lookup("#settings-sing-list");
    }

    private void layout() {
        root.applyCss();
        root.layout();
    }

    private String label(String selector) {
        return root.lookup(selector).lookupAll(".tile-label").stream().map(n -> ((Label) n).getText())
            .findFirst().orElse("");
    }

    private Node lookup(String selector) {
        return FxToolkit.call(() -> {
            layout();
            return root.lookup(selector);
        });
    }

    private Point2D centre(String selector) {
        return FxToolkit.call(() -> {
            layout();
            Node node = root.lookup(selector);
            Bounds bounds = node.localToScreen(node.getBoundsInLocal());
            return new Point2D(bounds.getCenterX(), bounds.getCenterY());
        });
    }

    /** Looks elsewhere (arms the tile), then at the centre of {@code selector} until {@code done} holds. */
    private void fixate(String selector, BooleanSupplier done) throws Exception {
        away(350);
        Point2D centre = centre(selector);
        long end = System.nanoTime() + 4_000_000_000L;
        while (!FxToolkit.call(done::getAsBoolean)) {
            assertThat(System.nanoTime()).as("fixation on " + selector).isLessThan(end);
            tracker.send(GazeSample.at(centre.getX(), centre.getY(), System.nanoTime(), "tobii"));
            Thread.sleep(10);
        }
    }

    /** Looks at the bottom left corner of the window, on no tile. */
    private void away(long millis) throws InterruptedException {
        Point2D corner = FxToolkit.call(() -> root.localToScreen(5, 995));
        sendFor(corner, millis);
    }

    private void sendFor(Point2D point, long millis) throws InterruptedException {
        long end = System.nanoTime() + millis * 1_000_000L;
        while (System.nanoTime() < end) {
            tracker.send(GazeSample.at(point.getX(), point.getY(), System.nanoTime(), "tobii"));
            Thread.sleep(10);
        }
    }

    private static void waitFor(String what, BooleanSupplier condition) throws InterruptedException {
        long end = System.nanoTime() + 5_000_000_000L;
        while (!FxToolkit.call(condition::getAsBoolean)) {
            assertThat(System.nanoTime()).as("waiting for " + what).isLessThan(end);
            Thread.sleep(20);
        }
    }

    /** An eye tracker driven by the test. */
    private static final class FakeTracker implements GazeSource {
        private volatile GazeSink sink;

        @Override
        public String id() {
            return "tobii";
        }

        @Override
        public void start(GazeSink target) {
            sink = target;
        }

        @Override
        public void stop() {
            sink = null;
        }

        @Override
        public GazeSourceStatus status() {
            return GazeSourceStatus.RUNNING;
        }

        void send(GazeSample sample) {
            GazeSink target = sink;
            if (target != null) {
                target.accept(sample);
            }
        }
    }
}
