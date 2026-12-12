package net.gazeplay.sdk;

import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Metadata of a game, read from its {@link GazePlayGame} annotation without instantiating it.
 *
 * @param id         stable identifier
 * @param legacyName v1 name of the game, empty for games created in v2
 * @param categories menu categories, at least one, without repetition; the first is the main category
 * @param type     game class
 * @param variants variant constants, in declaration order (a single {@link NoVariant#DEFAULT} if none)
 * @param sharesResourcesWith module whose resources this game shares ({@link GazePlayGame#sharesResourcesWith}),
 *                            empty if none
 * @param priority         v1 menu priority within a category ({@link GazePlayGame#priority}), higher first
 * @param absolutePriority v1 menu absolute priority ({@link GazePlayGame#absolutePriority}), higher first
 */
public record GameDescriptor(String id, String legacyName, List<GameCategory> categories,
                             Class<? extends Game<?>> type, List<Enum<?>> variants, String sharesResourcesWith,
                             int priority, int absolutePriority) {

    /** Allowed game identifiers. */
    public static final Pattern ID_PATTERN = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

    public GameDescriptor {
        Objects.requireNonNull(legacyName, "legacyName");
        Objects.requireNonNull(sharesResourcesWith, "sharesResourcesWith");
        if (!sharesResourcesWith.isEmpty() && !id.startsWith(sharesResourcesWith + "-")) {
            throw new IllegalArgumentException("Game " + id + " cannot share the resources of " + sharesResourcesWith);
        }
        categories = List.copyOf(categories);
        if (categories.isEmpty()) {
            throw new IllegalArgumentException("A game needs at least one category: " + id);
        }
        if (Set.copyOf(categories).size() != categories.size()) {
            throw new IllegalArgumentException("Repeated category for game " + id + ": " + categories);
        }
        Objects.requireNonNull(type, "type");
        if (!ID_PATTERN.matcher(id).matches()) {
            throw new IllegalArgumentException("Invalid game id: " + id);
        }
        if (variants.isEmpty()) {
            throw new IllegalArgumentException("A game needs at least one variant: " + id);
        }
        variants = List.copyOf(variants);
        for (Enum<?> variant : variants) {
            if (variant instanceof GroupedVariant grouped
                && (grouped.group() == null || !GroupedVariant.GROUP_PATTERN.matcher(grouped.group()).matches())) {
                throw new IllegalArgumentException("Invalid group " + grouped.group() + " of variant " + variant
                    + " of game " + id);
            }
        }
        for (Enum<?> variant : variants) {
            String folder = userFolderOf(variant);
            if (folder != null && !UserFolderVariant.FOLDER_PATTERN.matcher(folder).matches()) {
                throw new IllegalArgumentException("Invalid user folder " + folder + " of variant " + variant
                    + " of game " + id);
            }
            String setting = variant instanceof UserFolderVariant folders ? folders.legacyFolderSetting() : null;
            if (setting != null && (folder == null || !GameStorage.V1_SETTING_PATTERN.matcher(setting).matches())) {
                throw new IllegalArgumentException("Invalid v1 folder setting " + setting + " of variant " + variant
                    + " of game " + id);
            }
            if (folder != null && numberOf(variant) != null) {
                throw new IllegalArgumentException("Variant " + variant + " of game " + id
                    + " cannot take both a number and a user folder");
            }
        }
        if (variants.stream().map(GameDescriptor::numberOf).filter(Objects::nonNull).distinct().count() > 1) {
            throw new IllegalArgumentException("The variants of game " + id + " take different numbers: "
                + "every NumberedVariant must return the same VariantNumber (or null)");
        }
    }

    private static VariantNumber numberOf(Enum<?> variant) {
        return variant instanceof NumberedVariant numbered ? numbered.number() : null;
    }

    /**
     * The number the variants of this game take ({@link NumberedVariant}), the same for all of them; empty when no
     * variant takes one.
     */
    public java.util.Optional<VariantNumber> variantNumber() {
        return variants.stream().map(GameDescriptor::numberOf).filter(Objects::nonNull).findFirst();
    }

    /**
     * The folder of the user's files whose sub-folders are offered with {@code variant} ({@link UserFolderVariant}),
     * or null for a plain variant.
     */
    public static String userFolderOf(Enum<?> variant) {
        return variant instanceof UserFolderVariant folders ? folders.userFolder() : null;
    }

    /**
     * The v1 setting naming the folder of {@code variant} ({@link UserFolderVariant#legacyFolderSetting()}), or null
     * when it has none.
     */
    public static String legacyFolderSettingOf(Enum<?> variant) {
        return userFolderOf(variant) == null ? null : ((UserFolderVariant) variant).legacyFolderSetting();
    }

    /** Whether {@code variant} takes the {@linkplain #variantNumber() number} of the game. */
    public static boolean takesNumber(Enum<?> variant) {
        return numberOf(variant) != null;
    }

    /** Reads the descriptor of {@code type}. */
    public static GameDescriptor of(Class<? extends Game<?>> type) {
        GazePlayGame annotation = type.getAnnotation(GazePlayGame.class);
        if (annotation == null) {
            throw new IllegalArgumentException(type.getName() + " is not annotated with @GazePlayGame");
        }
        if (!Modifier.isPublic(type.getModifiers()) || !Modifier.isFinal(type.getModifiers())) {
            throw new IllegalArgumentException(type.getName() + " must be public final");
        }
        List<Enum<?>> constants = List.of(annotation.variants().getEnumConstants());
        return new GameDescriptor(annotation.id(), annotation.legacyName(), List.of(annotation.category()), type,
            constants, annotation.sharesResourcesWith(), annotation.priority(), annotation.absolutePriority());
    }

    /** Main category: the first declared. */
    public GameCategory category() {
        return categories.get(0);
    }

    /** Whether the menu shows the game in {@code category}. */
    public boolean isIn(GameCategory category) {
        return categories.contains(category);
    }

    /** Classpath folder of the game's resources, for example {@code games/bubbles/}. */
    public String resourceRoot() {
        return "games/" + id + "/";
    }

    /**
     * Classpath folders searched for the game's resources and texts, most specific first: the game's own
     * folder, then, for a game that {@linkplain GazePlayGame#sharesResourcesWith shares} its module's
     * resources, the module's folder ({@code games/bubbles-portrait/}, then {@code games/bubbles/}).
     */
    public List<String> resourceRoots() {
        return sharesResourcesWith.isEmpty() ? List.of(resourceRoot())
            : List.of(resourceRoot(), "games/" + sharesResourcesWith + "/");
    }

    /**
     * Groups of the variants ({@link GroupedVariant}), in the order of their first variant; empty when the variants
     * are not grouped.
     */
    public List<String> variantGroups() {
        return variants.stream()
            .filter(GroupedVariant.class::isInstance)
            .map(variant -> ((GroupedVariant) variant).group())
            .distinct()
            .toList();
    }

    /** Variants of {@code group}, in declaration order (all the variants when they are not grouped). */
    public List<Enum<?>> variantsOf(String group) {
        return variants.stream()
            .filter(variant -> !(variant instanceof GroupedVariant grouped) || grouped.group().equals(group))
            .toList();
    }

    /** Variant whose {@link Enum#name()} is {@code name}, ignoring case. */
    public Enum<?> variant(String name) {
        return variants.stream()
            .filter(variant -> variant.name().equalsIgnoreCase(name))
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Unknown variant " + name + " for game " + id
                + "; available: " + variants));
    }
}
