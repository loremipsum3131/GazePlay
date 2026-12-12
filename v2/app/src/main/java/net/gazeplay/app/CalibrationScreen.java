package net.gazeplay.app;

import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import net.gazeplay.app.CalibrationCheck.Point;
import net.gazeplay.app.CalibrationCheck.Quality;
import net.gazeplay.app.CalibrationCheck.Result;
import net.gazeplay.core.gaze.FxGazeService;
import net.gazeplay.core.i18n.BundleTranslations;
import net.gazeplay.core.session.DefaultGameScope;
import net.gazeplay.gaze.GazeSample;
import net.gazeplay.gaze.GazeSourceStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.BiFunction;

/**
 * Checks the calibration of the eye tracker (caregiver screen, opened from the settings): 9 targets, the live gaze
 * point, and for each target the offset of a stable fixation ({@link CalibrationCheck}), in pixels and in percent
 * of the screen diagonal, with a symbol and a word for its quality (never the colour alone).
 * <p>
 * Read only on the gaze chain: positions come from {@link FxGazeService#record}, which changes nothing the targets
 * of the application receive. With an eye tracker, only its samples are measured (the caregiver's mouse never
 * is); in mouse mode (also a pointer driven by the gaze through TD Control or Eye Control), the pointer is.
 * <p>
 * The Tobii calibration tool is never started from here: neither Tobii Experience (Windows, Tobii Eye Tracker
 * 4C / 5) nor Tobii Dynavox TD Control / Eye Tracking Settings (TD I-13, I-16) documents a command line or a URI
 * that opens its calibration. Sources (checked on 2026-12-12):
 * <ul>
 *   <li>Tobii help center, "Not happy with your calibration?" (https://help.tobii.com/hc/en-us/articles/213891645):
 *       in Tobii Experience, profiles and calibration are at the top right, next to the eye icon; "Improve
 *       calibration" from the profile;</li>
 *   <li>Tobii Dynavox, "How can I position the device to get a better calibration?"
 *       (https://us.tobiidynavox.com/blogs/support-articles/how-can-i-position-the-device-to-get-a-better-calibration):
 *       on the TD I-13 / I-16, calibrate in the Eye Tracking Settings app (Calibration tab on the PCEye);</li>
 *   <li>only undocumented switches of retired tools were found (Tobii.EyeX.Configuration.exe, Tobii.Configuration.exe
 *       {@code -Q}, Tobii developer forum), which must not be relied on.</li>
 * </ul>
 * The screen therefore only says where the calibration is. On macOS (no Tobii support) the help is not offered.
 */
final class CalibrationScreen {

    /** Operating systems, for the Tobii help. */
    enum Os {
        WINDOWS, LINUX, MAC_OS;

        static Os current() {
            String name = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
            if (name.startsWith("mac")) {
                return MAC_OS;
            }
            return name.startsWith("windows") ? WINDOWS : LINUX;
        }
    }

    /** Distance of the targets from the edges of the measured area, in pixels. */
    static final double MARGIN = 48;
    /**
     * Minimum distance between the bottom row of targets and the buttons under the measured area, as a fraction of
     * the screen height. With a pointer driven by the gaze through a program that clicks after a fixation (TD
     * Control), a pointer a little below a target must not rest on a button: it would be clicked.
     */
    static final double BUTTON_GAP_RATIO = 0.15;
    private static final double TARGET_RADIUS = 22;
    private static final double ACTIVE_RADIUS = 34;
    private static final double DOT_RADIUS = 16;
    private static final String ACTIVE = "calibration-target-active";

