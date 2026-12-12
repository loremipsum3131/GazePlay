package net.gazeplay.app;

import javafx.animation.AnimationTimer;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import net.gazeplay.core.catalog.GameCatalog;
import net.gazeplay.core.i18n.BundleTranslations;
import net.gazeplay.core.stats.GazeChannel;
import net.gazeplay.core.stats.GazeTrace;
import net.gazeplay.core.stats.HeatMap;
import net.gazeplay.core.stats.SessionRecord;
import net.gazeplay.core.stats.StatsDirectory.StoredSession;
import net.gazeplay.core.stats.StatsPolicy;
import net.gazeplay.core.stats.StatsService;
import net.gazeplay.sdk.GameDescriptor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;

/**
 * Statistics of the profile (ADR-0011): its games, v2 and GazePlay 1.x, most recent first; for the chosen game
 * its results, a heat map computed on the statistics thread when shown (no image is written), and a replay of
 * the recorded positions on a neutral background. Exports the profile's statistics to a zip chosen by the user,
 * after a warning that the zip holds sensitive data, unencrypted, and deletes them after a confirmation. Says
 * what the profile records and how long it is kept (ADR-0012).
 * <p>
 * For the caregiver: every control is click only (no gaze target), so a gaze on this screen never acts. No
 * file is read or written on the JavaFX thread; results of the background work are ignored once the screen is
 * closed or another game is chosen.
 */
