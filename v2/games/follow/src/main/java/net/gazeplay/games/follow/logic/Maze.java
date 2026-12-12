package net.gazeplay.games.follow.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Rules of "Follow the path" (v1 {@code Follow}): the player (Biboule) walks towards the point looked at, at
 * {@link #SPEED} pixels per frame, slides along the walls and picks up the items it walks over. Without JavaFX.
 */
public final class Maze {

    /** Cells of the area across (v1 {@code x}). */
    public static final int COLUMNS = 32;
    /** Cells of the area down (v1 {@code y}). */
    public static final int ROWS = 18;
    /** Pixels walked per frame (v1 {@code speed}). */
    public static final double SPEED = 4;

    private final double cellWidth;
    private final double cellHeight;
    private final double size;
    private final List<Piece> pieces = new ArrayList<>();
    private final List<Piece> walls = new ArrayList<>();
    private final List<Item> items = new ArrayList<>();
    private double playerX;
    private double playerY;
    private double pointerX;
    private double pointerY;
    private boolean canMove = true;
    private int coins;
    private int coinsToReach;

    /** Result of {@link #activate(Item)}. */
    public record Activation(boolean goal, boolean win, List<Piece> opened, Piece closed) {
    }

    Maze(double width, double height) {
        cellWidth = width / COLUMNS;
        cellHeight = height / ROWS;
        playerY = height / 2;
        playerX = width / 2;
        size = width / 50;
        contour(height, width);
    }

    /** The maze of {@code level} for an area of {@code width} x {@code height}, the player in the middle. */
    public static Maze build(Level level, double width, double height) {
        Maze maze = new Maze(width, height);
        level.build(maze);
        return maze;
    }

    /** v1 {@code contour}: a wall all around the area. */
    private void contour(double height, double width) {
        for (int i = 0; i < COLUMNS; i++) {
            wall(new Box(i * cellWidth, 0, cellWidth, cellHeight), Tile.WALL);
            wall(new Box(i * cellWidth, height - cellHeight, cellWidth, cellHeight), Tile.WALL);
        }
        for (int i = 1; i < ROWS - 1; i++) {
            wall(new Box(0, i * cellHeight, cellWidth, cellHeight), Tile.WALL);
            wall(new Box(width - cellWidth, i * cellHeight, cellWidth, cellHeight), Tile.WALL);
        }
    }

    /** v1 {@code build}: 1 is a wall, 2 a coin, inside the contour; read column by column. */
    void map(int[][] map) {
        for (int i = 0; i < COLUMNS - 2; i++) {
            for (int j = 0; j < ROWS - 2; j++) {
                if (map[j][i] == 1) {
                    wall(cells(i + 1, j + 1, 1, 1), Tile.WALL);
                } else if (map[j][i] == 2) {
                    coinsToReach++;
                    item(Item.of(new Piece(cells(i + 1, j + 1, 1, 1), Tile.COIN), Item.Effect.COIN));
                }
            }
        }
    }

    /** A box in cells. */
    Box cells(double column, double row, double columns, double rows) {
        return new Box(column * cellWidth, row * cellHeight, columns * cellWidth, rows * cellHeight);
    }

    Piece wall(Box box, Tile tile) {
        Piece piece = new Piece(box, tile);
        walls.add(piece);
        pieces.add(piece);
        return piece;
    }

    void item(Item item) {
        items.add(item);
        pieces.add(item.piece());
    }

    /** Walls and items in the v1 drawing order (later ones above). */
    public List<Piece> pieces() {
        return Collections.unmodifiableList(pieces);
    }

    /** Walls (doors and trap included) still standing. */
    public List<Piece> walls() {
        return Collections.unmodifiableList(walls);
    }

    /** Items not picked yet. */
    public List<Item> items() {
        return Collections.unmodifiableList(items);
    }

    /** The last point looked at, in the area (v1 {@code rx}, {@code ry}; the top-left corner at first). */
    public void pointAt(double x, double y) {
        pointerX = x;
        pointerY = y;
    }

    public double pointerX() {
        return pointerX;
    }

    public double pointerY() {
        return pointerY;
    }

    /** Centre of the player. */
    public double playerX() {
        return playerX;
    }

    public double playerY() {
        return playerY;
    }

    /** Side of the player (v1 {@code sizeP}). */
    public double playerSize() {
        return size;
    }

    /** Side of a cell. */
    public double cellWidth() {
        return cellWidth;
    }

    public double cellHeight() {
        return cellHeight;
    }

    /** The player stops for good (v1 {@code canmove = false} once the win transition is over). */
    public void stop() {
        canMove = false;
    }

    /**
     * One frame (v1 {@code followthegaze}): the player walks towards the pointer, stopped by the walls, then
     * picks up the items it is on. Returns them, in order; they are no longer in {@link #items()}.
     */
    public List<Item> step() {
        if (!canMove) {
            return List.of();
        }
        double x = pointerX - playerX;
        double y = pointerY - playerY;
        double dist = Math.sqrt(x * x + y * y);
        double tx;
        double ty;
        if (dist > SPEED) {
            tx = playerX + SPEED * x / dist;
            ty = playerY + SPEED * y / dist;
        } else {
            tx = pointerX;
            ty = pointerY;
        }

        boolean test = true;
        for (Piece piece : walls) {
            Box wall = piece.box();
            if (isIn(wall, tx, playerY, size)) {
                if (x > 0) {
                    tx = wall.x() - 1.001 * size / 2;
                } else {
                    tx = wall.x() + wall.width() + 1.001 * size / 2;
                }
                test = false;
            }
            if (isIn(wall, playerX, ty, size)) {
                if (y > 0) {
                    ty = wall.y() - 1.001 * size / 2;
                } else {
                    ty = wall.y() + wall.height() + 1.001 * size / 2;
                }
                test = false;
            }
        }
        if (test) {
            for (Piece piece : walls) {
                Box wall = piece.box();
                if (isIn(wall, tx, ty, size)) {
                    if (Math.abs(x) > Math.abs(y)) {
                        if (x > 0) {
                            tx = wall.x() - 1.001 * size / 2;
                        } else {
                            tx = wall.x() + wall.width() + 1.001 * size / 2;
                        }
                    } else {
                        if (y > 0) {
                            ty = wall.y() - 1.001 * size / 2;
                        } else {
                            ty = wall.y() + wall.height() + 1.001 * size / 2;
                        }
                    }
                }
            }
        }
        boolean in = false;
        for (Piece piece : walls) {
            in = in || isIn(piece.box(), tx, ty, size);
        }
        if (!in) {
            playerX = tx;
            playerY = ty;
        }
        return pickUp();
    }

    /** v1 {@code checkEI}. */
    private List<Item> pickUp() {
        List<Item> picked = new ArrayList<>();
        for (Item item : items) {
            if (isIn(item.piece().box(), playerX, playerY, size)) {
                picked.add(item);
            }
        }
        items.removeAll(picked);
        return picked;
    }

    /**
     * The effect of a picked item (v1: 10 ms after it is picked): opens doors, closes the trap, counts the coins.
     */
    public Activation activate(Item item) {
        return switch (item.effect()) {
            case COIN -> {
                coins++;
                yield new Activation(true, coins >= coinsToReach, List.of(), null);
            }
            case OPEN_DOORS -> {
                for (Piece door : item.doors()) {
                    walls.remove(door); // doors never share their place with another wall
                }
                yield new Activation(true, false, item.doors(), null);
            }
            case WIN -> new Activation(true, true, List.of(), null);
            case CLOSE_TRAP -> {
                walls.add(item.trap());
                yield new Activation(false, false, List.of(), item.trap());
            }
        };
    }

    /** v1 {@code isInWall}: whether a square of side {@code size} centred on (x, y) overlaps {@code box}. */
    static boolean isIn(Box box, double x, double y, double size) {
        double wx = box.x() + size / 2;
        double wy = box.y() + size / 2;
        return x + size > wx && y + size > wy && x < wx + box.width() && y < wy + box.height();
    }

    /** Coins of the level (v1 {@code scoretoreach}). */
    public int coinsToReach() {
        return coinsToReach;
    }
}
