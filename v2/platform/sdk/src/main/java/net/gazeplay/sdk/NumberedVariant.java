package net.gazeplay.sdk;

/**
 * Optional interface of a variant enum whose variants also take a whole number chosen on the variant screen (v1
 * trainSwitches: the number of trains, which v1 asked in a text field). The variant screen then shows the number
 * with "−" / "+" tiles, selectable by gaze or click, above the variants that take it; the chosen number is kept for
 * "play again" and for the rest of the run of the application.
 * <pre>{@code
 * public enum TrainVariant implements NumberedVariant {
 *     CLASSIC_3, UNIQUE_3, ...;
 *     private static final VariantNumber TRAINS = new VariantNumber("trains", 1, 50, 10);
 *     public VariantNumber number() { return name().startsWith("UNIQUE") ? TRAINS : null; }
 * }
 * }</pre>
 * Every variant of a game that takes a number takes the same one (checked by {@link GameDescriptor}).
 */
public interface NumberedVariant {

    /** The number this variant takes, or {@code null} when it takes none. */
    VariantNumber number();
}
