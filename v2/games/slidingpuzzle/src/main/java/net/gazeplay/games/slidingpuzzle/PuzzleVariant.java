package net.gazeplay.games.slidingpuzzle;

/** Pictures of the tiles (v1 {@code PuzzleGameVariant}). Labels: {@code variant.<NAME>}. */
public enum PuzzleVariant {
    NUMBERS("images/tiles/tile", ".png"),
    MONA_LISA("images/monalisa/p", ".jpg"),
    FISH("images/fish/p", ".jpg"),
    BIBOULE("images/biboule/p", ".jpg");

    private final String prefix;
    private final String extension;

    PuzzleVariant(String prefix, String extension) {
        this.prefix = prefix;
        this.extension = extension;
    }

    /** Picture of {@code tile} (1 to 9). */
    String picture(int tile) {
        return prefix + tile + extension;
    }
}