final class StatisticsScreen implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(StatisticsScreen.class);
    private static final double MAP_WIDTH = 720;
    private static final double MAP_MAX_HEIGHT = 450;
    private static final int HEAT_COLUMNS = 160;
    private static final long REPLAY_TRAIL_MS = 800;
    /** Gaze-driven cursor: delay before the deletion can be confirmed. */
    static final java.time.Duration CONFIRM_DELAY = java.time.Duration.ofSeconds(3);

    /** Asks the user where to write the export ({@link #fileChooser} in the application, a fixed path in tests). */
    @FunctionalInterface
    interface ExportTarget {
        Optional<Path> choose(Window owner);
    }

    private final StatsService statistics;
    private final BundleTranslations texts;
    private final GameCatalog catalog;
    private final Locale locale;
    private final ExportTarget exportTarget;
    private final Map<String, String> gameNames = new HashMap<>();
    private final DateTimeFormatter dateFormat;

    private final BorderPane view = new BorderPane();
    private final ListView<StoredSession> sessions = new ListView<>();
    private final Label status = new Label();
    private final HBox confirmation = new HBox(16);
    private final HBox exportWarning = new HBox(16);
    private final VBox details = new VBox(8);
    private final Label results = new Label();
    private final StackPane map = new StackPane();
    private final Rectangle background = new Rectangle();
    private final ImageView heat = new ImageView();
    private final Canvas replayCanvas = new Canvas();
    private final ToggleGroup channels = new ToggleGroup();
    private final Button replay = new Button();
    private final AnimationTimer replayTimer = new AnimationTimer() {
        @Override
        public void handle(long now) {
            drawReplay(now);
        }
    };

    /** Incremented whenever the shown game changes: results of earlier background work are dropped. */
    private int generation;
    private SessionRecord shown;
    private long replayStart = -1;
    private int replayFrom;
    private boolean closed;
    private final boolean gazeDrivenCursor;
    private final Button deleteYes;
    /** Gaze-driven cursor: the pointer came onto the enabled "Yes" button. */
    private boolean deleteReached;
    /** Gaze-driven cursor: "Yes" is enabled only after this delay. */
    private final PauseTransition confirmDelay = new PauseTransition(
        javafx.util.Duration.millis((double) CONFIRM_DELAY.toMillis()));

    StatisticsScreen(StatsService statistics, BundleTranslations texts, GameCatalog catalog, Locale locale,
                     Runnable onBack, ExportTarget exportTarget) {
        this(statistics, texts, catalog, locale, onBack, exportTarget, false);
    }

    /**
     * @param gazeDrivenCursor the pointer is moved by the gaze through a program that clicks wherever the user
     *                         looks: confirming the deletion then needs {@link #CONFIRM_DELAY} and a pointer that
     *                         came onto the button on purpose
     */
    StatisticsScreen(StatsService statistics, BundleTranslations texts, GameCatalog catalog, Locale locale,
                     Runnable onBack, ExportTarget exportTarget, boolean gazeDrivenCursor) {
        this(statistics, texts, catalog, locale, onBack, exportTarget, gazeDrivenCursor, StatsPolicy.DEFAULT);
    }

    /** @param policy what the profile records and how long it is kept ({@code STATS_*}), told on the screen */
    StatisticsScreen(StatsService statistics, BundleTranslations texts, GameCatalog catalog, Locale locale,
                     Runnable onBack, ExportTarget exportTarget, boolean gazeDrivenCursor, StatsPolicy policy) {
        this.statistics = statistics;
        this.gazeDrivenCursor = gazeDrivenCursor;
        this.texts = texts;
        this.catalog = catalog;
        this.locale = locale;
        this.exportTarget = exportTarget;
        this.dateFormat = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM).withLocale(locale);

        Label title = new Label(texts.text("stats.title"));
        title.getStyleClass().add("screen-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button export = button("stats-export", texts.text("stats.export"), () -> showExportWarning(true));
        Button delete = button("stats-delete", texts.text("stats.delete"), this::askToDelete);
        Button back = button("stats-back", texts.text("stats.back"), onBack);
        HBox top = new HBox(16, title, spacer, export, delete, back);
        top.setAlignment(Pos.CENTER_LEFT);

        Label question = new Label(texts.text("stats.deleteConfirm"));
        question.setWrapText(true);
        HBox.setHgrow(question, Priority.ALWAYS);
        deleteYes = button("stats-delete-confirm", texts.text("stats.deleteYes"), this::confirmDelete);
        // Armed by a pointer that comes onto the button once it is enabled (one resting there does not count).
        deleteYes.addEventHandler(MouseEvent.MOUSE_ENTERED, event -> deleteReached = !deleteYes.isDisabled());
        confirmDelay.setOnFinished(event -> deleteYes.setDisable(false));
        confirmation.getChildren().addAll(question, deleteYes,
            button("stats-delete-cancel", texts.text("stats.cancel"), () -> showConfirmation(false)));
        confirmation.setAlignment(Pos.CENTER_LEFT);
        confirmation.getStyleClass().add("stats-confirmation");
        showConfirmation(false);

        // The zip leaves GazePlay's control: say so every time, before the file is chosen.
        Label warning = new Label(texts.text("stats.exportWarning"));
        warning.setId("stats-export-warning-text");
        warning.setWrapText(true);
        warning.getStyleClass().add("settings-warning");
        HBox.setHgrow(warning, Priority.ALWAYS);
        exportWarning.getChildren().addAll(warning,
            button("stats-export-confirm", texts.text("stats.exportContinue"), this::export),
            button("stats-export-cancel", texts.text("stats.cancel"), () -> showExportWarning(false)));
        exportWarning.setId("stats-export-warning");
        exportWarning.setAlignment(Pos.CENTER_LEFT);
        exportWarning.getStyleClass().add("stats-confirmation");
        showExportWarning(false);

        Label privacy = new Label(privacyText(texts, policy));
        privacy.setId("stats-privacy");
        privacy.setWrapText(true);
        privacy.getStyleClass().add("hint");

        status.setId("stats-status");
        status.getStyleClass().add("hint");
        VBox header = new VBox(12, top, privacy, confirmation, exportWarning, status);
        header.setPadding(new Insets(24, 24, 12, 24));

        sessions.setId("stats-sessions");
        sessions.setPrefWidth(460);
        sessions.setCellFactory(list -> new SessionCell());
        sessions.getSelectionModel().selectedItemProperty().addListener((observable, before, chosen) -> show(chosen));
        BorderPane.setMargin(sessions, new Insets(0, 12, 24, 24));

        results.setId("stats-results");
        results.setWrapText(true);
        background.setFill(Color.web("#2b303b"));
        heat.setId("stats-heatmap");
        heat.setSmooth(true);
        heat.setPreserveRatio(false);
        replayCanvas.setMouseTransparent(true);
        map.getChildren().addAll(background, heat, replayCanvas);
        map.setAlignment(Pos.TOP_LEFT);
        map.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        HBox heatChoices = new HBox(8);
        for (Set<GazeChannel> choice : List.of(EnumSet.of(GazeChannel.GAZE), EnumSet.of(GazeChannel.MOUSE),
            EnumSet.allOf(GazeChannel.class))) {
            ToggleButton toggle = new ToggleButton(texts.text(choice.size() == 2 ? "stats.heatBoth"
                : choice.contains(GazeChannel.GAZE) ? "stats.heatGaze" : "stats.heatMouse"));
            toggle.setUserData(choice);
            toggle.setToggleGroup(channels);
            heatChoices.getChildren().add(toggle);
        }
        channels.selectToggle(channels.getToggles().get(2));
        channels.selectedToggleProperty().addListener((observable, before, chosen) -> {
            if (chosen == null) {
                channels.selectToggle(before); // always one choice
            } else if (shown != null) {
                computeHeatMap(shown, generation);
            }
        });
        replay.setId("stats-replay");
        replay.setOnAction(event -> toggleReplay());
        heatChoices.getChildren().add(replay);
        details.getChildren().addAll(results, heatChoices, map);
        details.setPadding(new Insets(0, 24, 24, 12));
        details.setVisible(false);

        view.setTop(header);
        view.setLeft(sessions);
        view.setCenter(details);
        view.getStyleClass().add("statistics-screen");
        refresh(null);
    }

    /** The default {@link ExportTarget}: a save dialog for a zip file. */
    static ExportTarget fileChooser(BundleTranslations texts) {
        return owner -> {
            FileChooser chooser = new FileChooser();
            chooser.setTitle(texts.text("stats.exportTitle"));
            chooser.setInitialFileName("gazeplay-statistics.zip");
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Zip", "*.zip"));
            return Optional.ofNullable(chooser.showSaveDialog(owner)).map(java.io.File::toPath);
        };
    }

    Node view() {
        return view;
    }

    /** What the profile records and how long it is kept, in the words of the settings screen. */
    static String privacyText(BundleTranslations texts, StatsPolicy policy) {
        return texts.text("stats.privacy", texts.text("settings.statsRecording." + policy.recording().name()),
            SettingsScreen.retentionText(texts, policy.retentionDays()));
    }

    private static Button button(String id, String text, Runnable action) {
        Button button = new Button(text);
        button.setId(id);
        button.getStyleClass().add("stats-button");
        button.setOnAction(event -> action.run());
        return button;
    }

    private void showExportWarning(boolean visible) {
        if (visible) {
            showConfirmation(false);
        }
        exportWarning.setVisible(visible);
        exportWarning.setManaged(visible);
    }

    private void showConfirmation(boolean visible) {
        if (visible) {
            showExportWarning(false);
        }
        confirmation.setVisible(visible);
        confirmation.setManaged(visible);
        confirmDelay.stop();
        deleteReached = false;
        if (visible && gazeDrivenCursor) {
            // A click of the gaze-driving program on "Delete" must not also press "Yes" just below it.
            deleteYes.setDisable(true);
            confirmDelay.playFromStart();
        } else {
            deleteYes.setDisable(false);
        }
    }

    private void confirmDelete() {
        if (gazeDrivenCursor && (deleteYes.isDisabled() || !deleteReached)) {
            return;
        }
        delete();
    }

    /** Reads the list of games in the background, then shows {@code message} (or says that there is none). */
    private void refresh(String message) {
        status.setText(texts.text("stats.loading"));
        int request = ++generation;
        whenDone(statistics.list(), request, (list, failure) -> {
            sessions.getItems().setAll(list == null ? List.of() : list);
            status.setText(message != null ? message : list == null || list.isEmpty() ? texts.text("stats.empty") : "");
            if (list != null && !list.isEmpty()) {
                sessions.getSelectionModel().selectFirst();
            }
        });
    }

    /** Runs {@code then} on the JavaFX thread once {@code future} is done, unless the screen moved on. */
    private <T> void whenDone(CompletableFuture<T> future, int request, BiConsumer<T, Throwable> then) {
        onFxThread(future, (value, failure) -> {
            if (request == generation) {
                then.accept(value, failure);
            }
        });
    }

    /** Runs {@code then} on the JavaFX thread once {@code future} is done, unless the screen is closed. */
    @SuppressWarnings("FutureReturnValueIgnored") // failures are handed to then
    private <T> void onFxThread(CompletableFuture<T> future, BiConsumer<T, Throwable> then) {
        future.whenComplete((value, failure) -> Platform.runLater(() -> {
            if (!closed) {
                then.accept(value, failure);
            }
        }));
    }

    private void show(StoredSession chosen) {
        stopReplay();
        shown = null;
        heat.setImage(null);
        clearCanvas();
        int request = ++generation;
        if (chosen == null) {
            details.setVisible(false);
            return;
        }
        details.setVisible(true);
        results.setText(summary(chosen.summary()) + "\n" + texts.text("stats.loading"));
        replay.setDisable(true);
        whenDone(statistics.load(chosen.file()), request, (record, failure) -> {
            if (failure != null) {
                log.warn("Cannot read {}", chosen.file(), failure);
                results.setText(summary(chosen.summary()) + "\n" + texts.text("stats.unreadable"));
                return;
            }
            shown = record;
            String text = summary(record);
            if (!record.trace().recorded()) {
                text += "\n" + texts.text("stats.noTrace");
            } else if (record.trace().size() == 0) {
                text += "\n" + texts.text("stats.noPositions");
            } else if (record.trace().truncated()) {
                text += "\n" + texts.text("stats.truncated");
            }
            results.setText(text);
            layoutMap(record);
            replay.setDisable(record.trace().size() == 0);
            computeHeatMap(record, request);
        });
    }

    private String summary(SessionRecord record) {
        StringBuilder text = new StringBuilder(gameName(record));
        if (record.formatVersion() == 1) {
            text.append(" (").append(texts.text("stats.v1")).append(')');
        }
        text.append('\n').append(texts.text("stats.date", dateFormat.format(record.start())));
        text.append('\n').append(texts.text("stats.duration", format(record.duration())));
        if (!record.variant().isEmpty()) {
            text.append('\n').append(texts.text("stats.variant", record.variant()));
        }
        text.append('\n').append(texts.text("stats.goals", record.goalsReached(), record.goalsToReach()));
        text.append('\n').append(texts.text("stats.mistakes", record.mistakes()));
        List<Long> durations = record.durationsBetweenGoals();
        if (!durations.isEmpty()) {
            long mean = durations.stream().mapToLong(Long::longValue).sum() / durations.size();
            text.append('\n').append(texts.text("stats.meanTime", format(Duration.ofMillis(mean))));
        }
        return text.toString();
    }

    private static String format(Duration duration) {
        long seconds = duration.toSeconds();
        if (seconds < 60) {
            return String.format(Locale.ROOT, "%.1f s", duration.toMillis() / 1000.0);
        }
        return String.format(Locale.ROOT, "%d min %02d s", seconds / 60, seconds % 60);
    }

    /** Translated name of the game: the v2 game's name if installed, else the recorded name. */
    private String gameName(SessionRecord record) {
        return gameNames.computeIfAbsent(record.gameId() + "/" + record.legacyName(), key -> {
            Optional<GameDescriptor> game = record.gameId().isEmpty() ? Optional.empty() : catalog.find(record.gameId());
            if (game.isEmpty() && !record.legacyName().isEmpty()) {
                game = catalog.find(record.legacyName());
            }
            return game.map(descriptor -> BundleTranslations.forGame(descriptor.type().getClassLoader(), locale,
                descriptor.resourceRoots()).text("game.name")).orElse(record.gameName());
        });
    }

    private void layoutMap(SessionRecord record) {
        double ratio = record.areaWidth() > 0 && record.areaHeight() > 0
            ? record.areaHeight() / record.areaWidth() : 10.0 / 16;
        double width = MAP_WIDTH;
        double height = width * ratio;
        if (height > MAP_MAX_HEIGHT) {
            height = MAP_MAX_HEIGHT;
            width = height / ratio;
        }
        background.setWidth(width);
        background.setHeight(height);
        heat.setFitWidth(width);
        heat.setFitHeight(height);
        replayCanvas.setWidth(width);
        replayCanvas.setHeight(height);
        map.setPrefSize(width, height);
    }

    @SuppressWarnings("unchecked")
    private void computeHeatMap(SessionRecord record, int request) {
        Set<GazeChannel> chosen = (Set<GazeChannel>) channels.getSelectedToggle().getUserData();
        double ratio = record.areaWidth() > 0 && record.areaHeight() > 0
            ? record.areaHeight() / record.areaWidth() : 10.0 / 16;
        int rows = Math.clamp(Math.round(HEAT_COLUMNS * ratio), 1, HeatMap.MAX_CELLS / HEAT_COLUMNS);
        GazeTrace trace = record.trace();
        whenDone(statistics.submit(() -> HeatMap.of(trace, chosen, HEAT_COLUMNS, rows, 2.5)), request,
            (heatMap, failure) -> {
                if (failure != null) {
                    log.warn("Cannot compute the heat map", failure);
                    return;
                }
                heat.setImage(image(heatMap));
            });
    }

    /** Transparent where nothing was looked at, then blue to red. Small image, scaled smoothly by the view. */
    private static WritableImage image(HeatMap heatMap) {
        WritableImage image = new WritableImage(heatMap.columns(), heatMap.rows());
        PixelWriter pixels = image.getPixelWriter();
        for (int row = 0; row < heatMap.rows(); row++) {
            for (int column = 0; column < heatMap.columns(); column++) {
                float value = heatMap.value(column, row);
                pixels.setColor(column, row, value < 0.02f ? Color.TRANSPARENT
                    : Color.hsb(240 * (1 - value), 1, 1, Math.min(1, 0.25 + value) * 0.85));
            }
        }
        return image;
    }

    private void toggleReplay() {
        if (replayStart >= 0) {
            stopReplay();
            heat.setVisible(true);
            clearCanvas();
            return;
        }
        if (shown == null || shown.trace().size() == 0) {
            return;
        }
        heat.setVisible(false);
        replayStart = System.nanoTime();
        replayFrom = 0;
        replay.setText(texts.text("stats.stop"));
        replayTimer.start();
    }

    private void stopReplay() {
        replayTimer.stop();
        replayStart = -1;
        heat.setVisible(true);
        replay.setText(texts.text("stats.replay"));
    }

    private void clearCanvas() {
        replayCanvas.getGraphicsContext2D().clearRect(0, 0, replayCanvas.getWidth(), replayCanvas.getHeight());
    }

    /** One replay frame: the positions of the last {@link #REPLAY_TRAIL_MS}, fading, the newest the largest. */
    private void drawReplay(long now) {
        GazeTrace trace = shown == null ? null : shown.trace();
        if (trace == null || replayStart < 0) {
            stopReplay();
            return;
        }
        long elapsed = (now - replayStart) / 1_000_000;
        while (replayFrom < trace.size() && trace.time(replayFrom) < elapsed - REPLAY_TRAIL_MS) {
            replayFrom++;
        }
        GraphicsContext graphics = replayCanvas.getGraphicsContext2D();
        double width = replayCanvas.getWidth();
        double height = replayCanvas.getHeight();
        graphics.clearRect(0, 0, width, height);
        for (int i = replayFrom; i < trace.size() && trace.time(i) <= elapsed; i++) {
            double age = (elapsed - trace.time(i)) / (double) REPLAY_TRAIL_MS;
            double radius = 4 + 10 * (1 - age);
            Color color = trace.channel(i) == GazeChannel.GAZE ? Color.web("#ffb000") : Color.web("#4fc3f7");
            graphics.setFill(color.deriveColor(0, 1, 1, Math.max(0.1, 1 - age)));
            graphics.fillOval(trace.x(i) * width - radius, trace.y(i) * height - radius, 2 * radius, 2 * radius);
        }
        if (replayFrom >= trace.size()) {
            stopReplay();
            clearCanvas();
        }
    }

    private void export() {
        showExportWarning(false);
        Window owner = view.getScene() == null ? null : view.getScene().getWindow();
        Optional<Path> target = exportTarget.choose(owner);
        if (target.isEmpty()) {
            return;
        }
        status.setText(texts.text("stats.loading"));
        // Not tied to the shown game: an export finishes even if another game is chosen meanwhile.
        onFxThread(statistics.exportZip(target.get()), (count, failure) -> {
            if (failure != null) {
                log.error("Export to {} failed", target.get(), failure);
                status.setText(texts.text("stats.exportFailed"));
            } else {
                status.setText(texts.text("stats.exported", count, target.get()));
            }
        });
    }

    private void askToDelete() {
        showConfirmation(true);
    }

    private void delete() {
        showConfirmation(false);
        stopReplay();
        status.setText(texts.text("stats.loading"));
        onFxThread(statistics.deleteAll(), (count, failure) -> {
            if (failure != null) {
                log.error("Deleting the statistics failed", failure);
            }
            sessions.getItems().clear();
            refresh(failure != null ? texts.text("stats.deleteFailed") : texts.text("stats.deleted", count));
        });
    }

    /**
     * Stops the replay and cancels the reads in progress (list, game, heat map); late background results are
     * ignored. An export or a deletion already asked for still completes.
     */
    @Override
    public void close() {
        closed = true;
        statistics.cancelReads();
        confirmDelay.stop();
        replayTimer.stop();
        heat.setImage(null);
        shown = null;
    }

    private final class SessionCell extends ListCell<StoredSession> {
        @Override
        protected void updateItem(StoredSession item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                return;
            }
            SessionRecord summary = item.summary();
            setText(dateFormat.format(summary.start()) + "  ·  " + gameName(summary) + "\n"
                + format(summary.duration()) + "  ·  "
                + texts.text("stats.goals", summary.goalsReached(), summary.goalsToReach()));
        }
    }
}
