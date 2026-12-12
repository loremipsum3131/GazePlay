package net.gazeplay.games.simon;

import net.gazeplay.games.simon.logic.SimonRules.Mode;
import net.gazeplay.sdk.GroupedVariant;

/**
 * v1 {@code SimonGameVariant}, same names and order. Labels: {@code variant.<NAME>} (v1 Easy, Normal, Hard,
 * "Simon copy you", Multiplayer). Groups: the v1 tabs Classic, Simon Copy and Multiplayer ({@code group.<GROUP>},
 * in English in every language as in v1, which did not translate them).
 */
public enum SimonVariant implements GroupedVariant {
    EASY_CLASSIC(Mode.CLASSIC, 10),
    NORMAL_CLASSIC(Mode.CLASSIC, 22),
    HARD_CLASSIC(Mode.CLASSIC, 33),
    MODE2(Mode.COPY, 33),
    MODE3(Mode.MULTIPLAYER, 33);

    private final Mode mode;
    private final int noteLimit;

    SimonVariant(Mode mode, int noteLimit) {
        this.mode = mode;
        this.noteLimit = noteLimit;
    }

    /** How the sequence is built. */
    public Mode mode() {
        return mode;
    }

    /** v1 tabs of the variant dialog. */
    @Override
    public String group() {
        return switch (mode) {
            case CLASSIC -> "CLASSIC";
            case COPY -> "COPY";
            case MULTIPLAYER -> "MULTIPLAYER";
        };
    }

    /** v1 {@code nbNoteMax}: 10 (Easy), 22 (Normal), 33 otherwise (never reached in multiplayer). */
    public int noteLimit() {
        return noteLimit;
    }
}
