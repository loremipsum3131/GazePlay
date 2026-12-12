package net.gazeplay.games.pet;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.RotateTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.scene.Cursor;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import net.gazeplay.sdk.GameContext;

/**
 * The pet (v1 {@code Mypet}): wings flapping, a body, a mouth and two eyes, sized from the zone. Its faces (basic,
 * happy, smiling, eating) and its blinking are v1's. Every animation is created once and reused.
 */
final class PetNode extends Pane {

    /** v1 natural sizes of the pictures, from which the pet is sized (the files may be smaller). */
    static final double BODY_WIDTH = 1381;
    static final double BODY_HEIGHT = 1152;
    static final double WING_HEIGHT = 1086;
    static final double MOUTH_WIDTH = 476;
    static final double MOUTH_HEIGHT = 258;
    static final double EYE_WIDTH = 349;
    static final double EYE_HEIGHT = 422;

    private final GameContext context;
    private final ImagePattern bodyPicture;
    private final ImagePattern mouthPicture;
    private final ImagePattern smilePicture;
    private final ImagePattern eyePicture;
    private final ImagePattern closedEyePicture;
    private final javafx.scene.image.Image wingPicture;
    private final ImageView leftWing;
    private final ImageView rightWing;
    private final Rectangle body;
    private final Rectangle mouth;
    private final Rectangle rightEye;
    private final Rectangle leftEye;
    private final double petHeight;
    private final double petWidth;
    private final Timeline blink;
    private final Timeline eat;
    private boolean eyesOpen = true;
    private int eating;
    private Runnable onEat = () -> { };

    PetNode(GameContext context, double zoneHeight, double zoneWidth) {
        this.context = context;
        bodyPicture = pattern("body.png");
        mouthPicture = pattern("mouth.png");
        smilePicture = pattern("smile.png");
        eyePicture = pattern("eye.png");
        closedEyePicture = pattern("eyeclosed.png");
        wingPicture = context.assets().image("images/wing.png");
        double hRatio = zoneHeight / 4d / BODY_HEIGHT;
        double wRatio = zoneWidth / 4d / BODY_WIDTH;

        // v1 init
        body = new Rectangle(0, 0, BODY_WIDTH * wRatio, BODY_HEIGHT * hRatio);
        body.setFill(bodyPicture);
        petHeight = 3 * body.getHeight() / 2;
        petWidth = 3 * body.getWidth() / 2;
        body.setLayoutX(petWidth / 2 - body.getWidth() / 2);
        body.setLayoutY(petHeight - body.getHeight());

        leftWing = new ImageView(wingPicture);
        leftWing.setPreserveRatio(true);
        leftWing.setFitHeight(WING_HEIGHT * hRatio);
        leftWing.setLayoutX(petWidth / 2 - 2 * body.getWidth() / 3);
        leftWing.setRotate(-30);
        rightWing = new ImageView(wingPicture);
        rightWing.setPreserveRatio(true);
        rightWing.setFitHeight(WING_HEIGHT * hRatio);
        rightWing.setLayoutX(petWidth / 2 + body.getWidth() / 3);
        rightWing.setRotate(30);

        mouth = new Rectangle(0, 0, MOUTH_WIDTH * wRatio, MOUTH_HEIGHT * hRatio);
        mouth.setX(petWidth / 2 - mouth.getWidth() / 2);
        mouth.setY(3 * petHeight / 4);
        mouth.setFill(mouthPicture);

        rightEye = new Rectangle(0, 0, EYE_WIDTH * wRatio, EYE_HEIGHT * hRatio);
        rightEye.setLayoutX(petWidth / 2 - petWidth / 8 - rightEye.getWidth() / 2);
        rightEye.setLayoutY(petHeight / 2);
        rightEye.setFill(eyePicture);
        leftEye = new Rectangle(0, 0, EYE_WIDTH * wRatio, EYE_HEIGHT * hRatio);
        leftEye.setLayoutX(petWidth / 2 + petWidth / 8 - leftEye.getWidth() / 2);
        leftEye.setLayoutY(petHeight / 2);
        leftEye.setFill(eyePicture);

        getChildren().addAll(leftWing, rightWing, body, mouth, rightEye, leftEye);
        leftEye.setCursor(Cursor.HAND);
        rightEye.setCursor(Cursor.HAND);
        body.setCursor(Cursor.OPEN_HAND);

        flapWings();
        blink = context.scope().animate(new Timeline());
        eat = context.scope().animate(new Timeline());
        prepareBlinking();
        prepareEating();
    }

    private ImagePattern pattern(String name) {
        return new ImagePattern(context.assets().image("images/" + name));
    }

