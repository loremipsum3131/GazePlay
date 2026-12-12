package net.gazeplay.games.pianosight.logic;

import java.util.Arrays;
import java.util.OptionalInt;

/**
 * Rules of v1 {@code Piano}, without JavaFX. The keyboard is a ring of 14 tiles: 7 white ones (0 to 6) and 7 black
 * ones (7 to 13, of which 8 and 12 are hidden), and a circle in the middle.
 * <p>
 * Free play: a fixation on a tile plays note {@code tile * 85 / 13 + 30}. With instructions: the tile of the next
 * note of the song is lit; a fixation on it plays the note and lights the tile of the following one, or the circle
 * when the same tile must be played again. A tile entered while it is not the one expected looks pressed until the
 * gaze leaves it.
 * <p>
 * Each tile shows one of these fills (v1 compared the fill of the tiles): {@link #LIT}, {@link #normal(int)} or
 * {@link #pressed(int)}. v1 quirks are kept: the first note of a song lights the tile of its pitch class (0 to 11)
 * without the mapping used for the following notes, so the tile of a D sharp is the hidden tile 8; a fixation that
 * ends on a tile which is no longer lit consumes the next note silently; a fixation on the lit circle plays the note
 * even if the song has moved on meanwhile.
 */
public final class PianoRules {

    /** Number of tiles. */
    public static final int TILES = 14;
    /** Fill of the tile to play (v1 {@code TILE_COLORS}) and of the circle when lit. */
    public static final int LIT = -1;
    /** v1 {@code NOTE_NAMES}: the tile of each pitch class (C = 0). */
    private static final int[] TILE_OF_PITCH = {0, 7, 1, 8, 2, 3, 9, 4, 10, 5, 11, 6};

    private final boolean instructed;
    private final int[] fills = new int[TILES];
    private Song song;
    private int expected = -1;
    private boolean circleLit;

    /** @param instructed {@code true} to play by following the song, {@code false} for free play */
    public PianoRules(boolean instructed) {
        this.instructed = instructed;
        for (int tile = 0; tile < TILES; tile++) {
            fills[tile] = normal(tile);
        }
    }

    /** The usual fill of {@code tile} (v1 {@code color1}). */
    public static int normal(int tile) {
        return 2 * tile;
    }

    /** The pressed fill of {@code tile} (v1 {@code color2}). */
    public static int pressed(int tile) {
        return 2 * tile + 1;
    }

    /** Whether {@code tile} is one of the two hidden and disabled black tiles. */
    public static boolean hidden(int tile) {
        return tile == 8 || tile == 12;
    }

    /** Fill of {@code tile}: {@link #LIT}, {@link #normal(int)} or {@link #pressed(int)} of some tile. */
    public int fill(int tile) {
        return fills[tile];
    }

    /** Fills of all tiles. */
    public int[] fills() {
        return Arrays.copyOf(fills, TILES);
    }

    /** Whether the circle is lit: the same tile must be played again. */
    public boolean circleLit() {
        return circleLit;
    }

    /** The tile of the next note to play, -1 when the song is over (v1 {@code firstNote}). */
    public int expected() {
        return expected;
    }

    /** Starts {@code next} (v1 {@code loadMusicStream}): every tile back to normal, the first note lit. */
    public void load(Song next) {
        song = next;
        for (int tile = 0; tile < TILES; tile++) {
            fills[tile] = normal(tile);
        }
        expected = song.nextNote();
        if (expected != -1 && instructed) {
            fills[expected] = LIT;
        }
    }

    /**
     * The gaze enters {@code tile}: returns whether its fixation starts. With instructions, only the expected tile
     * starts one; another tile looks pressed.
     */
    public boolean enterTile(int tile) {
        if (!instructed || tile == expected) {
            return true;
        }
        fills[tile] = pressed(tile);
        return false;
    }

    /** The gaze leaves {@code tile}: a pressed tile is back to normal. */
    public void exitTile(int tile) {
        if (fills[tile] == pressed(tile)) {
            fills[tile] = normal(tile);
        }
    }

    /**
     * The fixation on {@code tile} completes: returns the MIDI key to play (a goal, with an explosion), or nothing.
     */
    public OptionalInt finishTile(int tile) {
        if (!instructed) {
            return OptionalInt.of(tile * 85 / 13 + 30);
        }
        int previous = expected;
        int key = song.key();
        advance();
        if (previous == -1 || fills[previous] != LIT) {
            return OptionalInt.empty();
        }
        if (expected != -1 && fills[expected] == LIT) {
            fills[previous] = pressed(tile);
            circleLit = true;
        } else {
            fills[previous] = pressed(tile);
            if (expected != -1) {
                fills[expected] = LIT;
            }
        }
        return OptionalInt.of(key);
    }

    /** The gaze enters the circle: returns whether its fixation starts. */
    public boolean enterCircle() {
        return circleLit && expected != -1;
    }

    /**
     * The fixation on the circle completes: the MIDI key to play (always a goal, no explosion) and whether the
     * keyboard was updated (v1 failed right after the note when the song had moved to its end meanwhile).
     */
    public CircleOutcome finishCircle() {
        int previous = expected;
        int key = song.key();
        advance();
        if (previous == -1) {
            return new CircleOutcome(key, false);
        }
        fills[previous] = normal(previous);
        circleLit = false;
        if (expected != -1) {
            fills[expected] = LIT;
        }
        return new CircleOutcome(key, true);
    }

    /** Result of {@link #finishCircle()}. */
    public record CircleOutcome(int key, boolean completed) {
    }

    private void advance() {
        int pitch = song.nextNote();
        expected = pitch > -1 ? TILE_OF_PITCH[pitch] : pitch;
    }
}
