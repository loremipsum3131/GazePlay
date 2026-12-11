package net.gazeplay.sdk;

import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Metadata of a game, read from its {@link GazePlayGame} annotation without instantiating it.
 *
 * @param id         stable identifier
 * @param legacyName v1 name of the game, empty for games created in v2
 * @param category   menu category
 * @param type     game class
 * @param variants variant constants, in declaration order (a single {@link NoVariant#DEFAULT} if none)
 * @param sharesResourcesWith module whose resources this game shares ({@link GazePlayGame#sharesResourcesWith}),
 *                            empty if none
 */
public record GameDescriptor(String id, String legacyName, GameCategory category, Class<? extends Game<?>> type,
                             List<Enum<?>> variants, String sharesResourcesWith) {

    /** Allowed game identifiers. */
    public static final Pattern ID_PATTERN = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

    public GameDescriptor {
        Objects.requireNonNull(legacyName, "legacyName");
        Objects.requireNonNull(sharesResourcesWith, "sharesResourcesWith");
        if (!sharesResourcesWith.isEmpty() && !id.startsWith(sharesResourcesWith + "-")) {
            throw new IllegalArgumentException("Game " + id + " cannot share the resources of " + sharesResourcesWith);
        }
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(type, "type");
        if (!ID_PATTERN.matcher(id).matches()) {
            throw new IllegalArgumentException("Invalid game id: " + id);
        }
        if (variants.isEmpty()) {
            throw new IllegalArgumentException("A game needs at least one variant: " + id);
        }
        variants = List.copyOf(variants);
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
        return new GameDescriptor(annotation.id(), annotation.legacyName(), annotation.category(), type, constants,
            annotation.sharesResourcesWith());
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

    /** Variant whose {@link Enum#name()} is {@code name}, ignoring case. */
    public Enum<?> variant(String name) {
        return variants.stream()
            .filter(variant -> variant.name().equalsIgnoreCase(name))
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Unknown variant " + name + " for game " + id
                + "; available: " + variants));
    }
}
