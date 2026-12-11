package net.gazeplay.games.sprintfinish;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Sprint to the finish, gaze version (v1 {@code SprintFinishMouse}): the cat runs to the point looked at (or to
 * the mouse); the other player holds the nearest dog (A), the nearest moving wall (E) or charges the nearest
 * switch (Z) with the keyboard. Same levels as {@link SprintFinishGame}.
 */
@GazePlayGame(id = "sprintfinish-mouse", legacyName = "SprintFinishMouse", category = GameCategory.ACTION_REACTION,
    variants = SprintFinishVariant.class, sharesResourcesWith = "sprintfinish")
public final class SprintFinishMouseGame implements Game<SprintFinishVariant> {

    @Override
    public void start(GameContext context, SprintFinishVariant variant) {
        new SprintFinishBoard(context, variant.level(), true).start();
    }
}
