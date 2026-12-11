package net.gazeplay.games.rockpaperscissors;

import net.gazeplay.sdk.GroupedVariant;

/**
 * v1 {@code RockPaperScissorsGameVariant}, same names and order. Labels: {@code variant.<NAME>}, made of the v1 tab
 * ({@code Hide} / {@code Visible}) and the v1 label; the label alone ({@code playoff.<NAME>}) is shown in the game.
 */
public enum RockPaperScissorsVariant implements GroupedVariant {
    HIDE_BO3(false, 2),
    HIDE_BO5(false, 3),
    HIDE_BO7(false, 4),
    HIDE_BO9(false, 5),
    VISIBLE_3(true, 3),
    VISIBLE_5(true, 5),
    VISIBLE_10(true, 10);

    private final boolean opponentVisible;
    private final int roundsToWin;

    RockPaperScissorsVariant(boolean opponentVisible, int roundsToWin) {
        this.opponentVisible = opponentVisible;
        this.roundsToWin = roundsToWin;
    }

    /** Whether the opponent shows its sign before the player chooses (v1 {@code isVisible()}). */
    public boolean opponentVisible() {
        return opponentVisible;
    }

    /** Rounds the player (or, hidden, the opponent) must win to end the game (v1 {@code getNbRounds()}). */
    public int roundsToWin() {
        return roundsToWin;
    }

    /** v1 tabs of the variant dialog: Hide, Visible. */
    @Override
    public String group() {
        return opponentVisible ? "VISIBLE" : "HIDE";
    }
}
