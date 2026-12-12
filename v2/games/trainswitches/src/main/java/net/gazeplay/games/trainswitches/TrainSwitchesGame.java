package net.gazeplay.games.trainswitches;

import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.PathTransition;
import javafx.animation.Timeline;
import javafx.beans.binding.DoubleBinding;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundImage;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.media.Media;
import javafx.scene.media.MediaException;
import javafx.scene.media.MediaPlayer;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.QuadCurve;
import javafx.scene.text.Font;
import net.gazeplay.games.trainswitches.logic.Clock;
import net.gazeplay.games.trainswitches.logic.Geometry;
import net.gazeplay.games.trainswitches.logic.Level;
import net.gazeplay.games.trainswitches.logic.TrainColor;
import net.gazeplay.games.trainswitches.logic.TrainDispatcher;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Train switches (v1 {@code TrainSwitches}): trains of random colours leave the cave and follow the tracks; the
 * player looks at the switches to change their position, so that each train reaches the station of its colour. A
 * train at its own station is a goal, at another one a mistake. The timing of the departures, pauses and score is
 * in {@link TrainDispatcher}, the networks in {@link Level}; this class draws them, as v1 did.
 * <p>
 * Differences with v1: v1 forced the user's {@code ANIMATION_SPEED_RATIO} setting to 0.75 (and kept it for every
 * other game); v2 never changes a setting: the trains run at 0.75 here only, as they did in v1. The resume button of
 * the pause variant only reacts during a pause (v1: hidden, but the eye tracker could trigger it at any time, which
 * threw an exception or sent a train twice).
 */
@GazePlayGame(id = "trainswitches", legacyName = "TrainSwitches",
    category = {GameCategory.ACTION_REACTION, GameCategory.SELECTION}, variants = TrainSwitchesVariant.class)
public final class TrainSwitchesGame implements Game<TrainSwitchesVariant> {

    static final String SWITCH_STYLE = "trainswitches-switch";
    static final String RESUME_STYLE = "trainswitches-resume";
    static final String TRAIN_STYLE = "trainswitches-train";
    static final String SCORE_STYLE = "trainswitches-score";
    static final String STOPWATCH_STYLE = "trainswitches-stopwatch";
    static final String GAUGE_STYLE = "trainswitches-gauge";
    static final String CURVE_STYLE = "trainswitches-curve";

    /** v1 {@code setAnimationSpeedRatio(0.75)} at the start, then each section played at that rate. */
    static final double TRAIN_RATE = 0.75;
    /** v1 {@code playWinTransition(50, ...)}. */
    private static final Duration WIN_DELAY = Duration.ofMillis(50);
    private static final javafx.util.Duration MARK_FADE = javafx.util.Duration.seconds(3);
    private static final int COUNTDOWN_SECONDS = (int) (TrainDispatcher.INITIAL_DELAY / 1000);
    private static final System.Logger LOG = System.getLogger(TrainSwitchesGame.class.getName());

    private GameContext context;
    private Level level;
    private TrainDispatcher dispatcher;
    private long startMillis;
    private final Pane mainPane = new Pane();
    private final ProgressIndicator gauge = new ProgressIndicator(0);
    private final List<Path> sectionPaths = new ArrayList<>();
    private final List<SwitchView> switches = new ArrayList<>();
    private final List<StationView> stations = new ArrayList<>();
    /** Trains on the tracks, for their two-picture animation. */
    private final List<Train> trains = new ArrayList<>();
    /** Trains moving along a section (v1 {@code transitions}): paused and resumed together. */
    private final List<Train> running = new ArrayList<>();
    /** Section transitions of the trains that arrived, reused by the next trains. */
    private final Deque<PathTransition> freeTransitions = new ArrayDeque<>();
    /** Check marks and crosses shown on the stations, reused once faded. */
    private final List<Mark> marks = new ArrayList<>();
    private DoubleBinding trainWidth;
    private DoubleBinding trainHeight;
    private Label score;
    private Label stopwatch;
    private int stopwatchShown = -1;
    private boolean stopwatchRunning = true;
    private Button resumeButton;
    private MediaPlayer trainSound;
    private Train trainWaiting;
    private SwitchView switchWaiting;
    private boolean won;

