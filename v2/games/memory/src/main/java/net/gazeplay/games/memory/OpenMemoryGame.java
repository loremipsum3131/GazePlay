package net.gazeplay.games.memory;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Open memory (v1 {@code OpenMemory}): {@link MemoryGame} with every picture visible; the first card chosen is
 * marked by its full gauge, half transparent, and the second one is compared at once.
 */
@GazePlayGame(id = "memory-open", legacyName = "OpenMemory",
    category = {GameCategory.SELECTION, GameCategory.MEMORIZATION},
    variants = MemoryVariant.class, sharesResourcesWith = "memory")
public final class OpenMemoryGame implements Game<MemoryVariant> {

    @Override
    public void start(GameContext context, MemoryVariant variant) {
        MemoryBoard.play(context, variant, CardFaces.PICTURES, true);
    }
}