    private final BundleTranslations texts;
    private final FxGazeService gaze;
    private final boolean trackerMode;
    private final Locale locale;
    private final DefaultGameScope scope = new DefaultGameScope();
    private final StackPane view = new StackPane();
    private final Field field = new Field();
    private final Pane overlay = new Pane();
    private final Circle dot = new Circle(DOT_RADIUS);
    private final Label status = new Label();
    private final Label summary = new Label();
    private final List<Circle> rings = new ArrayList<>();
    private final List<Circle> centres = new ArrayList<>();
    private final List<Label> labels = new ArrayList<>();
    private final List<Line> lines = new ArrayList<>();
    private final List<Circle> marks = new ArrayList<>();
    private final CalibrationCheck check = new CalibrationCheck(CalibrationCheck.targets(1, 1, 0), 1);
    /** Last pointer position (mouse mode), in the coordinates of the field; measured at each frame. */
    private Point pointer;

    /**
     * @param trackerMode whether an eye tracker is in use (its samples are measured), else the pointer
     * @param clickTile   builds a click-only tile from a label and an action
     * @param onBack      leaves the screen (back to the settings)
     */
    CalibrationScreen(BundleTranslations texts, FxGazeService gaze, boolean trackerMode, Os os, Locale locale,
                      BiFunction<String, Runnable, Node> clickTile, Runnable onBack) {
        this.texts = texts;
        this.gaze = gaze;
        this.trackerMode = trackerMode;
        this.locale = locale;
        build(os, clickTile, onBack);
    }

    Node view() {
        return view;
    }

    /** Releases the recording, the frame loop and the listeners. Idempotent. */
    void close() {
        scope.close();
    }

    /** Resources still held (0 once closed; tests). */
    int registeredCount() {
        return scope.size();
    }

    private void build(Os os, BiFunction<String, Runnable, Node> clickTile, Runnable onBack) {
        view.setId("calibration-check");
        view.getStyleClass().add("calibration-screen");
        for (int i = 0; i < 9; i++) {
            Circle ring = new Circle(TARGET_RADIUS);
            ring.setId("calibration-target-" + i);
            ring.getStyleClass().add("calibration-target");
            Circle centre = new Circle(4);
            centre.getStyleClass().add("calibration-target-centre");
            Line line = new Line();
            line.getStyleClass().add("calibration-offset");
            line.setVisible(false);
            Circle mark = new Circle(7);
            mark.getStyleClass().add("calibration-measured");
            mark.setVisible(false);
            Label label = new Label();
            label.setId("calibration-result-" + i);
            label.getStyleClass().add("calibration-result");
            label.setVisible(false);
            label.setManaged(false);
            rings.add(ring);
            centres.add(centre);
            lines.add(line);
            marks.add(mark);
            labels.add(label);
            // The results under the drawing: a measured point is never hidden by a result.
            field.getChildren().add(0, label);
            field.getChildren().addAll(line, ring, centre, mark);
        }
        field.setMouseTransparent(true);

        Label title = new Label(texts.text("calibration.title"));
        title.getStyleClass().add("screen-title");
        status.setId("calibration-status");
        status.setWrapText(true);
        summary.setId("calibration-summary");
        summary.getStyleClass().add("calibration-summary");
        summary.setWrapText(true);
        summary.setVisible(false);
        summary.managedProperty().bind(summary.visibleProperty());
        scope.add(summary.managedProperty()::unbind);
        Label help = new Label(texts.text(os == Os.WINDOWS ? "calibration.tobii.windows" : "calibration.tobii.linux"));
        help.setId("calibration-tobii-help");
        help.getStyleClass().add("hint");
        help.setWrapText(true);
        help.setVisible(false);
        help.managedProperty().bind(help.visibleProperty());
        scope.add(help.managedProperty()::unbind);
        VBox top = new VBox(8, title, status, summary, help);
        top.setPadding(new Insets(24, 24, 0, 24));

        Node again = clickTile.apply(texts.text("calibration.restart"), this::restart);
        again.setId("calibration-restart");
        Node back = clickTile.apply(texts.text("calibration.back"), onBack);
        back.setId("calibration-back");
        FlowPane buttons = new FlowPane(16, 16, again);
        if (os != Os.MAC_OS) {
            // No Tobii support on macOS: nothing to calibrate there.
            Node tobii = clickTile.apply(texts.text("calibration.tobii.open"), () -> help.setVisible(!help.isVisible()));
            tobii.setId("calibration-tobii");
            buttons.getChildren().add(tobii);
        }
        buttons.getChildren().add(back);
        buttons.getChildren().forEach(button -> button.getStyleClass().add("calibration-button"));
        buttons.setAlignment(Pos.CENTER);
        buttons.setPadding(new Insets(0, 24, 24, 24));

        BorderPane layout = new BorderPane(field, top, null, buttons, null);
        dot.setId("calibration-gaze");
        dot.getStyleClass().add("calibration-gaze");
        dot.setManaged(false);
        dot.setVisible(false);
        overlay.getChildren().add(dot);
        overlay.setMouseTransparent(true);
        view.getChildren().addAll(layout, overlay);

        // Read only: nothing done here changes what the targets of the application receive.
        var recording = gaze.record(view, this::onSample);
        scope.add(recording::close);
        scope.everyFrame(now -> {
            if (!trackerMode && pointer != null) {
                // A still pointer sends no event: its position counts at each frame.
                measure(pointer, System.nanoTime());
            }
        });
        scope.listen(gaze.trackerStatusProperty(), (observable, before, now) -> updateStatus());
        updateStatus();
        showActive();
    }

