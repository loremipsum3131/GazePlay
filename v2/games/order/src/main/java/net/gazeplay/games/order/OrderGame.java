package net.gazeplay.games.order;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Order (v1 {@code order.Order}): targets appear one after the other; the player looks at them in the order in
 * which they appeared. A wrong target ends the round; all targets in the right order win it.
 */
@GazePlayGame(id = "order", legacyName = "Order", category = {GameCategory.SELECTION, GameCategory.MEMORIZATION},
    variants = OrderVariant.class)
public final class OrderGame implements Game<OrderVariant> {

    @Override
    public void start(GameContext context, OrderVariant variant) {
        new OrderBoard(context, variant.targets()).start();
    }
}
