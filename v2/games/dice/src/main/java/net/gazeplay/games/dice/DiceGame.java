package net.gazeplay.games.dice;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Dice (v1 {@code Dice}): one to six 3D dice; looking at the roll button throws them all, and their total
 * fades in once they are at rest. Gameplay identical to v1 ({@code dice.Dice}, {@code components.DiceRoller}).
 * The v1 categories were selection, logic and maths, multimedia; the menu shows the first one.
 */
@GazePlayGame(id = "dice", legacyName = "Dice",
    category = {GameCategory.SELECTION, GameCategory.LOGIC_MATHS, GameCategory.MULTIMEDIA},
    variants = DiceVariant.class)
public final class DiceGame implements Game<DiceVariant> {

    @Override
    public void start(GameContext context, DiceVariant variant) {
        new DiceBoard(context, variant.count()).start();
    }
}