    private void onSample(FxGazeService.Channel channel, GazeSample sample) {
        if (trackerMode != (channel == FxGazeService.Channel.EYE_TRACKER)) {
            return; // with a tracker, the caregiver's mouse is never measured; in mouse mode, only the pointer is
        }
        Point2D local = sample.valid() ? field.screenToLocal(sample.screenX(), sample.screenY()) : null;
        Point2D onScreen = sample.valid() ? overlay.screenToLocal(sample.screenX(), sample.screenY()) : null;
        if (local == null || onScreen == null) {
            dot.setVisible(false);
            pointer = null;
            check.lost();
            return;
        }
        dot.setCenterX(onScreen.getX());
        dot.setCenterY(onScreen.getY());
        dot.setVisible(true);
        Point position = new Point(local.getX(), local.getY());
        if (trackerMode) {
            measure(position, sample.timestampNanos());
        } else {
            pointer = position;
        }
    }

    private void updateStatus() {
        status.getStyleClass().remove("settings-warning");
        if (trackerMode && gaze.trackerStatusProperty().get() == GazeSourceStatus.UNAVAILABLE) {
            status.setText(texts.text("calibration.trackerUnavailable"));
            status.getStyleClass().add("settings-warning");
        } else {
            status.setText(texts.text(trackerMode ? "calibration.instructions" : "calibration.instructionsPointer"));
        }
    }

    private void restart() {
        check.restart();
        for (int i = 0; i < 9; i++) {
            labels.get(i).setVisible(false);
            lines.get(i).setVisible(false);
            marks.get(i).setVisible(false);
            labels.get(i).getStyleClass().removeAll(qualityClasses());
            marks.get(i).getStyleClass().removeAll(qualityClasses());
            lines.get(i).getStyleClass().removeAll(qualityClasses());
        }
        summary.setVisible(false);
        showActive();
    }

    private static List<String> qualityClasses() {
        return List.of(qualityClass(Quality.GOOD), qualityClass(Quality.FAIR), qualityClass(Quality.POOR));
    }

    private static String qualityClass(Quality quality) {
        return "calibration-" + quality.name().toLowerCase(Locale.ROOT);
    }

    /** Offers a position to the active target and shows its result once measured. */
    private void measure(Point position, long nanos) {
        int active = check.active();
        check.offer(position, nanos).ifPresent(result -> show(active, result));
    }

