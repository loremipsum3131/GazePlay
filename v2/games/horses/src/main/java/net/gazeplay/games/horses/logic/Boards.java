package net.gazeplay.games.horses.logic;

import java.util.List;

/**
 * The two boards of v1 Horses ({@code data/horses/positions.json} and {@code positionsSimplified.json}), generated
 * from the v1 files. Coordinates are pixels of the board picture.
 */
public final class Boards {

    /** A point of the board picture. */
    public record Point(double x, double y) {
    }

    /**
     * The squares of a team, in the v1 order of the teams (blue, red, green, yellow).
     *
     * @param finalPath   squares leading to the centre, numbered 1, 2, 3...
     * @param commonPath  squares of the common track from the team's door (the first is where its final path
     *                    starts, the second its start square)
     * @param spawnPoints places of the pawns before they enter the track
     */
    public record TeamPath(List<Point> finalPath, List<Point> commonPath, List<Point> spawnPoints) {

        public TeamPath {
            finalPath = List.copyOf(finalPath);
            commonPath = List.copyOf(commonPath);
            spawnPoints = List.copyOf(spawnPoints);
        }
    }

    /**
     * A board.
     *
     * @param image           picture
     * @param imageHeight     v1 height of the picture (the coordinates are relative to it)
     * @param pawns           pawns per team
     * @param elementsPerSide squares per side of the board
     * @param teams           paths of blue, red, green and yellow
     */
    public record Board(String image, double imageHeight, int pawns, int elementsPerSide, List<TeamPath> teams) {

        public Board {
            teams = List.copyOf(teams);
        }
    }

    /** v1 game versions. */
    public enum Kind {
        CLASSIC, SIMPLIFIED
    }

    private Boards() {
    }

    public static Board of(Kind kind) {
        return switch (kind) {
            case CLASSIC -> new Board("images/horsiesboard.png", 1080, 4, 15, List.of(
                new TeamPath(List.of(new Point(538, 106), new Point(538, 178), new Point(536, 247), new Point(538, 322), new Point(536, 389), new Point(536, 463)),
                    List.of(new Point(538, 33), new Point(612, 33), new Point(609, 108), new Point(609, 180), new Point(609, 254), new Point(609, 325), new Point(609, 394), new Point(610, 469), new Point(683, 467), new Point(754, 467), new Point(825, 469), new Point(897, 467), new Point(970, 467), new Point(1042, 467)),
                    List.of(new Point(764, 118), new Point(956, 313), new Point(957, 113), new Point(761, 313))),
                new TeamPath(List.of(new Point(972, 536), new Point(895, 540), new Point(825, 540), new Point(752, 540), new Point(679, 540), new Point(607, 540)),
                    List.of(new Point(1044, 538), new Point(1042, 610), new Point(970, 610), new Point(899, 612), new Point(828, 612), new Point(754, 612), new Point(683, 610), new Point(607, 610), new Point(610, 686), new Point(609, 756), new Point(609, 825), new Point(609, 901), new Point(610, 975), new Point(610, 1037)),
                    List.of(new Point(968, 761), new Point(732, 961), new Point(984, 959), new Point(752, 757))),
                new TeamPath(List.of(new Point(538, 968), new Point(540, 897), new Point(540, 828), new Point(536, 754), new Point(538, 681), new Point(536, 612)),
                    List.of(new Point(540, 1041), new Point(465, 1039), new Point(467, 970), new Point(465, 901), new Point(467, 826), new Point(467, 756), new Point(469, 686), new Point(463, 612), new Point(394, 610), new Point(327, 610), new Point(251, 610), new Point(178, 610), new Point(106, 612), new Point(35, 612)),
                    List.of(new Point(113, 756), new Point(324, 970), new Point(115, 968), new Point(316, 747))),
                new TeamPath(List.of(new Point(108, 540), new Point(182, 538), new Point(251, 538), new Point(327, 540), new Point(396, 538), new Point(465, 538)),
                    List.of(new Point(33, 541), new Point(31, 470), new Point(109, 469), new Point(180, 469), new Point(253, 469), new Point(324, 470), new Point(396, 469), new Point(469, 469), new Point(469, 396), new Point(469, 324), new Point(467, 253), new Point(469, 182), new Point(469, 109), new Point(469, 38)),
                    List.of(new Point(109, 338), new Point(327, 108), new Point(99, 116), new Point(327, 327)))));
            case SIMPLIFIED -> new Board("images/horsiesBoardSimplified.png", 1080, 1, 9, List.of(
                new TeamPath(List.of(new Point(540, 180), new Point(540, 300), new Point(540, 420)),
                    List.of(new Point(540, 60), new Point(660, 60), new Point(660, 180), new Point(660, 300), new Point(660, 420), new Point(780, 420), new Point(900, 420), new Point(1020, 420)),
                    List.of(new Point(900, 180))),
                new TeamPath(List.of(new Point(900, 540), new Point(780, 540), new Point(660, 540)),
                    List.of(new Point(1020, 540), new Point(1020, 660), new Point(900, 660), new Point(780, 660), new Point(660, 660), new Point(660, 780), new Point(660, 900), new Point(660, 1020)),
                    List.of(new Point(900, 900))),
                new TeamPath(List.of(new Point(540, 900), new Point(540, 780), new Point(540, 660)),
                    List.of(new Point(540, 1020), new Point(420, 1020), new Point(420, 900), new Point(420, 780), new Point(420, 660), new Point(300, 660), new Point(180, 660), new Point(60, 660)),
                    List.of(new Point(180, 900))),
                new TeamPath(List.of(new Point(180, 540), new Point(300, 540), new Point(420, 540)),
                    List.of(new Point(60, 540), new Point(60, 420), new Point(180, 420), new Point(300, 420), new Point(420, 420), new Point(420, 300), new Point(420, 180), new Point(420, 60)),
                    List.of(new Point(180, 180)))));
        };
    }
}
