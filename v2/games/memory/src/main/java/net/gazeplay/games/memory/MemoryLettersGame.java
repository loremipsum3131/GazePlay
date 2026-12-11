package net.gazeplay.games.memory;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Memory with letters (v1 {@code MemoryLetters}): {@link MemoryGame} with pictures of the letters A to Z.
 */
@GazePlayGame(id = "memory-letters", legacyName = "MemoryLetters",
    category = {GameCategory.SELECTION, GameCategory.MEMORIZATION, GameCategory.LITERACY},
    variants = MemoryVariant.class, sharesResourcesWith = "memory")
public final class MemoryLettersGame implements Game<MemoryVariant> {

    @Override
    public void start(GameContext context, MemoryVariant variant) {
        MemoryBoard.play(context, variant, CardFaces.LETTERS, false);
    }
}
