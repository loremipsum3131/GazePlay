package net.gazeplay.games.rushhour;

import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import net.gazeplay.games.rushhour.logic.CarSpec;
import net.gazeplay.games.rushhour.logic.Garage;
import net.gazeplay.games.rushhour.logic.GarageLayout;
import net.gazeplay.games.rushhour.logic.GazeExit;
import net.gazeplay.games.rushhour.logic.Level;
import net.gazeplay.games.rushhour.logic.Levels;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazeRegistration;

import java.util.ArrayList;
import java.util.List;

/**
 * The v1 screen ({@code RushHour}): the garage centred, its white wall with a grey door on the right, the cars,
 * and one fixation gauge shared by the cars. After a win the next level follows (level 1 after 33).
 *
 * <p>Gaze, as v1 {@code Car} (enter / exit events of each car, no start delay):
 * <ul>
 *   <li>entering a car that is not selected shows the gauge over it and fills it in the fixation length; full, it
 *       selects the car (opaque). Entering a selected car hides the gauge;</li>
 *   <li>leaving a car resets the gauge if it was filling for it. Left by one of its ends, a selected car moves one
 *       cell towards the gaze (and stays selected, so the gaze can push it on); left by a side, it is released
 *       and the gauge hidden;</li>
 *   <li>a move into a car or the wall is undone and releases the car; the taxi gone through the door wins.</li>
 * </ul>
 * The cars stay active during the win transition, as in v1.
 */
final class RushHourBoard {

    static final String CAR_STYLE_CLASS = "rushhour-car";
    static final String GAUGE_STYLE_CLASS = "rushhour-gauge";
    static final String GARAGE_STYLE_CLASS = "rushhour-garage";
    /** v1 {@code playWinTransition(500, ...)}. */
    private static final java.time.Duration WIN_DELAY = java.time.Duration.ofMillis(500);

    private final GameContext context;
    /** v1 {@code pi}: one gauge for all the cars, created once and reset for each level. */
    private final ProgressIndicator gauge = new ProgressIndicator(0);
    private final List<CarView> cars = new ArrayList<>();
    private final List<GazeRegistration> registrations = new ArrayList<>();
    private final Rectangle ground = new Rectangle();
    private final Rectangle up = new Rectangle();
    private final Rectangle down = new Rectangle();
    private final Rectangle left = new Rectangle();
    private final Rectangle right = new Rectangle();
    private final Rectangle door = new Rectangle();
    private final Pane pane = new Pane();
    /** v1 per-car {@code timelineProgressBar}: one timeline, owned by the car that started it last. */
    private Timeline gaugeFill;
    private CarView gaugeOwner;
    /** Index (from 0) of the level to play next (v1 {@code level}). */
    private int nextLevel;
    private Garage garage;
    private GarageLayout layout;
    private boolean endOfGame;

    RushHourBoard(GameContext context, int firstLevel) {
        this.context = context;
        this.nextLevel = firstLevel - 1;
    }

    void start() {
        gauge.setMouseTransparent(true);
        gauge.getStyleClass().add(GAUGE_STYLE_CLASS);
        gaugeFill = context.scope().animate(new Timeline(new KeyFrame(
            Duration.millis((double) context.settings().fixationLength().toMillis()),
            new KeyValue(gauge.progressProperty(), 1))));
        gaugeFill.setOnFinished(event -> {
            if (gaugeOwner != null) {
                gaugeOwner.setSelected(true);
            }
        });

        ground.setFill(Color.SLATEGRAY);
        for (Rectangle wall : List.of(up, down, left, right)) {
            wall.setFill(Color.WHITE);
        }
        door.setFill(Color.SLATEGRAY);
        pane.getStyleClass().add(GARAGE_STYLE_CLASS);

        context.scope().listen(context.widthProperty(), (observable, before, after) -> resize());
        context.scope().listen(context.heightProperty(), (observable, before, after) -> resize());
        launch();
    }

    /** v1 {@code launch}: shows the next level. */
    private void launch() {
        endOfGame = false;
        Level level = Levels.level(nextLevel + 1);
        nextLevel = (nextLevel + 1) % Levels.COUNT;
        garage = new Garage(level);
        layout = GarageLayout.of(context.widthProperty().get(), context.heightProperty().get());

        // v1 creates a new gauge for each level: empty, visible, at the top left, under the wall.
        gaugeFill.stop();
        gaugeOwner = null;
        gauge.setProgress(0);
        gauge.setOpacity(1);
        gauge.setLayoutX(0);
        gauge.setLayoutY(0);
        gauge.setStyle(context.settings().progressBarStyle());
        pane.getChildren().setAll(ground, gauge, up, down, left, right, door);

        for (int index = 0; index < garage.carCount(); index++) {
            CarSpec spec = garage.spec(index);
            boolean taxi = index == Level.TAXI;
            String picture = (taxi ? "images/taxi" : "images/car") + (spec.horizontal() ? "H.png" : "V.png");
            CarView car = new CarView(index, spec, context.assets().image(picture), taxi ? null : Color.BROWN);
            cars.add(car);
            pane.getChildren().add(car.node());
            registrations.add(context.gaze().onGaze(car.node(), (type, x, y) -> onGaze(car, type, x, y)));
        }
        place();
        context.root().getChildren().add(pane);
    }

