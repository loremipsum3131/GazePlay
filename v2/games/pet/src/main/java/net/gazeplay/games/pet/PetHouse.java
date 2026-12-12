package net.gazeplay.games.pet;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.RotateTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Shape;
import javafx.util.Duration;
import net.gazeplay.games.pet.logic.Needs;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazeRegistration;
import net.gazeplay.sdk.ProgressButton;

import java.util.ArrayList;
import java.util.List;

/**
 * The house of the pet (v1 {@code PetHouse}): the zone showing the room, the hand (or glove, spoon, shower head)
 * that follows the gaze inside it, the three bars and the four room buttons. Every animation is created once and
 * reused (v1 created new ones at each room, meal, ball and shower).
 */
final class PetHouse {

    static final int SPORT_MODE = 0;
    static final int INIT_MODE = 1;
    static final int EAT_MODE = 2;
    static final int BATH_MODE = 3;

    static final String ZONE_STYLE = "pet-zone";
    static final String HAND_STYLE = "pet-hand";
    static final String BUTTON_STYLE = "pet-button";
    static final String BOWL_STYLE = "pet-bowl";
    static final String BALL_STYLE = "pet-ball";
    static final String DROP_STYLE = "pet-drop";
    static final String PET_STYLE = "pet-pet";
    static final String SEGMENT_STYLE = "pet-segment";

    private static final Color[] ROOM_COLOURS = {Color.DARKSEAGREEN, Color.ALICEBLUE, Color.DARKSALMON, Color.LAVENDER};
    private static final String[] ROOMS = {"park.jpg", "room.jpg", "kitchen.jpg", "shower.jpg"};
    private static final String[] HANDS = {"glove.png", "hand.png", "emptyspoon.png", "pommeau.png"};
    private static final Color[] BAR_COLOURS = {Color.BLUE, Color.RED, Color.GREEN};
    /** Seconds before each segment of a bar fades (v1 {@code regressionTime}). */
    private static final double[] REGRESSION = {1, 2, 4};
    private static final int DROPS = 50;

    private final GameContext context;
    private final Needs needs = new Needs();
    private double width;
    private double height;
    private final Rectangle background = new Rectangle();
    private final Rectangle zone = new Rectangle();
    private final Rectangle hand = new Rectangle();
    private PetNode pet;
    private double handSize;
    private int mode = INIT_MODE;
    private boolean inside;
    private boolean spoonFull;
    private boolean ballGone;
    private final boolean[] eyeTouched = {false, false};
    private boolean bodyTouched;
    private boolean mouthTouched;
    private final Rectangle[][] segments = new Rectangle[3][Needs.LIFE];
    private final Timeline[] regressions = new Timeline[3];
    private Timeline scale;
    private Timeline sport;
    private boolean sportStarted;
    private ImageView bowl;
    private GazeRegistration bowlGaze;
    private final List<Circle> drops = new ArrayList<>();
    private final List<TranslateTransition> falls = new ArrayList<>();
    private boolean showering;
    private ImageView ball;
    private TranslateTransition ballIn;
    private TranslateTransition ballOut;
    private ParallelTransition ballFlight;
    private ImagePattern[] handPictures;
    private ImagePattern fullSpoon;
    private ImagePattern[] roomPictures;

    PetHouse(GameContext context) {
        this.context = context;
    }

