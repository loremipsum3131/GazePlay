package net.gazeplay.games.rockpaperscissors.logic;

import java.util.Locale;
import java.util.random.RandomGenerator;

/** A hand sign (v1 {@code HandSign}); {@link #UNKNOWN} is the hidden sign of the opponent. */
public enum HandSign {
    ROCK, PAPER, SCISSORS, UNKNOWN;

    /** The signs a hand can show, in the v1 order used by the draw. */
    private static final HandSign[] PLAYABLE = {ROCK, PAPER, SCISSORS};

    /**
     * v1 {@code fight}: 1 if this sign beats {@code opponent}, -1 if it loses, 0 for a draw. As in v1, any sign
     * beats {@link #UNKNOWN}, and {@link #UNKNOWN} loses to everything.
     */
    public int fight(HandSign opponent) {
        return switch (this) {
            case ROCK -> switch (opponent) {
                case ROCK -> 0;
                case PAPER -> -1;
                default -> 1;
            };
            case PAPER -> switch (opponent) {
                case PAPER -> 0;
                case SCISSORS -> -1;
                default -> 1;
            };
            case SCISSORS -> switch (opponent) {
                case ROCK -> -1;
                case SCISSORS -> 0;
                default -> 1;
            };
            case UNKNOWN -> -1;
        };
    }

    /** v1 {@code getPosX}: horizontal centre of the player's button, as a fraction of the width. */
    public double buttonCentreX() {
        return switch (this) {
            case ROCK -> 1.0 / 6.0;
            case PAPER -> 3.0 / 6.0;
            case SCISSORS -> 5.0 / 6.0;
            case UNKNOWN -> -1;
        };
    }

    /** Picture of the sign, relative to the game's resources (v1 {@code data/rockPaperScissors/<sign>.png}). */
    public String picture() {
        return "images/" + name().toLowerCase(Locale.ROOT) + ".png";
    }

    /** The opponent's sign: v1 {@code HandSign.values()[random.nextInt(3)]}. */
    public static HandSign draw(RandomGenerator random) {
        return PLAYABLE[random.nextInt(PLAYABLE.length)];
    }

    /** The three signs a player can choose. */
    public static HandSign[] playable() {
        return PLAYABLE.clone();
    }
}
