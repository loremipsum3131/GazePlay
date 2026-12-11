package net.gazeplay.games.colorblend.logic;

import javafx.scene.paint.Color;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PaletteColorTest {

    /** The JavaFX colours of v1 {@code createPalette}. */
    static final Map<PaletteColor, Color> V1_COLORS = new EnumMap<>(Map.of(
        PaletteColor.RED, Color.RED,
        PaletteColor.ORANGE, Color.ORANGE,
        PaletteColor.GREEN, Color.GREEN,
        PaletteColor.LIGHTBLUE, Color.LIGHTBLUE,
        PaletteColor.DARKBLUE, Color.DARKBLUE,
        PaletteColor.MAGENTA, Color.MAGENTA,
        PaletteColor.PINK, Color.PINK,
        PaletteColor.WHITE, Color.WHITE,
        PaletteColor.BLACK, Color.BLACK,
        PaletteColor.YELLOW, Color.YELLOW));

    @ParameterizedTest
    @EnumSource(PaletteColor.class)
    void eachColourIsExactlyTheV1One(PaletteColor color) {
        Color v1 = V1_COLORS.get(color);
        Rgb rgb = color.rgb();
        assertThat(new double[] {rgb.red(), rgb.green(), rgb.blue()})
            .containsExactly(v1.getRed(), v1.getGreen(), v1.getBlue());
    }

    @Test
    void theColoursAreLaidOutByPairsInTheV1Order() {
        assertThat(PaletteColor.values()).containsExactly(PaletteColor.RED, PaletteColor.ORANGE, PaletteColor.GREEN,
            PaletteColor.LIGHTBLUE, PaletteColor.DARKBLUE, PaletteColor.MAGENTA, PaletteColor.PINK, PaletteColor.WHITE,
            PaletteColor.BLACK, PaletteColor.YELLOW);
        // v1: colorGrid.addRow(i / 2, colors[i], colors[i + 1]).
        PaletteColor[] colors = PaletteColor.values();
        for (int i = 0; i < colors.length; i++) {
            assertThat(List.of(colors[i].row(), colors[i].column())).as("%s", colors[i]).containsExactly(i / 2, i % 2);
        }
    }
}