    @Override
    public void start(GameContext gameContext, TrainSwitchesVariant variant) {
        this.context = gameContext;
        this.level = Level.of(variant.stations());
        this.startMillis = System.nanoTime() / 1_000_000;
        this.dispatcher = new TrainDispatcher(variant.mode(), context.variantNumber(), startMillis);
        trainWidth = context.widthProperty().divide(level.width()).divide(2);
        trainHeight = context.heightProperty().divide(level.height()).divide(2);
        gauge.setOpacity(0);
        gauge.setMouseTransparent(true);
        gauge.getStyleClass().add(GAUGE_STYLE);
        createTrainSound();

        Pane root = context.root();
        Background previous = root.getBackground();
        root.setBackground(new Background(new BackgroundImage(context.assets().image("images/background.png"),
            null, null, null, null)));
        context.scope().onClose(() -> root.setBackground(previous));

        BorderPane borderPane = new BorderPane();
        root.getChildren().add(borderPane);
        borderPane.setCenter(mainPane);

        // v1 drawing order: sections, stations, switches.
        for (Level.Section section : level.sections()) {
            sectionPaths.add(drawSection(section));
        }
        mainPane.getChildren().addAll(sectionPaths);
        for (Level.Station station : level.stationList()) {
            StationView view = new StationView(station);
            stations.add(view);
            mainPane.getChildren().add(view.shape);
        }
        for (Level.Switch spec : level.switches()) {
            SwitchView view = new SwitchView(spec);
            switches.add(view);
            mainPane.getChildren().add(view.group);
        }

        HBox botBox = new HBox();
        botBox.setAlignment(Pos.CENTER);
        botBox.setPadding(new Insets(20, 0, 0, 0));
        borderPane.setBottom(botBox);

        score = new Label();
        score.setFont(new Font(60));
        score.setPadding(new Insets(0, 50, 0, 0));
        score.getStyleClass().add(SCORE_STYLE);
        botBox.getChildren().add(score);

        if (variant.mode() == net.gazeplay.games.trainswitches.logic.Mode.PAUSE) {
            botBox.getChildren().add(createResumeButton());
        }

        stopwatch = new Label();
        stopwatch.setPadding(new Insets(0, 0, 0, 50));
        stopwatch.setFont(new Font(60));
        stopwatch.getStyleClass().add(STOPWATCH_STYLE);
        botBox.getChildren().add(stopwatch);

        ImageView cave = new ImageView(context.assets().image("images/cave.png"));
        cave.setManaged(false);
        cave.setPreserveRatio(true);
        cave.fitWidthProperty().bind(context.widthProperty().subtract(Geometry.X_OFFSET).divide(level.width())
            .multiply(1.5));
        cave.fitHeightProperty().bind(context.heightProperty().subtract(Geometry.Y_OFFSET).divide(level.height())
            .multiply(1.5));
        cave.xProperty().bind(gridX(level.cave().x()).subtract(cave.fitWidthProperty().divide(2)));
        cave.yProperty().bind(gridY(level.cave().y()).subtract(cave.fitHeightProperty().divide(1.5)));
        mainPane.getChildren().add(cave);

        countdown(cave);

        context.scope().everyFrame(this::frame);
        root.getChildren().add(gauge);
    }

