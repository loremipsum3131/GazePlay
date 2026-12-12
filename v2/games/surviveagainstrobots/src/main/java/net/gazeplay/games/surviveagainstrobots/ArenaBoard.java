package net.gazeplay.games.surviveagainstrobots;

import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import net.gazeplay.games.surviveagainstrobots.logic.Arena;
import net.gazeplay.games.surviveagainstrobots.logic.Bonus;
import net.gazeplay.games.surviveagainstrobots.logic.Box;
import net.gazeplay.games.surviveagainstrobots.logic.Bullet;
import net.gazeplay.games.surviveagainstrobots.logic.Dir;
import net.gazeplay.games.surviveagainstrobots.logic.Flash;
import net.gazeplay.games.surviveagainstrobots.logic.Robot;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.GameContext;

import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Display of the arena (v1 {@code SurviveAgainstRobots}): the rules are in {@link Arena}; this class draws it and
 * feeds it the frames and the arrow keys or the gaze. One frame loop replaces the v1 timers and timelines (one per
 * robot, bullet, bonus and flash, most never stopped).
 */
final class ArenaBoard {

    static final String BACKGROUND_STYLE = "robots-background";
    static final String PLAYER_STYLE = "robots-player";
    static final String ROBOT_STYLE = "robots-robot";
    static final String BULLET_STYLE = "robots-bullet";
    static final String BONUS_STYLE = "robots-bonus";
    static final String FLASH_STYLE = "robots-flash";
    static final String SCORE_STYLE = "robots-score";
    static final String HUD_STYLE = "robots-hud";

    private static final String[] PLAYER_PICTURES = {"Red", "Green", "Orange", "Yellow"};

    private final GameContext context;
    private final boolean pointer;
    private final boolean automatic;
    private final Arena.Difficulty difficulty;
    private Arena arena;
    private final Rectangle player = new Rectangle();
    private final Label score = new Label();
    private final Map<Bonus.Kind, ImagePattern> bonusPictures = new EnumMap<>(Bonus.Kind.class);
    private ImagePattern shooterPicture;
    private ImagePattern robotPicture;
    private ImagePattern flashPicture;
    private final IdentityHashMap<Object, Node> shapes = new IdentityHashMap<>();
    private final IdentityHashMap<Bonus, Node[]> huds = new IdentityHashMap<>();
    private String shownScore;
    private int raises;
    private boolean ended;

    ArenaBoard(GameContext context, boolean pointer, boolean automatic, Arena.Difficulty difficulty) {
        this.context = context;
        this.pointer = pointer;
        this.automatic = automatic;
        this.difficulty = difficulty;
    }

    void start() {
        double width = context.widthProperty().get();
        double height = context.heightProperty().get();
        arena = new Arena(width, height, pointer, automatic, difficulty, context.random());
        for (Bonus.Kind kind : Bonus.Kind.values()) {
            String name = switch (kind) {
                case FIRERATE -> "fire";
                case SHIELD -> "shield";
                case SLOW -> "slow";
            };
            bonusPictures.put(kind, new ImagePattern(context.assets().image("images/bonus/" + name + ".png")));
        }
        shooterPicture = new ImagePattern(context.assets().image("images/robots/Red.png"));
        robotPicture = new ImagePattern(context.assets().image("images/robots/Orange.png"));
        flashPicture = new ImagePattern(context.assets().image("images/Flash.png"));

        // v1 order: the background, the walls, the player, the score; then robots, bullets, bonuses as they come.
        Rectangle background = new Rectangle(0, 0, width, height);
        background.setFill(new ImagePattern(context.assets().image("images/background/background.png")));
        background.getStyleClass().add(BACKGROUND_STYLE);
        add(background);
        for (Box wall : arena.walls()) {
            Rectangle shape = new Rectangle(wall.x(), wall.y(), wall.width(), wall.height());
            shape.setFill(Color.TRANSPARENT);
            add(shape);
        }
        player.setWidth(arena.player().width());
        player.setHeight(arena.player().height());
        player.setFill(new ImagePattern(context.assets().image(
            "images/player/" + PLAYER_PICTURES[arena.player().picture()] + ".png")));
        player.getStyleClass().add(PLAYER_STYLE);
        add(player);
        score.setLayoutX(50);
        score.setLayoutY(50);
        score.setFont(new Font("Arial", 50));
        score.setStyle("-fx-text-fill: gray ;");
        score.setOpacity(0.8);
        score.getStyleClass().add(SCORE_STYLE);
        add(score);
        draw();

        if (pointer) {
            // v1: GAZE_MOVED and MOUSE_MOVED filters on the scene; the tracker reached them through the root that
            // addStats registers (GAZE-COMPAT §2 bis). The game area receives both: parity.
            context.gaze().onGaze(context.root(), (type, x, y) -> {
                if (type == GazeEventType.MOVED) {
                    arena.pointAt(x, y);
                }
            });
        } else {
            for (KeyCode code : List.of(KeyCode.LEFT, KeyCode.RIGHT, KeyCode.UP, KeyCode.DOWN)) {
                Dir key = Dir.valueOf(code.name());
                context.keyboard().onKey(code, pressed -> {
                    if (pressed) {
                        arena.keyPressed(key);
                    } else {
                        arena.keyReleased(key);
                    }
                });
            }
        }
        context.scope().everyFrame(this::frame);
    }

