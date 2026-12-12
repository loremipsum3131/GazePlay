package net.gazeplay.games.space;

import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.TranslateTransition;
import javafx.scene.Group;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;
import net.gazeplay.games.space.logic.Enemy;
import net.gazeplay.games.space.logic.Highscores;
import net.gazeplay.games.space.logic.Shot;
import net.gazeplay.games.space.logic.SpaceBattle;
import net.gazeplay.gaze.GazeEventType;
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
 * Space game (v1 {@code SpaceGame}): the spaceship follows the point looked at and fires on its own; destroying the
 * aliens and their bosses scores; a shot of theirs on the spaceship ends the game, with the score, the best score of
 * the profile and a restart button. The rules are in {@link SpaceBattle}; this class draws them and keeps the three
 * best scores ({@link Highscores}) in the profile, reading those of v1 the first time.
 */
@GazePlayGame(id = "space", legacyName = "SpaceGame", category = GameCategory.ACTION_REACTION,
    variants = SpaceVariant.class)
public final class SpaceGame implements Game<SpaceVariant> {

    static final String OVERLAY_STYLE = "space-overlay";
    static final String SHIP_STYLE = "space-ship";
    static final String ALIEN_STYLE = "space-alien";
    static final String SHOT_STYLE = "space-shot";
    static final String ENEMY_SHOT_STYLE = "space-enemy-shot";
    static final String SCORE_STYLE = "space-score";
    static final String FINAL_SCORE_STYLE = "space-final-score";
    static final String RESTART_STYLE = "space-restart";

    /** Storage key of the three best scores, in the v1 format. */
    static final String HIGHSCORES_KEY = "highscores";
    /** Where v1 kept them: {@code statistics/<user>/space-game/highscore.dat}. */
    static final String V1_FOLDER = "space-game";
    static final String V1_FILE = "highscore.dat";

    private static final List<String> ALIENS = List.of("alien/Blue.png", "alien/Green.png", "alien/Orange.png",
        "alien/Red.png", "alien/Yellow.png");
    private static final Duration BACKGROUND_SCROLL = Duration.millis(10_000);

    private GameContext context;
    private SpaceBattle battle;
    private double width;
    private double height;
    private final Group backgroundLayer = new Group();
    private final Group middleLayer = new Group();
    private final Group foregroundLayer = new Group();
    private final Rectangle spaceship = new Rectangle();
    private final Rectangle overlay = new Rectangle();
    private final Rectangle shade = new Rectangle();
    private final Text scoreText = new Text();
    private final Text finalScoreText = new Text();
    private final Rectangle[] backgrounds = {new Rectangle(), new Rectangle()};
    private final Map<Enemy, Rectangle> enemies = new HashMap<>();
    private final Map<Shot, Rectangle> shots = new HashMap<>();
    private ParallelTransition scroll;
    private ProgressButton restart;
    /** Gaze registration of the overlay, renewed at each game. */
    private GazeRegistration overlayGaze;
    private int shownScore;
    private boolean lost;
    private Highscores highscores;
    private Integer pendingScore;

    @Override
    public void start(GameContext gameContext, SpaceVariant variant) {
        this.context = gameContext;
        width = context.widthProperty().get();
        height = context.heightProperty().get();
        battle = new SpaceBattle(width, height, variant.shotMillis(), context.settings().animationSpeedRatio(),
            context.random());
        context.root().getChildren().addAll(backgroundLayer, middleLayer, foregroundLayer);

        scoreText.setX(0);
        scoreText.setY(50);
        scoreText.setFill(Color.WHITE);
        scoreText.setTextAlignment(TextAlignment.CENTER);
        scoreText.setFont(new Font(50));
        scoreText.setWrappingWidth(width);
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

        // v1: two copies of the starry sky scroll down in 10 s, one above the other.
        Image sky = context.assets().image("background/space_img.jpg");
        for (Rectangle background : backgrounds) {
            background.widthProperty().bind(context.widthProperty());
            background.heightProperty().bind(context.heightProperty());
            background.setFill(new ImagePattern(sky));
        }
        TranslateTransition first = new TranslateTransition(BACKGROUND_SCROLL, backgrounds[0]);
        first.setFromY(0);
        first.setToY(height);
        first.setInterpolator(Interpolator.LINEAR);
        TranslateTransition second = new TranslateTransition(BACKGROUND_SCROLL, backgrounds[1]);
        second.setFromY(-height);
        second.setToY(0);
        second.setInterpolator(Interpolator.LINEAR);
        scroll = context.scope().animate(new ParallelTransition(first, second));
        scroll.setCycleCount(Animation.INDEFINITE);

        spaceship.getStyleClass().add(SHIP_STYLE);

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
        shade.setOpacity(0);
        restart.node().setOpacity(0);
        restart.node().setDisable(true);
        finalScoreText.setOpacity(0);
        overlay.setDisable(false);

        backgroundLayer.getChildren().setAll(backgrounds);
        middleLayer.getChildren().clear();
        enemies.clear();
        shots.clear();
        scroll.playFromStart();

        // v1: the spaceship is drawn before the aliens.
        SpaceBattle.Ship ship = context.random().nextInt(2) == 0 ? SpaceBattle.Ship.SPACESHIP
            : SpaceBattle.Ship.SPACESHIP3;
        spaceship.setFill(new ImagePattern(context.assets().image(ship == SpaceBattle.Ship.SPACESHIP3
            ? "spaceship/spaceship3.gif" : "spaceship/spaceship.gif")));
        spaceship.setWidth(width / 8);
        spaceship.setHeight(height / 7);
        middleLayer.getChildren().add(spaceship);
        battle.start(ship, System.nanoTime() / 1_000_000);
        lost = false;
        shownScore = 0;
        scoreText.setText("0");
        draw(System.nanoTime() / 1_000_000);
        followGaze();
    }

