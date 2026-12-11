package net.gazeplay.core.catalog;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.GroupedVariant;

/** A game whose variants come in groups (v1 tabs). */
@GazePlayGame(id = "grouped-game", category = GameCategory.SELECTION, variants = GroupedGame.Level.class)
public final class GroupedGame implements Game<GroupedGame.Level> {

    /** Two groups, declared in a mixed order. */
    public enum Level implements GroupedVariant {
        CLASSIC_2("CLASSIC"),
        SHRINK_2("SHRINK"),
        CLASSIC_3("CLASSIC");

        private final String group;

        Level(String group) {
            this.group = group;
        }

        @Override
        public String group() {
            return group;
        }
    }

    @Override
    public void start(GameContext context, Level variant) {
        context.endGame();
    }
}
