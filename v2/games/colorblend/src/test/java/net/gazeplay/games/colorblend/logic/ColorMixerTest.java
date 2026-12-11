package net.gazeplay.games.colorblend.logic;

import javafx.scene.paint.Color;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ColorMixerTest {

    private final ColorMixer mixer = new ColorMixer();

    @Test
    void theCircleIsEmptyAtFirst() {
        assertThat(mixer.current()).isEmpty();
    }

    @Test
    void theFirstColourFillsTheCircle() {
        assertThat(mixer.choose(PaletteColor.GREEN.rgb())).isEqualTo(ColorMixer.Outcome.FILLED);
        assertThat(mixer.current()).contains(PaletteColor.GREEN.rgb());
    }

    @Test
    void eachNextColourIsAveragedWithTheCircle() {
        mixer.choose(PaletteColor.RED.rgb());
        assertThat(mixer.choose(PaletteColor.YELLOW.rgb())).isEqualTo(ColorMixer.Outcome.BLENDED);
        assertThat(mixer.current()).contains(new Rgb(1, 0.5, 0));

        // The next colour is blended with the blend, not with the previous colour.
        assertThat(mixer.choose(PaletteColor.WHITE.rgb())).isEqualTo(ColorMixer.Outcome.BLENDED);
        assertThat(mixer.current()).contains(new Rgb(1, 0.75, 0.5));
    }

    @Test
    void theSameColourAgainIsBlendedWithItself() {
        mixer.choose(PaletteColor.PINK.rgb());
        assertThat(mixer.choose(PaletteColor.PINK.rgb())).isEqualTo(ColorMixer.Outcome.BLENDED);
        assertThat(mixer.current()).contains(PaletteColor.PINK.rgb());
    }

    @Test
    void theGlassEmptiesTheCircleAndTheNextColourFillsItAgain() {
        mixer.choose(PaletteColor.RED.rgb());
        mixer.choose(PaletteColor.BLACK.rgb());
        mixer.reset();
        assertThat(mixer.current()).isEmpty();

        assertThat(mixer.choose(PaletteColor.DARKBLUE.rgb())).isEqualTo(ColorMixer.Outcome.FILLED);
        assertThat(mixer.current()).contains(PaletteColor.DARKBLUE.rgb());
    }

    @Test
    void theGlassOnAnEmptyCircleDoesNothing() {
        mixer.reset();
        assertThat(mixer.current()).isEmpty();
        assertThat(mixer.choose(PaletteColor.ORANGE.rgb())).isEqualTo(ColorMixer.Outcome.FILLED);
    }

    /** v1 blended JavaFX colours, which keep float components: the blends must be identical, step after step. */
    @Test
    void successiveBlendsGiveExactlyTheV1Colours() {
        List<PaletteColor> choices = List.of(PaletteColor.ORANGE, PaletteColor.LIGHTBLUE, PaletteColor.MAGENTA,
            PaletteColor.PINK, PaletteColor.GREEN, PaletteColor.DARKBLUE, PaletteColor.YELLOW, PaletteColor.BLACK);
        Color v1 = null;
        for (PaletteColor choice : choices) {
            Color chosen = PaletteColorTest.V1_COLORS.get(choice);
            v1 = v1 == null ? chosen : v1BlendColors(v1, chosen);
            mixer.choose(choice.rgb());
            Rgb current = mixer.current().orElseThrow();
            assertThat(new double[] {current.red(), current.green(), current.blue()})
                .as("after %s", choice)
                .containsExactly(v1.getRed(), v1.getGreen(), v1.getBlue());
        }
    }

    /** Copy of v1 {@code ColorBlend.blendColors}. */
    private static Color v1BlendColors(Color color1, Color color2) {
        double r = (color1.getRed() + color2.getRed()) / 2;
        double g = (color1.getGreen() + color2.getGreen()) / 2;
        double b = (color1.getBlue() + color2.getBlue()) / 2;
        return new Color(r, g, b, 1);
    }

    @Test
    void componentsMustBeBetweenZeroAndOne() {
        assertThatThrownBy(() -> new Rgb(1.5, 0, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Rgb(0, -0.1, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Rgb(0, 0, Double.NaN)).isInstanceOf(IllegalArgumentException.class);
        assertThat(new Rgb(0, 1, 0.25).blue()).isEqualTo(0.25);
    }
}
