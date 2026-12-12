package net.gazeplay.games.simon;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Simon (v1 {@code Simon}, package {@code simon}): the computer plays a sequence of coloured pads and notes, the
 * player repeats it by looking at the pads. Classic (Easy, Normal, Hard: the game ends once the sequence reaches
 * 10, 22 or 33 notes), "Simon copies you" (the player adds the next note) and two-player modes. Gameplay and
 * timing identical to v1.
 */
@GazePlayGame(id = "simon", legacyName = "Simon",
    category = {GameCategory.ACTION_REACTION, GameCategory.SELECTION, GameCategory.MULTIMEDIA},
    variants = SimonVariant.class)
public final class SimonGame implements Game<SimonVariant> {

    @Override
    public void start(GameContext context, SimonVariant variant) {
        new SimonBoard(context, variant).start();
    }
}
