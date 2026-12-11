package net.gazeplay.sdk;

import java.util.regex.Pattern;

/**
 * Optional interface of a variant enum whose variants come in groups, as the tabs of the v1 variant dialog
 * ({@code GameVariantDialog}): Classic / ImageShrink for egg, Static / Dynamic for memory, levels 1-5, 6-11... for
 * rushhour. The variant screen then shows the groups, selectable by gaze or click, and the variants of the selected
 * group only; the first group is selected when the screen opens.
 * <pre>{@code
 * public enum EggVariant implements GroupedVariant {
 *     CLASSIC_2(...), IMAGE_SHRINK_2(...);
 *     public String group() { return shrink ? "IMAGE_SHRINK" : "CLASSIC"; }
 * }
 * }</pre>
 * Groups appear in the order of their first variant. The label of a group is the text {@code group.<group>} of the
 * game ({@code group.IMAGE_SHRINK}), or the group name in lower case when missing.
 */
public interface GroupedVariant {

    /** Allowed group names: letters, digits and underscores. */
    Pattern GROUP_PATTERN = Pattern.compile("[A-Za-z0-9_]+");

    /** Group of this variant: letters, digits and underscores ({@link #GROUP_PATTERN}). */
    String group();
}
