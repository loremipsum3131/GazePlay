package net.gazeplay.games.simon.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

/** The musical notes of the pads (v1 {@code Simon.initMusicNotes}). */
public final class Notes {

    /** The seven notes of v1, in the order of its list before the shuffle; each is a sound {@code <note>.mp3}. */
    public static final List<String> ALL = List.of("do", "fa", "la", "mi", "re", "si", "sol");

    private Notes() {
    }

    /**
     * v1: the seven notes shuffled, the first four given to the red, green, yellow and blue pads. Four different
     * notes, drawn anew at each game.
     */
    public static Map<Pad, String> draw(RandomGenerator random) {
        List<String> notes = new ArrayList<>(ALL);
        Collections.shuffle(notes, random);
        Map<Pad, String> byPad = new EnumMap<>(Pad.class);
        int next = 0;
        for (Pad pad : Pad.values()) {
            byPad.put(pad, notes.get(next++));
        }
        return byPad;
    }
}
