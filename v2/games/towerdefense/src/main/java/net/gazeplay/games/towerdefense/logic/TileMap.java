package net.gazeplay.games.towerdefense.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A map of tiles (v1 {@code maps.Map}, {@code MapOne}, {@code MapTwo}): grass, road, tower spots, the start of the
 * enemies and the castle.
 */
public final class TileMap {

    /** v1 {@code GRASS}. */
    public static final int GRASS = 0;
    /** v1 {@code ROAD}. */
    public static final int ROAD = 1;
    /** v1 {@code TURRET}: a spot where a tower can be built. */
    public static final int TURRET = 2;
    /** v1 {@code START}: where the enemies come from. */
    public static final int START = 8;
    /** v1 {@code END}: the castle. */
    public static final int END = 9;

    /** A tile: column and row. */
    public record Tile(int column, int row) {
    }

    private static final int[][] MAP_ONE = {
        {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 8, 0, 0},
        {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0},
        {0, 0, 0, 0, 1, 1, 1, 1, 1, 1, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0},
        {0, 0, 0, 0, 1, 2, 0, 2, 0, 1, 0, 0, 0, 2, 0, 0, 0, 1, 2, 0},
        {0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 1, 1, 1, 0, 0, 1, 1, 1},
        {0, 0, 0, 2, 1, 0, 0, 0, 0, 1, 0, 0, 1, 0, 1, 0, 0, 0, 0, 1},
        {9, 1, 1, 1, 1, 0, 0, 0, 0, 1, 0, 0, 1, 0, 1, 0, 2, 1, 1, 1},
        {0, 0, 2, 0, 0, 0, 0, 0, 0, 1, 0, 2, 1, 0, 1, 0, 0, 1, 0, 0},
        {0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 0, 1, 1, 1, 1, 0, 0},
        {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 2, 0, 0, 0, 0, 0},
        {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
    };

    private static final int[][] MAP_TWO = {
        {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 8, 0, 0},
        {0, 0, 9, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0},
        {0, 0, 1, 0, 0, 2, 0, 0, 0, 0, 2, 0, 0, 0, 0, 0, 0, 1, 0, 0},
        {0, 0, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 0, 0, 1, 0, 0},
        {0, 0, 0, 2, 0, 0, 0, 2, 0, 0, 0, 0, 0, 2, 1, 0, 2, 1, 0, 0},
        {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 1, 2, 0},
        {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 1, 0, 0},
        {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 2, 1, 0, 0},
        {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 2, 0},
        {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
        {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
    };

    private final int[][] tiles;
    private final List<Tile> turrets = new ArrayList<>();
    private Tile start;

    private TileMap(int[][] tiles) {
        this.tiles = tiles;
        for (int row = 0; row < rows(); row++) {
            for (int column = 0; column < columns(); column++) {
                if (tiles[row][column] == START) {
                    start = new Tile(column, row);
                } else if (tiles[row][column] == TURRET) {
                    turrets.add(new Tile(column, row));
                }
            }
        }
    }

    /** v1 {@code MapOne} (variant "Map 1"). */
    public static TileMap one() {
        return new TileMap(MAP_ONE);
    }

    /** v1 {@code MapTwo} (variant "Map 2"). */
    public static TileMap two() {
        return new TileMap(MAP_TWO);
    }

    /** A map from rows of tile codes (tests). */
    public static TileMap of(int[][] tiles) {
        int[][] copy = new int[tiles.length][];
        for (int row = 0; row < tiles.length; row++) {
            copy[row] = tiles[row].clone();
        }
        return new TileMap(copy);
    }

    /** v1 {@code getNbRows}. */
    public int rows() {
        return tiles.length;
    }

    /** v1 {@code getNbCols}. */
    public int columns() {
        return tiles[0].length;
    }

    /** v1 {@code getTile}: {@link #GRASS} outside the map. */
    public int tile(int column, int row) {
        if (row < 0 || row >= rows() || column < 0 || column >= columns()) {
            return GRASS;
        }
        return tiles[row][column];
    }

    /** Where the enemies appear. */
    public Tile start() {
        return start;
    }

    /** The tower spots, row by row. */
    public List<Tile> turrets() {
        return Collections.unmodifiableList(turrets);
    }
}
