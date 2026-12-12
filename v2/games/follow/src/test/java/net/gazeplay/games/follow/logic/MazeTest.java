package net.gazeplay.games.follow.logic;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class MazeTest {

    private static final double WIDTH = 1280;
    private static final double HEIGHT = 720;

    @ParameterizedTest
    @EnumSource(Level.class)
    void thePlayerStartsInTheMiddleSurroundedByAWall(Level level) {
        Maze maze = Maze.build(level, WIDTH, HEIGHT);

        assertThat(maze.playerX()).isEqualTo(640);
        assertThat(maze.playerY()).isEqualTo(360);
        assertThat(maze.playerSize()).isEqualTo(WIDTH / 50);
        assertThat(maze.cellWidth()).isEqualTo(40);
        assertThat(maze.cellHeight()).isEqualTo(40);
        // v1 contour: 2 rows of 32 cells and 2 columns of 16.
        assertThat(maze.walls().stream().filter(wall -> wall.box().y() == 0)).hasSize(Maze.COLUMNS);
        assertThat(maze.walls().stream().filter(wall -> wall.box().x() == 0)).hasSize(Maze.ROWS);
        assertThat(maze.pointerX()).isZero();
        assertThat(maze.pointerY()).isZero();
    }

    @Test
    void theLevelsHaveTheV1Items() {
        assertThat(tiles(Maze.build(Level.KEY_EASY, WIDTH, HEIGHT))).containsExactly(Tile.RUBY, Tile.KEY);
        assertThat(tiles(Maze.build(Level.KEY, WIDTH, HEIGHT)))
            .containsExactly(Tile.RED_KEY, Tile.GREEN_KEY, Tile.RUBY, Tile.NOTHING);
        Maze coins = Maze.build(Level.COIN, WIDTH, HEIGHT);
        assertThat(coins.coinsToReach()).isEqualTo(coins.items().size()).isEqualTo(312);
        assertThat(tiles(coins)).containsOnly(Tile.COIN);
    }

    @Test
    void thePlayerWalksFourPixelsPerFrameTowardsThePointer() {
        Maze maze = Maze.build(Level.KEY_EASY, WIDTH, HEIGHT);
        maze.pointAt(640 + 30, 360 + 40);

        maze.step();

        assertThat(maze.playerX()).isCloseTo(640 + 4 * 0.6, within(1e-9));
        assertThat(maze.playerY()).isCloseTo(360 + 4 * 0.8, within(1e-9));
        maze.pointAt(maze.playerX() + 1, maze.playerY());
        maze.step();
        assertThat(maze.playerX()).isCloseTo(640 + 4 * 0.6 + 1, within(1e-9));
    }

    @Test
    void aWallStopsThePlayer() {
        Maze maze = Maze.build(Level.KEY_EASY, WIDTH, HEIGHT);
        maze.pointAt(0, 200);

        for (int i = 0; i < 400; i++) {
            maze.step();
        }

        // Stopped by the contour (one cell of 40 pixels), never inside it.
        double half = maze.playerSize() / 2;
        assertThat(maze.playerX()).isGreaterThan(40).isLessThan(40 + 2 * half);
        assertThat(maze.walls()).noneMatch(wall -> Maze.isIn(wall.box(), maze.playerX(), maze.playerY(),
            maze.playerSize()));
    }

    @Test
    void theKeyOpensTheJailOfTheRubyWhichWins() {
        Maze maze = Maze.build(Level.KEY_EASY, WIDTH, HEIGHT);
        Item key = item(maze, Tile.KEY);
        Piece bars = key.doors().getFirst();
        assertThat(maze.walls()).contains(bars);

        List<Item> picked = walkTo(maze, key);

        assertThat(picked).containsExactly(key);
        assertThat(maze.items()).doesNotContain(key);
        Maze.Activation activation = maze.activate(key);
        assertThat(activation.goal()).isTrue();
        assertThat(activation.win()).isFalse();
        assertThat(activation.opened()).containsExactly(bars);
        assertThat(maze.walls()).doesNotContain(bars);

        Maze.Activation ruby = maze.activate(item(maze, Tile.RUBY));
        assertThat(ruby.goal()).isTrue();
        assertThat(ruby.win()).isTrue();
    }

    @Test
    void theRubyCannotBeReachedThroughTheJail() {
        Maze maze = Maze.build(Level.KEY_EASY, WIDTH, HEIGHT);
        Item ruby = item(maze, Tile.RUBY);

        assertThat(walkTo(maze, ruby)).isEmpty();
        assertThat(maze.items()).contains(ruby);
    }

    @Test
    void theTrapClosesAJailBehindThePlayer() {
        Maze maze = Maze.build(Level.KEY, WIDTH, HEIGHT);
        Item trap = item(maze, Tile.NOTHING);
        int walls = maze.walls().size();

        Maze.Activation activation = maze.activate(trap);

        assertThat(activation.goal()).isFalse();
        assertThat(activation.closed()).isSameAs(trap.trap());
        assertThat(activation.closed().tile()).isEqualTo(Tile.JAIL_BAR);
        assertThat(maze.walls()).hasSize(walls + 1).contains(trap.trap());
    }

    @Test
    void theGreenKeyOpensTwoDoors() {
        Maze maze = Maze.build(Level.KEY, WIDTH, HEIGHT);

        Maze.Activation activation = maze.activate(item(maze, Tile.GREEN_KEY));

        assertThat(activation.opened()).hasSize(2).allMatch(door -> door.tile() == Tile.GREEN_DOOR);
        assertThat(maze.walls()).noneMatch(wall -> wall.tile() == Tile.GREEN_DOOR);
        assertThat(maze.walls()).anyMatch(wall -> wall.tile() == Tile.RED_DOOR);
    }

    @Test
    void theLastCoinWins() {
        Maze maze = Maze.build(Level.COIN, WIDTH, HEIGHT);
        List<Item> coins = new ArrayList<>(maze.items());

        for (Item coin : coins.subList(0, coins.size() - 1)) {
            Maze.Activation activation = maze.activate(coin);
            assertThat(activation.goal()).isTrue();
            assertThat(activation.win()).isFalse();
        }
        assertThat(maze.activate(coins.getLast()).win()).isTrue();
    }

    @Test
    void walkingIntoTheCoinsPicksThemUp() {
        Maze maze = Maze.build(Level.COIN, WIDTH, HEIGHT);
        // Straight down: the coins of the cells (15, 10) and (16, 10), then a wall.
        maze.pointAt(650, 600);
        List<Item> picked = new ArrayList<>();

        for (int i = 0; i < 100; i++) {
            picked.addAll(maze.step());
        }

        assertThat(picked).extracting(item -> item.piece().box()).containsExactlyInAnyOrder(new Box(600, 400, 40, 40),
            new Box(640, 400, 40, 40));
        assertThat(maze.playerY()).isEqualTo(440 - 1.001 * maze.playerSize() / 2);
    }

    @Test
    void aStoppedPlayerNoLongerMoves() {
        Maze maze = Maze.build(Level.KEY_EASY, WIDTH, HEIGHT);
        maze.pointAt(0, 0);
        maze.stop();

        assertThat(maze.step()).isEmpty();
        assertThat(maze.playerX()).isEqualTo(640);
    }

    private static List<Item> walkTo(Maze maze, Item item) {
        maze.pointAt(item.piece().box().x() + item.piece().box().width() / 2,
            item.piece().box().y() + item.piece().box().height() / 2);
        List<Item> picked = new ArrayList<>();
        for (int i = 0; i < 1000 && picked.isEmpty(); i++) {
            picked.addAll(maze.step());
        }
        return picked;
    }

    private static Item item(Maze maze, Tile tile) {
        return maze.items().stream().filter(each -> each.piece().tile() == tile).findFirst().orElseThrow();
    }

    private static List<Tile> tiles(Maze maze) {
        return maze.items().stream().map(item -> item.piece().tile()).toList();
    }
}
