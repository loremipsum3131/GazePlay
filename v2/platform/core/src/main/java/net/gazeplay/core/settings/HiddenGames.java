package net.gazeplay.core.settings;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Games left out of the home screen ({@code HIDDEN_GAMES}, v2 only: v1 ignores the key and keeps it), by v2 game
 * id, separated by commas as v1 writes its other sets ({@code FAVORITE_GAMES}). Every game is shown by default,
 * new ones included: the profile lists what it hides, not what it keeps.
 *
 * @param ids the hidden game ids, in their order
 */
public record HiddenGames(Set<String> ids) {

    /** Nothing hidden. */
    public static final HiddenGames NONE = new HiddenGames(Set.of());

    public HiddenGames {
        Set<String> clean = new LinkedHashSet<>();
        for (String id : ids) {
            String trimmed = id == null ? "" : id.trim();
            // A comma would split the id when read back; game ids never contain one.
            if (!trimmed.isEmpty() && trimmed.indexOf(',') < 0) {
                clean.add(trimmed);
            }
        }
        ids = java.util.Collections.unmodifiableSet(clean);
    }

    /** The games of {@code ids} (blank and duplicate ids dropped). */
    public static HiddenGames of(Collection<String> ids) {
        return ids.isEmpty() ? NONE : new HiddenGames(new LinkedHashSet<>(ids));
    }

    /** The value of {@code HIDDEN_GAMES}; missing or blank: nothing hidden. */
    public static HiddenGames parse(String value) {
        if (value == null || value.isBlank()) {
            return NONE;
        }
        return of(List.of(value.split(",", -1)));
    }

    /** Whether the game {@code id} is hidden. */
    public boolean hides(String id) {
        return ids.contains(id);
    }

    /** The value written in {@code HIDDEN_GAMES} (empty when nothing is hidden). */
    public String value() {
        return String.join(",", ids);
    }
}