    /** v1 {@code launch}. */
    void start() {
        width = context.widthProperty().get();
        height = context.heightProperty().get();
        handPictures = new ImagePattern[HANDS.length];
        roomPictures = new ImagePattern[ROOMS.length];
        for (int i = 0; i < HANDS.length; i++) {
            handPictures[i] = new ImagePattern(context.assets().image("images/" + HANDS[i]));
            roomPictures[i] = new ImagePattern(context.assets().image("images/" + ROOMS[i]), 0, 0, 1, 1, true);
        }
        fullSpoon = new ImagePattern(context.assets().image("images/fullspoon.png"));

        background.setWidth(width);
        background.setHeight(height);
        background.setFill(Color.BEIGE);
        context.root().getChildren().add(background);

        double factor = (2 / 2.5) + (1 - 2 / 2.5) / 3;
        zone.setWidth(width / 1.7);
        zone.setHeight(factor * height);
        zone.setFill(Color.WHITE);
        zone.setX(width / 2 - width / (1.7 * 2));
        zone.setY(height / 2 - height / 2.5);
        zone.getStyleClass().add(ZONE_STYLE);
        handSize = zone.getWidth() > zone.getHeight() ? zone.getHeight() / 10 : zone.getWidth() / 10;

        // v1 createHand: added, then sent to the back (behind the background) until the gaze enters the zone.
        hand.setWidth(handSize);
        hand.setHeight(handSize);
        hand.setMouseTransparent(true);
        hand.setVisible(false);
        hand.getStyleClass().add(HAND_STYLE);
        context.root().getChildren().add(hand);
        hand.toBack();
        watchZone();
        context.root().getChildren().add(zone);
        zone.toFront();

        Group buttons = new Group();
        context.root().getChildren().add(buttons);
        context.root().getChildren().add(bars());
        startRegressions();

        pet = new PetNode(context, zone.getHeight(), zone.getWidth());
        pet.getStyleClass().add(PET_STYLE);
        pet.onEat(() -> refill(Needs.FOOD));
        pet.setLayoutX(zone.getX() + zone.getWidth() / 2 - pet.petWidth() / 2);
        pet.setLayoutY(zone.getY() + zone.getHeight() / 2 - pet.petHeight() / 2);
        watchHand();
        // v1: MOUSE_MOVED and GAZE_MOVED filters on the pet (the tracker reached it only through the zone).
        context.gaze().onGaze(pet, (type, x, y) -> {
            if (type == GazeEventType.MOVED) {
                inside = true;
                Point2D point = pet.localToParent(x, y);
                follow(point.getX(), point.getY());
            }
        });
        context.root().getChildren().add(pet);
        scale = context.scope().animate(new Timeline());
        sport = context.scope().animate(new Timeline());
        prepareShower();
        prepareBall();
        bowl = new ImageView(context.assets().image("images/bowl.png"));
        bowl.getStyleClass().add(BOWL_STYLE);
        activateScreen(INIT_MODE);

        addButtons(buttons);
    }

    /** v1 {@code createZoneEvents}: the hand follows the gaze in the zone and goes away when the gaze leaves it. */
    private void watchZone() {
        context.gaze().onGaze(zone, (type, x, y) -> {
            switch (type) {
                case ENTERED -> {
                    inside = true;
                    hand.toFront();
                    hand.setVisible(true);
                    place(x, y);
                }
                case MOVED -> place(x, y);
                case EXITED -> {
                    inside = false;
                    hand.toBack();
                    hand.setVisible(false);
                }
            }
        });
    }

    /** The hand centred on a point of the area (the spoon a little to the top right). */
    private void place(double x, double y) {
        double offsetX = 0;
        double offsetY = 0;
        if (mode == EAT_MODE) {
            offsetX = hand.getWidth() / 4;
            offsetY = -hand.getHeight() / 4;
        }
        hand.setX(offsetX + x - hand.getWidth() / 2);
        hand.setY(offsetY + y - hand.getHeight() / 2);
    }

    /** v1 {@code onEvent} (gaze or mouse on the pet or the bowl). */
    private void follow(double x, double y) {
        place(x, y);
        hand.toFront();
        hand.setVisible(true);
    }

    /** v1 {@code createBars}: three bars of 18 segments, centred at the top. */
    private HBox bars() {
        HBox box = new HBox();
        context.scope().listen(box.widthProperty(), (observable, before, value) ->
            box.setLayoutX(width / 2 - value.doubleValue() / 2));
        context.scope().listen(box.heightProperty(), (observable, before, value) ->
            box.setLayoutY(value.doubleValue() / 2));
        box.setSpacing(height / Needs.LIFE);
        double size = height / 20;
        for (int bar = 0; bar < 3; bar++) {
            HBox segmentsBox = new HBox();
            for (int i = 0; i < Needs.LIFE; i++) {
                Rectangle segment = new Rectangle(0, 0, (6 * size) / Needs.LIFE, size);
                segment.setFill(BAR_COLOURS[bar]);
                segment.getStyleClass().add(SEGMENT_STYLE);
                segments[bar][i] = segment;
                segmentsBox.getChildren().add(segment);
            }
            box.getChildren().add(segmentsBox);
        }
        return box;
    }

    /** v1 {@code activateBars}: a segment fades every 1, 2 or 4 s (and 0.5 s of fading). */
    private void startRegressions() {
        for (int bar = 0; bar < 3; bar++) {
            int number = bar;
            Timeline timeline = context.scope().animate(new Timeline());
            regressions[bar] = timeline;
            timeline.setDelay(Duration.seconds(REGRESSION[bar]));
            timeline.getKeyFrames().setAll(fade(bar, needs.next(bar)));
            timeline.setRate(context.settings().animationSpeedRatio());
            timeline.setOnFinished(event -> {
                int index = needs.next(number);
                if (index >= 0) {
                    timeline.setDelay(Duration.seconds(REGRESSION[number]));
                    timeline.getKeyFrames().setAll(fade(number, index));
                    timeline.play();
                } else {
                    timeline.stop();
                }
            });
            timeline.play();
        }
    }

