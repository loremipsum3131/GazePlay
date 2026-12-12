package net.gazeplay.games.pet.logic;

import java.util.ArrayList;
import java.util.List;

/**
 * The three needs of the pet (v1 {@code PetHouse.it}, {@code refill}, {@code waterNeeded}): each bar has
 * {@link #LIFE} segments and loses one at a time (the segment of {@link #next(int)} fades to white); washing,
 * eating and playing refill them. Without JavaFX.
 */
public final class Needs {

    /** Segments of a bar (v1 {@code LIFE_SIZE}). */
    public static final int LIFE = 18;
    /** The bar refilled by the shower (blue). */
    public static final int WASH = 0;
    /** The bar refilled by eating (red). */
    public static final int FOOD = 1;
    /** The bar refilled by the ball (green). */
    public static final int PLAY = 2;
    /** Drops of water on the pet for one refill of {@link #WASH}. */
    public static final int WATER = 100;

    private final int[] levels = {LIFE, LIFE, LIFE};
    private int waterNeeded = WATER;

    /**
     * What a refill does to the bar.
     *
     * @param fading    the segment that now fades to white (the regression goes on from there)
     * @param recolored the segments coloured again, in order
     * @param resumed   whether the regression starts again (a segment fades) and a goal is counted. v1 failed
     *                  (index out of the bar) on a nearly empty food or play bar, which left its regression stopped
     *                  until the next refill; fixed here (user decision of 2026-12-12): the missing segment is
     *                  skipped and the bar keeps emptying down to zero
     */
    public record Refill(int fading, List<Integer> recolored, boolean resumed) {
    }

    /** v1 {@code getIt}: the bar loses a level; returns the segment that fades (negative: the bar is empty). */
    public int next(int bar) {
        levels[bar]--;
        return levels[bar];
    }

    /** Current level (v1 {@code it[bar]}), from -1 (empty) to {@link #LIFE}. */
    public int level(int bar) {
        return levels[bar];
    }

    /** v1 {@code refill}: 2 segments (3 for food, 1 when nearly full); {@code null} when the bar is full. */
    public Refill refill(int bar) {
        if (levels[bar] >= LIFE) {
            return null;
        }
        if (levels[bar] < LIFE - 2 && bar == FOOD) {
            levels[bar] += 3;
        } else if (levels[bar] < LIFE - 1) {
            levels[bar] += 2;
        } else {
            levels[bar] += 1;
        }
        int fading = next(bar);
        int level = levels[bar];
        List<Integer> recolored = new ArrayList<>();
        recolored.add(level);
        if (level > 0) {
            recolored.add(level - 1);
        }
        if (bar != WASH && level < LIFE - 1 && level >= 2) {
            recolored.add(level - 2);
        }
        return new Refill(fading, List.copyOf(recolored), fading >= 0);
    }

    /** A drop of water on the pet; returns whether the pet had enough (the wash bar is then refilled). */
    public boolean drop() {
        waterNeeded--;
        if (waterNeeded <= 0) {
            waterNeeded = WATER;
            return true;
        }
        return false;
    }
}
