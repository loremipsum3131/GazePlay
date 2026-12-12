package net.gazeplay.games.biboulejump;

import javafx.scene.Group;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import net.gazeplay.games.biboulejump.logic.Highscores;
import net.gazeplay.games.biboulejump.logic.Jump;
import net.gazeplay.games.biboulejump.logic.Platform;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.GazeRegistration;
import net.gazeplay.sdk.ProgressButton;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Biboule Jump (v1 {@code BibouleJump}): Biboule bounces from cloud to cloud and goes towards the point looked at; the
 * higher it climbs, the higher the score. When it falls out of the screen, the score and the best score of the
 * profile are shown with a restart button. The rules and physics are in {@link Jump}; this class draws them and
 * keeps the three best scores ({@link Highscores}) in the profile, reading those of v1 the first time.
 */
@GazePlayGame(id = "biboulejump", legacyName = "BibJump", category = GameCategory.ACTION_REACTION,
    variants = BibouleJumpVariant.class)
public final class BibouleJumpGame implements Game<BibouleJumpVariant> {

    static final String OVERLAY_STYLE = "biboulejump-overlay";
    static final String BIBOULE_STYLE = "biboulejump-biboule";
    static final String PLATFORM_STYLE = "biboulejump-platform";
    static final String SCORE_STYLE = "biboulejump-score";
    static final String FINAL_SCORE_STYLE = "biboulejump-final-score";
    static final String RESTART_STYLE = "biboulejump-restart";

    /** Storage key of the three best scores, in the v1 format. */
    static final String HIGHSCORES_KEY = "highscores";
    /** Where v1 kept them: {@code statistics/<user>/biboule-jump/highscores.dat}. */
    static final String V1_FOLDER = "biboule-jump";
    static final String V1_FILE = "highscores.dat";

    private static final List<String> BIBOULES = List.of("biboules/Blue.png", "biboules/green.png",
        "biboules/Orange.png", "biboules/Red.png", "biboules/Yellow.png");
    private static final List<String> CLOUDS = List.of("clouds/cloud.png", "clouds/cloud2.png");

    private GameContext context;
    private BibouleJumpVariant variant;
    private double width;
    private double height;
    private Jump jump;
    private final Group backgroundLayer = new Group();
    private final Group middleLayer = new Group();
    private final Group foregroundLayer = new Group();
    private final Rectangle biboule = new Rectangle();
    private final Rectangle overlay = new Rectangle();
    private final Rectangle shade = new Rectangle();
    private final Text scoreText = new Text();
    private final Text finalScoreText = new Text();
    private final Map<Platform, Rectangle> platforms = new HashMap<>();
    private ProgressButton restart;
    /** Gaze registration of the overlay, renewed at each game. */
    private GazeRegistration overlayGaze;
    private long previousFrame;
    private boolean firstFrame;
    private double animationSeconds;
    private Highscores highscores;
    /** Score of a game that ended before the best scores were read (shown once they are). */
    private Integer pendingScore;

    @Override
    public void start(GameContext gameContext, BibouleJumpVariant chosen) {
        this.context = gameContext;
        this.variant = chosen;
        width = context.widthProperty().get();
        height = context.heightProperty().get();
        context.root().getChildren().addAll(backgroundLayer, middleLayer, foregroundLayer);

        if (context.settings().backgroundEnabled()) {
            Rectangle sky = new Rectangle(0, 0, width, height);
            if (context.settings().backgroundStyle() == BackgroundStyle.LIGHT) {
                ColorAdjust grayscale = new ColorAdjust();
                grayscale.setSaturation(-0.7);
                sky.setFill(Color.LIGHTSKYBLUE);
                sky.setEffect(grayscale);
            } else {
                sky.setFill(Color.SKYBLUE);
            }
            backgroundLayer.getChildren().add(sky);
        }

        scoreText.setX(0);
        scoreText.setY(50);
        scoreText.setTextAlignment(TextAlignment.CENTER);
        scoreText.setFont(new Font(50));
        scoreText.setWrappingWidth(width);
        scoreText.setFill(context.settings().backgroundStyle() == BackgroundStyle.LIGHT ? Color.BLACK : Color.WHITE);
        scoreText.getStyleClass().add(SCORE_STYLE);

        shade.setWidth(width);
        shade.setHeight(height);
        shade.setFill(new Color(0, 0, 0, 0.75));

        ImageView restartImage = new ImageView(context.assets().image("menu/restart.png"));
        restartImage.setFitHeight(height / 6);
        restartImage.setFitWidth(height / 6);
        restart = new ProgressButton(context, restartImage);
        restart.node().setLayoutX(width / 2 - height / 12);
        restart.node().setLayoutY(height / 2 - height / 12);
        restart.node().getStyleClass().add(RESTART_STYLE);
        // v1 ProgressButton.assignIndicatorUpdatable: 300 ms, then the fixation.
        restart.arm(this::newGame);

        finalScoreText.setX(0);
        finalScoreText.setY(height / 4);
        finalScoreText.setFill(Color.WHITE);
        finalScoreText.setTextAlignment(TextAlignment.CENTER);
        finalScoreText.setFont(new Font(50));
        finalScoreText.setWrappingWidth(width);
        finalScoreText.getStyleClass().add(FINAL_SCORE_STYLE);

        // v1: a transparent rectangle over everything follows the gaze and the mouse (GAZE_MOVED, MOUSE_MOVED).
        overlay.setWidth(width);
        overlay.setHeight(height);
        overlay.setFill(Color.TRANSPARENT);
        overlay.getStyleClass().add(OVERLAY_STYLE);
        foregroundLayer.getChildren().addAll(scoreText, shade, finalScoreText, restart.node(), overlay);

        biboule.getStyleClass().add(BIBOULE_STYLE);
        middleLayer.getChildren().add(biboule);

        loadHighscores();
        newGame();
        context.scope().everyFrame(this::frame);
    }

