package net.gazeplay.games.memory;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Memory (v1 {@code Memory}): face-down cards hide pairs of pictures (the user's {@code magiccards} pictures,
 * or GazePlay's default pictures); looking at a card for the fixation length turns it over; two cards with the
 * same picture leave the table, otherwise both turn back after 1 s. Gameplay identical to v1
 * ({@code memory.Memory}, {@code memory.MemoryCard}).
 */
@GazePlayGame(id = "memory", legacyName = "Memory", category = {GameCategory.SELECTION, GameCategory.MEMORIZATION},
    variants = MemoryVariant.class)
public final class MemoryGame implements Game<MemoryVariant> {

    @Override
    public void start(GameContext context, MemoryVariant variant) {
        MemoryBoard.play(context, variant, CardFaces.PICTURES, false);
    }
}
