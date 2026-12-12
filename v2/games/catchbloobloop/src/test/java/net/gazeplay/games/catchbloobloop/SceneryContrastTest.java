package net.gazeplay.games.catchbloobloop;

import javafx.scene.paint.Color;
import net.gazeplay.games.catchbloobloop.logic.Hideouts;
import net.gazeplay.sdk.mascot.MascotContrast;
import net.gazeplay.sdk.mascot.MascotPalette;
import net.gazeplay.sdk.mascot.MascotPreset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * BlooBloop stays visible on both cartoon backdrops: for every body colour of the kit, the outline the engine chooses
 * from the colour the game gives it (the sky in the clear middle, the mean colour of the edge where he hides) gives a
 * silhouette of at least 3:1 (WCAG 1.4.11) against that colour. Pure colour computations (no JavaFX toolkit needed).
 * The busy edges are not uniform: pixel by pixel, the default Mango and Snow keep 3:1 everywhere, the other colours on
 * 62 to 97 % of the pixels (measured on the pictures; the halo is turned on in the hiding places).
 */
class SceneryContrastTest {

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
    void everyBodyColourStandsOutFromTheEdgesWhereHeHides(MascotPreset preset) {
        for (Map<Hideouts.Kind, Color> edges : List.of(Scenery.DAY_EDGES, Scenery.NIGHT_EDGES)) {
            assertThat(edges).containsOnlyKeys(Hideouts.Kind.values());
            for (Color edge : edges.values()) {
                Color outline = outline(preset.color(), edge);
                assertThat(MascotContrast.silhouette(preset.color(), outline, edge)).as("%s on %s", preset, edge)
                    .isGreaterThanOrEqualTo(MascotContrast.GRAPHICS_AA);
            }
        }
    }

    @Test
    void theSkiesAreTurquoiseByDayAndDeepBlueVioletAtNight() {
        assertThat(Scenery.DAY_SKY.getHue()).isBetween(180.0, 205.0);
        assertThat(Scenery.NIGHT_SKY.getHue()).isBetween(230.0, 250.0);
        assertThat(MascotContrast.luminance(Scenery.NIGHT_SKY)).isLessThan(0.05);
        // The default Mango: dark outline well readable on the day sky, the body itself on the night sky.
        assertThat(MascotContrast.ratio(MascotPalette.DARK_OUTLINE, Scenery.DAY_SKY)).isGreaterThan(7);
        assertThat(MascotContrast.ratio(MascotPreset.MANGO.color(), Scenery.NIGHT_SKY)).isGreaterThan(6);
    }
}
