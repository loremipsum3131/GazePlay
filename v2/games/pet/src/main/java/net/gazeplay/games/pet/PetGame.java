package net.gazeplay.games.pet;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.NoVariant;

/**
 * I've got a Biboule! (v1 {@code Pet}): a pet to look after. Four buttons choose the room: in the bedroom the hand
 * strokes it, in the kitchen the spoon feeds it from the bowl, in the shower the water washes it, in the park it
 * plays with a ball; each fills one of its three bars, which empty slowly. Gameplay identical to v1.
 */
@GazePlayGame(id = "pet", legacyName = "Pet", category = GameCategory.SELECTION)
public final class PetGame implements Game<NoVariant> {

    @Override
    public void start(GameContext context, NoVariant variant) {
        new PetHouse(context).start();
    }
}
