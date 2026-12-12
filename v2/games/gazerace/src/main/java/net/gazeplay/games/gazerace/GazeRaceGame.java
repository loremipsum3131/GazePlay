package net.gazeplay.games.gazerace;

import javafx.animation.RotateTransition;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.effect.Light;
import javafx.scene.effect.Lighting;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.util.Duration;
import net.gazeplay.games.gazerace.logic.Body;
import net.gazeplay.games.gazerace.logic.Car;
import net.gazeplay.games.gazerace.logic.Flash;
import net.gazeplay.games.gazerace.logic.Race;
import net.gazeplay.games.gazerace.logic.Stripe;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * GazeRace (v1 {@code GazeRace}): the player's car (blue) drives towards the point looked at (or the mouse) and
 * avoids the other cars and the cones; a goal every 3 s survived, 3 lives. The rules are in {@link Race}; this
 * class draws them and feeds them the gaze and the frames. Gameplay identical to v1.
 */
@GazePlayGame(id = "gazerace", legacyName = "GazeRace", category = GameCategory.ACTION_REACTION,
    variants = GazeRaceVariant.class)
public final class GazeRaceGame implements Game<GazeRaceVariant> {

    static final String BACKGROUND_STYLE = "gazerace-background";
    static final String PLAYER_STYLE = "gazerace-player";
    static final String CAR_STYLE = "gazerace-car";
    static final String CONE_STYLE = "gazerace-cone";
    static final String FLASH_STYLE = "gazerace-flash";
    static final String SCORE_STYLE = "gazerace-score";

    private GameContext context;
    private Race race;
    private ImagePattern carPicture;
    private ImagePattern flashPicture;
    private Image conePicture;
    private final Rectangle player = new Rectangle();
    private final Label score = new Label();
    private final Map<Car, Rectangle> cars = new HashMap<>();
    private final Map<Stripe, Node[]> cones = new HashMap<>();
    private final Map<Flash, Rectangle> flashes = new HashMap<>();
    private final Map<Stripe, Rectangle> lanes = new HashMap<>();
    private RotateTransition spin;
    private int hits;
    private int score0 = -1;
    private boolean ended;

    @Override
    public void start(GameContext gameContext, GazeRaceVariant variant) {
        this.context = gameContext;
        double width = context.widthProperty().get();
        double height = context.heightProperty().get();
        boolean horizontal = variant == GazeRaceVariant.HORIZONTAL;
        race = new Race(horizontal, width, height, context.random());
        carPicture = new ImagePattern(context.assets().image(horizontal ? "images/carH.png" : "images/carV.png"));
        flashPicture = new ImagePattern(context.assets().image("images/Flash.png"));
        conePicture = context.assets().image("images/cone-construction-road.png");

        // v1 drawing order: the black background, the walls, the score, the player, the lanes, the divider; then
        // the cars and cones as they come, the player kept in front.
        Rectangle background = new Rectangle(0, 0, width, height);
        background.setFill(Color.BLACK);
        background.getStyleClass().add(BACKGROUND_STYLE);
        add(background);
        for (Body wall : race.walls()) {
            add(rectangle(wall, wall.shown() ? Color.WHITE : Color.TRANSPARENT));
        }
        score.setLayoutX(50);
        score.setLayoutY(50);
        score.setFont(new Font("Arial", 50));
        score.setStyle("-fx-text-fill: gray ;");
        score.setOpacity(0.8);
        score.getStyleClass().add(SCORE_STYLE);
        drawScore();
        add(score);
        Body body = race.player();
        player.setWidth(body.width());
        player.setHeight(body.height());
        player.setEffect(light(Color.BLUE));
        player.getStyleClass().add(PLAYER_STYLE);
        drawPlayer();
        add(player);
        for (int i = 0; i < race.topLanes().size(); i++) {
            for (Stripe lane : List.of(race.topLanes().get(i), race.bottomLanes().get(i))) {
                Rectangle shape = rectangle(lane, Color.WHITE);
                lanes.put(lane, shape);
                add(shape);
            }
        }
        add(rectangle(race.divider(), Color.WHITE));
        spin = context.scope().animate(new RotateTransition(Duration.seconds(1), player));
        spin.setByAngle(360);

        // v1: GAZE_MOVED and MOUSE_MOVED filters on the scene; the tracker reached them through the root that
        // addStats registers (GAZE-COMPAT §2 bis). The game area receives both: parity.
        context.gaze().onGaze(context.root(), (type, x, y) -> {
            if (type == GazeEventType.MOVED) {
                race.pointAt(x, y);
            }
        });
        context.scope().everyFrame(now -> frame());
    }