    private void frame(long now) {
        if (ended) {
            return;
        }
        int goals = arena.frame(now);
        for (int i = 0; i < goals; i++) {
            context.stats().goalReached();
        }
        draw();
        if (arena.over()) {
            // v1 endOfGame: the area is cleared, then the round statistics.
            ended = true;
            context.root().getChildren().clear();
            context.endRound();
        }
    }

    private void draw() {
        player.setX(arena.player().x());
        player.setY(arena.player().y());
        if (!arena.player().onBoard()) {
            context.root().getChildren().remove(player);
        } else if (arena.raises() != raises) {
            raises = arena.raises();
            player.toFront();
        }
        // Gone things first, then the new ones are appended in their v1 order.
        shapes.entrySet().removeIf(entry -> {
            boolean gone = entry.getKey() instanceof Box box ? !box.onBoard()
                : ((Flash) entry.getKey()).over();
            if (gone) {
                context.root().getChildren().remove(entry.getValue());
            }
            return gone;
        });
        for (Robot robot : arena.robots()) {
            Rectangle shape = (Rectangle) shapes.computeIfAbsent(robot,
                key -> box(robot, robot.shooter() ? shooterPicture : robotPicture, ROBOT_STYLE));
            shape.setX(robot.x());
            shape.setY(robot.y());
        }
        for (Bullet bullet : arena.bullets()) {
            Rectangle shape = (Rectangle) shapes.computeIfAbsent(bullet, key -> box(bullet, Color.RED, BULLET_STYLE));
            shape.setX(bullet.x());
            shape.setY(bullet.y());
        }
        for (Bonus bonus : arena.bonuses()) {
            Rectangle shape = (Rectangle) shapes.computeIfAbsent(bonus,
                key -> box(bonus, bonusPictures.get(bonus.kind()), BONUS_STYLE));
            shape.setFill(bonus.shown() ? bonusPictures.get(bonus.kind()) : Color.TRANSPARENT);
        }
        for (Flash flash : arena.flashes()) {
            shapes.computeIfAbsent(flash, key -> {
                Rectangle shape = new Rectangle(flash.x(), flash.y(), flash.width(), flash.height());
                shape.setFill(flashPicture);
                shape.getStyleClass().add(FLASH_STYLE);
                add(shape);
                return shape;
            });
        }
        drawCountdowns();
        String text = arena.score();
        if (!text.equals(shownScore)) {
            shownScore = text;
            score.setText(context.translations().text("score") + " : " + text);
        }
    }

    /** v1 {@code showBonusTimer}: the icon of a bonus in effect at the top right, and its countdown under it. */
    private void drawCountdowns() {
        huds.entrySet().removeIf(entry -> {
            if (!entry.getKey().hud() || entry.getKey().stopped()) {
                context.root().getChildren().removeAll(entry.getValue());
                return true;
            }
            return false;
        });
        double width = context.widthProperty().get();
        for (Bonus bonus : arena.activeBonuses()) {
            if (!bonus.hud()) {
                continue;
            }
            Node[] nodes = huds.computeIfAbsent(bonus, key -> {
                double x = width - switch (bonus.kind()) {
                    case SLOW -> 400;
                    case SHIELD -> 300;
                    case FIRERATE -> 200;
                };
                Rectangle icon = new Rectangle(x, 20, 100, 100);
                icon.setFill(bonusPictures.get(bonus.kind()));
                icon.setOpacity(0.8);
                icon.getStyleClass().add(HUD_STYLE);
                Label countdown = new Label();
                countdown.setFont(new Font("Arial", 30));
                countdown.setStyle("-fx-text-fill: black ;");
                countdown.setLayoutX(x + 50);
                countdown.setLayoutY(120);
                countdown.getStyleClass().add(HUD_STYLE);
                add(icon);
                add(countdown);
                return new Node[] {icon, countdown};
            });
            ((Label) nodes[1]).setText(bonus.hudText());
        }
    }

    private Rectangle box(Box box, javafx.scene.paint.Paint fill, String style) {
        Rectangle shape = new Rectangle(box.x(), box.y(), box.width(), box.height());
        shape.setFill(fill);
        shape.getStyleClass().add(style);
        add(shape);
        return shape;
    }

    private void add(Node node) {
        context.root().getChildren().add(node);
    }
}