    /** v1 initial countdown: an orange disc counting down 5 s, turning green while it moves to the cave. */
    private void countdown(ImageView cave) {
        StackPane stackPane = new StackPane();
        stackPane.layoutXProperty().bind(context.widthProperty().subtract(stackPane.widthProperty()).divide(2));
        stackPane.layoutYProperty().bind(context.heightProperty().subtract(stackPane.heightProperty()).divide(2));
        mainPane.getChildren().add(stackPane);

        Circle countdownCircle = new Circle();
        countdownCircle.setFill(Color.ORANGE);
        countdownCircle.setRadius(200);
        Label countdownLabel = new Label(Integer.toString(COUNTDOWN_SECONDS));
        countdownLabel.setFont(new Font(100));
        stackPane.getChildren().addAll(countdownCircle, countdownLabel);

        Timeline fade = context.scope().animate(new Timeline(new KeyFrame(javafx.util.Duration.seconds(1),
            e -> countdownLabel.setText(Integer.toString(Integer.parseInt(countdownLabel.getText()) - 1)),
            new KeyValue(countdownCircle.opacityProperty(), 0),
            new KeyValue(countdownCircle.radiusProperty(), 0),
            new KeyValue(countdownLabel.opacityProperty(), 0))));
        fade.setCycleCount(COUNTDOWN_SECONDS);
        fade.play();

        // v1: the target is computed once, before the first layout of the disc.
        Timeline move = context.scope().animate(new Timeline(new KeyFrame(
            javafx.util.Duration.seconds(COUNTDOWN_SECONDS - 2.0),
            new KeyValue(countdownCircle.fillProperty(), Color.GREEN),
            new KeyValue(stackPane.translateXProperty(), cave.xProperty().add(cave.fitWidthProperty().divide(2))
                .subtract(stackPane.layoutXProperty()).get()),
            new KeyValue(stackPane.translateYProperty(), cave.yProperty().add(cave.fitHeightProperty().divide(2))
                .subtract(stackPane.layoutYProperty()).get()))));
        move.setDelay(javafx.util.Duration.seconds(2));
        move.play();
    }

    private Button createResumeButton() {
        resumeButton = new Button(context.translations().text("resume"));
        resumeButton.getStyleClass().add(RESUME_STYLE);
        resumeButton.setVisible(false);
        // v1: hidden but still sensitive to the eye tracker; here inactive until the game pauses.
        resumeButton.setDisable(true);
        resumeButton.setMaxHeight(500);
        resumeButton.setMinWidth(500);
        resumeButton.setMaxWidth(500);
        // v1 setOnMouseClicked: the caregiver can resume with a click.
        context.caregiver().onClick(resumeButton, this::resume);
        // v1: a timeline of FIXATION_LENGTH started at each entry, without delay.
        DwellRegistration dwell = context.gaze().onDwell(resumeButton,
            DwellSpec.of(context.settings().fixationLength()), () -> {
                gauge.setOpacity(0);
                resume();
            });
        context.gaze().onGaze(resumeButton, (type, x, y) -> {
            if (type == GazeEventType.ENTERED) {
                Bounds bounds = context.root().sceneToLocal(resumeButton.localToScene(resumeButton.getBoundsInLocal()));
                showGauge(bounds.getMinX() + resumeButton.getWidth() / 2, bounds.getMinY() + resumeButton.getHeight() / 2,
                    dwell);
            } else if (type == GazeEventType.EXITED) {
                gauge.setOpacity(0);
            }
        });
        return resumeButton;
    }

    /** v1 {@code enterSwitchHandle} / {@code resumeEnterHandle}: the gauge, centred on the target, from 0. */
    private void showGauge(double centerX, double centerY, DwellRegistration dwell) {
        gauge.setStyle(context.settings().progressBarStyle());
        gauge.setMinSize(context.settings().progressBarSize(), context.settings().progressBarSize());
        gauge.setLayoutX(centerX - gauge.getWidth() / 2);
        gauge.setLayoutY(centerY - gauge.getHeight() / 2);
        gauge.progressProperty().bind(dwell.progressProperty());
        gauge.setOpacity(1);
    }

    private void createTrainSound() {
        double volume = context.settings().effectsVolume();
        if (volume <= 0) {
            return;
        }
        try {
            MediaPlayer player = new MediaPlayer(new Media(context.assets().url("sounds/train.mp3")));
            player.setVolume(volume);
            player.setCycleCount(MediaPlayer.INDEFINITE);
            context.scope().onClose(player::dispose);
            trainSound = player;
        } catch (MediaException | UnsupportedOperationException e) {
            // A missing codec (Linux without libav) must not break the game.
            LOG.log(System.Logger.Level.WARNING, "Cannot play the train sound", e);
        }
    }

