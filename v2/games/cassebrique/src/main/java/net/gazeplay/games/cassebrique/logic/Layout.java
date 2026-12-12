package net.gazeplay.games.cassebrique.logic;

import java.util.List;

/**
 * The four v1 walls of bricks (variants Bloc, Space, Arc, Smiley), row by row: one letter per brick
 * (P purple, B blue, C cyan, G green, Y yellow, O orange, R red, # grey: unbreakable), {@code .} for none.
 */
public enum Layout {
    BLOC(
        "PBCGYORPBCGYORPBCGY",
        "BCGYORPBCGYORPBCGYO",
        "CGYORPBCGYORPBCGYOR",
        "GYORPBCGYORPBCGYORP",
        "YORPBCGYORPBCGYORPB",
        "ORPBCGYORPBCGYORPBC",
        "RPBCGYORPBCGYORPBCG",
        "PBCGYORPBCGYORPBCGY",
        "BCGYORPBCGYORPBCGYO",
        "CGYORPBCGYORPBCGYOR"),
    SPACE(
        "...................",
        ".....C.......C.....",
        "......C.....C......",
        ".....CCCCCCCCC.....",
        "....CC.CCCCC.CC....",
        "...CCCCCCCCCCCCC...",
        "...CCCCCCCCCCC.C...",
        "...C.C.......C.C...",
        "......CCC.CCC......",
        "..................."),
    ARC(
        "...................",
        ".........R.........",
        "........ROR........",
        ".......ROYOR.......",
        "......ROYGYOR......",
        ".....ROYGCGYOR.....",
        "....ROYGCBCGYOR....",
        "...ROYGCBPBCGYOR...",
        "..ROYGCBP.PBCGYOR..",
        ".ROYGCBP...PBCGYOR."),
    SMILEY(
        ".................",
        ".................",
        "......Y...Y......",
        "......Y...Y......",
        "......Y...Y......",
        ".................",
        ".....Y.....Y.....",
        "......YYYYY......",
        ".................");

    @SuppressWarnings("ImmutableEnumChecker") // List.of: unmodifiable
    private final List<String> rows;

    Layout(String... rows) {
        this.rows = List.of(rows);
    }

    /** Rows of the wall, top first. */
    public List<String> rows() {
        return rows;
    }

    /** Colour of a letter, or {@code null} for no brick. */
    static Brick.Colour colour(char letter) {
        return switch (letter) {
            case 'P' -> Brick.Colour.PURPLE;
            case 'B' -> Brick.Colour.BLUE;
            case 'C' -> Brick.Colour.CYAN;
            case 'G' -> Brick.Colour.GREEN;
            case 'Y' -> Brick.Colour.YELLOW;
            case 'O' -> Brick.Colour.ORANGE;
            case 'R' -> Brick.Colour.RED;
            case '#' -> Brick.Colour.GRAY;
            case '.' -> null;
            default -> throw new IllegalArgumentException("Unknown brick " + letter);
        };
    }
}