    /** The best scores of the profile, or else those v1 kept (read only), or none. */
    private void loadHighscores() {
        context.storage().load(HIGHSCORES_KEY, saved -> {
            if (saved.isPresent()) {
                highscoresLoaded(saved);
            } else {
                context.storage().loadV1Statistics(V1_FOLDER, V1_FILE, this::highscoresLoaded);
            }
        });
    }

    private void highscoresLoaded(Optional<String> text) {
        highscores = text.map(Highscores::parse).orElseGet(Highscores::empty);
        if (pendingScore != null) {
            int score = pendingScore;
            pendingScore = null;
            showFinalScore(score);
        }
    }

    /** v1 {@code launch}, also used by the restart button. */
    private void newGame() {
        // v1 hides the end menu and gives the gaze back to the game area.
        shade.setOpacity(0);
        restart.node().setOpacity(0);
        restart.node().setDisable(true);
        finalScoreText.setOpacity(0);
        overlay.setDisable(false);

        backgroundLayer.getChildren().removeAll(platforms.values());
        platforms.clear();

        // v1: the picture of Biboule is drawn before the platforms.
        Image picture = context.assets().image(BIBOULES.get(context.random().nextInt(BIBOULES.size())));
        jump = new Jump(width, height, variant == BibouleJumpVariant.MOVING, context.random(), animationSeconds);
        biboule.setWidth(jump.size());
        biboule.setHeight(jump.size());
        biboule.setFill(new ImagePattern(picture));
        for (Platform platform : jump.platforms()) {
            draw(platform);
        }
        scoreText.setText("0");
        firstFrame = true;
        place();
        followGaze();
    }

    /**
     * v1: GAZE_MOVED and MOUSE_MOVED on the overlay steer Biboule. v1 created a new overlay at each game; here the
     * overlay is reused, so its registration is renewed after it is enabled again: the gaze never leaves a
     * full-screen area, and a registration disabled under it would wait for an exit and stay silent.
     */
    private void followGaze() {
        if (overlayGaze != null) {
            overlayGaze.close();
        }
        overlayGaze = context.gaze().onGaze(overlay, (type, x, y) -> {
            if (type == GazeEventType.MOVED) {
                jump.lookAt(x);
            }
        });
    }

    private void frame(long now) {
        double realElapsed = previousFrame == 0 ? 0 : (now - previousFrame) / 1e6;
        previousFrame = now;
        double ratio = context.settings().animationSpeedRatio();
        // v1: the moving clouds are timelines at the speed ratio, running whatever the game loop does.
        animationSeconds += realElapsed / 1000 * ratio;
        jump.animate(animationSeconds);
        if (!jump.isDead()) {
            // v1: the first frame after a (re)start counts no time; then the time divided by the duration ratio.
            Jump.Step step = jump.step(firstFrame ? 0 : realElapsed * ratio);
            firstFrame = false;
            for (Platform bounced : step.bounces()) {
                context.audio().play(bounced.sound());
            }
            if (step.scoreIncrement() > 0) {
                // v1 BibouleJumpStats.incrementNumberOfGoalsReached(increment).
                for (int i = 0; i < step.scoreIncrement(); i++) {
                    context.stats().goalReached();
                }
                scoreText.setText(String.valueOf(jump.score()));
            }
            for (Platform gone : step.removed()) {
                backgroundLayer.getChildren().remove(platforms.remove(gone));
            }
            for (Platform created : step.created()) {
                draw(created);
            }
            if (step.died()) {
                death();
            }
        }
        place();
    }

    private void place() {
        biboule.setX(jump.x());
        biboule.setY(jump.y());
        for (Platform platform : jump.platforms()) {
            Rectangle shape = platforms.get(platform);
            shape.setX(platform.x());
            shape.setY(platform.y());
        }
    }

    private void draw(Platform platform) {
        Rectangle shape = new Rectangle(platform.x(), platform.y(), platform.width(), platform.height());
        String picture = platform.kind() == Platform.Kind.BOUNCEPAD ? "bouncepad.png"
            : CLOUDS.get(platform.picture());
        shape.setFill(new ImagePattern(context.assets().image(picture)));
        shape.getStyleClass().add(PLATFORM_STYLE);
        platforms.put(platform, shape);
        backgroundLayer.getChildren().add(shape);
    }

    /** v1 {@code death}: the end menu with the score, the best score and the restart button. */
    private void death() {
        overlay.setDisable(true);
        shade.setOpacity(1);
        finalScoreText.setText("");
        if (highscores == null) {
            pendingScore = jump.score();
        } else {
            showFinalScore(jump.score());
        }
        finalScoreText.setOpacity(1);
        // v1 ProgressButton.active().
        restart.node().setOpacity(1);
        restart.gauge().setOpacity(0);
        restart.node().setDisable(false);
    }

    /** v1 {@code getsetHighscore} then the text of the end menu. */
    private void showFinalScore(int score) {
        highscores = highscores.record(score);
        context.storage().save(HIGHSCORES_KEY, highscores.format());
        int best = highscores.best();
        String colon = context.translations().text("colon");
        StringBuilder text = new StringBuilder();
        text.append(context.translations().text("score")).append(colon).append(' ').append(score).append('\n');
        text.append(context.translations().text("highscore")).append(colon).append(' ').append(best).append('\n');
        if (best <= score) {
            text.append(context.translations().text("highscore.new"));
        }
        finalScoreText.setText(text.toString());
    }
}