    private void frame(long now) {
        long millis = now / 1_000_000;
        if (dispatcher.poll(millis)) {
            sendTrain(now);
        }
        if (stopwatchRunning) {
            int seconds = Clock.stopwatchSeconds(millis - startMillis);
            if (seconds != stopwatchShown && seconds >= 0) {
                stopwatchShown = seconds;
                stopwatch.setText(Clock.stopwatchText(seconds));
            }
        }
        for (Train train : trains) {
            train.show(Clock.locoPicture((now - train.created) / 1_000_000));
        }
    }

    /** v1 {@code getSendTrainTask}: a train of a random colour of the stations leaves the cave, with a whistle. */
    private void sendTrain(long now) {
        List<TrainColor> colors = level.colors();
        Train train = new Train(colors.get(context.random().nextInt(colors.size())), now);
        context.audio().play("sounds/whistle.mp3");
        launch(0, train);
        mainPane.getChildren().add(train.shape);
        trains.add(train);
    }

    /** v1 {@code launchTrainOnSection}. */
    private void launch(int section, Train train) {
        PathTransition transition = train.transition;
        transition.stop();
        transition.setDuration(javafx.util.Duration.seconds(level.sections().get(section).seconds()));
        transition.setRate(TRAIN_RATE);
        transition.setPath(sectionPaths.get(section));
        transition.setOnFinished(event -> sectionEnd(train));
        running.add(train);
        if (!dispatcher.isPaused()) {
            transition.playFromStart();
            if (trainSound != null && trainSound.getStatus() != MediaPlayer.Status.PLAYING) {
                trainSound.play();
            }
        }
    }

    private void sectionEnd(Train train) {
        running.remove(train);
        double x = train.shape.getTranslateX() + train.shape.getFitWidth() / 2;
        double y = train.shape.getTranslateY() + train.shape.getFitHeight() / 2;
        SwitchView atSwitch = switches.stream().filter(s -> s.reaches(x, y)).findFirst().orElse(null);
        StationView atStation = stations.stream().filter(s -> s.reaches(x, y)).findFirst().orElse(null);
        long now = System.nanoTime() / 1_000_000;
        if (atSwitch != null) {
            if (dispatcher.trainAtSwitch(now)) {
                for (Train other : running) {
                    other.transition.pause();
                }
                trainWaiting = train;
                switchWaiting = atSwitch;
                resumeButton.setDisable(false);
                resumeButton.setVisible(true);
                if (trainSound != null) {
                    trainSound.pause();
                }
            } else {
                launch(atSwitch.output(), train);
            }
        } else if (atStation != null) {
            arrive(train, atStation, now);
        }
    }

    private void arrive(Train train, StationView station, long now) {
        context.stats().addGoalsToReach(1);
        mainPane.getChildren().remove(train.shape);
        trains.remove(train);
        freeTransitions.push(train.transition);
        boolean correct = train.color == station.color;
        if (correct) {
            context.stats().goalReached();
            context.audio().play("sounds/correct.mp3");
        } else {
            context.stats().mistake();
            context.audio().play("sounds/wrong.mp3");
        }
        boolean wonNow = dispatcher.arrived(correct, now);
        score.setText(context.translations().text("score") + ": " + dispatcher.correct() + "/" + dispatcher.reached());
        if (wonNow && !won) {
            won = true;
            if (trainSound != null) {
                trainSound.stop();
            }
            stopwatchRunning = false;
            // v1 endWinTransition: the "Bravo" goes, the network stays.
            context.celebrate(WIN_DELAY, () -> { });
        }
        showMark(correct ? "images/check.png" : "images/cross.png", station.shape);
    }

