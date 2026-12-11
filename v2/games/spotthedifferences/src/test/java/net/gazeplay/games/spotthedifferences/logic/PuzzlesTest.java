package net.gazeplay.games.spotthedifferences.logic;

import org.junit.jupiter.api.Test;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** The puzzles are those of v1 {@code instances.json}, in the same order, and their pictures are shipped. */
class PuzzlesTest {

    @Test
    void sevenPuzzlesInTheV1Order() {
        assertThat(Puzzles.ALL).extracting(Puzzle::leftImage).containsExactly("images/house1.png",
            "images/camp1.png", "images/sea1.png", "images/oasis1.png", "images/snow1.png", "images/concert1.png",
            "images/kitchen1.png");
        assertThat(Puzzles.ALL).extracting(Puzzle::rightImage).containsExactly("images/house2.png",
            "images/camp2.png", "images/sea2.png", "images/oasis2.png", "images/snow2.png", "images/concert2.png",
            "images/kitchen2.png");
        assertThat(Puzzles.ALL).extracting(puzzle -> puzzle.differences().size())
            .containsExactly(4, 6, 4, 6, 4, 4, 5);
    }

    @Test
    void differencesAreThoseOfV1() {
        assertThat(Puzzles.ALL.getFirst().differences()).containsExactly(
            new Puzzle.Difference(400, 275, 150), new Puzzle.Difference(1160, 385, 150),
            new Puzzle.Difference(1500, 480, 200), new Puzzle.Difference(560, 980, 150));
        assertThat(Puzzles.ALL.get(3).differences()).containsExactly(
            new Puzzle.Difference(320, 285, 200), new Puzzle.Difference(1030, 450, 150),
            new Puzzle.Difference(1115, 910, 150), new Puzzle.Difference(500, 1175, 150),
            new Puzzle.Difference(1615, 980, 150), new Puzzle.Difference(1550, 1550, 175));
        assertThat(Puzzles.ALL.getLast().differences()).containsExactly(
            new Puzzle.Difference(355, 535, 150), new Puzzle.Difference(660, 230, 150),
            new Puzzle.Difference(1460, 650, 150), new Puzzle.Difference(1360, 1370, 150),
            new Puzzle.Difference(850, 1550, 150));
        double sum = Puzzles.ALL.stream().flatMap(puzzle -> puzzle.differences().stream())
            .mapToDouble(difference -> difference.x() + difference.y() + difference.radius()).sum();
        // Sum of every x + y + radius of the v1 instances.json: no value was mistyped.
        assertThat(sum).isEqualTo(61525);
    }

    @Test
    void puzzlesFollowEachOtherThenStartAgain() {
        assertThat(Puzzles.next(0)).isEqualTo(1);
        assertThat(Puzzles.next(5)).isEqualTo(6);
        assertThat(Puzzles.next(6)).isZero();
    }

    @Test
    void picturesAreShippedAtTheirV1Size() throws IOException {
        for (Puzzle puzzle : Puzzles.ALL) {
            for (String picture : List.of(puzzle.leftImage(), puzzle.rightImage())) {
                assertThat(pngSize(picture)).as(picture)
                    .containsExactly((int) puzzle.imageWidth(), (int) puzzle.imageHeight());
            }
        }
    }

    /** Width and height from the PNG header (the differences are in pixels of the v1 pictures). */
    private static int[] pngSize(String picture) throws IOException {
        try (InputStream in = PuzzlesTest.class.getResourceAsStream("/games/spotthedifferences/" + picture)) {
            assertThat(in).as(picture).isNotNull();
            DataInputStream data = new DataInputStream(in);
            data.skipNBytes(16); // signature (8), IHDR length and type (8)
            return new int[] {data.readInt(), data.readInt()};
        }
    }
}
