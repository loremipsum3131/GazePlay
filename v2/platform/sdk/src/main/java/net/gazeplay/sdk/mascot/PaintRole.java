package net.gazeplay.sdk.mascot;

import java.util.Optional;

/**
 * Semantic paints of the kit ({@code data-fill-role}, {@code data-stroke-role}): a shape is painted by role, so
 * that a new body colour never changes the eyes, the mouth or the tongue.
 */
public enum PaintRole {
    BODY("body"),
    OUTLINE("outline"),
    EYE_WHITE("eyeWhite"),
    PUPIL("pupil"),
    MOUTH("mouth"),
    TONGUE("tongue"),
    HIGHLIGHT("highlight");

    private final String svgName;

    PaintRole(String svgName) {
        this.svgName = svgName;
    }

    /** Value of the role in the SVG files: {@code eyeWhite}. */
    public String svgName() {
        return svgName;
    }

    /** The role named {@code value} in an SVG file, if any. */
    static Optional<PaintRole> fromSvg(String value) {
        for (PaintRole role : values()) {
            if (role.svgName.equals(value)) {
                return Optional.of(role);
            }
        }
        return Optional.empty();
    }
}
