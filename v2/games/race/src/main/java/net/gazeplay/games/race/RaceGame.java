package net.gazeplay.games.race;

import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.TranslateTransition;
import javafx.scene.Group;
import javafx.scene.control.Label;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.util.Duration;
import net.gazeplay.games.race.logic.RaceRules;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.GazeRegistration;
import net.gazeplay.sdk.NoVariant;

import java.util.ArrayList;
import java.util.List;

/**
 * Frogs race (v1 {@code race.Race}, "FrogsRace"): flies cross the screen and are caught as soon as the gaze touches
 * them; every two flies, the player's frog jumps forward. Three other frogs run on their own: if one of them reaches
 * the finish first, a new race starts; 18 jumps win the race. Gameplay identical to v1.
 *
 * <p>The 14 flies are reused slots (nodes, animations, gaze registration renewed at each flight), as in the shooter
 * port: the game scope stays bounded however long the game lasts.
 */
@GazePlayGame(id = "race", legacyName = "FrogsRace", category = GameCategory.ACTION_REACTION)
public final class RaceGame implements Game<NoVariant> {

    static final String FLY_STYLE = "race-fly";
    static final String PLAYER_STYLE = "race-player";
    static final String OPPONENT_STYLE = "race-opponent";
    static final String SCORE_STYLE = "race-score";
    static final String BACKGROUND_STYLE = "race-background";
    static final String HAND_STYLE = "race-hand";

    /** v1 fly pictures: the flash shown when caught, five colours (only the first two are used), the frog. */
    private static final String[] FRAMES = {"Flash", "Blue", "Green", "Yellow", "Orange", "Red"};
    private static final int FLASH = 0;
    private static final int GREEN = 2;
    /** v1 {@code playWinTransition(500, ...)}. */
    private static final java.time.Duration WIN_DELAY = java.time.Duration.ofMillis(500);
    private static final Duration CAUGHT_FADE = Duration.millis(500);
    private static final Duration RECOIL = Duration.millis(100);
    /**
     * Delay of the "pointer already over the new fly" check: one frame. JavaFX updates {@code hover} only at the
     * pulse after a node moves; checked at once, a pointer resting where the previous fly was caught would catch the
     * fly that reappeared elsewhere.
     */
    private static final java.time.Duration NEXT_FRAME = java.time.Duration.ofMillis(1);

    private GameContext context;
    private double width;
    private double height;
    private double speed;
    private final RaceRules rules = new RaceRules();
    private final Group layer = new Group();
    private final Image[] frames = new Image[FRAMES.length];
    private Image frog;
    private StackPane hand;
    private ImageView handShot;
    private Label score;
    private ImageView cage;
    private final List<Fly> flies = new ArrayList<>();
    private StackPane player;
    private TranslateTransition playerJump;
    private final List<StackPane> opponents = new ArrayList<>();
    private final List<TranslateTransition> opponentRuns = new ArrayList<>();
    private SequentialTransition recoil;

    @Override
    public void start(GameContext gameContext, NoVariant variant) {
        this.context = gameContext;
        width = context.widthProperty().get();
        height = context.heightProperty().get();
        speed = context.settings().animationSpeedRatio();
        for (int i = 0; i < FRAMES.length; i++) {
            frames[i] = context.assets().image("images/" + FRAMES[i] + ".png");
        }
        frog = context.assets().image("images/frogJump.gif");

        Rectangle background = new Rectangle(0, 0, width, height);
        background.widthProperty().bind(context.widthProperty());
        background.heightProperty().bind(context.heightProperty());
        background.setFill(new ImagePattern(context.assets().image("images/Background.jpg")));
        double style = context.settings().backgroundStyle() == BackgroundStyle.LIGHT ? 0.5 : 1;
        background.setOpacity(context.settings().backgroundEnabled() ? style : 0);
        background.getStyleClass().add(BACKGROUND_STYLE);
        context.root().getChildren().addAll(background, layer);
        // v1: the hand points at the mouse on the background (and at the gaze on a fly, in its local coordinates);
        // here the gaze on the background turns it too, as in the shooter port.
        context.gaze().onGaze(background, (type, x, y) -> {
            if (type != GazeEventType.EXITED) {
                hand.setRotate(RaceRules.handAngle(x, y, width, height));
            }
        });

        addHandScoreAndCage();
        createRecoil();
        for (int i = 0; i < RaceRules.FLIES; i++) {
            flies.add(new Fly());
        }
        addPlayer();
        addOpponents();
        newRace();
    }

