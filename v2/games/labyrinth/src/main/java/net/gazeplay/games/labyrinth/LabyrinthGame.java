package net.gazeplay.games.labyrinth;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Labyrinth (v1 {@code Labyrinth}, package {@code labyrinth}): a mouse (or an animal) goes through a random
 * labyrinth to the cheese (or the house), moved by looking at the destination cell, at arrows around it or around
 * the labyrinth, or selected then following the gaze; optionally the labyrinth is dug before the eyes of the
 * player. Each cheese reached is a goal and the cheese moves elsewhere. Gameplay identical to v1.
 */
@GazePlayGame(id = "labyrinth", legacyName = "Labyrinth",
    category = {GameCategory.ACTION_REACTION, GameCategory.SELECTION}, variants = LabyrinthVariant.class)
public final class LabyrinthGame implements Game<LabyrinthVariant> {

    @Override
    public void start(GameContext context, LabyrinthVariant variant) {
        new LabyrinthBoard(context, variant).start();
    }
}