    private KeyFrame fade(int bar, int index) {
        return new KeyFrame(Duration.millis(500), new KeyValue(segments[bar][index].fillProperty(), Color.WHITE));
    }

    /** v1 {@code refill}: one goal per refill. */
    private void refill(int bar) {
        Needs.Refill refill = needs.refill(bar);
        if (refill == null) {
            return;
        }
        Timeline timeline = regressions[bar];
        timeline.stop();
        timeline.getKeyFrames().setAll(fade(bar, refill.fading()));
        for (int index : refill.recolored()) {
            segments[bar][index].setFill(BAR_COLOURS[bar]);
        }
        if (refill.resumed()) {
            timeline.play();
            context.stats().goalReached();
        }
    }

    /** v1 {@code createButtons}: sport and bedroom on the right, kitchen and shower on the left. */
    private void addButtons(Group buttons) {
        double buttonSize = height / 4;
        for (int i = 0; i < 4; i++) {
            ImageView picture = new ImageView(context.assets().image("images/menu" + i + ".png"));
            picture.setPreserveRatio(true);
            // v1 ProgressButton: the picture is resized to 1.8 x the radius when the radius is set.
            picture.setFitWidth(1.8 * buttonSize / 2);
            ProgressButton button = new ProgressButton(context, picture);
            button.disc().setRadius(buttonSize / 2);
            button.node().setLayoutY((((i % 2) + 1) * (height / 2.5)) - (buttonSize * 1.5));
            button.node().setLayoutX(i < 2 ? width - buttonSize * 1.2 : buttonSize * 0.2);
            button.node().getStyleClass().add(BUTTON_STYLE);
            button.node().setId(BUTTON_STYLE + "-" + i);
            int room = i;
            // v1 assignIndicatorUpdatable: 300 ms, then the fixation length.
            button.arm(() -> activateScreen(room));
            buttons.getChildren().add(button.node());
        }
    }

    /** v1 {@code activateScreen}. */
    private void activateScreen(int number) {
        turnOffShower();
        stopSport();
        removeBowl();
        pet.setBasic();
        mode = number;
        background.setFill(ROOM_COLOURS[number]);
        int size = 1;
        switch (number) {
            case INIT_MODE -> {
                size = 2;
                hand.setWidth(2 * handSize);
                hand.setHeight(2 * handSize);
            }
            case BATH_MODE -> {
                hand.setWidth(3 * handSize);
                hand.setHeight(2 * handSize);
                turnOnShower();
            }
            case EAT_MODE -> {
                hand.setWidth(3 * handSize);
                hand.setHeight(2 * handSize);
                letsEat();
            }
            default -> {
                hand.setWidth(2 * handSize);
                hand.setHeight(2 * handSize);
                doSport();
            }
        }
        hand.setFill(handPictures[number]);
        scale.stop();
        scale.getKeyFrames().setAll(new KeyFrame(Duration.millis(200), new KeyValue(pet.scaleXProperty(), size)),
            new KeyFrame(Duration.millis(200), new KeyValue(pet.scaleYProperty(), size)));
        scale.play();
        zone.setFill(roomPictures[number]);
    }

    /** v1 hand listeners of {@code Mypet}: what the hand touches, in each room. */
    private void watchHand() {
        context.scope().listen(hand.xProperty(), (observable, before, value) -> touchEyes());
        context.scope().listen(hand.xProperty(), (observable, before, value) -> touchBody());
        context.scope().listen(hand.xProperty(), (observable, before, value) -> touchMouth());
    }

    private static boolean touches(Shape first, Shape second) {
        return Shape.intersect(first, second).getBoundsInLocal().getWidth() != -1;
    }

    /** v1 {@code createEyesHandlers}: in the bedroom, a touched eye closes. */
    private void touchEyes() {
        if (mode != INIT_MODE) {
            return;
        }
        boolean left = touches(hand, pet.leftEye());
        boolean right = touches(hand, pet.rightEye());
        if (!left && !right && eyeTouched[0] && eyeTouched[1]) {
            pet.openEyes();
            pet.setBlinkingEnabled(true);
            eyeTouched[0] = false;
            eyeTouched[1] = false;
        } else {
            if (left) {
                pet.setBlinkingEnabled(false);
                pet.winkLeft();
                eyeTouched[0] = true;
            }
            if (right) {
                pet.setBlinkingEnabled(false);
                pet.winkRight();
                eyeTouched[1] = true;
            }
        }
    }

