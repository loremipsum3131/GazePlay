package net.gazeplay.sdk.mascot;

import javafx.scene.paint.Color;

/** The body colours of the kit ({@code manifest.json}, {@code presets}); {@link #MANGO} is the default. */
public enum MascotPreset {
    MANGO("#FFB800"),
    TURQUOISE("#19BBD0"),
    APPLE("#8BCB20"),
    RASPBERRY("#F04488"),
    BLUEBERRY("#9254D5"),
    STRAWBERRY("#EF4444"),
    OCEAN("#427BE5"),
    SNOW("#FFFFFF");

    private final String hex;

    MascotPreset(String hex) {
        this.hex = hex;
    }

    /** {@code #RRGGBB}, upper case. */
    public String hex() {
        return hex;
    }

    public Color color() {
        return Color.web(hex);
    }

    /** The palette of the kit with this body colour. */
    public MascotPalette palette() {
        return MascotPalette.DEFAULT.withBody(color());
    }

    /** The preset of body colour {@code hex} ({@code #RRGGBB}, any case), if it is one. */
    public static java.util.Optional<MascotPreset> of(String hex) {
        for (MascotPreset preset : values()) {
            if (preset.hex.equalsIgnoreCase(hex)) {
                return java.util.Optional.of(preset);
            }
        }
        return java.util.Optional.empty();
    }
}
