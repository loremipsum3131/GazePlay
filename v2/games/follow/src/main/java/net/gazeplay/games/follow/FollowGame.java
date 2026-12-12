package net.gazeplay.games.follow;

import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import net.gazeplay.games.follow.logic.Item;
import net.gazeplay.games.follow.logic.Maze;
import net.gazeplay.games.follow.logic.Piece;
import net.gazeplay.games.follow.logic.Tile;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

import java.time.Duration;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Follow the path (v1 {@code Follow}): Biboule walks towards the point looked at (or the mouse) through a maze,
 * picks up keys that open doors, coins, and the ruby that ends the round. The rules are in {@link Maze}; this
 * class draws the maze and feeds it the gaze and the frames. Gameplay identical to v1.
 */
@GazePlayGame(id = "follow", legacyName = "Follow", category = GameCategory.LOGIC_MATHS, variants = FollowVariant.class)
public final class FollowGame implements Game<FollowVariant> {

    static final String SLAB_STYLE = "follow-slab";
    static final String PLAYER_STYLE = "follow-player";
    static final String POINTER_STYLE = "follow-pointer";

    /** v1 {@code startafterdelay}: the player starts walking 1 s after the launch. */
    private static final Duration START_DELAY = Duration.ofSeconds(1);
    /** v1 {@code EventItem.active}: the effect of an item comes 10 ms after it is picked. */
    private static final Duration ITEM_DELAY = Duration.ofMillis(10);
    /** v1 {@code playWinTransition(500, ...)}. */
    private static final Duration WIN_DELAY = Duration.ofMillis(500);

    private GameContext context;
    private Maze maze;
    private final Map<Tile, ImagePattern> pictures = new EnumMap<>(Tile.class);
    private final IdentityHashMap<Piece, Rectangle> shapes = new IdentityHashMap<>();
    private Rectangle player;
    private Rectangle pointer;

    @Override
    public void start(GameContext gameContext, FollowVariant variant) {
        this.context = gameContext;
        double width = context.widthProperty().get();
        double height = context.heightProperty().get();
        maze = Maze.build(variant.level(), width, height);

        // v1 drawing order: the floor, the player, the walls and items, then the pointer.
        ImagePattern slab = new ImagePattern(context.assets().image("images/slab1.png"));
        for (int i = 0; i < Maze.COLUMNS; i++) {
            for (int j = 0; j < Maze.ROWS; j++) {
                Rectangle cell = new Rectangle(i * maze.cellWidth(), j * maze.cellHeight(), maze.cellWidth(),
                    maze.cellHeight());
                cell.setFill(slab);
                cell.getStyleClass().add(SLAB_STYLE);
                context.root().getChildren().add(cell);
            }
        }
        double size = maze.playerSize();
        player = new Rectangle(maze.playerX() - size / 2, maze.playerY() - size / 2, size, size);
        player.setFill(new ImagePattern(context.assets().image("images/Biboule.png")));
        player.getStyleClass().add(PLAYER_STYLE);
        context.root().getChildren().add(player);
        for (Piece piece : maze.pieces()) {
            add(piece);
        }
        pointer = new Rectangle(0, 0, width / 200, width / 200);
        pointer.setFill(picture(Tile.RUBY));
        pointer.getStyleClass().add(POINTER_STYLE);
        context.root().getChildren().add(pointer);

        // v1: GAZE_MOVED and MOUSE_MOVED filters on the scene root; the tracker reached them through the root that
        // addStats registers (GAZE-COMPAT §2 bis). The game area receives both, in its own coordinates: parity.
        context.gaze().onGaze(context.root(), (type, x, y) -> {
            if (type == GazeEventType.MOVED) {
                maze.pointAt(x, y);
            }
        });
        context.scope().after(START_DELAY, () -> context.scope().everyFrame(now -> frame()));
    }

    /** v1 {@code followthegaze}, once per frame (v1: a 5 ms pause started again at each frame). */
    private void frame() {
        pointer.setX(maze.pointerX());
        pointer.setY(maze.pointerY());
        List<Item> picked = maze.step();
        double size = maze.playerSize();
        player.setX(maze.playerX() - size / 2);
        player.setY(maze.playerY() - size / 2);
        for (Item item : picked) {
            context.root().getChildren().remove(shapes.remove(item.piece()));
            context.scope().after(ITEM_DELAY, () -> apply(maze.activate(item)));
        }
    }

    private void apply(Maze.Activation activation) {
        for (Piece door : activation.opened()) {
            context.root().getChildren().remove(shapes.remove(door));
        }
        if (activation.closed() != null) {
            add(activation.closed());
        }
        if (activation.goal()) {
            context.stats().goalReached();
        }
        if (activation.win()) {
            // v1: the player walks on during the transition, then stops.
            context.celebrate(WIN_DELAY, () -> {
                maze.stop();
                context.endRound();
            });
        }
    }

    private void add(Piece piece) {
        Rectangle shape = new Rectangle(piece.box().x(), piece.box().y(), piece.box().width(), piece.box().height());
        shape.setFill(picture(piece.tile()));
        shape.getStyleClass().add("follow-" + piece.tile().name().toLowerCase(java.util.Locale.ROOT).replace('_', '-'));
        shapes.put(piece, shape);
        context.root().getChildren().add(shape);
    }

    private ImagePattern picture(Tile tile) {
        return pictures.computeIfAbsent(tile,
            each -> new ImagePattern(context.assets().image("images/" + each.picture())));
    }
}
