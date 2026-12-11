package net.gazeplay.games.flowerofnumbers;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.NoVariant;

/**
 * The Flower of Numbers (v1 {@code FlowerOfNumbers}): make the number of the pistil on each petal with digits,
 * words, fingers, dice and money. Gameplay identical to v1 ({@code flowerOfNumbers.FlowerOfNumbersGame}). The v1
 * categories were selection, logic and maths; the menu shows the first one.
 */
@GazePlayGame(id = "flowerofnumbers", legacyName = "FlowerOfNumbers",
    category = {GameCategory.SELECTION, GameCategory.LOGIC_MATHS})
public final class FlowerOfNumbersGame implements Game<NoVariant> {

    @Override
    public void start(GameContext context, NoVariant variant) {
        new FlowerBoard(context).start();
    }
}
