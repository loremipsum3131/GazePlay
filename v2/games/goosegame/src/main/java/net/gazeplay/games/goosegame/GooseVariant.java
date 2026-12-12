package net.gazeplay.games.goosegame;

/**
 * Number of players (v1 {@code IntRangeVariantGenerator("Choose number of players", 2, 5)}, labelled with the
 * number). Labels: {@code variant.<NAME>}.
 */
public enum GooseVariant {
    PLAYERS_2(2),
    PLAYERS_3(3),
    PLAYERS_4(4),
    PLAYERS_5(5);

    private final int players;

    GooseVariant(int players) {
        this.players = players;
    }

    public int players() {
        return players;
    }
}
