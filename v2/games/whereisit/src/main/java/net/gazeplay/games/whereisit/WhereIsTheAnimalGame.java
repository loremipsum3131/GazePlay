package net.gazeplay.games.whereisit;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Where is the animal? (v1 {@code WhereIsTheAnimal}): find the animal named by the question, in six sets, or in
 * the dynamic variant (always a cat, among animals of a level that follows the player's results).
 * Rules, texts, sounds and timing of v1; see {@link WhereIsItBoard}.
 */
@GazePlayGame(id = "whereisit-animal", legacyName = "WhereIsTheAnimal",
    category = {GameCategory.SELECTION, GameCategory.MEMORIZATION},
    variants = AnimalVariant.class, sharesResourcesWith = "whereisit")
public final class WhereIsTheAnimalGame implements Game<AnimalVariant> {

    @Override
    public void start(GameContext context, AnimalVariant variant) {
        new WhereIsItBoard(context, variant).start();
    }
}