    /** v1 {@code createBodyHandlers}: stroked in the bedroom; in the park, touching it brings the ball. */
    private void touchBody() {
        if (mode == INIT_MODE) {
            boolean touched = touches(hand, pet.body());
            if (touched && !bodyTouched && !eyeTouched[0] && !eyeTouched[1]) {
                pet.setBlinkingEnabled(false);
                pet.setHappy();
                bodyTouched = true;
            } else if (!touched && bodyTouched) {
                pet.setBasic();
                pet.setBlinkingEnabled(true);
                bodyTouched = false;
            }
        } else if (mode == SPORT_MODE && !ballGone && touches(hand, pet.body())) {
            throwBall();
        }
    }

    /** v1 {@code createMouthHandlers}: in the kitchen, the full spoon in the mouth, then out: the pet eats. */
    private void touchMouth() {
        if (mode != EAT_MODE) {
            return;
        }
        boolean touched = touches(hand, pet.mouth());
        if (touched && !mouthTouched) {
            pet.setBlinkingEnabled(false);
            pet.setHappy();
            hand.setFill(handPictures[EAT_MODE]);
            mouthTouched = true;
        } else if (!touched && mouthTouched && spoonFull) {
            pet.setEating();
            spoonFull = false;
            mouthTouched = false;
        }
    }

    /** v1 {@code letsEat}: the bowl, at the bottom left of the zone, fills the spoon when the gaze enters it. */
    private void letsEat() {
        bowl.setPreserveRatio(true);
        if (zone.getWidth() > zone.getHeight()) {
            bowl.setFitHeight(zone.getHeight() / 5);
        } else {
            bowl.setFitWidth(zone.getWidth() / 4);
        }
        bowl.setY(zone.getY() + 4 * zone.getHeight() / 5);
        bowl.setX(zone.getX());
        context.root().getChildren().add(bowl);
        // v1 created a new bowl each time: a gaze already on it enters it again.
        bowlGaze = context.gaze().onGaze(bowl, (type, x, y) -> {
            if (type == GazeEventType.ENTERED) {
                pet.setBasic();
                pet.setBlinkingEnabled(true);
                inside = true;
                hand.setFill(fullSpoon);
                spoonFull = true;
            } else if (type == GazeEventType.MOVED) {
                // v1 onEvent; the bowl's own coordinates are those of the area.
                follow(x, y);
            }
        });
    }

    private void removeBowl() {
        context.root().getChildren().remove(bowl);
        if (bowlGaze != null) {
            bowlGaze.close();
            bowlGaze = null;
        }
    }

    /** v1 {@code doSport}: the pet moves to a random place of the zone every second. */
    private void doSport() {
        double coefX = zone.getWidth() - zone.getWidth() / 3;
        double coefY = zone.getHeight() - zone.getHeight() / 3;
        sport.stop();
        sport.getKeyFrames().setAll(moveTo(Duration.millis(1000), zone.getX() + context.random().nextDouble() * coefX,
            zone.getY() + context.random().nextDouble() * coefY));
        sport.setOnFinished(event -> {
            sport.getKeyFrames().setAll(moveTo(Duration.millis(1000),
                zone.getX() + context.random().nextDouble() * coefX,
                zone.getY() + context.random().nextDouble() * coefY));
            sport.play();
        });
        // v1: the sport timeline follows the animation speed from the first game in the park.
        sport.setRate(context.settings().animationSpeedRatio());
        sportStarted = true;
        sport.play();
    }

    private KeyFrame[] moveTo(Duration at, double x, double y) {
        return new KeyFrame[] {new KeyFrame(at, new KeyValue(pet.layoutXProperty(), x)),
            new KeyFrame(at, new KeyValue(pet.layoutYProperty(), y))};
    }

    /** v1 {@code stopSport}: back to the middle in 0.1 s. */
    private void stopSport() {
        sport.stop();
        if (!sportStarted) {
            sport.setRate(1);
        }
        sport.getKeyFrames().setAll(moveTo(Duration.millis(100),
            zone.getX() + zone.getWidth() / 2 - pet.petWidth() / 2,
            zone.getY() + zone.getHeight() / 2 - pet.petHeight() / 2));
        sport.setOnFinished(event -> {
        });
        sport.play();
    }

