package net.gazeplay.games.ninja;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Ninja (v1 {@code Ninja}): a portrait moves on the screen (randomly or back and forth on a line); looking at it
 * for the fixation length slices it into ten small portraits that fly away, and it reappears elsewhere. The
 * {@code DYNAMIC_} variants adapt the speed to the player. Gameplay identical to v1 ({@code ninja.Ninja},
 * {@code ninja.Target}).
 */
@GazePlayGame(id = "ninja", legacyName = "Ninja", category = GameCategory.ACTION_REACTION, absolutePriority = 1,
    variants = NinjaVariant.class)
public final class NinjaGame implements Game<NinjaVariant> {

    @Override
    public void start(GameContext context, NinjaVariant variant) {
        new NinjaTarget(context, variant).start();
    }
}
