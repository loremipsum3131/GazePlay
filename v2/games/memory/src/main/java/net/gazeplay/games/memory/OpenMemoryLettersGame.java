package net.gazeplay.games.memory;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Open memory with letters (v1 {@code OpenMemoryLetters}): {@link OpenMemoryGame} with the letters A to Z.
 */
@GazePlayGame(id = "memory-open-letters", legacyName = "OpenMemoryLetters",
    category = {GameCategory.SELECTION, GameCategory.MEMORIZATION, GameCategory.LITERACY},
    variants = MemoryVariant.class, sharesResourcesWith = "memory")
public final class OpenMemoryLettersGame implements Game<MemoryVariant> {

    @Override
    public void start(GameContext context, MemoryVariant variant) {
        MemoryBoard.play(context, variant, CardFaces.LETTERS, true);
    }
}
