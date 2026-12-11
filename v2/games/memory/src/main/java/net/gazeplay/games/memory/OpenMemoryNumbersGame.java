package net.gazeplay.games.memory;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Open memory with numbers (v1 {@code OpenMemoryNumbers}): {@link OpenMemoryGame} with the digits 0 to 9.
 */
@GazePlayGame(id = "memory-open-numbers", legacyName = "OpenMemoryNumbers",
    category = {GameCategory.SELECTION, GameCategory.MEMORIZATION, GameCategory.LOGIC_MATHS, GameCategory.LITERACY},
    variants = MemoryVariant.class, sharesResourcesWith = "memory")
public final class OpenMemoryNumbersGame implements Game<MemoryVariant> {

    @Override
    public void start(GameContext context, MemoryVariant variant) {
        MemoryBoard.play(context, variant, CardFaces.NUMBERS, true);
    }
}
