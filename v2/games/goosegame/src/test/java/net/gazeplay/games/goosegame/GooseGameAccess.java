package net.gazeplay.games.goosegame;

/** Gives the tests of the {@code logic} package access to package-private helpers of the game. */
public final class GooseGameAccess {

    private GooseGameAccess() {
    }

    public static String fill(String text, Object... values) {
        return GooseGame.fill(text, values);
    }
}