    /** The ball and its flight, once (v1 created them at each throw). */
    private void prepareBall() {
        ball = new ImageView(context.assets().image("images/ball.png"));
        ball.setPreserveRatio(true);
        ball.fitWidthProperty().bind(hand.widthProperty());
        ball.setX(0);
        ball.getStyleClass().add(BALL_STYLE);
        ballIn = new TranslateTransition(Duration.millis(1000), ball);
        ballOut = new TranslateTransition(Duration.millis(500), ball);
        SequentialTransition flight = new SequentialTransition(ballIn, ballOut);
        ballIn.setOnFinished(event -> pet.setSmiling());
        RotateTransition spin = new RotateTransition(Duration.millis(500), ball);
        spin.setByAngle(360);
        spin.setCycleCount(Animation.INDEFINITE);
        ballFlight = context.scope().animate(new ParallelTransition(flight, spin));
        flight.setOnFinished(event -> {
            sport.play();
            ballFlight.stop();
            context.root().getChildren().remove(ball);
            ballGone = false;
            pet.setBasic();
            pet.setBlinkingEnabled(true);
            refill(Needs.PLAY);
        });
    }

    /** v1 body handler in the park: a ball comes from an edge to the pet, then leaves by an edge. */
    private void throwBall() {
        ballGone = true;
        sport.stop();
        context.root().getChildren().add(ball);
        Point2D from = edgePoint();
        ballIn.setFromX(from.getX());
        ballIn.setFromY(from.getY());
        pet.setBlinkingEnabled(false);
        pet.setHappy();
        ballIn.setToX(pet.getLayoutX() + (pet.getWidth() / 3));
        ballIn.setToY(pet.getLayoutY());
        Point2D to = edgePoint();
        ballOut.setToX(to.getX());
        ballOut.setToY(to.getY());
        ballFlight.playFromStart();
    }

    /** A random point on an edge of the area (v1: left, top, right or bottom). */
    private Point2D edgePoint() {
        int edge = context.random().nextInt(4);
        return switch (edge) {
            case 0 -> new Point2D(0, context.random().nextDouble() * height);
            case 1 -> new Point2D(context.random().nextDouble() * width, 0);
            case 2 -> new Point2D(width, context.random().nextDouble() * height);
            default -> new Point2D(context.random().nextDouble() * width, height);
        };
    }

    /** The 50 drops of the shower and their fall, once (v1 created them each time the shower was turned on). */
    private void prepareShower() {
        for (int i = 0; i < DROPS; i++) {
            Circle drop = new Circle();
            drop.setMouseTransparent(true);
            drop.setFill(Color.AQUA);
            drop.getStyleClass().add(DROP_STYLE);
            TranslateTransition fall = context.scope().animate(new TranslateTransition(Duration.seconds(1), drop));
            context.scope().listen(drop.translateYProperty(), (observable, before, value) -> {
                if (!showering) {
                    return;
                }
                // v1: the drop is on the body (bounds in the area).
                if (pet.localToParent(pet.body().getBoundsInParent()).contains(drop.getBoundsInParent())) {
                    fall.stop();
                    if (inside && mode == BATH_MODE) {
                        fromHand(fall);
                        fall.play();
                        pet.setBlinkingEnabled(false);
                        if (pet.eyesOpen()) {
                            pet.setHappy();
                        }
                        if (needs.drop()) {
                            refill(Needs.WASH);
                        }
                    } else {
                        drop.setOpacity(0);
                        fall.play();
                    }
                }
            });
            fall.setOnFinished(event -> {
                if (inside && mode == BATH_MODE) {
                    fromHand(fall);
                    drop.setOpacity(1);
                    fall.play();
                } else if (mode == BATH_MODE) {
                    drop.setOpacity(0);
                    fall.play();
                } else {
                    fall.stop();
                    drop.setOpacity(0);
                }
            });
            drops.add(drop);
            falls.add(fall);
        }
    }

    private void fromHand(TranslateTransition fall) {
        fall.setFromX(hand.getX() + context.random().nextDouble() * (hand.getWidth() / 2));
        fall.setFromY(hand.getY() + hand.getHeight() / 2);
        fall.setToY(zone.getHeight());
    }

    /** v1 {@code turnOnShower}: the drops fall from the shower head, invisible until the first fall ends. */
    private void turnOnShower() {
        showering = true;
        for (int i = 0; i < DROPS; i++) {
            Circle drop = drops.get(i);
            TranslateTransition fall = falls.get(i);
            drop.setOpacity(0);
            drop.setRadius(hand.getHeight() / 20);
            context.root().getChildren().add(drop);
            fall.setDuration(Duration.seconds(1 + context.random().nextDouble()));
            fromHand(fall);
            fall.playFromStart();
        }
    }

    /** v1 {@code turnOffShower}: the drops go (their falls end, as v1 did at the end of the fall). */
    private void turnOffShower() {
        showering = false;
        for (int i = 0; i < DROPS; i++) {
            falls.get(i).stop();
            context.root().getChildren().remove(drops.get(i));
        }
    }
}
