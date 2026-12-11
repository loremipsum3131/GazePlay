package net.gazeplay.games.whereisit;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * What is this sound? (v1 {@code WhereIsTheSound}): a sound is played, find the picture of what makes it.
 * Rules, texts, sounds and timing of v1; see {@link WhereIsItBoard}.
 */
@GazePlayGame(id = "whereisit-sound", legacyName = "WhereIsTheSound",
    category = {GameCategory.SELECTION, GameCategory.MEMORIZATION},
    variants = SoundVariant.class, sharesResourcesWith = "whereisit")
public final class WhereIsTheSoundGame implements Game<SoundVariant> {

    @Override
    public void start(GameContext context, SoundVariant variant) {
        new WhereIsItBoard(context, variant).start();
    }
}
