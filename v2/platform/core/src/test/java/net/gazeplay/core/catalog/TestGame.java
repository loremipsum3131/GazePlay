package net.gazeplay.core.catalog;

import javafx.scene.shape.Rectangle;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.Game;

/** Minimal game registered by the SDK processor in the test sources. */
@GazePlayGame(id = "test-game", category = GameCategory.SELECTION, variants = TestGame.Level.class)
public final class TestGame implements Game<TestGame.Level> {

    /** Variants of the test game. */
    public enum Level {
        EASY,
        HARD
    }

    @Override
    public void start(GameContext context, Level variant) {
        Rectangle target = new Rectangle(100, 100, variant == Level.EASY ? 300 : 100, 100);
        target.getStyleClass().add("target");
        context.root().getChildren().add(target);
        context.stats().addGoalsToReach(1);
        context.gaze().onDwell(target, () -> {
            context.stats().goalReached();
            context.endGame();
        });
    }
}
