package net.gazeplay.core.catalog;

import java.util.Comparator;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/**
 * Order of the games in a category of the menu, as the v1 {@code GameSummaryComparator}: absolute priority (higher
 * first), then priority (higher first), then name in the user's language (natural order of the strings, as v1).
 */
public final class MenuOrder {

    private MenuOrder() {
    }

    /** The v1 order of entries of type {@code T}, whatever their origin (v2 games or GazePlay 1.x games). */
    public static <T> Comparator<T> v1(ToIntFunction<T> absolutePriority, ToIntFunction<T> priority,
                                       Function<T, String> name) {
        return Comparator.<T>comparingInt(absolutePriority).reversed()
            .thenComparing(Comparator.<T>comparingInt(priority).reversed())
            .thenComparing(name);
    }
}
