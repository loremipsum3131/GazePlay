package net.gazeplay.app;

import net.gazeplay.core.settings.Profile;
import net.gazeplay.core.settings.Profiles;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * Profile used at start-up, as v1 {@code GazePlayFxApp}: {@code --default-user} (which wins over {@code --user},
 * as in v1), else {@code --user <name>}, else the player chooses on the profile screen when there are named
 * profiles; with none, the default profile without asking.
 *
 * @param profile the profile to use, empty when the player must choose
 * @param invalidUser the {@code --user} name refused (not a simple name), or null
 */
record StartupProfile(Optional<Profile> profile, String invalidUser) {

    private static final Logger log = LoggerFactory.getLogger(StartupProfile.class);

    /** Whether the profile screen must be shown. */
    boolean ask() {
        return profile.isEmpty();
    }

    static StartupProfile resolve(Path home, String user, boolean defaultUser, List<Profile> profiles) {
        if (defaultUser) {
            return new StartupProfile(Optional.of(Profiles.defaultProfile(home)), null);
        }
        if (user != null) {
            Optional<Profile> named = Profiles.named(home, user);
            if (named.isPresent()) {
                return new StartupProfile(named, null);
            }
            log.warn("Profile name {} refused (not a simple name): default profile", user);
            return new StartupProfile(Optional.of(Profiles.defaultProfile(home)), user);
        }
        if (profiles.isEmpty()) {
            return new StartupProfile(Optional.of(Profiles.defaultProfile(home)), null);
        }
        return new StartupProfile(Optional.empty(), null);
    }
}
