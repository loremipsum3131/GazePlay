package net.gazeplay.games.memory;

/** Pictures on the faces of the cards (v1 {@code Memory.MemoryGameType}). */
enum CardFaces {
    /**
     * v1 {@code DEFAULT}: the user's {@code magiccards} pictures, completed by GazePlay's default pictures (20, more
     * than the 11 pairs of the largest table).
     */
    PICTURES(20),
    /** v1 {@code LETTERS}: {@code data/common/letters}, A to Z. */
    LETTERS(26),
    /** v1 {@code NUMBERS}: {@code data/common/numbers}, 0 to 9. */
    NUMBERS(10);

    private final int count;

    CardFaces(int count) {
        this.count = count;
    }

    /** Number of distinct pictures, hence the most pairs a table may have. */
    int maxPairs() {
        return count;
    }

    /** Path of picture {@code index} shipped with the game ({@link #LETTERS} and {@link #NUMBERS} only). */
    String resource(int index) {
        return switch (this) {
            case LETTERS -> "images/letters/" + (char) ('A' + index) + ".jpg";
            case NUMBERS -> "images/numbers/" + index + ".jpg";
            case PICTURES -> throw new IllegalStateException("The pictures are the user's");
        };
    }
}
