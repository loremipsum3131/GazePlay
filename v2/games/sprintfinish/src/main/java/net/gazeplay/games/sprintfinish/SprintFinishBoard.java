package net.gazeplay.games.sprintfinish;

import javafx.animation.AnimationTimer;
import javafx.event.EventHandler;
import javafx.scene.Scene;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import net.gazeplay.games.sprintfinish.logic.Box;
import net.gazeplay.games.sprintfinish.logic.Courses;
import net.gazeplay.games.sprintfinish.logic.Direction;
import net.gazeplay.games.sprintfinish.logic.Dog;
import net.gazeplay.games.sprintfinish.logic.HelperKey;
import net.gazeplay.games.sprintfinish.logic.KeyLatch;
import net.gazeplay.games.sprintfinish.logic.Look;
import net.gazeplay.games.sprintfinish.logic.MovingWall;
import net.gazeplay.games.sprintfinish.logic.Race;
import net.gazeplay.games.sprintfinish.logic.Switch;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazeRegistration;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Display of the race (v1 {@code SprintFinish}, {@code Cat}, {@code Interrupteur}, {@code MovingWall}): the rules
 * are in {@link Race}; this class draws it and feeds it the frames, the gaze and the keyboard.
 * <p>
 * One {@link AnimationTimer} for the whole game drives every level (v1 started three timers and a timeline per
 * level and never stopped them). The gaze targets of a level are released when the next one is built.
 */
final class SprintFinishBoard {

    static final String BACKGROUND_STYLE = "sprintfinish-background";
    static final String CAT_STYLE = "sprintfinish-cat";
    static final String DOG_STYLE = "sprintfinish-dog";
    static final String BOWL_STYLE = "sprintfinish-bowl";
    static final String SWITCH_STYLE = "sprintfinish-switch";
    static final String GAUGE_STYLE = "sprintfinish-gauge";
    static final String DOOR_STYLE = "sprintfinish-door";
    static final String WALL_STYLE = "sprintfinish-wall";
    static final String MOVING_WALL_STYLE = "sprintfinish-moving-wall";
    static final String BORDER_STYLE = "sprintfinish-border";

    /** v1 {@code playWinTransition(500, ...)}. */
    private static final Duration WIN_DELAY = Duration.ofMillis(500);

    private final GameContext context;
    private final boolean pointerCat;
    private final KeyLatch latch = new KeyLatch();
    private final List<GazeRegistration> levelTargets = new ArrayList<>();
    private final List<Runnable> drawers = new ArrayList<>();
    private final EventHandler<KeyEvent> keyPressed = event -> onKey(event.getCode(), true);
    private final EventHandler<KeyEvent> keyReleased = event -> onKey(event.getCode(), false);
    private int level;
    private Race race;
    private Scene keyboardScene;
    private ImagePattern background;
    private ImagePattern catPicture;
    private ImagePattern dogPicture;
    private ImagePattern bowlPicture;
    private ImagePattern switchOff;
    private ImagePattern switchOn;

    SprintFinishBoard(GameContext context, int level, boolean pointerCat) {
        this.context = context;
        this.level = level;
        this.pointerCat = pointerCat;
    }

    void start() {
        background = new ImagePattern(context.assets().image("images/background.png"));
        catPicture = new ImagePattern(context.assets().image("images/chat.png"));
        dogPicture = new ImagePattern(context.assets().image("images/chien.png"));
        bowlPicture = new ImagePattern(context.assets().image("images/gamelle.png"));
        switchOff = new ImagePattern(context.assets().image("images/pushButtonOff.png"));
        switchOn = new ImagePattern(context.assets().image("images/pushButtonOn.png"));

        AnimationTimer loop = new AnimationTimer() {
            @Override
            public void handle(long now) {
                race.frame(now);
                draw();
            }
        };
        listenToKeyboard();
        if (pointerCat) {
            // v1: the cat runs to the last position of the mouse anywhere in the scene (MOUSE_MOVED) or of the gaze
            // (GAZE_MOVED). The game area receives both, in its own coordinates.
            context.gaze().onGaze(context.root(), (type, x, y) -> {
                if (type == GazeEventType.MOVED) {
                    race.pointerMoved(x, y);
                }
            });
        }
        launchLevel();
        loop.start();
        context.scope().onClose(loop::stop);
    }

    /**
     * The second player uses the keyboard (v1 key filters on the scene): the arrow keys move the cat, or A / Z / E
     * help the cat that follows the pointer. The SDK has no keyboard API; the filters follow the scene of the game
     * area and are removed when the game ends.
     */
    private void listenToKeyboard() {
        attachKeyboard(context.root().getScene());
        context.scope().listen(context.root().sceneProperty(), (observable, before, scene) -> attachKeyboard(scene));
        context.scope().onClose(() -> attachKeyboard(null));
    }

    private void attachKeyboard(Scene scene) {
        if (keyboardScene != null) {
            keyboardScene.removeEventFilter(KeyEvent.KEY_PRESSED, keyPressed);
            keyboardScene.removeEventFilter(KeyEvent.KEY_RELEASED, keyReleased);
        }
        keyboardScene = scene;
        if (scene != null) {
            scene.addEventFilter(KeyEvent.KEY_PRESSED, keyPressed);
            scene.addEventFilter(KeyEvent.KEY_RELEASED, keyReleased);
        }
    }

