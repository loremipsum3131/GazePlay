package net.gazeplay.games.rushhour;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Rush Hour (v1 {@code RushHour}): get the taxi out of a jammed garage by pushing the cars one cell at a time.
 * Looking at a car for the fixation length selects it; the gaze then leaving it by one of its ends pushes it one
 * cell that way. Gameplay identical to v1 ({@code rushhour.RushHour}, {@code rushhour.Car}). The v1 categories
 * were selection, logic and maths; the menu shows the first one.
 */
@GazePlayGame(id = "rushhour", legacyName = "RushHour", category = {GameCategory.SELECTION, GameCategory.LOGIC_MATHS},
    variants = RushHourVariant.class)
public final class RushHourGame implements Game<RushHourVariant> {

    @Override
    public void start(GameContext context, RushHourVariant variant) {
        new RushHourBoard(context, variant.number()).start();
    }
}
