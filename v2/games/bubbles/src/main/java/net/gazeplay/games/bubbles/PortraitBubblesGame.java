package net.gazeplay.games.bubbles;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Portrait bubbles (v1 {@code PortraitBubbles}): {@link BubblesGame} with the pictures of the user's
 * {@code portraits} folder (or GazePlay's default pictures) in the bubbles. Shares the backgrounds, sounds
 * and variant names of {@code games/bubbles/}; has its own thumbnail and name.
 */
@GazePlayGame(id = "bubbles-portrait", legacyName = "PortraitBubbles", category = GameCategory.ACTION_REACTION,
    variants = BubblesVariant.class, sharesResourcesWith = "bubbles")
public final class PortraitBubblesGame implements Game<BubblesVariant> {

    @Override
    public void start(GameContext context, BubblesVariant variant) {
        BubblesGame.play(context, variant, BubbleLook.PORTRAIT);
    }
}
