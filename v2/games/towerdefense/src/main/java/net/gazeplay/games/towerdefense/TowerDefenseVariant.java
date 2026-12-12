package net.gazeplay.games.towerdefense;

import net.gazeplay.games.towerdefense.logic.TileMap;

/** v1 {@code TowerDefenseVariant}, same names and order. Labels: {@code variant.<NAME>} (v1 Map1, Map2). */
public enum TowerDefenseVariant {
    MAP_ONE,
    MAP_TWO;

    /** A new copy of the map. */
    public TileMap map() {
        return switch (this) {
            case MAP_ONE -> TileMap.one();
            case MAP_TWO -> TileMap.two();
        };
    }
}