    /**
     * v1: GAZE_MOVED and MOUSE_MOVED on the overlay steer the spaceship. The overlay, disabled during the end menu, is
     * enabled again for a new game; its registration is renewed too: the gaze never leaves a full-screen area, and a
     * registration disabled under it would wait for an exit and stay silent.
     */
    private void followGaze() {
        if (overlayGaze != null) {
            overlayGaze.close();
        }
        overlayGaze = context.gaze().onGaze(overlay, (type, x, y) -> {
            if (type == GazeEventType.MOVED) {
                battle.lookAt(x);
            }
        });
    }

    private void frame(long nanos) {
        long now = nanos / 1_000_000;
        battle.frame(now);
        int score = battle.score();
        if (score != shownScore) {
            // v1 SpaceGameStats: the goals reached are the score.
            for (int i = shownScore; i < score; i++) {
                context.stats().goalReached();
            }
            shownScore = score;
            scoreText.setText(String.valueOf(score));
        }
        draw(now);
        if (battle.isLost() && !lost) {
            lost = true;
            death();
        }
    }

    private void draw(long now) {
        spaceship.setX(battle.shipX());
        spaceship.setY(battle.shipY());
        if (!battle.shipShown()) {
            middleLayer.getChildren().remove(spaceship);
        }
        List<Enemy> shown = battle.shownEnemies();
        enemies.keySet().removeIf(enemy -> {
            if (!shown.contains(enemy)) {
                backgroundLayer.getChildren().remove(enemies.get(enemy));
                return true;
            }
            return false;
        });
        for (Enemy enemy : shown) {
            Rectangle shape = enemies.computeIfAbsent(enemy, this::enemyShape);
            shape.setX(enemy.x(now));
            shape.setTranslateY(enemy.translateY(now));
            if (enemy.isBoss()) {
                shape.setOpacity(enemy.opacity(now));
            }
        }
        List<Shot> flying = battle.flyingShots();
        shots.keySet().removeIf(shot -> {
            if (!flying.contains(shot) || shot.look() == Shot.Look.REMOVED) {
                Rectangle shape = shots.get(shot);
                backgroundLayer.getChildren().remove(shape);
                middleLayer.getChildren().remove(shape);
                return true;
            }
            return false;
        });
        for (Shot shot : flying) {
            if (shot.look() != Shot.Look.REMOVED) {
                Rectangle shape = shots.computeIfAbsent(shot, this::shotShape);
                shape.setTranslateY(shot.translateY(now));
                shape.setOpacity(shot.opacity(now));
            }
        }
    }

    private Rectangle enemyShape(Enemy enemy) {
        Rectangle shape = new Rectangle(enemy.x(0), enemy.baseY(), enemy.width(), enemy.height());
        shape.setFill(new ImagePattern(context.assets().image(enemy.isBoss() ? "enemy/boss.gif"
            : ALIENS.get(enemy.picture()))));
        if (!enemy.isBoss()) {
            shape.getStyleClass().add(ALIEN_STYLE);
        }
        backgroundLayer.getChildren().add(shape);
        return shape;
    }

    private Rectangle shotShape(Shot shot) {
        Rectangle shape = new Rectangle(shot.x(), shot.y(), shot.width(), shot.height());
        shape.setFill(new ImagePattern(context.assets().image(shot.isFromSpaceship() ? "bullet/laserBlue01.png"
            : "bullet/laserRed01.png")));
        shape.getStyleClass().add(shot.isFromSpaceship() ? SHOT_STYLE : ENEMY_SHOT_STYLE);
        // v1: the spaceship's shots above the aliens, theirs among them.
        (shot.isFromSpaceship() ? middleLayer : backgroundLayer).getChildren().add(shape);
        return shape;
    }

    /** v1 {@code death}: the end menu with the score, the best score and the restart button. */
    private void death() {
        overlay.setDisable(true);
        shade.setOpacity(1);
        finalScoreText.setText("");
        if (highscores == null) {
            pendingScore = battle.score();
        } else {
            showFinalScore(battle.score());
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
