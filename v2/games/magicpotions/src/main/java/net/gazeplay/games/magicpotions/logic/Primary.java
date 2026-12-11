package net.gazeplay.games.magicpotions.logic;

/** The three potions on the table, each of a primary colour. */
public enum Primary {
    RED(Hue.RED),
    YELLOW(Hue.YELLOW),
    BLUE(Hue.BLUE);

    private final Hue hue;

    Primary(Hue hue) {
        this.hue = hue;
    }

    /** Colour of the potion. */
    public Hue hue() {
        return hue;
    }
}
