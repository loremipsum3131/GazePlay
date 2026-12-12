package net.gazeplay.games.simon.logic;

/**
 * The four coloured pads of the Simon board (v1 {@code Bouton}, identified by a French colour name). Declared in
 * the order v1 assigned the drawn musical notes: {@code musicNotes.get(0)} went to the red pad, then green, yellow
 * and blue.
 */
public enum Pad {
    /** v1 {@code "rouge"}, top right. */
    RED,
    /** v1 {@code "vert"}, top left. */
    GREEN,
    /** v1 {@code "jaune"}, bottom left. */
    YELLOW,
    /** v1 {@code "bleu"}, bottom right. */
    BLUE
}