    /** v1: a check mark or a cross over the station, fading out in 3 s, above everything. */
    private void showMark(String picture, ImageView station) {
        Mark mark = marks.stream().filter(Mark::isFree).findFirst().orElseGet(() -> {
            Mark created = new Mark();
            marks.add(created);
            return created;
        });
        Pane root = context.root();
        root.getChildren().remove(mark.view);
        root.getChildren().add(mark.view);
        mark.view.setImage(context.assets().image(picture));
        mark.view.setPreserveRatio(true);
        mark.view.setFitWidth(station.getFitWidth());
        mark.view.setFitHeight(station.getFitHeight());
        mark.view.setX(station.getX());
        mark.view.setY(station.getY());
        mark.fade.playFromStart();
    }

    /** v1 {@code resume}: the paused trains go on, the waiting one takes the current position of its switch. */
    private void resume() {
        if (!dispatcher.isPaused()) {
            return;
        }
        dispatcher.resume(System.nanoTime() / 1_000_000);
        for (Train train : running) {
            train.transition.play();
        }
        launch(switchWaiting.output(), trainWaiting);
        if (trainSound != null) {
            trainSound.play();
        }
        resumeButton.setVisible(false);
        resumeButton.setDisable(true);
        trainWaiting = null;
        switchWaiting = null;
    }

    private DoubleBinding gridX(double x) {
        return context.widthProperty().subtract(Geometry.X_OFFSET).divide(level.width()).multiply(x)
            .add(Geometry.X_OFFSET);
    }

    private DoubleBinding gridY(double y) {
        return context.heightProperty().subtract(Geometry.Y_OFFSET).divide(level.height()).multiply(y)
            .add(Geometry.Y_OFFSET);
    }

    /** v1 {@code Section}: a green path, 20 px wide. */
    private Path drawSection(Level.Section section) {
        Path path = new Path();
        path.setStroke(Color.GREEN);
        path.setStrokeWidth(20);
        List<Level.Point> points = section.points();
        MoveTo start = new MoveTo();
        start.xProperty().bind(gridX(points.get(0).x()));
        start.yProperty().bind(gridY(points.get(0).y()));
        path.getElements().add(start);
        for (Level.Point point : points.subList(1, points.size())) {
            LineTo line = new LineTo();
            line.xProperty().bind(gridX(point.x()));
            line.yProperty().bind(gridY(point.y()));
            path.getElements().add(line);
        }
        return path;
    }

    /** v1 {@code Switch}: a green disc, red rim, with the curve of its position; changed by gaze. */
    private final class SwitchView {

        final Group group = new Group();
        final Circle circle = new Circle(50);
        final List<QuadCurve> curves = new ArrayList<>();
        final Level.Switch spec;
        final DoubleBinding centerX;
        final DoubleBinding centerY;
        int selected;

        SwitchView(Level.Switch spec) {
            this.spec = spec;
            centerX = gridX(spec.at().x());
            centerY = gridY(spec.at().y());
            group.getStyleClass().add(SWITCH_STYLE);
            // v1: radius in an IntegerProperty, so whole pixels.
            IntegerProperty radius = new SimpleIntegerProperty(50);
            radius.bind(context.heightProperty().divide(level.height()).divide(4));
            circle.setFill(Color.GREEN);
            circle.centerXProperty().bind(centerX);
            circle.centerYProperty().bind(centerY);
            circle.radiusProperty().bind(radius);
            circle.setStroke(Color.RED);
            circle.setStrokeWidth(5);
            for (Level.Curve curve : spec.curves()) {
                curves.add(curve(curve));
            }
            group.getChildren().addAll(circle, curves.get(0));

            // v1: a timeline of FIXATION_LENGTH started at each entry (both channels), without delay.
            DwellRegistration dwell = context.gaze().onDwell(group,
                DwellSpec.of(context.settings().fixationLength()), this::change);
            context.gaze().onGaze(group, (type, x, y) -> {
                if (type == GazeEventType.ENTERED) {
                    showGauge(centerX.get(), centerY.get(), dwell);
                } else if (type == GazeEventType.EXITED) {
                    gauge.setOpacity(0);
                }
            });
        }

