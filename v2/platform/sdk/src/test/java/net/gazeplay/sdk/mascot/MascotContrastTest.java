package net.gazeplay.sdk.mascot;

import javafx.scene.paint.Color;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/** WCAG contrast, choice of the outline, palettes and preferences. */
class MascotContrastTest {

    private static final Color DARK = MascotPalette.DARK_OUTLINE;
    private static final Color LIGHT = MascotPalette.LIGHT_OUTLINE;

    @Test
    void luminanceAndRatiosAreThoseOfWcag() {
        assertThat(MascotContrast.luminance(Color.WHITE)).isCloseTo(1, within(1e-9));
        assertThat(MascotContrast.luminance(Color.BLACK)).isCloseTo(0, within(1e-9));
        assertThat(MascotContrast.ratio(Color.BLACK, Color.WHITE)).isCloseTo(21, within(1e-9));
        assertThat(MascotContrast.ratio(Color.WHITE, Color.WHITE)).isCloseTo(1, within(1e-9));
        // Reference value: #777777 on white is 4.48:1.
        assertThat(MascotContrast.ratio(Color.web("#777777"), Color.WHITE)).isCloseTo(4.48, within(0.01));
    }

    /** The kit colours keep the dark outline of the kit, which stays readable on them (AA for graphics). */
    @ParameterizedTest
    @EnumSource(MascotPreset.class)
    void everyPresetKeepsAReadableDarkOutline(MascotPreset preset) {
        Color outline = MascotContrast.outline(preset.color(), DARK, LIGHT, null);
        assertThat(outline).isEqualTo(DARK);
        assertThat(MascotContrast.ratio(outline, preset.color())).isGreaterThanOrEqualTo(MascotContrast.GRAPHICS_AA);
    }

    @Test
    void aDarkBodyGetsALightOutline() {
        Color navy = Color.web("#1A2050");
        assertThat(MascotContrast.outline(navy, DARK, LIGHT, null)).isEqualTo(LIGHT);
        assertThat(MascotContrast.outline(Color.BLACK, DARK, LIGHT, Color.WHITE)).isEqualTo(LIGHT);
    }

    @Test
    void theBackdropDecidesOnlyWhenTheBodyDoesNotStandOutFromIt() {
        Color ocean = MascotPreset.OCEAN.color();
        Color blueBackdrop = Color.web("#3F78E0");
        // Both outlines readable on the body; the body blends into the backdrop: the light outline draws it.
        assertThat(MascotContrast.ratio(ocean, blueBackdrop)).isLessThan(MascotContrast.GRAPHICS_AA);
        assertThat(MascotContrast.outline(ocean, DARK, LIGHT, blueBackdrop)).isEqualTo(LIGHT);
        // A dark backdrop: the body stands out by itself, the outline of the kit stays.
        assertThat(MascotContrast.outline(ocean, DARK, LIGHT, Color.web("#10131A"))).isEqualTo(DARK);
        assertThat(MascotContrast.silhouette(ocean, LIGHT, blueBackdrop)).isGreaterThan(3);
    }

    @Test
    void theHaloIsLightOnDarkBackdropsAndDarkOnLightOnes() {
        assertThat(MascotContrast.luminance(MascotContrast.halo(Color.BLACK))).isGreaterThan(0.9);
        assertThat(MascotContrast.luminance(MascotContrast.halo(null))).isGreaterThan(0.9);
        assertThat(MascotContrast.luminance(MascotContrast.halo(Color.WHITE))).isLessThan(0.1);
    }

    @Test
    void aNewBodyColourChangesOnlyTheBody() {
        MascotPalette palette = MascotPalette.DEFAULT.withBody(Color.web("#19BBD0", 0.4));
        assertThat(palette.bodyHex()).isEqualTo("#19BBD0");
        assertThat(palette.body().getOpacity()).isEqualTo(1);
        for (PaintRole role : PaintRole.values()) {
            if (role != PaintRole.BODY) {
                assertThat(palette.color(role)).as(role.name()).isEqualTo(MascotPalette.DEFAULT.color(role));
            }
        }
        assertThat(MascotPalette.DEFAULT.color(PaintRole.TONGUE)).isEqualTo(Color.web("#F46A79"));
        assertThat(MascotPreset.of("#ffb800")).contains(MascotPreset.MANGO);
        assertThat(MascotPreset.of("#123456")).isEmpty();
    }

    @Test
    void preferencesValidateAndStep() {
        MascotPreferences defaults = MascotPreferences.DEFAULT;
        assertThat(defaults.color()).isEqualTo("#FFB800");
        assertThat(defaults.palette()).isEqualTo(MascotPalette.DEFAULT);
        assertThat(defaults.withSizePercent(500).sizePercent()).isEqualTo(MascotPreferences.MAX_SIZE);
        assertThat(defaults.withSizePercent(10).sizePercent()).isEqualTo(MascotPreferences.MIN_SIZE);
        assertThat(defaults.withColor(Color.web("#19bbd0")).color()).isEqualTo("#19BBD0");
        assertThat(new MascotPreferences(true, "#abcdef", 100, false, false, false).color()).isEqualTo("#ABCDEF");
        assertThatThrownBy(() -> new MascotPreferences(true, "red", 100, false, false, false))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MascotPreferences(true, "#FFB800", 20, false, false, false))
            .isInstanceOf(IllegalArgumentException.class);
        MascotPreferences changed = defaults.withEnabled(false).withHalo(true).withHighContrast(true)
            .withReducedMotion(true);
        assertThat(changed).isEqualTo(new MascotPreferences(false, "#FFB800", 100, true, true, true));
    }
}