    /** v1 {@code dispose} then {@code launch}, at the end of the win transition. */
    private void nextLevel() {
        registrations.forEach(GazeRegistration::close);
        registrations.clear();
        cars.clear();
        context.root().getChildren().remove(pane);
        launch();
    }

    private void resize() {
        layout = GarageLayout.of(context.widthProperty().get(), context.heightProperty().get());
        place();
    }

    /** Sizes and places every node for the current layout (v1 {@code createGarage} and the size listeners). */
    private void place() {
        int cell = layout.cell();
        int groundWidth = GarageLayout.groundWidth(cell);
        int groundHeight = GarageLayout.groundHeight(cell);
        set(ground, 0, 0, groundWidth, groundHeight);
        set(up, 0, 0, groundWidth, cell);
        set(down, 0, (Garage.HEIGHT + 1) * cell, groundWidth, cell);
        set(left, 0, 0, cell, groundHeight);
        set(right, (Garage.WIDTH + 1) * cell, 0, cell, groundHeight);
        set(door, layout.position(Garage.DOOR_COLUMN), layout.position(Garage.DOOR_ROW), cell, cell);
        gauge.setPrefSize(cell, cell);
        for (CarView car : cars) {
            car.place(layout, garage.column(car.index()), garage.row(car.index()));
        }
        pane.setLayoutX(layout.x());
        pane.setLayoutY(layout.y());
    }

    private static void set(Rectangle rectangle, double x, double y, double width, double height) {
        rectangle.setX(x);
        rectangle.setY(y);
        rectangle.setWidth(width);
        rectangle.setHeight(height);
    }

    private void onGaze(CarView car, GazeEventType type, double x, double y) {
        if (type == GazeEventType.ENTERED) {
            entered(car);
        } else if (type == GazeEventType.EXITED) {
            exited(car, x, y);
        }
    }

    /** v1 {@code enterEvent}. */
    private void entered(CarView car) {
        if (car.selected()) {
            gauge.setOpacity(0);
            return;
        }
        Rectangle node = car.node();
        gauge.setStyle(context.settings().progressBarStyle());
        gauge.setLayoutX(node.getX() + node.getWidth() / 2 - gauge.getWidth() / 2);
        gauge.setLayoutY(node.getY() + node.getHeight() / 2 - gauge.getHeight() / 2);
        gauge.setOpacity(1);
        gauge.toFront();
        // v1: a new timeline from the current progress to 1 in the fixation length.
        gaugeOwner = car;
        gaugeFill.playFromStart();
        car.setTimerRunning(true);
    }

    /** v1 {@code exitEvent}. */
    private void exited(CarView car, double x, double y) {
        if (car.timerRunning()) {
            stopGaugeOf(car);
            gauge.setProgress(0);
            car.setTimerRunning(false);
        }
        Rectangle node = car.node();
        int way = GazeExit.way(car.horizontal(), node.getX(), node.getY(), node.getWidth(), node.getHeight(), x, y);
        if (way == 0) {
            // v1 checkPos: left by a side.
            car.setSelected(false);
            stopGaugeOf(car);
            gauge.setProgress(0);
            gauge.setOpacity(0);
        }
        // v1 also required the pointer not to be on the car (onMouse): an exit event means it is not.
        if (car.selected()) {
            push(car, way);
        }
        if (!car.selected()) {
            gauge.setOpacity(0);
        }
    }

    /** v1 {@code timelineProgressBar.stop()}: each car stopped only its own timeline. */
    private void stopGaugeOf(CarView car) {
        if (gaugeOwner == car) {
            gaugeFill.stop();
        }
    }

    /** v1 {@code moveTo} with the position listeners ({@code toWinListener}, then {@code checkIntersections}). */
    private void push(CarView car, int way) {
        Garage.Move move = garage.move(car.index(), way);
        if (move.taxiFreed() && !endOfGame) {
            win();
        }
        if (move.moved()) {
            car.place(layout, garage.column(car.index()), garage.row(car.index()));
        } else {
            car.setSelected(false);
        }
    }

    /** v1 {@code win}. */
    private void win() {
        endOfGame = true;
        // v1 updateScore: only the goal count of the limiter is ported.
        context.stats().goalReached();
        context.celebrate(WIN_DELAY, this::nextLevel);
    }
}
