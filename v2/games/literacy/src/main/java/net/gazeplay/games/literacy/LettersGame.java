package net.gazeplay.games.literacy;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Letters (v1 {@code literacy.Letters}): a voice asks for a letter; after the question, a picture is hidden under a
 * grid of coloured blocks showing letters. Fixating a block showing the asked letter removes it and says the letter;
 * once all are gone, the picture shows, the win transition plays and a new letter is asked. v1 categories: selection
 * (first, kept here), literacy, memorization.
 */
@GazePlayGame(id = "literacy", legacyName = "Letters",
    category = {GameCategory.SELECTION, GameCategory.MEMORIZATION, GameCategory.LITERACY},
    variants = LettersVariant.class)
public final class LettersGame implements Game<LettersVariant> {

    @Override
    public void start(GameContext context, LettersVariant variant) {
        new LettersBoard(context, variant.lines(), variant.columns()).start();
    }
}
