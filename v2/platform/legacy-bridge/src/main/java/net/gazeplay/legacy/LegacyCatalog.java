package net.gazeplay.legacy;

import net.gazeplay.sdk.GameCategory;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The v1 games (generated from v1 by {@code scripts/legacy/DumpLegacyCatalog.java}) and their names in every
 * language (generated from the v1 {@code multilinguism.csv}).
 */
public final class LegacyCatalog {

    static final String CATALOG = "net/gazeplay/legacy/legacy-games.tsv";
    static final String NAMES = "net.gazeplay.legacy.i18n.messages";
    /** v1 menu order within a category: absolute priority, then priority (both higher first), then name. */
    private static final Comparator<LegacyGame> V1_ORDER = Comparator.comparing(LegacyGame::category)
        .thenComparing(Comparator.comparingInt(LegacyGame::absolutePriority).reversed())
        .thenComparing(Comparator.comparingInt(LegacyGame::priority).reversed())
        .thenComparing(LegacyGame::nameCode);

    private final List<LegacyGame> games;

    LegacyCatalog(List<LegacyGame> games) {
        this.games = games.stream().sorted(V1_ORDER).toList();
    }

    /** The catalog shipped with the bridge. */
    public static LegacyCatalog load() {
        try (InputStream in = LegacyCatalog.class.getClassLoader().getResourceAsStream(CATALOG)) {
            if (in == null) {
                throw new IllegalStateException("Missing " + CATALOG);
            }
            return parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Parses {@code nameCode TAB categories TAB thumbnail TAB absolutePriority TAB priority} lines; the categories are
     * separated by commas.
     */
    static LegacyCatalog parse(String tsv) {
        List<LegacyGame> games = new ArrayList<>();
        tsv.lines().filter(line -> !line.isBlank() && !line.startsWith("#")).forEach(line -> {
            String[] fields = line.split("\t", -1);
            if (fields.length != 5) {
                throw new IllegalArgumentException("Invalid catalog line: " + line);
            }
            List<GameCategory> categories = java.util.Arrays.stream(fields[1].split(",", -1))
                .map(String::strip).map(GameCategory::valueOf).toList();
            games.add(new LegacyGame(fields[0], categories, fields[2],
                Integer.parseInt(fields[3]), Integer.parseInt(fields[4])));
        });
        return new LegacyCatalog(games);
    }

    /** Every v1 game, in the v1 menu order. */
    public List<LegacyGame> games() {
        return games;
    }

    /** The games whose v1 name is not in {@code ported} (ignoring case): those not ported to v2 yet. */
    public LegacyCatalog without(Collection<String> ported) {
        Set<String> names = ported.stream().map(name -> name.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
        return new LegacyCatalog(games.stream()
            .filter(game -> !names.contains(game.nameCode().toLowerCase(Locale.ROOT)))
            .toList());
    }

    /** The game with this v1 name, ignoring case (v1 command lines). */
    public Optional<LegacyGame> find(String nameCode) {
        return games.stream().filter(game -> game.nameCode().equalsIgnoreCase(nameCode)).findFirst();
    }

    /** Name of the game in {@code locale}, English when not translated (never the system language). */
    public static String name(LegacyGame game, Locale locale) {
        try {
            ResourceBundle names = ResourceBundle.getBundle(NAMES, locale, LegacyCatalog.class.getClassLoader(),
                ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES));
            return names.containsKey(game.nameCode()) ? names.getString(game.nameCode()) : game.nameCode();
        } catch (MissingResourceException e) {
            return game.nameCode();
        }
    }
}
