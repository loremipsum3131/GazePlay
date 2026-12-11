package net.gazeplay.games.dice.logic;

/**
 * Sizes of the v1 screen ({@code Dice} constructor), from the size of the game area: the dice in a row centred
 * on the screen, the roll button centred at the bottom, the total near the top.
 */
public final class DiceLayout {

    private DiceLayout() {
    }

    /**
     * Half the edge of a die: 30 % of the column of each die, at most a quarter of the height (v1, computed
     * in {@code float}).
     */
    public static float dieHalfEdge(double width, double height, int count) {
        float halfEdge = (float) ((width / count) * 0.6) / 2;
        if (halfEdge > height / 4) {
            halfEdge = (float) (height / 4);
        }
        return halfEdge;
    }

    /** Horizontal gap between two dice: 40 % of the column of each die. */
    public static double gap(double width, int count) {
        return (width / count) * 0.4;
    }

    /** Edge of the square roll button: a sixth of the height. */
    public static double buttonSize(double height) {
        return height / 6;
    }

    /** Left of the roll button: centred. */
    public static double buttonX(double width, double height) {
        return width / 2 - buttonSize(height) / 2;
    }

    /** Top of the roll button: 1.2 button heights above the bottom. */
    public static double buttonY(double height) {
        return height - 1.2 * buttonSize(height);
    }

    /** Baseline of the total. */
    public static double totalBaseline(double height) {
        return height / 5;
    }

    /** Font size of the total. */
    public static double totalFontSize(double height) {
        return height / 4;
    }
}
