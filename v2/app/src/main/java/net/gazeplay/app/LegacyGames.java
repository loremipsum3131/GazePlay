package net.gazeplay.app;

import net.gazeplay.core.catalog.GameCatalog;
import net.gazeplay.legacy.LegacyCatalog;
import net.gazeplay.legacy.LegacyInstallation;
import net.gazeplay.legacy.LegacyLaunch;
import net.gazeplay.sdk.GameDescriptor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.Optional;

/**
 * The GazePlay 1.x games not ported yet, run by the installed 1.x distribution (ADR-0010).
 *
 * @param user v1 profile given on the command line, passed to the 1.x games (null: default profile)
 */
record LegacyGames(LegacyInstallation installation, LegacyCatalog catalog, String user) {

    private static final Logger log = LoggerFactory.getLogger(LegacyGames.class);

    /**
     * The 1.x games of the distribution at {@code home} (if any), minus those {@code ported} provides, for the
     * default profile. Reads the distribution (its manifest, {@code lib/}): never on the JavaFX thread.
     *
     * @param manifestRequired whether the distribution must come with its SHA-256 manifest (shipped one)
     */
    static Optional<LegacyGames> locate(Optional<Path> home, boolean manifestRequired, GameCatalog ported) {
        Optional<LegacyInstallation> installation = home.flatMap(path -> LegacyInstallation.at(path, manifestRequired));
        if (installation.isEmpty()) {
            log.info("No GazePlay 1.x distribution in {}: only the ported games are available", home);
            return Optional.empty();
        }
        LegacyCatalog remaining = LegacyCatalog.load().without(ported.games().stream()
            .map(GameDescriptor::legacyName).filter(name -> !name.isEmpty()).toList());
        log.info("{} GazePlay 1.x games run by {}", remaining.games().size(), installation.get().home());
        return Optional.of(new LegacyGames(installation.get(), remaining, null));
    }

    /** The same games for the profile {@code user} (null: default profile). No I/O. */
    LegacyGames forUser(String user) {
        String profile = user;
        if (user != null && !LegacyLaunch.isValidUser(user)) {
            log.warn("Ignored profile name {}: not a simple name; GazePlay 1.x games use the default profile", user);
            profile = null;
        }
        return new LegacyGames(installation, catalog, profile);
    }
}
