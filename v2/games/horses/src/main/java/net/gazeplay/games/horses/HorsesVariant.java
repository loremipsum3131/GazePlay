package net.gazeplay.games.horses;

/**
 * Number of players (v1 {@code IntRangeVariantGenerator("Choose number of players", 2, 4)}, labelled with the
 * number). Labels: {@code variant.<NAME>}.
 */
public enum HorsesVariant {
    PLAYERS_2(2),
    PLAYERS_3(3),
    PLAYERS_4(4);

    private final int players;

    HorsesVariant(int players) {
        this.players = players;
    }

    public int players() {
        return players;
    }
}
