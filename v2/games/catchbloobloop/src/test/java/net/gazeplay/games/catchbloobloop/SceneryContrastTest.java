package net.gazeplay.games.catchbloobloop;

import javafx.scene.paint.Color;
import net.gazeplay.sdk.mascot.MascotContrast;
import net.gazeplay.sdk.mascot.MascotPalette;
import net.gazeplay.sdk.mascot.MascotPreset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * BlooBloop stays visible on both cartoon backdrops: for every body colour of the kit, the outline the engine
 * chooses from the dominant colour of the backdrop (its sky) gives a silhouette of at least 3:1 (WCAG 1.4.11), on
 * the sky and on the grass of the bottom of the picture. Pure colour computations (no JavaFX toolkit needed).
 */
class SceneryContrastTest {

    /** Grass of the bottom of each picture (measured), where BlooBloop's feet may stand. */
    private static final Color DAY_GRASS = Color.web("#A0CC70");
    private static final Color NIGHT_GRASS = Color.web("#5A8F6A");

    private static Color outline(Color body, Color backdrop) {
        return MascotContrast.outline(body, MascotPalette.DARK_OUTLINE, MascotPalette.LIGHT_OUTLINE, backdrop);
    }

    @ParameterizedTest
    @EnumSource(MascotPreset.class)
    void everyBodyColourStandsOutFromBothSkies(MascotPreset preset) {
        for (Color sky : List.of(Scenery.DAY_SKY, Scenery.NIGHT_SKY)) {
            Color outline = outline(preset.color(), sky);
            assertThat(MascotContrast.silhouette(preset.color(), outline, sky)).as("%s on %s", preset, sky)
                .isGreaterThanOrEqualTo(MascotContrast.GRAPHICS_AA);
        }
    }

    @ParameterizedTest
    @EnumSource(MascotPreset.class)
    void theOutlineChosenForTheSkyStaysReadableOnTheGrass(MascotPreset preset) {
        Color day = outline(preset.color(), Scenery.DAY_SKY);
        Color night = outline(preset.color(), Scenery.NIGHT_SKY);
        assertThat(MascotContrast.silhouette(preset.color(), day, DAY_GRASS))
            .isGreaterThanOrEqualTo(MascotContrast.GRAPHICS_AA);
        assertThat(MascotContrast.silhouette(preset.color(), night, NIGHT_GRASS))
            .isGreaterThanOrEqualTo(MascotContrast.GRAPHICS_AA);
    }

    @Test
    void theDarkOutlineOfTheKitIsWellReadableOnTheDaySky() {
        assertThat(MascotContrast.ratio(MascotPalette.DARK_OUTLINE, Scenery.DAY_SKY)).isGreaterThan(9);
        // Mango on the night sky: the body itself stands out (about 5.5:1).
        assertThat(MascotContrast.ratio(MascotPreset.MANGO.color(), Scenery.NIGHT_SKY)).isGreaterThan(5);
    }
}
