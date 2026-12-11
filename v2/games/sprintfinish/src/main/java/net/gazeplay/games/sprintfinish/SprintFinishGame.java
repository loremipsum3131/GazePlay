package net.gazeplay.games.sprintfinish;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Sprint to the finish (v1 {@code SprintFinish}), a cooperative game: one player drives the cat to its bowl with
 * the arrow keys; the other, with the eyes, stops the dogs and the moving walls and charges the switches that open
 * the doors. Gameplay identical to v1.
 */
@GazePlayGame(id = "sprintfinish", legacyName = "SprintFinish", category = GameCategory.ACTION_REACTION,
    variants = SprintFinishVariant.class)
public final class SprintFinishGame implements Game<SprintFinishVariant> {

    @Override
    public void start(GameContext context, SprintFinishVariant variant) {
        new SprintFinishBoard(context, variant.level(), false).start();
    }
}
