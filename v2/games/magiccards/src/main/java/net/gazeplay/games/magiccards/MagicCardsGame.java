package net.gazeplay.games.magiccards;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Magic cards (v1 {@code MagicCards}): face-down cards; a fixation turns a card over. One card hides a picture of
 * the user's folder {@code magiccards} (or a default picture): it counts one point, the other cards disappear, it
 * grows to the middle of the screen and a new round starts after the win transition. The other cards show a
 * cross and fade out. Gameplay identical to v1.
 */
@GazePlayGame(id = "magiccards", legacyName = "MagicCards", category = GameCategory.SELECTION,
    variants = MagicCardsVariant.class)
public final class MagicCardsGame implements Game<MagicCardsVariant> {

    @Override
    public void start(GameContext context, MagicCardsVariant variant) {
        new MagicCardsBoard(context, variant.lines(), variant.columns()).start();
    }
}