    private void onKey(KeyCode code, boolean pressed) {
        if (pointerCat) {
            HelperKey key = switch (code) {
                case A -> HelperKey.STOP_DOG;
                case Z -> HelperKey.SWITCH;
                case E -> HelperKey.STOP_WALL;
                default -> null;
            };
            if (key != null && pressed) {
                race.helperKeyPressed(key, System.nanoTime());
            } else if (key != null) {
                race.helperKeyReleased(key);
            }
        } else {
            Direction direction = switch (code) {
                case UP -> Direction.UP;
                case DOWN -> Direction.DOWN;
                case LEFT -> Direction.LEFT;
                case RIGHT -> Direction.RIGHT;
                default -> null;
            };
            if (direction != null && pressed) {
                race.catKeyPressed(direction);
            } else if (direction != null) {
                race.catKeyReleased(direction);
            }
        }
    }

    /** v1 {@code launch()}: the level is built again from scratch (also after a loss). */
    private void launchLevel() {
        for (GazeRegistration target : levelTargets) {
            target.close();
        }
        levelTargets.clear();
        drawers.clear();
        Pane root = context.root();
        root.getChildren().clear();
        if (level < 1 || level > Courses.LEVELS) {
            level = 1;
        }
        double width = context.widthProperty().get();
        double height = context.heightProperty().get();
        Race next = Courses.build(level, width, height, pointerCat, context.settings().fixationLength(), latch,
            new Race.Listener() {
                @Override
                public void won() {
                    onWin();
                }

                @Override
                public void lost() {
                    launchLevel();
                }
            }, System.nanoTime());
        race = next;

        Rectangle backdrop = new Rectangle(0, 0, width, height);
        backdrop.setFill(background);
        backdrop.getStyleClass().add(BACKGROUND_STYLE);
        root.getChildren().add(backdrop);
        // v1 drawing order: the switches (and their gauges), the cat, the bowl, the doors, the dogs, the walls,
        // the moving walls, then the transparent borders.
        for (Switch each : next.switches()) {
            Rectangle button = shape(each.button(), SWITCH_STYLE, switchOff);
            drawers.add(() -> button.setFill(each.activated() ? switchOn : switchOff));
            addGauge(next, each);
        }
        shape(next.cat(), CAT_STYLE, catPicture);
        shape(next.bowl(), BOWL_STYLE, bowlPicture);
        for (Switch each : next.switches()) {
            for (Box door : each.doors()) {
                shape(door, DOOR_STYLE, Color.BROWN);
            }
        }
        for (Dog dog : next.dogs()) {
            Rectangle shape = shape(dog.box(), DOG_STYLE, dogPicture);
            shape.setId(DOG_STYLE + "-" + next.dogs().indexOf(dog));
            levelTargets.add(context.gaze().onGaze(shape, (type, x, y) -> next.lookAtDog(dog, look(type))));
        }
        for (Box wall : next.walls()) {
            shape(wall, WALL_STYLE, Color.BLACK);
        }
        for (MovingWall wall : next.movingWalls()) {
            Rectangle shape = shape(wall.box(), MOVING_WALL_STYLE, Color.RED);
            drawers.add(() -> shape.setFill(wall.red() ? Color.RED : Color.BLUE));
            levelTargets.add(context.gaze().onGaze(shape, (type, x, y) -> next.lookAtWall(wall, look(type))));
        }
        for (Box border : next.borders()) {
            shape(border, BORDER_STYLE, Color.TRANSPARENT);
        }
        draw();
    }

    /**
     * v1 {@code createProgressIndicator}: a gauge a little larger than the button, offset, hidden (opacity 0) until
     * it charges. It is the gaze target of the switch, hidden or not, as in v1.
     */
    private void addGauge(Race next, Switch target) {
        Box button = target.button();
        double width = button.width() + 10;
        double height = button.height() + 10;
        ProgressIndicator gauge = new ProgressIndicator(0);
        gauge.setTranslateX(button.x() + width * 0.05);
        gauge.setTranslateY(button.y() + height * 0.2);
        gauge.setMinWidth(width);
        gauge.setMinHeight(height);
        gauge.setOpacity(0);
        gauge.setStyle(context.settings().progressBarStyle());
        gauge.getStyleClass().add(GAUGE_STYLE);
        context.root().getChildren().add(gauge);
        drawers.add(() -> {
            gauge.setOpacity(target.gaugeShown() ? 1 : 0);
            gauge.setProgress(target.progress());
        });
        levelTargets.add(context.gaze().onGaze(gauge,
            (type, x, y) -> next.lookAtSwitch(target, look(type), System.nanoTime())));
    }

    private Rectangle shape(Box box, String style, javafx.scene.paint.Paint fill) {
        Rectangle shape = new Rectangle(box.x(), box.y(), box.width(), box.height());
        shape.setFill(fill);
        shape.getStyleClass().add(style);
        context.root().getChildren().add(shape);
        drawers.add(() -> {
            shape.setX(box.x());
            shape.setY(box.y());
        });
        return shape;
    }

    private void draw() {
        for (Runnable drawer : drawers) {
            drawer.run();
        }
    }

    /** v1 {@code endOfGame(true)}: one goal, the win transition, then the next level or the round statistics. */
    private void onWin() {
        context.stats().goalReached();
        context.celebrate(WIN_DELAY, () -> {
            level++;
            if (Courses.roundEndsBefore(level)) {
                context.endRound();
            } else {
                launchLevel();
            }
        });
    }

    private static Look look(GazeEventType type) {
        return switch (type) {
            case ENTERED -> Look.ENTERED;
            case EXITED -> Look.EXITED;
            default -> Look.MOVED;
        };
    }
}
