package net.gazeplay.legacy;

import net.gazeplay.sdk.GameCategory;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * A v1 game, as listed by the v1 menu.
 *
 * @param nameCode         v1 identifier ({@code --game} of the v1 launcher), e.g. {@code Ninja}
 * @param categories       menu categories (v1 {@code GameSummary.categories}, in the v1 order), at least one
 * @param thumbnail        resource path of the thumbnail inside the v1 distribution, e.g.
 *                         {@code data/common/Thumbnails/ninja.png}
 * @param absolutePriority v1 {@code GameSummary.absolutePriority} (higher first, whatever the name)
 * @param priority         v1 {@code GameSummary.priority} (higher first within a category)
 */
public record LegacyGame(String nameCode, List<GameCategory> categories, String thumbnail, int absolutePriority,
                         int priority) {

    /** v1 name codes: letters, digits, spaces and a few separators ({@code Math101: Addition}). */
    static final Pattern NAME_CODE = Pattern.compile("[A-Za-z0-9][A-Za-z0-9 :_-]*");
    private static final Pattern THUMBNAIL = Pattern.compile("data/[A-Za-z0-9_/.-]+\\.(png|jpg|jpeg|gif)");

    public LegacyGame {
        categories = List.copyOf(categories);
        if (categories.isEmpty() || Set.copyOf(categories).size() != categories.size()) {
            throw new IllegalArgumentException("Invalid categories for " + nameCode + ": " + categories);
        }
        if (!NAME_CODE.matcher(nameCode).matches()) {
            throw new IllegalArgumentException("Invalid v1 game name: " + nameCode);
        }
        if (!THUMBNAIL.matcher(thumbnail).matches() || thumbnail.contains("..")) {
            throw new IllegalArgumentException("Invalid thumbnail path for " + nameCode + ": " + thumbnail);
        }
    }

    /** A game in a single category. */
    public LegacyGame(String nameCode, GameCategory category, String thumbnail, int absolutePriority, int priority) {
        this(nameCode, List.of(Objects.requireNonNull(category, "category")), thumbnail, absolutePriority, priority);
    }

    /** Main category: the first one. */
    public GameCategory category() {
        return categories.get(0);
    }

    /** Whether the menu shows the game in {@code category}. */
    public boolean isIn(GameCategory category) {
        return categories.contains(category);
    }
}
