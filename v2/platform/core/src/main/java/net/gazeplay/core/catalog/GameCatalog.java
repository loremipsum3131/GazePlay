package net.gazeplay.core.catalog;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameDescriptor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.ServiceLoader;
import java.util.Set;

/**
 * Games found on the class path. Games register themselves (annotation processor of the SDK): nothing in
 * the application names a particular game (ADR-0004).
 */
public final class GameCatalog {

    private static final Logger log = LoggerFactory.getLogger(GameCatalog.class);

    private final List<GameDescriptor> games;

    private GameCatalog(List<GameDescriptor> games) {
        this.games = List.copyOf(games);
    }

    /** Discovers the games visible to {@code loader} without instantiating them. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static GameCatalog discover(ClassLoader loader) {
        List<GameDescriptor> found = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        ServiceLoader<Game> loaded = ServiceLoader.load(Game.class, loader);
        loaded.stream().forEach(provider -> {
            try {
                GameDescriptor descriptor = GameDescriptor.of((Class) provider.type());
                if (ids.add(descriptor.id())) {
                    found.add(descriptor);
                } else {
                    log.error("Duplicate game id {} ({}): ignored", descriptor.id(), provider.type().getName());
                }
            } catch (RuntimeException e) {
                log.error("Invalid game {}: ignored", provider.type().getName(), e);
            }
        });
        found.sort(MenuOrder.v1(GameDescriptor::absolutePriority, GameDescriptor::priority, GameDescriptor::id));
        return new GameCatalog(found);
    }

    /** All games, in the v1 menu order with their id as name ({@link MenuOrder}). */
    public List<GameDescriptor> games() {
        return games;
    }

    /** The game with this id, or with this v1 name (so that v1 command lines keep working). */
    public Optional<GameDescriptor> find(String idOrLegacyName) {
        return games.stream()
            .filter(game -> game.id().equals(idOrLegacyName) || game.legacyName().equalsIgnoreCase(idOrLegacyName))
            .findFirst();
    }
}