    private void addHandScoreAndCage() {
        ImageView handPicture = new ImageView(context.assets().image("images/hand.png"));
        handShot = new ImageView(context.assets().image("images/handShot.png"));
        for (ImageView view : new ImageView[] {handPicture, handShot}) {
            view.setPreserveRatio(true);
            view.setFitHeight(height);
        }
        handShot.setOpacity(0);
        hand = new StackPane(handPicture, handShot);
        hand.setLayoutX(3 * (width / 7));
        hand.setLayoutY(height / 2);
        hand.setMouseTransparent(true);
        hand.getStyleClass().add(HAND_STYLE);

        Label title = new Label(context.translations().text("score") + ":");
        title.setTextFill(Color.WHITE);
        title.setFont(Font.font(height / 20));
        title.setLineSpacing(10);
        score = new Label("0");
        score.setTextFill(Color.WHITE);
        score.setFont(Font.font(height / 20));
        score.setLayoutX(width * 0.08);
        score.getStyleClass().add(SCORE_STYLE);

        cage = new ImageView(context.assets().image("images/Cage.png"));
        cage.setLayoutX(8.5 * width / 29.7);
        cage.setLayoutY(3.5 * height / 21);
        cage.setFitHeight(height / 8.5);
        cage.setPreserveRatio(true);
        layer.getChildren().addAll(hand, title, score, cage);
    }

    /** v1 sets the "from" of the first step twice: the hand jumps to 0.7, stays 100 ms, grows back in 100 ms. */
    private void createRecoil() {
        ScaleTransition shrink = new ScaleTransition(RECOIL, hand);
        shrink.setFromX(0.7);
        shrink.setFromY(0.7);
        shrink.setToX(0.7);
        shrink.setToY(0.7);
        ScaleTransition grow = new ScaleTransition(RECOIL, hand);
        grow.setToX(1);
        grow.setToY(1);
        recoil = context.scope().animate(new SequentialTransition(shrink, grow));
    }

    private StackPane frogNode(double size) {
        ImageView picture = new ImageView(frog);
        picture.setFitHeight(size);
        picture.setFitWidth(size * 5 / 4);
        return new StackPane(picture);
    }

    /** v1 {@code makePlayer}: the player's frog, at 60 % of the height. */
    private void addPlayer() {
        player = frogNode(Math.min(width / 15, height / 15));
        player.setLayoutY(height * 0.6);
        player.getStyleClass().add(PLAYER_STYLE);
        layer.getChildren().add(player);
        playerJump = context.scope().animate(new TranslateTransition(Duration.seconds(1), player));
        playerJump.setRate(speed);
    }

    /** v1 {@code makeRacers}: three brighter frogs at 70, 80 and 90 % of the height. */
    private void addOpponents() {
        for (double place : new double[] {0.7, 0.8, 0.9}) {
            StackPane opponent = frogNode(Math.min(width / 10, height / 10));
            ColorAdjust brighter = new ColorAdjust();
            brighter.setSaturation(1.3);
            opponent.setEffect(brighter);
            opponent.setLayoutY(height * place);
            opponent.getStyleClass().add(OPPONENT_STYLE);
            layer.getChildren().add(opponent);
            opponents.add(opponent);
            TranslateTransition run = context.scope().animate(new TranslateTransition());
            run.setNode(opponent);
            run.setToX(width - width * 0.1);
            // v1 endGame: the first opponent at the finish starts a new race.
            run.setOnFinished(event -> {
                if (opponent.getBoundsInParent().getMinX() >= width * 9 / 10) {
                    newRace();
                }
            });
            opponentRuns.add(run);
        }
    }

    /** v1 {@code launch}: score 0, new flies, the frogs back at the start. */
    private void newRace() {
        rules.restart();
        score.setText("0");
        opponentRuns.forEach(TranslateTransition::stop);
        playerJump.stop();
        for (Fly fly : flies) {
            fly.stop();
        }
        for (Fly fly : flies) {
            fly.spawn();
        }
        player.setTranslateX(0);
        for (int i = 0; i < opponents.size(); i++) {
            opponents.get(i).setTranslateX(0);
            TranslateTransition run = opponentRuns.get(i);
            run.setDuration(Duration.millis(RaceRules.opponentMillis(context.random())));
            run.playFromStart();
        }
    }

