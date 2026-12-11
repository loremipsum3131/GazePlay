package net.gazeplay.games.memory;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Memory with numbers (v1 {@code MemoryNumbers}): {@link MemoryGame} with pictures of the digits 0 to 9.
 */
@GazePlayGame(id = "memory-numbers", legacyName = "MemoryNumbers",
    category = {GameCategory.SELECTION, GameCategory.MEMORIZATION, GameCategory.LOGIC_MATHS, GameCategory.LITERACY},
    variants = MemoryVariant.class, sharesResourcesWith = "memory")
public final class MemoryNumbersGame implements Game<MemoryVariant> {

    @Override
    public void start(GameContext context, MemoryVariant variant) {
        MemoryBoard.play(context, variant, CardFaces.NUMBERS, false);
    }
}
