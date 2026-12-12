package net.gazeplay.games.towerdefense;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Tower Defense (v1 {@code TowerDefense}, package {@code TowerDefense}): defend the castle from waves of enemies by
 * building towers on the tower spots (look at a spot, then at a tower), send the next wave, freeze the enemies with
 * the blizzard. Gameplay identical to v1, simulated frame by frame as in v1.
 */
@GazePlayGame(id = "towerdefense", legacyName = "TowerDefense", category = GameCategory.ACTION_REACTION,
    variants = TowerDefenseVariant.class)
public final class TowerDefenseGame implements Game<TowerDefenseVariant> {

    @Override
    public void start(GameContext context, TowerDefenseVariant variant) {
        new TowerDefenseBoard(context, variant).start();
    }
}