    /** v1 {@code enter}: the fly flashes and fades out, the hand fires, the score and maybe the frog move. */
    private void caught(Fly fly) {
        fly.caught = true;
        fly.flight.stop();
        context.stats().goalReached();
        RaceRules.Catch result = rules.caught();
        score.setText(Integer.toString(rules.score()));
        context.audio().play("sounds/frog.wav");
        fly.views[FLASH].setOpacity(1);
        handShot.setOpacity(1);
        recoil.playFromStart();
        fly.vanish.playFromStart();
        if (result != RaceRules.Catch.SCORE) {
            playerJump.stop();
            playerJump.setToX(width * RaceRules.JUMP_RATIO * rules.jumps());
            playerJump.playFromStart();
        }
        if (result == RaceRules.Catch.WIN) {
            opponentRuns.forEach(TranslateTransition::stop);
            context.celebrate(WIN_DELAY, this::newRace);
        }
    }

    /** One of the 14 flies: nodes, animations and gaze registration reused from flight to flight. */
    private final class Fly {
        private final StackPane node = new StackPane();
        private final ImageView[] views = new ImageView[FRAMES.length + 1];
        private final FadeTransition toGreen;
        private final TranslateTransition travel = new TranslateTransition();
        private final ScaleTransition growth = new ScaleTransition();
        private final ParallelTransition flight;
        private final ParallelTransition vanish;
        private boolean caught;
        /** Incremented at each flight, so that a hover check scheduled for an earlier flight does nothing. */
        private int flightNumber;
        private GazeRegistration gaze;

        Fly() {
            double size = Math.min(width / 30, height / 30);
            for (int i = 0; i <= FRAMES.length; i++) {
                views[i] = new ImageView(i < FRAMES.length ? frames[i] : frog);
                views[i].setFitHeight(size);
                views[i].setFitWidth(size * 5 / 4);
                node.getChildren().add(views[i]);
            }
            node.getStyleClass().add(FLY_STYLE);
            toGreen = new FadeTransition(Duration.ONE, views[GREEN]);
            toGreen.setFromValue(0);
            toGreen.setToValue(1);
            travel.setNode(node);
            growth.setNode(node);
            growth.setByX(1);
            growth.setByY(1);
            flight = context.scope().animate(new ParallelTransition(new SequentialTransition(toGreen), travel, growth));
            flight.setRate(speed);
            flight.setOnFinished(event -> spawn());

            FadeTransition fadeFly = new FadeTransition(CAUGHT_FADE, node);
            fadeFly.setFromValue(1);
            fadeFly.setToValue(0);
            FadeTransition fadeShot = new FadeTransition(CAUGHT_FADE, handShot);
            fadeShot.setFromValue(1);
            fadeShot.setToValue(0);
            vanish = context.scope().animate(new ParallelTransition(fadeFly, fadeShot));
            vanish.setOnFinished(event -> spawn());
        }

        void stop() {
            flight.stop();
            vanish.stop();
        }

        /** v1 {@code newCircle} and {@code moveCircle}: a blue fly that turns green while it flies away. */
        void spawn() {
            caught = false;
            flightNumber++;
            node.setOpacity(1);
            node.setTranslateX(0);
            node.setTranslateY(0);
            node.setScaleX(1);
            node.setScaleY(1);
            for (int i = 0; i < views.length; i++) {
                views[i].setOpacity(i == 1 ? 1 : 0);
            }
            double[] start = RaceRules.flyStart(context.random(), width, height);
            node.setLayoutX(start[0]);
            node.setLayoutY(start[1]);
            if (!layer.getChildren().contains(node)) {
                layer.getChildren().add(node);
            }
            // v1 counted a goal for each new fly.
            context.stats().goalReached();

            double[] route = RaceRules.flight(context.random(), width, height, start[0], start[1]);
            Duration duration = Duration.millis(route[0]);
            travel.setDuration(duration);
            travel.setToX(route[1]);
            travel.setToY(route[2]);
            growth.setDuration(duration);
            toGreen.setDuration(duration.divide(4));
            if ((int) route[3] == 2) {
                node.toFront();
            } else {
                node.toBack();
                score.toBack();
                cage.toBack();
            }
            flight.playFromStart();
            arm();
        }

        /**
         * v1 filters on MOUSE_ENTERED / GAZE_ENTERED: a fly is caught as soon as it is touched, once. v1 made a new
         * node for each fly: the registration is renewed at each flight, and a pointer already over it catches it.
         * That check waits one frame: JavaFX recomputes {@code hover} for the new position only at the next pulse.
         */
        private void arm() {
            if (gaze != null) {
                gaze.close();
            }
            gaze = context.gaze().onGaze(node, (type, x, y) -> {
                if (type == GazeEventType.ENTERED && !caught) {
                    caught(this);
                }
            });
            int flight = flightNumber;
            context.scope().after(NEXT_FRAME, () -> {
                if (flight == flightNumber && !caught && node.isHover()) {
                    caught(this);
                }
            });
        }
    }
}
