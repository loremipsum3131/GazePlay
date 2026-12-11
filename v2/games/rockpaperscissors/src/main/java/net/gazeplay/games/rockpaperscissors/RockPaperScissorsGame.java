package net.gazeplay.games.rockpaperscissors;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Rock paper scissors (v1 {@code RockPaperScissors}): look at rock, paper or scissors to play against the
 * computer, whose sign is shown beforehand or hidden. Gameplay identical to v1 ({@code rockPaperScissors}).
 * The v1 categories were selection, logic and maths; the menu shows the first one.
 */
@GazePlayGame(id = "rockpaperscissors", legacyName = "RockPaperScissors",
    category = {GameCategory.SELECTION, GameCategory.LOGIC_MATHS},
    variants = RockPaperScissorsVariant.class)
public final class RockPaperScissorsGame implements Game<RockPaperScissorsVariant> {

    @Override
    public void start(GameContext context, RockPaperScissorsVariant variant) {
        new RockPaperScissorsBoard(context, variant).start();
    }
}