        private QuadCurve curve(Level.Curve spec) {
            Level.Point at = this.spec.at();
            QuadCurve curve = new QuadCurve();
            curve.getStyleClass().add(CURVE_STYLE);
            curve.setStroke(Color.BEIGE);
            curve.setFill(Color.TRANSPARENT);
            curve.setStrokeWidth(20);
            curve.controlXProperty().bind(gridX(at.x()));
            curve.controlYProperty().bind(gridY(at.y()));
            curve.startXProperty().bind(gridX(at.x() + spec.input().curveDx()));
            curve.startYProperty().bind(gridY(at.y() + spec.input().curveDy()));
            curve.endXProperty().bind(gridX(at.x() + spec.output().curveDx()));
            curve.endYProperty().bind(gridY(at.y() + spec.output().curveDy()));
            return curve;
        }

        /** v1 fixation on a switch: a click, then the other position. */
        private void change() {
            context.audio().play("sounds/click.mp3");
            gauge.setOpacity(0);
            selected = (selected + 1) % curves.size();
            group.getChildren().set(1, curves.get(selected));
        }

        int output() {
            return spec.outputs().get(selected);
        }

        boolean reaches(double x, double y) {
            return Geometry.reaches(x, y, centerX.get(), centerY.get());
        }
    }

    /** v1 {@code Station}: its picture, half a cell, stretched. */
    private final class StationView {

        final ImageView shape;
        final TrainColor color;

        StationView(Level.Station station) {
            color = station.color();
            shape = new ImageView(context.assets().image(color.station()));
            shape.fitWidthProperty().bind(context.widthProperty().divide(level.width()).divide(2));
            shape.fitHeightProperty().bind(context.heightProperty().divide(level.height()).divide(2));
            shape.xProperty().bind(gridX(station.at().x()).subtract(shape.fitWidthProperty().divide(2)));
            shape.yProperty().bind(gridY(station.at().y()).subtract(shape.fitHeightProperty().divide(2)));
        }

        boolean reaches(double x, double y) {
            return Geometry.reaches(x, y, shape.getX() + shape.getFitWidth() / 2,
                shape.getY() + shape.getFitHeight() / 2);
        }
    }

    /** v1 {@code Train}: a locomotive of two pictures, half a cell, along the tracks. */
    private final class Train {

        final TrainColor color;
        final ImageView shape;
        final Image[] pictures;
        final long created;
        final PathTransition transition;
        int picture;

        Train(TrainColor color, long created) {
            this.color = color;
            this.created = created;
            pictures = new Image[] {context.assets().image(color.loco()), context.assets().image(color.loco2())};
            shape = new ImageView(pictures[0]);
            shape.getStyleClass().add(TRAIN_STYLE);
            shape.setPreserveRatio(true);
            shape.setMouseTransparent(true);
            switch (level.trainHeading()) {
                case UP -> shape.setRotate(90);
                case DOWN -> shape.setRotate(-90);
                case RIGHT -> shape.setScaleX(-1);
                case LEFT -> {
                    shape.setScaleX(-1);
                    shape.setScaleY(-1);
                }
            }
            shape.fitWidthProperty().bind(trainWidth);
            shape.fitHeightProperty().bind(trainHeight);
            PathTransition free = freeTransitions.poll();
            transition = free != null ? free : context.scope().animate(new PathTransition());
            transition.setNode(shape);
            transition.setOrientation(PathTransition.OrientationType.ORTHOGONAL_TO_TANGENT);
            transition.setInterpolator(Interpolator.LINEAR);
        }

        void show(int index) {
            if (index != picture) {
                picture = index;
                shape.setImage(pictures[index]);
            }
        }
    }

    /** A check mark or a cross with its fade. */
    private final class Mark {

        final ImageView view = new ImageView();
        final FadeTransition fade = context.scope().animate(new FadeTransition(MARK_FADE, view));

        Mark() {
            fade.setFromValue(1.0);
            fade.setToValue(0);
        }

        boolean isFree() {
            return fade.getStatus() != javafx.animation.Animation.Status.RUNNING;
        }
    }
}