    private void frame() {
        if (ended) {
            return;
        }
        int goals = race.frame();
        for (int i = 0; i < goals; i++) {
            context.stats().goalReached();
        }
        draw();
        if (race.over()) {
            // v1 endOfGame: the area is cleared, then the round statistics.
            ended = true;
            context.root().getChildren().clear();
            context.endRound();
        }
    }

    private void draw() {
        drawPlayer();
        if (race.hits() != hits) {
            hits = race.hits();
            spin.playFromStart();
        }
        for (Map.Entry<Stripe, Rectangle> lane : lanes.entrySet()) {
            lane.getValue().setX(lane.getKey().x());
            lane.getValue().setY(lane.getKey().y());
        }
        // Cars: new ones appended (v1: added when generated), gone ones removed.
        cars.entrySet().removeIf(entry -> {
            if (!race.cars().contains(entry.getKey())) {
                context.root().getChildren().remove(entry.getValue());
                return true;
            }
            return false;
        });
        for (Car car : race.cars()) {
            Rectangle shape = cars.computeIfAbsent(car, this::carShape);
            shape.setX(car.x());
            shape.setY(car.y());
        }
        for (Stripe cone : race.cones()) {
            Node[] nodes = cones.computeIfAbsent(cone, this::coneShapes);
            ((Rectangle) nodes[0]).setX(cone.x());
            ((Rectangle) nodes[0]).setY(cone.y());
            nodes[1].relocate(cone.leftConeX(), cone.leftConeY());
            nodes[2].relocate(cone.rightConeX(), cone.rightConeY());
        }
        flashes.entrySet().removeIf(entry -> {
            if (!race.flashes().contains(entry.getKey())) {
                context.root().getChildren().remove(entry.getValue());
                return true;
            }
            return false;
        });
        for (Flash flash : race.flashes()) {
            flashes.computeIfAbsent(flash, this::flashShape);
        }
        if (!race.playerOnRoad()) {
            context.root().getChildren().remove(player);
        } else {
            // v1 generalAnimation: player.toFront() at each frame.
            player.toFront();
        }
        drawScore();
    }

    private void drawPlayer() {
        player.setX(race.player().x());
        player.setY(race.player().y());
        player.setFill(race.playerVisible() ? carPicture : Color.TRANSPARENT);
    }

    private void drawScore() {
        if (race.shownScore() != score0) {
            score0 = race.shownScore();
            score.setText(context.translations().text("score") + " : " + score0);
        }
    }

    private Rectangle carShape(Car car) {
        Rectangle shape = new Rectangle(car.x(), car.y(), car.width(), car.height());
        shape.setFill(carPicture);
        // v1 Car: the picture points to the right (or down); turned for the other way.
        if (car.direction() == Car.Direction.LEFT || car.direction() == Car.Direction.UP) {
            shape.setRotate(180);
        }
        shape.setEffect(light(switch (car.colour()) {
            case RED -> Color.RED;
            case BROWN -> Color.BROWN;
            case GREEN -> Color.GREEN;
            case YELLOW -> Color.YELLOW;
            case MAGENTA -> Color.MAGENTA;
        }));
        shape.getStyleClass().add(CAR_STYLE);
        add(shape);
        return shape;
    }

    /** v1 obstacle {@code BackgroundRoad}: the orange stripe, then the two cones, the right one in front. */
    private Node[] coneShapes(Stripe cone) {
        Rectangle stripe = rectangle(cone, Color.ORANGE);
        stripe.getStyleClass().add(CONE_STYLE);
        ImageView left = coneView();
        ImageView right = coneView();
        add(stripe);
        add(left);
        add(right);
        return new Node[] {stripe, left, right};
    }

    private ImageView coneView() {
        ImageView view = new ImageView(conePicture);
        view.setFitWidth(Stripe.CONE_SIZE);
        view.setFitHeight(Stripe.CONE_SIZE);
        return view;
    }

    private Rectangle flashShape(Flash flash) {
        Rectangle shape = new Rectangle(flash.x(), flash.y(), flash.width(), flash.height());
        shape.setFill(flashPicture);
        shape.getStyleClass().add(FLASH_STYLE);
        add(shape);
        return shape;
    }

    /** v1 {@code Lighting}: the car picture tinted by a distant light. */
    private static Lighting light(Color colour) {
        Lighting lighting = new Lighting();
        lighting.setDiffuseConstant(100.0);
        lighting.setSpecularConstant(0.0);
        lighting.setSpecularExponent(0.0);
        lighting.setSurfaceScale(0.0);
        lighting.setLight(new Light.Distant(30, 30, colour));
        return lighting;
    }

    private static Rectangle rectangle(Body body, Color fill) {
        Rectangle shape = new Rectangle(body.x(), body.y(), body.width(), body.height());
        shape.setFill(fill);
        return shape;
    }

    private void add(Node node) {
        context.root().getChildren().add(node);
    }
}