    /** Shows the result just measured for target {@code index} and the next target. */
    private void show(int index, Result result) {
        String quality = qualityClass(result.quality());
        Label label = labels.get(index);
        label.setText(resultText(result));
        label.getStyleClass().add(quality);
        label.setVisible(true);
        marks.get(index).getStyleClass().add(quality);
        lines.get(index).getStyleClass().add(quality);
        marks.get(index).setVisible(true);
        lines.get(index).setVisible(true);
        if (check.finished()) {
            List<Result> results = check.results();
            double pixels = results.stream().mapToDouble(Result::pixels).average().orElse(0);
            double percent = CalibrationCheck.meanPercent(results).orElse(0.0);
            summary.setText(texts.text("calibration.summary", qualityText(Quality.of(percent)), round(pixels),
                oneDecimal(percent)));
            summary.setVisible(true);
        }
        showActive();
        field.requestLayout();
    }

    /** "✓ Good: 23 px (1.4 %)": a symbol and a word, not only a colour. */
    String resultText(Result result) {
        return texts.text("calibration.result", qualityText(result.quality()), round(result.pixels()),
            oneDecimal(result.percent()));
    }

    private String qualityText(Quality quality) {
        return texts.text("calibration.quality." + quality.name());
    }

    private static String round(double value) {
        return Long.toString(Math.round(value));
    }

    private String oneDecimal(double value) {
        return String.format(locale, "%.1f", value);
    }

    private void showActive() {
        int active = check.active();
        for (int i = 0; i < 9; i++) {
            boolean on = i == active;
            rings.get(i).setRadius(on ? ACTIVE_RADIUS : TARGET_RADIUS);
            rings.get(i).getStyleClass().remove(ACTIVE);
            if (on) {
                rings.get(i).getStyleClass().add(ACTIVE);
            }
        }
    }

    /** The measured area: the targets, a margin from its edges, and the results next to them. */
    private final class Field extends Pane {
        private double placedWidth = -1;
        private double placedHeight = -1;

        @Override
        protected void layoutChildren() {
            double width = getWidth();
            double height = getHeight();
            double screenHeight = getScene() == null ? height : getScene().getHeight();
            // The buttons are right under this area: the bottom row stays well above them.
            List<Point> targets = CalibrationCheck.targets(width, height, MARGIN,
                Math.max(MARGIN, BUTTON_GAP_RATIO * screenHeight));
            if (width != placedWidth || height != placedHeight) {
                // Only on a new size: a result shown must never restart the fixation in progress.
                placedWidth = width;
                placedHeight = height;
                double diagonal = getScene() == null ? Math.hypot(width, height)
                    : Math.hypot(getScene().getWidth(), getScene().getHeight());
                check.place(targets, diagonal);
            }
            for (int i = 0; i < 9; i++) {
                Point target = targets.get(i);
                rings.get(i).setCenterX(target.x());
                rings.get(i).setCenterY(target.y());
                centres.get(i).setCenterX(target.x());
                centres.get(i).setCenterY(target.y());
                Result result = check.result(i);
                if (result != null) {
                    // Drawn relative to the target: still right after a resize.
                    double dx = result.measured().x() - result.target().x();
                    double dy = result.measured().y() - result.target().y();
                    lines.get(i).setStartX(target.x());
                    lines.get(i).setStartY(target.y());
                    lines.get(i).setEndX(target.x() + dx);
                    lines.get(i).setEndY(target.y() + dy);
                    marks.get(i).setCenterX(target.x() + dx);
                    marks.get(i).setCenterY(target.y() + dy);
                }
                Label label = labels.get(i);
                label.autosize();
                double x = Math.clamp(target.x() - label.getWidth() / 2, 0, Math.max(0, width - label.getWidth()));
                // Below the target, above it on the bottom row.
                double y = i >= 6 ? target.y() - ACTIVE_RADIUS - 8 - label.getHeight() : target.y() + ACTIVE_RADIUS + 8;
                label.relocate(x, y);
            }
        }
    }

    /** The measure in progress (tests). */
    CalibrationCheck check() {
        return check;
    }

    /** Where target {@code index} is on the screen (tests). */
    Optional<Point2D> targetOnScreen(int index) {
        Circle ring = rings.get(index);
        return Optional.ofNullable(field.localToScreen(ring.getCenterX(), ring.getCenterY()));
    }
}
