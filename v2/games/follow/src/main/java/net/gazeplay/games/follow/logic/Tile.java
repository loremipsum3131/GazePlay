package net.gazeplay.games.follow.logic;

/** Picture of a piece of the maze (v1 {@code data/follow/*.png}). */
public enum Tile {
    WALL("wall1.png"),
    JAIL_BAR("jailbar1.png"),
    RED_DOOR("door1rouge.png"),
    GREEN_DOOR("door1verte.png"),
    COIN("coin.png"),
    RUBY("ruby1RS.png"),
    KEY("key.png"),
    RED_KEY("keyred.png"),
    GREEN_KEY("keygreen.png"),
    /** The invisible trap of the "Find the keys" level. */
    NOTHING("nothing.png");

    private final String picture;

    Tile(String picture) {
        this.picture = picture;
    }

    /** File name of the picture, under {@code images/}. */
    public String picture() {
        return picture;
    }
}
