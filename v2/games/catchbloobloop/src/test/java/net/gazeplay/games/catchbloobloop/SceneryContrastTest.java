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
 * BlooBloop stays visible on both backdrops: for every body colour of the kit, the outline the engine chooses from
 * the colour the game gives it (the sky above the horizon, the grass below) gives a silhouette of at least 3:1 (WCAG
 * 1.4.11) against that colour (computed: at least 3.1:1, 6.6:1 or more for the default Mango). The vector backdrops keep
 * flat, clear colours where he stands; the busy details are on the foreground elements, drawn above him with their
 * own dark outlines. Pure colour computations (no JavaFX toolkit needed).
 */
class SceneryContrastTest {

    private static final List<Color> BACKDROPS = List.of(Scenery.DAY_SKY, Scenery.DAY_GRASS, Scenery.NIGHT_SKY,
        Scenery.NIGHT_GRASS);

    private static Color outline(Color body, Color backdrop) {
        return MascotContrast.outline(body, MascotPalette.DARK_OUTLINE, MascotPalette.LIGHT_OUTLINE, backdrop);
    }

    @ParameterizedTest
    @EnumSource(MascotPreset.class)
    void everyBodyColourStandsOutFromTheSkiesAndTheGrass(MascotPreset preset) {
        for (Color backdrop : BACKDROPS) {
            Color outline = outline(preset.color(), backdrop);
            assertThat(MascotContrast.silhouette(preset.color(), outline, backdrop)).as("%s on %s", preset, backdrop)
                .isGreaterThanOrEqualTo(MascotContrast.GRAPHICS_AA);
        }
    }

    @Test
    void theSkiesAreTurquoiseByDayAndDeepBlueVioletAtNight() {
        assertThat(Scenery.DAY_SKY.getHue()).isBetween(180.0, 195.0);
        assertThat(Scenery.NIGHT_SKY.getHue()).isBetween(245.0, 260.0);
        assertThat(MascotContrast.luminance(Scenery.NIGHT_SKY)).isLessThan(0.05);
        // The default Mango: dark outline well readable on the day sky and grass, the body on the night sky.
        assertThat(MascotContrast.ratio(MascotPalette.DARK_OUTLINE, Scenery.DAY_SKY)).isGreaterThan(7);
        assertThat(MascotContrast.ratio(MascotPalette.DARK_OUTLINE, Scenery.DAY_GRASS)).isGreaterThan(7);
        assertThat(MascotContrast.ratio(MascotPreset.MANGO.color(), Scenery.NIGHT_SKY)).isGreaterThan(5);
    }
}
