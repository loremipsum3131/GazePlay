package net.gazeplay.games.colors.logic;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DrawingTest {

    private static final int W = Drawing.WHITE;
    private static final int B = Drawing.BLACK;
    private static final int RED = 0xFFFF0000;
    private static final int BLUE = 0xFF0000FF;

    private static int grey(int level) {
        return 0xFF000000 | level << 16 | level << 8 | level;
    }

    /** A picture from rows of characters: '#' black, '.' white. */
    private static Drawing picture(String... rows) {
        int width = rows[0].length();
        int[] pixels = new int[width * rows.length];
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < width; x++) {
                pixels[y * width + x] = rows[y].charAt(x) == '#' ? B : W;
            }
        }
        return new Drawing(width, rows.length, pixels);
    }

    /** The picture as rows of characters: '#' black, '.' white, 'r' red, 'b' blue. */
    private static String[] rows(Drawing drawing) {
        String[] rows = new String[drawing.height()];
        for (int y = 0; y < drawing.height(); y++) {
            StringBuilder row = new StringBuilder();
            for (int x = 0; x < drawing.width(); x++) {
                int argb = drawing.argb(x, y);
                row.append(argb == B ? '#' : argb == W ? '.' : argb == RED ? 'r' : argb == BLUE ? 'b' : '?');
            }
            rows[y] = row.toString();
        }
        return rows;
    }

    @Test
    void blackAndWhiteUsesThreeQuartersOfTheMeanGrey() {
        // Mean grey (0 + 100 + 200 + 255) / 4 / 255 = 0.544; threshold 0.408 (104 / 255).
        Drawing drawing = new Drawing(4, 1, new int[] {grey(0), grey(100), grey(200), grey(255)});
        drawing.toBlackAndWhite();
        assertThat(drawing.pixels()).containsExactly(B, B, W, W);
        // A coloured pixel is judged by the mean of its components: (255 + 0 + 0) / 3 = 0.33 < threshold.
        Drawing coloured = new Drawing(3, 1, new int[] {RED, grey(255), grey(255)});
        coloured.toBlackAndWhite();
        assertThat(coloured.pixels()).containsExactly(B, W, W);
        assertThat(coloured.hasChanges()).isTrue();
    }

    @Test
    void blackAndWhiteKeepsABlackAndWhitePicture() {
        Drawing drawing = picture("#..#", ".##.");
        int[] before = drawing.pixels().clone();
        drawing.toBlackAndWhite();
        assertThat(drawing.pixels()).containsExactly(before);
    }

    @Test
    void coloursCloserThanTenOver255AreEqual() {
        assertThat(Drawing.isEqualColors(B, grey(5))).isTrue();   // sqrt(3) x 5 / 255 = 0.034
        assertThat(Drawing.isEqualColors(B, grey(6))).isFalse();  // sqrt(3) x 6 / 255 = 0.041
        // Components are floats, as in JavaFX Color: 10 / 255 rounds up and is no longer within the threshold.
        assertThat(Drawing.isEqualColors(B, 0xFF090000)).isTrue();
        assertThat(Drawing.isEqualColors(B, 0xFF0A0000)).isFalse();
        assertThat(Drawing.isEqualColors(RED, RED)).isTrue();
    }

    @Test
    void fillsTheZoneUpToTheBlackLines() {
        Drawing drawing = picture(
            ".......",
            ".#####.",
            ".#...#.",
            ".#.#.#.",
            ".#...#.",
            ".#####.",
            ".......");
        assertThat(drawing.fill(2, 2, RED)).isTrue();
        assertThat(rows(drawing)).containsExactly(
            ".......",
            ".#####.",
            ".#rrr#.",
            ".#r#r#.",
            ".#rrr#.",
            ".#####.",
            ".......");
        assertThat(drawing.changedMinX()).isEqualTo(2);
        assertThat(drawing.changedMaxX()).isEqualTo(4);
        assertThat(drawing.changedMinY()).isEqualTo(2);
        assertThat(drawing.changedMaxY()).isEqualTo(4);
    }

    @Test
    void zonesTouchingByACornerOnlyAreSeparate() {
        Drawing drawing = picture(
            "..#",
            "..#",
            "##.");
        assertThat(drawing.fill(0, 0, BLUE)).isTrue();
        assertThat(rows(drawing)).containsExactly("bb#", "bb#", "##.");
    }

    @Test
    void likeV1ALineFilledToTheRightStopsBeforeTheLastColumn() {
        Drawing fromLeft = picture(".....", ".....");
        fromLeft.fill(0, 0, RED);
        assertThat(rows(fromLeft)).containsExactly("rrrr.", "rrrr.");
        // From the last column, the left fill reaches the first one.
        Drawing fromRight = picture(".....");
        fromRight.fill(4, 0, RED);
        assertThat(rows(fromRight)).containsExactly("rrrrr");
    }

    @Test
    void nearlyWhitePixelsAreFilledToo() {
        int[] pixels = {W, grey(250), grey(240), B};
        Drawing drawing = new Drawing(4, 1, pixels);
        drawing.fill(3, 0, RED); // black: nothing
        assertThat(drawing.hasChanges()).isFalse();
        drawing.fill(0, 0, RED);
        // 250 is within 10 / 255 of white, 240 is not.
        assertThat(drawing.pixels()).containsExactly(RED, RED, grey(240), B);
    }

    @Test
    void nothingIsFilledOnBlackOnTheSameColourOrOutside() {
        Drawing drawing = picture("#..", "...");
        assertThat(drawing.fill(0, 0, RED)).isFalse();
        assertThat(drawing.fill(-1, 0, RED)).isFalse();
        assertThat(drawing.fill(3, 0, RED)).isFalse();
        assertThat(drawing.fill(0, 2, RED)).isFalse();
        assertThat(drawing.fill(1, 0, W)).isFalse();
        assertThat(drawing.hasChanges()).isFalse();
        assertThat(drawing.fill(1, 1, RED)).isTrue();
        // Then a new colour over the red zone.
        drawing.resetChanges();
        assertThat(drawing.fill(1, 1, RED)).isFalse();
        assertThat(drawing.fill(1, 1, BLUE)).isTrue();
        assertThat(rows(drawing)).containsExactly("#b.", "bb.");
    }

    @Test
    void aWholePictureIsFilledLikeV1() {
        // A large empty picture: everything but the last column of each row.
        Drawing drawing = new Drawing(50, 40, filled(50 * 40, W));
        drawing.fill(10, 10, RED);
        long red = Arrays.stream(drawing.pixels()).filter(argb -> argb == RED).count();
        assertThat(red).isEqualTo(49L * 40);
    }

    @Test
    void rejectsAnInconsistentSize() {
        assertThatThrownBy(() -> new Drawing(2, 2, new int[3])).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Drawing(0, 1, new int[0])).isInstanceOf(IllegalArgumentException.class);
    }

    private static int[] filled(int size, int argb) {
        int[] pixels = new int[size];
        Arrays.fill(pixels, argb);
        return pixels;
    }
}