    /** v1 {@code setMovingWings(true)}. */
    private void flapWings() {
        Duration duration = Duration.millis(150);
        TranslateTransition left = new TranslateTransition(duration, leftWing);
        TranslateTransition right = new TranslateTransition(duration, rightWing);
        left.setAutoReverse(true);
        right.setAutoReverse(true);
        left.setToY(body.getLayoutY());
        right.setToY(body.getLayoutY());
        RotateTransition leftTurn = new RotateTransition(duration, leftWing);
        RotateTransition rightTurn = new RotateTransition(duration, rightWing);
        leftTurn.setAutoReverse(true);
        rightTurn.setAutoReverse(true);
        leftTurn.setToAngle(-120);
        rightTurn.setToAngle(120);
        ParallelTransition wings = context.scope().animate(new ParallelTransition(left, right, leftTurn, rightTurn));
        wings.setCycleCount(Animation.INDEFINITE);
        wings.setAutoReverse(true);
        wings.play();
    }

    /** v1 {@code setBlinking}: prepared, started by the first {@link #setBlinkingEnabled(boolean) enabling}. */
    private void prepareBlinking() {
        eyesOpen = true;
        blink.getKeyFrames().setAll(eyesTo(Duration.millis(200), eyePicture));
        blink.setOnFinished(event -> {
            double time = context.random().nextDouble() * 10000;
            if (eyesOpen) {
                blink.getKeyFrames().setAll(eyesTo(Duration.millis(time), closedEyePicture));
            } else {
                blink.getKeyFrames().setAll(eyesTo(Duration.millis(200), eyePicture));
            }
            eyesOpen = !eyesOpen;
            blink.play();
        });
    }

    private KeyFrame[] eyesTo(Duration at, ImagePattern picture) {
        return new KeyFrame[] {new KeyFrame(at, new KeyValue(leftEye.fillProperty(), picture)),
            new KeyFrame(at, new KeyValue(rightEye.fillProperty(), picture))};
    }

    /** v1 {@code setEating}: the mouth chews ten times, then the basic face. */
    private void prepareEating() {
        eat.setOnFinished(event -> {
            if (eating > 0) {
                ImagePattern picture = eating % 2 == 0 ? smilePicture : mouthPicture;
                eat.getKeyFrames().setAll(new KeyFrame(Duration.millis(200),
                    new KeyValue(mouth.fillProperty(), picture)));
                eat.play();
            } else {
                setBasic();
                setBlinkingEnabled(true);
            }
            eating--;
        });
    }

    void setEating() {
        eating = 10;
        onEat.run();
        eat.stop();
        eat.getKeyFrames().setAll(new KeyFrame(Duration.millis(200), new KeyValue(mouth.fillProperty(), mouthPicture)));
        eat.play();
        eyesOpen = false;
    }

    /** What eating does to the needs (v1 {@code ph.refill(1)}). */
    void onEat(Runnable action) {
        onEat = action;
    }

    void setBasic() {
        body.setFill(bodyPicture);
        leftWing.setImage(wingPicture);
        rightWing.setImage(wingPicture);
        mouth.setFill(mouthPicture);
        rightEye.setFill(eyePicture);
        leftEye.setFill(eyePicture);
        eyesOpen = true;
    }

    void setHappy() {
        leftEye.setFill(closedEyePicture);
        rightEye.setFill(closedEyePicture);
        mouth.setFill(smilePicture);
        eyesOpen = false;
    }

    void setSmiling() {
        leftEye.setFill(eyePicture);
        rightEye.setFill(eyePicture);
        mouth.setFill(smilePicture);
        eyesOpen = true;
    }

    /** v1: one eye closed (the one touched), the other open. */
    void winkLeft() {
        leftEye.setFill(closedEyePicture);
        rightEye.setFill(eyePicture);
    }

    void winkRight() {
        leftEye.setFill(eyePicture);
        rightEye.setFill(closedEyePicture);
    }

    void openEyes() {
        leftEye.setFill(eyePicture);
        rightEye.setFill(eyePicture);
    }

    void setBlinkingEnabled(boolean enabled) {
        if (enabled) {
            blink.play();
        } else {
            blink.stop();
        }
    }

    boolean eyesOpen() {
        return eyesOpen;
    }

    Rectangle body() {
        return body;
    }

    Rectangle mouth() {
        return mouth;
    }

    Rectangle leftEye() {
        return leftEye;
    }

    Rectangle rightEye() {
        return rightEye;
    }

    /** v1 {@code getBibouleh}. */
    double petHeight() {
        return petHeight;
    }

    /** v1 {@code getBiboulew}. */
    double petWidth() {
        return petWidth;
    }
}
